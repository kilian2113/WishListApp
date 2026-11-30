package es.ulpgc.wishlistapp.ui.home

data class HomeState(
    val friendCount: Int = 0,
    val wishListCount: Int = 0,
    val upcomingBirthdays: List<UpcomingHomeItem> = emptyList(),
    val upcomingEvents: List<UpcomingHomeItem> = emptyList(),
    val isLoadingFriends: Boolean = true,
    val isLoadingWishLists: Boolean = true,
    val friendsError: String? = null,
    val wishListsError: String? = null,
    val showWelcome: Boolean = true
)

data class UpcomingHomeItem(
    val id: String,
    val name: String,
    val dateLabel: String,
    val dateTimestamp: Long,
    val avatarId: String? = null
)

sealed interface HomeEvent {
    data object RetryLoading : HomeEvent
}
