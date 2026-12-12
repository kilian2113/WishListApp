package es.ulpgc.wishlistapp.ui.screens.friends

import es.ulpgc.wishlistapp.domain.error.CannotAddYourselfException
import es.ulpgc.wishlistapp.domain.error.FriendAlreadyAddedException
import es.ulpgc.wishlistapp.domain.error.FriendCodeNotFoundException
import es.ulpgc.wishlistapp.domain.error.InvalidFriendCodeFormatException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.model.Friend
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val friendAna = Friend(
        uid = "friend-1",
        name = "Ana Pérez",
        username = "ana_p",
        avatarId = "avatar-1"
    )
    private val friendCarlos = Friend(
        uid = "friend-2",
        name = "Carlos López",
        username = "carlos_7",
        avatarId = "avatar-2"
    )
    private val friends = listOf(friendAna, friendCarlos)
    private val friendRepository: FriendRepository = mockk()

    @Test
    fun loadsFriendsWhenViewModelIsCreated() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { friendRepository.loadFriends() } returns Result.success(friends)

        val viewModel = FriendsViewModel(friendRepository)

        assertTrue(viewModel.state.value.isLoadingFriends)
        advanceUntilIdle()

        assertEquals(friends, viewModel.state.value.friends)
        assertFalse(viewModel.state.value.isLoadingFriends)
        assertNull(viewModel.state.value.friendsError)
        coVerify(exactly = 1) { friendRepository.loadFriends() }
    }

    @Test
    fun showsErrorWhenLoadingFriendsFails() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { friendRepository.loadFriends() } returns
            Result.failure(IllegalStateException("internal error"))

        val viewModel = FriendsViewModel(friendRepository)
        advanceUntilIdle()

        assertEquals("No se pudo cargar la lista de amigos.", viewModel.state.value.friendsError)
        assertFalse(viewModel.state.value.isLoadingFriends)
    }

    @Test
    fun showsNoInternetErrorWhenLoadingFriendsFails() = runTest(mainDispatcherRule.testDispatcher) {
        val exception = NoInternetException()
        coEvery { friendRepository.loadFriends() } returns Result.failure(exception)

        val viewModel = FriendsViewModel(friendRepository)
        advanceUntilIdle()

        assertEquals(exception.message, viewModel.state.value.friendsError)
        assertFalse(viewModel.state.value.isLoadingFriends)
    }

    @Test
    fun retryLoadingFriendsRecoversAfterFailure() = runTest(mainDispatcherRule.testDispatcher) {
        val loadResults = listOf<Result<List<Friend>>>(
            Result.failure(IllegalStateException("initial error")),
            Result.success(friends)
        )
        coEvery { friendRepository.loadFriends() } returnsMany loadResults

        val viewModel = FriendsViewModel(friendRepository)
        advanceUntilIdle()

        viewModel.onEvent(FriendsEvent.RetryLoadingFriends)
        advanceUntilIdle()

        assertEquals(friends, viewModel.state.value.friends)
        assertFalse(viewModel.state.value.isLoadingFriends)
        assertNull(viewModel.state.value.friendsError)
        coVerify(exactly = 2) { friendRepository.loadFriends() }
    }

    @Test
    fun filtersFriendsByNameOrUsernameIgnoringCaseAndOuterSpaces() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()

            viewModel.onEvent(FriendsEvent.SearchQueryChanged("  ANA "))
            assertEquals(listOf(friendAna), viewModel.state.value.filteredFriends)

            viewModel.onEvent(FriendsEvent.SearchQueryChanged(" CARLOS_7 "))
            assertEquals(listOf(friendCarlos), viewModel.state.value.filteredFriends)

            viewModel.onEvent(FriendsEvent.SearchQueryChanged(""))
            assertEquals(friends, viewModel.state.value.filteredFriends)
        }

    @Test
    fun addFriendClickedOpensDialogAndDismissResetsForm() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()

            viewModel.onEvent(FriendsEvent.AddFriendClicked)
            assertTrue(viewModel.state.value.isAddDialogVisible)

            viewModel.onEvent(FriendsEvent.ConfirmAddFriend)
            assertEquals("Introduce el código de amigo.", viewModel.state.value.friendCodeError)

            viewModel.onEvent(FriendsEvent.DismissAddDialog)

            assertFalse(viewModel.state.value.isAddDialogVisible)
            assertEquals("", viewModel.state.value.friendCode)
            assertNull(viewModel.state.value.friendCodeError)
            assertNull(viewModel.state.value.operationError)
        }

    @Test
    fun changingFriendCodeNormalizesInputAndClearsFieldError() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.AddFriendClicked)
            viewModel.onEvent(FriendsEvent.ConfirmAddFriend)

            viewModel.onEvent(FriendsEvent.FriendCodeChanged("  abcdefgh_extra "))

            assertEquals("ABCDEFGH", viewModel.state.value.friendCode)
            assertNull(viewModel.state.value.friendCodeError)
            assertNull(viewModel.state.value.operationError)
        }

    @Test
    fun blankAndInvalidFriendCodesAreRejectedWithoutRepositoryCall() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.AddFriendClicked)

            viewModel.onEvent(FriendsEvent.ConfirmAddFriend)
            assertEquals("Introduce el código de amigo.", viewModel.state.value.friendCodeError)

            viewModel.onEvent(FriendsEvent.FriendCodeChanged("123"))
            viewModel.onEvent(FriendsEvent.ConfirmAddFriend)
            assertEquals(
                "El código debe tener 8 caracteres válidos.",
                viewModel.state.value.friendCodeError
            )

            coVerify(exactly = 0) { friendRepository.addFriendByCode(any()) }
        }

    @Test
    fun successfulAddClosesDialogShowsSuccessAndReloadsFriends() =
        runTest(mainDispatcherRule.testDispatcher) {
            val refreshedFriends = friends + Friend(
                uid = "friend-3",
                name = "María",
                username = "maria_3",
                avatarId = "avatar-3"
            )
            val loadResults = listOf<Result<List<Friend>>>(
                Result.success(friends),
                Result.success(refreshedFriends)
            )
            coEvery { friendRepository.loadFriends() } returnsMany loadResults
            coEvery { friendRepository.addFriendByCode("ABCDEFGH") } returns Result.success(Unit)

            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.AddFriendClicked)
            viewModel.onEvent(FriendsEvent.FriendCodeChanged("abcdefgh"))

            viewModel.onEvent(FriendsEvent.ConfirmAddFriend)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isAddDialogVisible)
            assertEquals("", viewModel.state.value.friendCode)
            assertFalse(viewModel.state.value.isAddingFriend)
            assertEquals("Amigo añadido correctamente.", viewModel.state.value.successMessage)
            assertEquals(refreshedFriends, viewModel.state.value.friends)
            coVerify(exactly = 1) { friendRepository.addFriendByCode("ABCDEFGH") }
            coVerify(exactly = 2) { friendRepository.loadFriends() }

            viewModel.onEvent(FriendsEvent.SuccessMessageShown)
            assertNull(viewModel.state.value.successMessage)
        }

    @Test
    fun friendCodeDomainFailuresAreShownInCodeField() =
        runTest(mainDispatcherRule.testDispatcher) {
            val failures = listOf(
                FriendCodeNotFoundException() to "No se encontró ningún amigo con ese código.",
                FriendAlreadyAddedException() to "Este amigo ya está en tu lista.",
                CannotAddYourselfException() to "No puedes añadirte a ti mismo como amigo.",
                InvalidFriendCodeFormatException() to "El código de amigo no tiene un formato válido."
            )
            val addResults: List<Result<Unit>> =
                failures.map { Result.failure(it.first) }
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { friendRepository.addFriendByCode("ABCDEFGH") } returnsMany addResults

            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.AddFriendClicked)

            failures.forEach { (_, expectedMessage) ->
                viewModel.onEvent(FriendsEvent.FriendCodeChanged("ABCDEFGH"))
                viewModel.onEvent(FriendsEvent.ConfirmAddFriend)
                advanceUntilIdle()

                assertEquals(expectedMessage, viewModel.state.value.friendCodeError)
                assertNull(viewModel.state.value.operationError)
            }

            coVerify(exactly = failures.size) {
                friendRepository.addFriendByCode("ABCDEFGH")
            }
        }

    @Test
    fun noInternetWhenAddingFriendIsShownAsOperationError() =
        runTest(mainDispatcherRule.testDispatcher) {
            val exception = NoInternetException()
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { friendRepository.addFriendByCode("ABCDEFGH") } returns
                Result.failure(exception)

            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.AddFriendClicked)
            viewModel.onEvent(FriendsEvent.FriendCodeChanged("ABCDEFGH"))

            viewModel.onEvent(FriendsEvent.ConfirmAddFriend)
            advanceUntilIdle()

            assertEquals(exception.message, viewModel.state.value.operationError)
            assertNull(viewModel.state.value.friendCodeError)
            assertFalse(viewModel.state.value.isAddingFriend)

            viewModel.onEvent(FriendsEvent.FriendCodeChanged("BCDEFGHJ"))
            assertNull(viewModel.state.value.operationError)
        }

    @Test
    fun unknownAddFailureUsesOperationFallback() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { friendRepository.addFriendByCode("ABCDEFGH") } returns
                Result.failure(IllegalStateException("internal error"))

            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.AddFriendClicked)
            viewModel.onEvent(FriendsEvent.FriendCodeChanged("ABCDEFGH"))

            viewModel.onEvent(FriendsEvent.ConfirmAddFriend)
            advanceUntilIdle()

            assertEquals(
                "No se pudo añadir al amigo. Inténtalo de nuevo más tarde.",
                viewModel.state.value.operationError
            )
            assertNull(viewModel.state.value.friendCodeError)
        }

    @Test
    fun selectingAndDismissingFriendRemovalUpdatesSelection() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()

            viewModel.onEvent(FriendsEvent.RemoveFriendClicked(friendAna))

            assertEquals(friendAna, viewModel.state.value.friendToRemove)
            assertNull(viewModel.state.value.removeFriendError)

            viewModel.onEvent(FriendsEvent.DismissRemoveFriendDialog)

            assertNull(viewModel.state.value.friendToRemove)
            assertNull(viewModel.state.value.removeFriendError)
            assertEquals(friends, viewModel.state.value.friends)
        }

    @Test
    fun successfulRemovalRemovesOnlySelectedFriend() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { friendRepository.removeFriend(friendAna.uid) } returns Result.success(Unit)

            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.RemoveFriendClicked(friendAna))

            viewModel.onEvent(FriendsEvent.ConfirmRemoveFriend)
            advanceUntilIdle()

            assertEquals(listOf(friendCarlos), viewModel.state.value.friends)
            assertNull(viewModel.state.value.friendToRemove)
            assertNull(viewModel.state.value.removeFriendError)
            assertFalse(viewModel.state.value.isRemovingFriend)
            assertEquals("Amigo eliminado correctamente.", viewModel.state.value.successMessage)
            coVerify(exactly = 1) { friendRepository.removeFriend(friendAna.uid) }
        }

    @Test
    fun failedRemovalShowsFriendSpecificErrorAndKeepsSelection() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { friendRepository.removeFriend(friendAna.uid) } returns
                Result.failure(NoInternetException())

            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.RemoveFriendClicked(friendAna))

            viewModel.onEvent(FriendsEvent.ConfirmRemoveFriend)
            advanceUntilIdle()

            assertEquals(
                NoInternetException().message,
                viewModel.state.value.removeFriendError
            )
            assertEquals(friendAna, viewModel.state.value.friendToRemove)
            assertFalse(viewModel.state.value.isRemovingFriend)
            assertEquals(friends, viewModel.state.value.friends)
        }

    @Test
    fun unknownRemovalFailureShowsFriendSpecificFallbackAndKeepsSelection() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { friendRepository.loadFriends() } returns Result.success(friends)
            coEvery { friendRepository.removeFriend(friendAna.uid) } returns
                Result.failure(IllegalStateException("internal error"))

            val viewModel = FriendsViewModel(friendRepository)
            advanceUntilIdle()
            viewModel.onEvent(FriendsEvent.RemoveFriendClicked(friendAna))

            viewModel.onEvent(FriendsEvent.ConfirmRemoveFriend)
            advanceUntilIdle()

            assertEquals(
                "No se pudo eliminar a Ana Pérez. Inténtalo de nuevo.",
                viewModel.state.value.removeFriendError
            )
            assertEquals(friendAna, viewModel.state.value.friendToRemove)
            assertFalse(viewModel.state.value.isRemovingFriend)
            assertEquals(friends, viewModel.state.value.friends)
        }
}
