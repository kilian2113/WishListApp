package es.ulpgc.wishlistapp.domain.repository

import es.ulpgc.wishlistapp.domain.model.GiftReservation
import kotlinx.coroutines.flow.Flow

interface ReservationRepository {
    suspend fun reserveGift(ownerUid: String, listId: String, giftId: String): Result<Unit>
    suspend fun cancelReservation(giftId: String): Result<Unit>
    fun observeReservationsForList(listId: String): Flow<List<GiftReservation>>
    fun observeMyReservations(): Flow<List<GiftReservation>>
}
