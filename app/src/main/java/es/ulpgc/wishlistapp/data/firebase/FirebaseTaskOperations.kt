package es.ulpgc.wishlistapp.data.firebase

import com.google.android.gms.tasks.Task
import es.ulpgc.wishlistapp.data.mapper.FirebaseExceptionMapper
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal suspend fun <T> Task<T>.await(): T =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            if (continuation.isActive) {
                if (task.isSuccessful) {
                    continuation.resume(task.result)
                } else {
                    continuation.resumeWithException(
                        task.exception ?: IllegalStateException("La operación de Firebase falló.")
                    )
                }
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
