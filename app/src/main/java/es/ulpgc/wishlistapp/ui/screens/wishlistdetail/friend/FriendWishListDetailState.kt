package es.ulpgc.wishlistapp.ui.screens.wishlistdetail.friend

import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftReservationStatus
import es.ulpgc.wishlistapp.domain.model.WishList

data class FriendWishListDetailState(
    val wishList: WishList? = null,
    val gifts: List<Gift> = emptyList(),
    val selectedGift: Gift? = null,
    val reservationMap: Map<String, GiftReservationStatus> = emptyMap(),
    val operatingGiftId: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val actionError: String? = null
)
