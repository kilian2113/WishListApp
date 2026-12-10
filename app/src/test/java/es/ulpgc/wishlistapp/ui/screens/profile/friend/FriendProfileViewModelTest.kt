package es.ulpgc.wishlistapp.ui.screens.profile.friend

import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.domain.repository.ProfileRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import es.ulpgc.wishlistapp.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FriendProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val friendProfile = UserProfile(
        uid = "friend-1",
        username = "maria_123",
        name = "María",
        friendCode = "ABC12345",
        description = "Perfil de amiga",
        hobbies = listOf("Lectura"),
        avatarId = "avatar-2",
        shirtSize = "M",
        pantsSize = "S",
        shoeSize = "38"
    )
    private val friendWishLists = listOf(
        WishList(id = "list-1", userId = "friend-1", name = "Navidad")
    )

    private val profileRepository: ProfileRepository = mockk()
    private val wishListRepository: WishListRepository = mockk()

    @Test
    fun loadsFriendProfileAndWishListsSuccessfully() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { profileRepository.loadFriendProfile("friend-1") } returns
                Result.success(friendProfile)
            coEvery { wishListRepository.loadUserWishLists("friend-1") } returns
                Result.success(friendWishLists)

            val viewModel = FriendProfileViewModel(profileRepository, wishListRepository)

            viewModel.loadFriendProfile("friend-1")
            advanceUntilIdle()

            assertEquals(friendProfile, viewModel.state.value.profile)
            assertEquals(friendWishLists, viewModel.state.value.wishLists)
            assertFalse(viewModel.state.value.isLoading)
            assertFalse(viewModel.state.value.isLoadingLists)
            assertNull(viewModel.state.value.error)
            coVerify(exactly = 1) { profileRepository.loadFriendProfile("friend-1") }
            coVerify(exactly = 1) { wishListRepository.loadUserWishLists("friend-1") }
        }

    @Test
    fun setsLoadingFlagsWhenLoadingAnotherFriend() =
        runTest(mainDispatcherRule.testDispatcher) {
            val anotherFriendProfile = friendProfile.copy(
                uid = "friend-2",
                username = "carlos_456",
                name = "Carlos"
            )
            coEvery { profileRepository.loadFriendProfile("friend-1") } returns
                Result.success(friendProfile)
            coEvery { profileRepository.loadFriendProfile("friend-2") } returns
                Result.success(anotherFriendProfile)
            coEvery { wishListRepository.loadUserWishLists(any()) } returns
                Result.success(friendWishLists)

            val viewModel = FriendProfileViewModel(profileRepository, wishListRepository)
            viewModel.loadFriendProfile("friend-1")
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isLoading)
            assertFalse(viewModel.state.value.isLoadingLists)

            viewModel.loadFriendProfile("friend-2")

            assertTrue(viewModel.state.value.isLoading)
            assertTrue(viewModel.state.value.isLoadingLists)

            advanceUntilIdle()

            assertEquals(anotherFriendProfile, viewModel.state.value.profile)
            coVerify(exactly = 1) { profileRepository.loadFriendProfile("friend-2") }
            coVerify(exactly = 1) { wishListRepository.loadUserWishLists("friend-2") }
        }

    @Test
    fun changingFriendCancelsPreviousLoadAndKeepsLatestProfile() =
        runTest(mainDispatcherRule.testDispatcher) {
            val anotherFriendProfile = friendProfile.copy(
                uid = "friend-2",
                username = "carlos_456",
                name = "Carlos"
            )
            coEvery { profileRepository.loadFriendProfile("friend-1") } coAnswers {
                delay(1_000)
                Result.success(friendProfile)
            }
            coEvery { profileRepository.loadFriendProfile("friend-2") } returns
                Result.success(anotherFriendProfile)
            coEvery { wishListRepository.loadUserWishLists(any()) } returns
                Result.success(emptyList())

            val viewModel = FriendProfileViewModel(profileRepository, wishListRepository)

            viewModel.loadFriendProfile("friend-1")
            runCurrent()
            viewModel.loadFriendProfile("friend-2")
            advanceUntilIdle()

            assertEquals(anotherFriendProfile, viewModel.state.value.profile)
            coVerify(exactly = 1) { profileRepository.loadFriendProfile("friend-1") }
            coVerify(exactly = 1) { profileRepository.loadFriendProfile("friend-2") }
        }

    @Test
    fun showsDomainErrorWhenFriendProfileLoadingFails() =
        runTest(mainDispatcherRule.testDispatcher) {
            val exception = NoInternetException()
            coEvery { profileRepository.loadFriendProfile("friend-1") } returns
                Result.failure(exception)
            coEvery { wishListRepository.loadUserWishLists("friend-1") } returns
                Result.success(friendWishLists)

            val viewModel = FriendProfileViewModel(profileRepository, wishListRepository)

            viewModel.loadFriendProfile("friend-1")
            advanceUntilIdle()

            assertNull(viewModel.state.value.profile)
            assertEquals(exception.message, viewModel.state.value.error)
            assertFalse(viewModel.state.value.isLoading)
            assertFalse(viewModel.state.value.isLoadingLists)
        }

    @Test
    fun showsFallbackWhenFriendProfileLoadingFailsWithUnknownException() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { profileRepository.loadFriendProfile("friend-1") } returns
                Result.failure(IllegalStateException("internal error"))
            coEvery { wishListRepository.loadUserWishLists("friend-1") } returns
                Result.success(friendWishLists)

            val viewModel = FriendProfileViewModel(profileRepository, wishListRepository)

            viewModel.loadFriendProfile("friend-1")
            advanceUntilIdle()

            assertNull(viewModel.state.value.profile)
            assertEquals(
                "No se pudo cargar el perfil del amigo.",
                viewModel.state.value.error
            )
            assertFalse(viewModel.state.value.isLoading)
            assertFalse(viewModel.state.value.isLoadingLists)
        }

    @Test
    fun showsLoadedProfileWithEmptyListsWhenWishListLoadingFails() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { profileRepository.loadFriendProfile("friend-1") } returns
                Result.success(friendProfile)
            coEvery { wishListRepository.loadUserWishLists("friend-1") } returns
                Result.failure(IllegalStateException("list loading failed"))

            val viewModel = FriendProfileViewModel(profileRepository, wishListRepository)

            viewModel.loadFriendProfile("friend-1")
            advanceUntilIdle()

            assertEquals(friendProfile, viewModel.state.value.profile)
            assertEquals(emptyList<WishList>(), viewModel.state.value.wishLists)
            assertFalse(viewModel.state.value.isLoading)
            assertFalse(viewModel.state.value.isLoadingLists)
            assertNull(viewModel.state.value.error)
        }
}
