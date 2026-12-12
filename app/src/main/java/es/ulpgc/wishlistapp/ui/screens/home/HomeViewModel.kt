package es.ulpgc.wishlistapp.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.model.Friend
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import es.ulpgc.wishlistapp.ui.error.ErrorMessageMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeViewModel(
    private val friendRepository: FriendRepository,
    private val wishListRepository: WishListRepository
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        loadSummary()
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.RetryLoading -> loadSummary()
        }
    }

    fun onScreenResumed() {
        if (!_state.value.isLoadingFriends && !_state.value.isLoadingWishLists) {
            loadSummary()
        }
    }

    private fun loadSummary() {
        _state.update {
            it.copy(
                isLoadingFriends = true,
                isLoadingWishLists = true,
                friendsError = null,
                wishListsError = null
            )
        }
        viewModelScope.launch {
            val (friendsResult, wishListsResult) = coroutineScope {
                val friends = async { friendRepository.loadFriends() }
                val wishLists = async { wishListRepository.loadWishLists() }
                friends.await() to wishLists.await()
            }

            friendsResult
                .onSuccess { friends ->
                    _state.update {
                        it.copy(
                            friendCount = friends.size,
                            upcomingBirthdays = friends.upcomingBirthdays(),
                            isLoadingFriends = false,
                            friendsError = null
                        )
                    }
                }
                .onFailure { exception ->
                    if (exception is CancellationException) throw exception
                    _state.update {
                        it.copy(
                            isLoadingFriends = false,
                            friendsError = ErrorMessageMapper.toSpanishMessage(
                                exception,
                                "No se pudieron cargar los amigos."
                            )
                        )
                    }
                }

            wishListsResult
                .onSuccess { wishLists ->
                    _state.update {
                        it.copy(
                            wishListCount = wishLists.size,
                            upcomingEvents = wishLists.upcomingEvents(),
                            isLoadingWishLists = false,
                            wishListsError = null
                        )
                    }
                }
                .onFailure { exception ->
                    if (exception is CancellationException) throw exception
                    _state.update {
                        it.copy(
                            isLoadingWishLists = false,
                            wishListsError = ErrorMessageMapper.toSpanishMessage(
                                exception,
                                "No se pudieron cargar tus listas."
                            )
                        )
                    }
                }
        }
    }

    private fun List<Friend>.upcomingBirthdays(): List<UpcomingHomeItem> {
        val today = Calendar.getInstance().startOfDay()
        val lastIncludedDay = today.clone() as Calendar
        lastIncludedDay.add(Calendar.DAY_OF_YEAR, UPCOMING_BIRTHDAY_DAYS)

        return mapNotNull { friend ->
            val birthDate = parseDate(friend.birthDate) ?: return@mapNotNull null
            val birthday = Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, today.get(Calendar.YEAR))
                set(Calendar.MONTH, birthDate.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, birthDate.get(Calendar.DAY_OF_MONTH))
            }
            if (birthday.before(today)) birthday.add(Calendar.YEAR, 1)
            if (birthday.after(lastIncludedDay)) return@mapNotNull null

            UpcomingHomeItem(
                id = friend.uid,
                name = friend.name,
                dateLabel = formatDate(birthday.timeInMillis, BIRTHDAY_DATE_PATTERN),
                dateTimestamp = birthday.timeInMillis,
                avatarId = friend.avatarId
            )
        }.sortedBy(UpcomingHomeItem::dateTimestamp)
    }

    private fun List<WishList>.upcomingEvents(): List<UpcomingHomeItem> {
        val today = Calendar.getInstance().startOfDay()
        return mapNotNull { wishList ->
            val eventDate = parseDate(wishList.eventDate) ?: return@mapNotNull null
            if (eventDate.before(today)) return@mapNotNull null

            UpcomingHomeItem(
                id = wishList.id,
                name = wishList.name,
                dateLabel = formatDate(eventDate.timeInMillis, EVENT_DATE_PATTERN),
                dateTimestamp = eventDate.timeInMillis
            )
        }.sortedBy(UpcomingHomeItem::dateTimestamp)
            .take(MAX_UPCOMING_EVENTS)
    }

    private fun parseDate(value: String): Calendar? {
        if (!DATE_PATTERN.matches(value)) return null
        val formatter = SimpleDateFormat(EVENT_DATE_PATTERN, Locale.getDefault()).apply {
            isLenient = false
        }
        val date = runCatching { formatter.parse(value) }.getOrNull() ?: return null
        return Calendar.getInstance().apply { time = date }.startOfDay()
    }

    private fun formatDate(timestamp: Long, pattern: String): String =
        SimpleDateFormat(pattern, Locale.getDefault()).format(timestamp)

    private fun Calendar.startOfDay(): Calendar = apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private companion object {
        const val UPCOMING_BIRTHDAY_DAYS = 30
        const val MAX_UPCOMING_EVENTS = 10
        const val EVENT_DATE_PATTERN = "dd/MM/yyyy"
        const val BIRTHDAY_DATE_PATTERN = "dd/MM"
        val DATE_PATTERN = Regex("^\\d{2}/\\d{2}/\\d{4}$")
    }
}
