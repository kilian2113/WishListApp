package es.ulpgc.wishlistapp.ui.profile

import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.WishList

data class FriendWishListDetailState(
    val wishList: WishList? = null,
    val gifts: List<Gift> = emptyList(),
    val selectedGift: Gift? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)
