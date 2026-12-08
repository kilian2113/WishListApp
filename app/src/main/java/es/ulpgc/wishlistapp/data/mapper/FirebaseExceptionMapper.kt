package es.ulpgc.wishlistapp.data.mapper

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
import es.ulpgc.wishlistapp.domain.error.BackendPermissionDeniedException
import es.ulpgc.wishlistapp.domain.error.EmailAlreadyRegisteredException
import es.ulpgc.wishlistapp.domain.error.InvalidCredentialsException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.error.TooManyLoginAttemptsException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.error.UserNotFoundException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

internal object FirebaseExceptionMapper {
    fun toDomainException(exception: Throwable): Throwable =
        when (exception) {
            is CancellationException,
            is BackendPermissionDeniedException,
            is NoInternetException,
            is InvalidCredentialsException,
            is UserNotFoundException,
            is EmailAlreadyRegisteredException,
            is TooManyLoginAttemptsException,
            is UserNotAuthenticatedException -> exception

            is FirebaseNetworkException -> NoInternetException(cause = exception)
            is FirebaseFirestoreException -> exception.toDomainException()
            is FirebaseAuthException -> exception.toDomainException()
            else -> exception
        }

    private fun FirebaseFirestoreException.toDomainException(): Throwable =
        when (code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                BackendPermissionDeniedException(
                    cause = this,
                    message = message.orEmpty()
                )

            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                UserNotAuthenticatedException(message = message.orEmpty(), cause = this)

            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                NoInternetException(message = message.orEmpty(), cause = this)

            else -> this
        }

    private fun FirebaseAuthException.toDomainException(): Throwable =
        when (this) {
            is FirebaseAuthInvalidCredentialsException ->
                InvalidCredentialsException(cause = this)

            is FirebaseAuthInvalidUserException -> when (errorCode) {
                "ERROR_USER_NOT_FOUND" -> UserNotFoundException(cause = this)
                else -> this
            }

            is FirebaseAuthUserCollisionException ->
                EmailAlreadyRegisteredException(cause = this)

            else -> when (errorCode) {
                "ERROR_NETWORK_REQUEST_FAILED" ->
                    NoInternetException(message = message.orEmpty(), cause = this)

                "ERROR_INVALID_CREDENTIAL",
                "ERROR_INVALID_LOGIN_CREDENTIALS",
                "ERROR_INVALID_EMAIL",
                "ERROR_INVALID_PASSWORD",
                "ERROR_WRONG_PASSWORD" ->
                    InvalidCredentialsException(message = message.orEmpty(), cause = this)

                "ERROR_USER_NOT_FOUND" ->
                    UserNotFoundException(message = message.orEmpty(), cause = this)

                "ERROR_EMAIL_ALREADY_IN_USE",
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                    EmailAlreadyRegisteredException(message = message.orEmpty(), cause = this)

                "ERROR_TOO_MANY_REQUESTS" ->
                    TooManyLoginAttemptsException(message = message.orEmpty(), cause = this)

                else -> this
            }
        }
}

private data class TimedOperationResult<T>(val value: T)

internal suspend fun <T> withFirestoreOperationTimeout(
    operation: suspend () -> T
): T {
    val result = withTimeoutOrNull(FIRESTORE_OPERATION_TIMEOUT_MILLIS) {
        TimedOperationResult(operation())
    }
    return if (result == null) {
        throw NoInternetException()
    } else {
        result.value
    }
}

internal suspend fun <T> runMappedFirebaseOperation(
    operation: suspend () -> T
): Result<T> =
    try {
        Result.success(operation())
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Result.failure(FirebaseExceptionMapper.toDomainException(exception))
    }

private const val FIRESTORE_OPERATION_TIMEOUT_MILLIS = 10_000L

internal fun <T> Result<T>.mapFirebaseExceptions(): Result<T> =
    fold(
        onSuccess = { Result.success(it) },
        onFailure = { exception ->
            Result.failure(FirebaseExceptionMapper.toDomainException(exception))
        }
    )
