package es.ulpgc.wishlistapp.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import es.ulpgc.wishlistapp.data.mapper.*
import es.ulpgc.wishlistapp.domain.error.CannotCancelAnotherUsersReservationException
import es.ulpgc.wishlistapp.domain.error.GiftAlreadyReservedByYouException
import es.ulpgc.wishlistapp.domain.error.GiftReservedByAnotherUserException
import es.ulpgc.wishlistapp.domain.error.OwnListReservationNotAllowedException
import es.ulpgc.wishlistapp.domain.error.ReservationNotFoundException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.model.GiftReservation
import es.ulpgc.wishlistapp.domain.repository.ReservationRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class ReservationRepositoryImpl(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : ReservationRepository {

    private val currentUserId: String?
        get() = firebaseAuth.currentUser?.uid

    override suspend fun reserveGift(
        ownerUid: String,
        listId: String,
        giftId: String
    ): Result<Unit> = suspendCancellableCoroutine { continuation ->
        val reserverUid = currentUserId
        if (reserverUid == null) {
            return@suspendCancellableCoroutine continuation.resume(
                Result.failure(UserNotAuthenticatedException("Usuario no autenticado."))
            )
        }

        if (reserverUid == ownerUid) {
            return@suspendCancellableCoroutine continuation.resume(
                Result.failure(OwnListReservationNotAllowedException())
            )
        }

        val reservationRef = firestore.collection("reservations").document(giftId)

        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(reservationRef)
            if (snapshot.exists()) {
                val existingReserver = snapshot.getString("reserverUid")
                if (existingReserver == reserverUid) {
                    throw GiftAlreadyReservedByYouException()
                } else {
                    throw GiftReservedByAnotherUserException()
                }
            }

            val reservationData = hashMapOf(
                "giftId" to giftId,
                "listId" to listId,
                "ownerUid" to ownerUid,
                "reserverUid" to reserverUid,
                "reservedAt" to System.currentTimeMillis()
            )
            transaction.set(reservationRef, reservationData)
        }.addOnSuccessListener {
            if (continuation.isActive) {
                continuation.resume(Result.success(Unit))
            }
        }.addOnFailureListener { exception ->
            if (continuation.isActive) {
                continuation.resume(
                    Result.failure(FirebaseExceptionMapper.toDomainException(exception))
                )
            }
        }
    }

    override suspend fun cancelReservation(giftId: String): Result<Unit> = suspendCancellableCoroutine { continuation ->
        val reserverUid = currentUserId
        if (reserverUid == null) {
            return@suspendCancellableCoroutine continuation.resume(
                Result.failure(UserNotAuthenticatedException("Usuario no autenticado."))
            )
        }

        val reservationRef = firestore.collection("reservations").document(giftId)

        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(reservationRef)
            if (!snapshot.exists()) {
                throw ReservationNotFoundException()
            }
            val existingReserver = snapshot.getString("reserverUid")
            if (existingReserver != reserverUid) {
                throw CannotCancelAnotherUsersReservationException()
            }
            transaction.delete(reservationRef)
        }.addOnSuccessListener {
            if (continuation.isActive) {
                continuation.resume(Result.success(Unit))
            }
        }.addOnFailureListener { exception ->
            if (continuation.isActive) {
                continuation.resume(
                    Result.failure(FirebaseExceptionMapper.toDomainException(exception))
                )
            }
        }
    }

    override fun observeReservationsForList(listId: String): Flow<List<GiftReservation>> = callbackFlow {
        val listenerRegistration = firestore.collection("reservations")
            .whereEqualTo("listId", listId)
            .addSnapshotListener { querySnapshot, error ->
                if (error != null) {
                    close(FirebaseExceptionMapper.toDomainException(error))
                    return@addSnapshotListener
                }

                val reservations = querySnapshot?.documents?.mapNotNull { doc ->
                    try {
                        GiftReservation(
                            giftId = doc.getString("giftId").orEmpty(),
                            listId = doc.getString("listId").orEmpty(),
                            ownerUid = doc.getString("ownerUid").orEmpty(),
                            reserverUid = doc.getString("reserverUid").orEmpty(),
                            reservedAt = doc.getLong("reservedAt") ?: System.currentTimeMillis()
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                trySend(reservations)
            }

        awaitClose {
            listenerRegistration.remove()
        }
    }

    override fun observeMyReservations(): Flow<List<GiftReservation>> = callbackFlow {
        val reserverUid = currentUserId
        if (reserverUid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listenerRegistration = firestore.collection("reservations")
            .whereEqualTo("reserverUid", reserverUid)
            .addSnapshotListener { querySnapshot, error ->
                if (error != null) {
                    close(FirebaseExceptionMapper.toDomainException(error))
                    return@addSnapshotListener
                }

                val reservations = querySnapshot?.documents?.mapNotNull { doc ->
                    try {
                        GiftReservation(
                            giftId = doc.getString("giftId").orEmpty(),
                            listId = doc.getString("listId").orEmpty(),
                            ownerUid = doc.getString("ownerUid").orEmpty(),
                            reserverUid = doc.getString("reserverUid").orEmpty(),
                            reservedAt = doc.getLong("reservedAt") ?: System.currentTimeMillis()
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()

                trySend(reservations)
            }

        awaitClose {
            listenerRegistration.remove()
        }
    }
}
