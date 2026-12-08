package es.ulpgc.wishlistapp.data.repository

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import es.ulpgc.wishlistapp.data.mapper.*
import es.ulpgc.wishlistapp.data.service.NetworkConnectivityChecker
import es.ulpgc.wishlistapp.domain.error.CannotAddYourselfException
import es.ulpgc.wishlistapp.domain.error.FriendAlreadyAddedException
import es.ulpgc.wishlistapp.domain.error.FriendCodeNotFoundException
import es.ulpgc.wishlistapp.domain.error.InvalidFriendCodeFormatException
import es.ulpgc.wishlistapp.domain.error.InvalidFriendIdException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.model.Friend
import es.ulpgc.wishlistapp.domain.policy.FriendCodePolicy
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class FriendRepositoryImpl(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val networkConnectivityChecker: NetworkConnectivityChecker
) : FriendRepository {

    override suspend fun loadFriends(): Result<List<Friend>> {
        val currentUid = firebaseAuth.currentUser?.uid
            ?: return Result.failure(
                UserNotAuthenticatedException("No hay una sesión iniciada.")
            )

        return try {
            val friendDocuments = firestore.collection("users")
                .document(currentUid)
                .collection("friends")
                .orderBy("addedAt", Query.Direction.DESCENDING)
                .get()
                .await()
            val friendUids = friendDocuments.documents.mapNotNull { document ->
                document.getString("uid")
            }.distinct()

            if (friendUids.isEmpty()) {
                return Result.success(emptyList())
            }

            val friendProfiles = friendUids
                .chunked(MAX_PROFILE_LOOKUP_IDS)
                .flatMap { uids ->
                    coroutineScope {
                        uids.map { friendUid ->
                            async {
                                firestore.collection("users")
                                    .document(friendUid)
                                    .get()
                                    .await()
                            }
                        }.awaitAll()
                    }
                }
                .filter { it.exists() }
                .associateBy { it.id }

            Result.success(
                friendUids.mapNotNull { friendUid ->
                    val profile = friendProfiles[friendUid] ?: return@mapNotNull null
                    profile.toFriend()
                }
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Result.failure(FirebaseExceptionMapper.toDomainException(exception))
        }
    }

    override suspend fun addFriendByCode(code: String): Result<Unit> {
        val currentUid = firebaseAuth.currentUser?.uid
            ?: return Result.failure(
                UserNotAuthenticatedException("No hay una sesión iniciada.")
            )
        val normalizedCode = FriendCodePolicy.normalize(code)
        if (!FriendCodePolicy.isValid(normalizedCode)) {
            return Result.failure(InvalidFriendCodeFormatException())
        }

        return try {
            when (firestore.runTransaction { transaction ->
                val codeReference = firestore.collection("friendCodes").document(normalizedCode)
                val codeDocument = transaction.get(codeReference)
                val friendUid = codeDocument.getString("uid")
                    ?: return@runTransaction AddFriendResult.CodeNotFound

                if (friendUid == currentUid) {
                    return@runTransaction AddFriendResult.CannotAddSelf
                }

                val friendReference = firestore.collection("users")
                    .document(currentUid)
                    .collection("friends")
                    .document(friendUid)
                if (transaction.get(friendReference).exists()) {
                    return@runTransaction AddFriendResult.AlreadyAdded
                }

                transaction.set(
                    friendReference,
                    mapOf(
                        "uid" to friendUid,
                        "addedAt" to FieldValue.serverTimestamp()
                    )
                )
                AddFriendResult.Added
            }.await()) {
                AddFriendResult.Added -> Result.success(Unit)
                AddFriendResult.CodeNotFound -> Result.failure(FriendCodeNotFoundException())
                AddFriendResult.AlreadyAdded -> Result.failure(FriendAlreadyAddedException())
                AddFriendResult.CannotAddSelf -> Result.failure(CannotAddYourselfException())
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Result.failure(FirebaseExceptionMapper.toDomainException(exception))
        }
    }

    override suspend fun removeFriend(friendUid: String): Result<Unit> {
        if (!networkConnectivityChecker.hasValidatedInternetConnection()) {
            return Result.failure(NoInternetException())
        }

        val currentUid = firebaseAuth.currentUser?.uid
            ?: return Result.failure(
                UserNotAuthenticatedException("No hay una sesión iniciada.")
            )
        if (friendUid.isBlank() || friendUid == currentUid) {
            return Result.failure(InvalidFriendIdException())
        }

        return runMappedFirebaseOperation {
            val deleteTask = firestore.collection("users")
                .document(currentUid)
                .collection("friends")
                .document(friendUid)
                .delete()
            withFirestoreOperationTimeout { deleteTask.await() }
            Unit
        }
    }

    private suspend fun <T> Task<T>.await(): T =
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

    private sealed interface AddFriendResult {
        data object Added : AddFriendResult
        data object CodeNotFound : AddFriendResult
        data object AlreadyAdded : AddFriendResult
        data object CannotAddSelf : AddFriendResult
    }

    private companion object {
        const val MAX_PROFILE_LOOKUP_IDS = 30
    }
}
