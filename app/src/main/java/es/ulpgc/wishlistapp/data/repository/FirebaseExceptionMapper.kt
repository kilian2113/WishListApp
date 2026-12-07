package es.ulpgc.wishlistapp.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
import es.ulpgc.wishlistapp.domain.repository.AccountDisabledException
import es.ulpgc.wishlistapp.domain.repository.BackendPermissionDeniedException
import es.ulpgc.wishlistapp.domain.repository.EmailAlreadyRegisteredException
import es.ulpgc.wishlistapp.domain.repository.InvalidCredentialsException
import es.ulpgc.wishlistapp.domain.repository.NoInternetException
import es.ulpgc.wishlistapp.domain.repository.TooManyLoginAttemptsException
import es.ulpgc.wishlistapp.domain.repository.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.repository.UserNotFoundException
import kotlinx.coroutines.CancellationException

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
            is AccountDisabledException,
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
                "ERROR_USER_DISABLED" -> AccountDisabledException(
                    message = "No existe ninguna cuenta registrada con este correo electrónico.",
                    cause = this
                )

                else -> UserNotFoundException(cause = this)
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

                "ERROR_USER_DISABLED" ->
                    AccountDisabledException(message = message.orEmpty(), cause = this)

                "ERROR_EMAIL_ALREADY_IN_USE",
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                    EmailAlreadyRegisteredException(message = message.orEmpty(), cause = this)

                "ERROR_TOO_MANY_REQUESTS" ->
                    TooManyLoginAttemptsException(message = message.orEmpty(), cause = this)

                else -> this
            }
        }
}

internal fun <T> Result<T>.mapFirebaseExceptions(): Result<T> =
    fold(
        onSuccess = { Result.success(it) },
        onFailure = { exception ->
            Result.failure(FirebaseExceptionMapper.toDomainException(exception))
        }
    )
