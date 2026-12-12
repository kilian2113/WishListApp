package es.ulpgc.wishlistapp.ui.screens.profile.friend

import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.domain.model.WishList

data class FriendProfileState(
    val profile: UserProfile? = null,
    val wishLists: List<WishList> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingLists: Boolean = false,
    val error: String? = null
)
