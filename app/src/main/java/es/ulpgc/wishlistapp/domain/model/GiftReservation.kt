package es.ulpgc.wishlistapp.domain.model

data class GiftReservation(
    val giftId: String = "",
    val listId: String = "",
    val ownerUid: String = "",
    val reserverUid: String = "",
    val reservedAt: Long = System.currentTimeMillis()
)
