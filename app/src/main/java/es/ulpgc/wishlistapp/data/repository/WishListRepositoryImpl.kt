package es.ulpgc.wishlistapp.data.repository

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import es.ulpgc.wishlistapp.data.mapper.*
import es.ulpgc.wishlistapp.data.service.NetworkConnectivityChecker
import es.ulpgc.wishlistapp.domain.error.BackendPermissionDeniedException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.error.WishListNotFoundException
import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.domain.model.WishListVisibility
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class WishListRepositoryImpl(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val networkConnectivityChecker: NetworkConnectivityChecker
) : WishListRepository {

    private val currentUserId: String?
        get() = firebaseAuth.currentUser?.uid

    override suspend fun loadWishLists(): Result<List<WishList>> {
        val userId = currentUserId ?: return Result.failure(UserNotAuthenticatedException())
        return loadUserWishLists(userId)
    }

    override suspend fun createWishList(
        name: String,
        description: String,
        visibility: WishListVisibility,
        allowedFriendUids: List<String>
    ): Result<WishList> {
        if (!networkConnectivityChecker.hasValidatedInternetConnection()) {
            return Result.failure(NoInternetException())
        }

        return runMappedFirebaseOperation {
            val userId = currentUserId ?: throw UserNotAuthenticatedException()
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("wishlists")
                .document()

            val now = System.currentTimeMillis()
            val listData = hashMapOf(
                "id" to docRef.id,
                "userId" to userId,
                "name" to name,
                "description" to description,
                "itemCount" to 0,
                "eventDate" to "",
                "createdAt" to now,
                "visibility" to visibility.name,
                "allowedFriendUids" to allowedFriendUids
            )

            withFirestoreOperationTimeout {
                firestore.runTransaction { transaction ->
                    transaction.set(docRef, listData)
                    docRef.id
                }.await()
            }
            WishList(
                id = docRef.id,
                userId = userId,
                name = name,
                description = description,
                itemCount = 0,
                eventDate = "",
                createdAt = now,
                visibility = visibility,
                allowedFriendUids = allowedFriendUids
            )
        }
    }

    override suspend fun deleteWishList(listId: String): Result<Unit> {
        if (!networkConnectivityChecker.hasValidatedInternetConnection()) {
            return Result.failure(NoInternetException())
        }

        return runMappedFirebaseOperation {
            val userId = currentUserId ?: throw UserNotAuthenticatedException()
            withFirestoreOperationTimeout {
                firestore.collection("users")
                    .document(userId)
                    .collection("wishlists")
                    .document(listId)
                    .delete()
                    .await()
            }
            Unit
        }
    }

    override suspend fun getWishList(listId: String): Result<WishList> {
        val userId = currentUserId ?: return Result.failure(UserNotAuthenticatedException())
        return getUserWishList(userId, listId)
    }

    override suspend fun updateWishList(
        listId: String,
        name: String,
        description: String,
        eventDate: String,
        visibility: WishListVisibility,
        allowedFriendUids: List<String>
    ): Result<Unit> {
        if (!networkConnectivityChecker.hasValidatedInternetConnection()) {
            return Result.failure(NoInternetException())
        }

        return runMappedFirebaseOperation {
            val userId = currentUserId ?: throw UserNotAuthenticatedException()
            val updates = hashMapOf<String, Any>(
                "name" to name,
                "description" to description,
                "eventDate" to eventDate,
                "visibility" to visibility.name,
                "allowedFriendUids" to allowedFriendUids
            )
            withFirestoreOperationTimeout {
                firestore.collection("users")
                    .document(userId)
                    .collection("wishlists")
                    .document(listId)
                    .update(updates)
                    .await()
            }

            if (visibility == WishListVisibility.PRIVATE_FRIENDS) {
                try {
                    val querySnapshot = withFirestoreOperationTimeout {
                        firestore.collection("reservations")
                            .whereEqualTo("listId", listId)
                            .get()
                            .await()
                    }
                    for (doc in querySnapshot.documents) {
                        val reserverUid = doc.getString("reserverUid")
                        if (reserverUid != null && !allowedFriendUids.contains(reserverUid)) {
                            withFirestoreOperationTimeout { doc.reference.delete().await() }
                        }
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: NoInternetException) {
                    throw exception
                } catch (_: Exception) {
                }
            }
            Unit
        }
    }

    override suspend fun loadGifts(listId: String): Result<List<Gift>> {
        val userId = currentUserId ?: return Result.failure(UserNotAuthenticatedException())
        return loadUserGifts(userId, listId)
    }

    override suspend fun createGift(listId: String, gift: Gift): Result<Gift> {
        if (!networkConnectivityChecker.hasValidatedInternetConnection()) {
            return Result.failure(NoInternetException())
        }

        return runMappedFirebaseOperation {
            val userId = currentUserId ?: throw UserNotAuthenticatedException()
            val listDocRef = firestore.collection("users")
                .document(userId)
                .collection("wishlists")
                .document(listId)

            val giftDocRef = listDocRef.collection("gifts").document()
            val now = System.currentTimeMillis()
            val giftData = hashMapOf(
                "id" to giftDocRef.id,
                "listId" to listId,
                "name" to gift.name,
                "price" to gift.price,
                "priority" to gift.priority.name,
                "description" to gift.description,
                "productUrl" to gift.productUrl,
                "imageUrl" to gift.imageUrl,
                "createdAt" to now
            )

            withFirestoreOperationTimeout {
                firestore.runTransaction { transaction ->
                    transaction.set(giftDocRef, giftData)
                    transaction.update(listDocRef, "itemCount", FieldValue.increment(1))
                    Unit
                }.await()
            }
            gift.copy(
                id = giftDocRef.id,
                listId = listId,
                createdAt = now
            )
        }
    }

    override suspend fun updateGift(listId: String, gift: Gift): Result<Unit> {
        if (!networkConnectivityChecker.hasValidatedInternetConnection()) {
            return Result.failure(NoInternetException())
        }

        return runMappedFirebaseOperation {
            val userId = currentUserId ?: throw UserNotAuthenticatedException()
            val giftData = hashMapOf<String, Any>(
                "name" to gift.name,
                "price" to gift.price,
                "priority" to gift.priority.name,
                "description" to gift.description,
                "productUrl" to gift.productUrl,
                "imageUrl" to gift.imageUrl
            )

            withFirestoreOperationTimeout {
                firestore.collection("users")
                    .document(userId)
                    .collection("wishlists")
                    .document(listId)
                    .collection("gifts")
                    .document(gift.id)
                    .update(giftData)
                    .await()
            }
            Unit
        }
    }

    override suspend fun deleteGift(listId: String, giftId: String): Result<Unit> {
        if (!networkConnectivityChecker.hasValidatedInternetConnection()) {
            return Result.failure(NoInternetException())
        }

        return runMappedFirebaseOperation {
            val userId = currentUserId ?: throw UserNotAuthenticatedException()
            val listDocRef = firestore.collection("users")
                .document(userId)
                .collection("wishlists")
                .document(listId)

            val giftDocRef = listDocRef.collection("gifts").document(giftId)
            withFirestoreOperationTimeout {
                firestore.runTransaction { transaction ->
                    if (transaction.get(giftDocRef).exists()) {
                        transaction.delete(giftDocRef)
                        transaction.update(listDocRef, "itemCount", FieldValue.increment(-1))
                    }
                    Unit
                }.await()
            }
            Unit
        }
    }

    override suspend fun loadUserWishLists(userId: String): Result<List<WishList>> = runCatching {
        val myUid = currentUserId.orEmpty()
        val isOwner = (myUid == userId)

        val querySnapshot = firestore.collection("users")
            .document(userId)
            .collection("wishlists")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .get()
            .await()

        querySnapshot.documents.mapNotNull { doc ->
            val wishList = doc.toWishList() ?: return@mapNotNull null
            if (isOwner) {
                wishList
            } else {
                when (wishList.visibility) {
                    WishListVisibility.PUBLIC -> wishList
                    WishListVisibility.PRIVATE_FRIENDS -> {
                        if (wishList.allowedFriendUids.contains(myUid)) wishList else null
                    }
                }
            }
        }
    }.mapFirebaseExceptions()

    override suspend fun getUserWishList(userId: String, listId: String): Result<WishList> = runCatching {
        val myUid = currentUserId.orEmpty()
        val isOwner = (myUid == userId)

        val doc = firestore.collection("users")
            .document(userId)
            .collection("wishlists")
            .document(listId)
            .get()
            .await()

        val wishList = doc.toWishList() ?: throw WishListNotFoundException()

        if (!isOwner && wishList.visibility == WishListVisibility.PRIVATE_FRIENDS && !wishList.allowedFriendUids.contains(myUid)) {
            throw BackendPermissionDeniedException(
                message = "No tienes permiso para acceder a esta lista privada."
            )
        }

        wishList
    }.mapFirebaseExceptions()

    override suspend fun loadUserGifts(userId: String, listId: String): Result<List<Gift>> = runCatching {
        val querySnapshot = firestore.collection("users")
            .document(userId)
            .collection("wishlists")
            .document(listId)
            .collection("gifts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .get()
            .await()

        querySnapshot.documents.mapNotNull { doc -> doc.toGift() }
    }.mapFirebaseExceptions()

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
}
