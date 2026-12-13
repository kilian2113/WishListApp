package es.ulpgc.wishlistapp.ui.screens.home

import es.ulpgc.wishlistapp.domain.model.Friend
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import es.ulpgc.wishlistapp.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val friendRepository: FriendRepository = mockk()
    private val wishListRepository: WishListRepository = mockk()

    @Test
    fun loadsSummaryAndClearsLoadingStateWhenViewModelIsCreated() =
        runTest(mainDispatcherRule.testDispatcher) {
            val friends = listOf(friend("friend-1"), friend("friend-2"))
            val wishLists = listOf(wishList("list-1"), wishList("list-2"), wishList("list-3"))
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { wishListRepository.loadWishLists() } returns Result.success(wishLists)

            val viewModel = HomeViewModel(friendRepository, wishListRepository)

            assertTrue(viewModel.state.value.isLoadingFriends)
            assertTrue(viewModel.state.value.isLoadingWishLists)
            advanceUntilIdle()

            assertEquals(friends.size, viewModel.state.value.friendCount)
            assertEquals(wishLists.size, viewModel.state.value.wishListCount)
            assertFalse(viewModel.state.value.isLoadingFriends)
            assertFalse(viewModel.state.value.isLoadingWishLists)
            assertNull(viewModel.state.value.friendsError)
            assertNull(viewModel.state.value.wishListsError)
            coVerify(exactly = 1) { friendRepository.loadFriends() }
            coVerify(exactly = 1) { wishListRepository.loadWishLists() }
        }

    @Test
    fun friendLoadingFailureKeepsWishListSummaryAndShowsFriendsError() =
        runTest(mainDispatcherRule.testDispatcher) {
            val wishLists = listOf(wishList("list-1"))
            coEvery { friendRepository.loadFriends() } returns
                Result.failure(IllegalStateException("internal error"))
            coEvery { wishListRepository.loadWishLists() } returns Result.success(wishLists)

            val viewModel = HomeViewModel(friendRepository, wishListRepository)
            advanceUntilIdle()

            assertEquals("No se pudieron cargar los amigos.", viewModel.state.value.friendsError)
            assertFalse(viewModel.state.value.isLoadingFriends)
            assertEquals(wishLists.size, viewModel.state.value.wishListCount)
            assertFalse(viewModel.state.value.isLoadingWishLists)
            assertNull(viewModel.state.value.wishListsError)
        }

    @Test
    fun wishListLoadingFailureKeepsFriendSummaryAndShowsWishListsError() =
        runTest(mainDispatcherRule.testDispatcher) {
            val friends = listOf(friend("friend-1"))
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { wishListRepository.loadWishLists() } returns
                Result.failure(IllegalStateException("internal error"))

            val viewModel = HomeViewModel(friendRepository, wishListRepository)
            advanceUntilIdle()

            assertEquals("No se pudieron cargar tus listas.", viewModel.state.value.wishListsError)
            assertFalse(viewModel.state.value.isLoadingWishLists)
            assertEquals(friends.size, viewModel.state.value.friendCount)
            assertFalse(viewModel.state.value.isLoadingFriends)
            assertNull(viewModel.state.value.friendsError)
        }

    @Test
    fun upcomingBirthdaysIncludeOnlyNextThirtyDaysAndAreSorted() =
        runTest(mainDispatcherRule.testDispatcher) {
            val friends = listOf(
                friend("later", birthDate = birthDateAfterDays(10)),
                friend("invalid", birthDate = "31/02/2025"),
                friend("today", birthDate = birthDateAfterDays(0)),
                friend("boundary", birthDate = birthDateAfterDays(30)),
                friend("too-late", birthDate = birthDateAfterDays(31)),
                friend("soon", birthDate = birthDateAfterDays(2)),
                friend("past", birthDate = birthDateAfterDays(-1))
            )
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { wishListRepository.loadWishLists() } returns Result.success(emptyList())

            val viewModel = HomeViewModel(friendRepository, wishListRepository)
            advanceUntilIdle()

            assertEquals(
                listOf("today", "soon", "later", "boundary"),
                viewModel.state.value.upcomingBirthdays.map { it.id }
            )
        }

    @Test
    fun noInternetShowsDomainMessageForBothSummaries() =
        runTest(mainDispatcherRule.testDispatcher) {
            val exception = NoInternetException()
            coEvery { friendRepository.loadFriends() } returns Result.failure(exception)
            coEvery { wishListRepository.loadWishLists() } returns Result.failure(exception)

            val viewModel = HomeViewModel(friendRepository, wishListRepository)
            advanceUntilIdle()

            assertEquals(exception.message, viewModel.state.value.friendsError)
            assertEquals(exception.message, viewModel.state.value.wishListsError)
            assertFalse(viewModel.state.value.isLoadingFriends)
            assertFalse(viewModel.state.value.isLoadingWishLists)
        }

    @Test
    fun upcomingEventsExcludePastAndInvalidDatesSortAndLimitToTen() =
        runTest(mainDispatcherRule.testDispatcher) {
            val wishLists = buildList {
                add(wishList("past", eventDate = dateAfterDays(-1)))
                add(wishList("invalid", eventDate = "31/02/2025"))
                for (day in 12 downTo 2) {
                    add(wishList("event-$day", eventDate = dateAfterDays(day)))
                }
            }
            coEvery { friendRepository.loadFriends() } returns Result.success(emptyList())
            coEvery { wishListRepository.loadWishLists() } returns Result.success(wishLists)

            val viewModel = HomeViewModel(friendRepository, wishListRepository)
            advanceUntilIdle()

            assertEquals(
                (2..11).map { "event-$it" },
                viewModel.state.value.upcomingEvents.map { it.id }
            )
        }

    @Test
    fun retryLoadingReloadsBothSummariesAndClearsErrors() =
        runTest(mainDispatcherRule.testDispatcher) {
            val friends = listOf(friend("friend-1"))
            val wishLists = listOf(wishList("list-1"))
            coEvery { friendRepository.loadFriends() } returnsMany listOf(
                Result.failure(IllegalStateException("initial error")),
                Result.success(friends)
            )
            coEvery { wishListRepository.loadWishLists() } returnsMany listOf(
                Result.failure(IllegalStateException("initial error")),
                Result.success(wishLists)
            )

            val viewModel = HomeViewModel(friendRepository, wishListRepository)
            advanceUntilIdle()
            assertEquals("No se pudieron cargar los amigos.", viewModel.state.value.friendsError)
            assertEquals("No se pudieron cargar tus listas.", viewModel.state.value.wishListsError)

            viewModel.onEvent(HomeEvent.RetryLoading)
            advanceUntilIdle()

            assertEquals(friends.size, viewModel.state.value.friendCount)
            assertEquals(wishLists.size, viewModel.state.value.wishListCount)
            assertNull(viewModel.state.value.friendsError)
            assertNull(viewModel.state.value.wishListsError)
            assertFalse(viewModel.state.value.isLoadingFriends)
            assertFalse(viewModel.state.value.isLoadingWishLists)
            coVerify(exactly = 2) { friendRepository.loadFriends() }
            coVerify(exactly = 2) { wishListRepository.loadWishLists() }
        }

    @Test
    fun screenResumedReloadsSummariesAfterInitialLoadCompletes() =
        runTest(mainDispatcherRule.testDispatcher) {
            val initialFriends = listOf(friend("friend-1"))
            val refreshedFriends = listOf(friend("friend-1"), friend("friend-2"))
            val initialWishLists = emptyList<WishList>()
            val refreshedWishLists = listOf(wishList("list-1"))
            coEvery { friendRepository.loadFriends() } returnsMany listOf(
                Result.success(initialFriends),
                Result.success(refreshedFriends)
            )
            coEvery { wishListRepository.loadWishLists() } returnsMany listOf(
                Result.success(initialWishLists),
                Result.success(refreshedWishLists)
            )

            val viewModel = HomeViewModel(friendRepository, wishListRepository)
            advanceUntilIdle()

            viewModel.onScreenResumed()
            advanceUntilIdle()

            assertEquals(refreshedFriends.size, viewModel.state.value.friendCount)
            assertEquals(refreshedWishLists.size, viewModel.state.value.wishListCount)
            coVerify(exactly = 2) { friendRepository.loadFriends() }
            coVerify(exactly = 2) { wishListRepository.loadWishLists() }
        }

    @Test
    fun screenResumedDoesNotDuplicateAnActiveInitialLoad() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(emptyList())
            coEvery { wishListRepository.loadWishLists() } returns Result.success(emptyList())

            val viewModel = HomeViewModel(friendRepository, wishListRepository)
            viewModel.onScreenResumed()
            advanceUntilIdle()

            coVerify(exactly = 1) { friendRepository.loadFriends() }
            coVerify(exactly = 1) { wishListRepository.loadWishLists() }
        }

    private fun friend(
        uid: String,
        birthDate: String = ""
    ) = Friend(
        uid = uid,
        name = uid,
        username = uid,
        avatarId = "avatar-$uid",
        birthDate = birthDate
    )

    private fun wishList(
        id: String,
        eventDate: String = ""
    ) = WishList(
        id = id,
        name = id,
        eventDate = eventDate
    )

    private fun dateAfterDays(days: Int): String {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(calendar.time)
    }

    private fun birthDateAfterDays(days: Int, birthYear: Int = 1996): String {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.YEAR, birthYear)
        }
        return SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(calendar.time)
    }
}
