package es.ulpgc.wishlistapp.ui.screens.wishlists

import es.ulpgc.wishlistapp.domain.model.Friend
import es.ulpgc.wishlistapp.domain.model.WishList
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

/**
 * Pruebas unitarias para [WishListsViewModel].
 *
 * Utilizando MockK en lugar de implementaciones "Fake" manuales, evalúa:
 * - Carga de listas (éxito y fallo).
 * - Modificación de criterios de búsqueda.
 * - Flujo de creación de una nueva lista (apertura del diálogo, cambio de campos, validaciones y creación exitosa).
 * - Flujo de eliminación de una lista.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WishListsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val wishList1 = WishList(id = "list-1", name = "Cumpleaños", description = "Regalos de cumple")
    private val wishList2 = WishList(id = "list-2", name = "Navidad", description = "Regalos de navidad")
    private val sampleLists = listOf(wishList1, wishList2)

    private val wishListRepository: WishListRepository = mockk()
    private val friendRepository: FriendRepository = mockk()

    @Test
    fun loadListsSuccessUpdatesState() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.loadWishLists() } returns Result.success(sampleLists)

        val viewModel = WishListsViewModel(wishListRepository, friendRepository)
        advanceUntilIdle()

        assertEquals(sampleLists, viewModel.state.value.lists)
        assertFalse(viewModel.state.value.isLoadingLists)
        assertNull(viewModel.state.value.listsError)
        coVerify(exactly = 1) { wishListRepository.loadWishLists() }
    }

    @Test
    fun loadListsFailureUpdatesStateWithError() = runTest(mainDispatcherRule.testDispatcher) {
        val exception = Exception("Network error")
        coEvery { wishListRepository.loadWishLists() } returns Result.failure(exception)

        val viewModel = WishListsViewModel(wishListRepository, friendRepository)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.lists.isEmpty())
        assertFalse(viewModel.state.value.isLoadingLists)
        assertTrue(viewModel.state.value.listsError?.contains("No se pudieron cargar las listas") == true)
        coVerify(exactly = 1) { wishListRepository.loadWishLists() }
    }

    @Test
    fun onSearchQueryChangedUpdatesState() {
        coEvery { wishListRepository.loadWishLists() } returns Result.success(emptyList())
        val viewModel = WishListsViewModel(wishListRepository, friendRepository)

        viewModel.onEvent(WishListsEvent.SearchQueryChanged("navidad"))

        assertEquals("navidad", viewModel.state.value.searchQuery)
    }

    @Test
    fun onAddListClickedShowsDialogAndLoadsFriends() = runTest(mainDispatcherRule.testDispatcher) {
        val friends = listOf(Friend("friend-1", "Amigo 1", "amigo1", "avatar", ""))
        coEvery { wishListRepository.loadWishLists() } returns Result.success(emptyList())
        coEvery { friendRepository.loadFriends() } returns Result.success(friends)

        val viewModel = WishListsViewModel(wishListRepository, friendRepository)
        advanceUntilIdle()

        viewModel.onEvent(WishListsEvent.AddListClicked)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isAddDialogVisible)
        assertEquals(friends, viewModel.state.value.availableFriends)
        coVerify(exactly = 1) { friendRepository.loadFriends() }
    }

    @Test
    fun onCreateListSuccessClosesDialogAndReloadsLists() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.loadWishLists() } returns Result.success(emptyList())
        coEvery { friendRepository.loadFriends() } returns Result.success(emptyList())
        coEvery {
            wishListRepository.createWishList(any(), any(), any(), any())
        } returns Result.success(wishList1)

        val viewModel = WishListsViewModel(wishListRepository, friendRepository)
        advanceUntilIdle()

        viewModel.onEvent(WishListsEvent.AddListClicked)
        viewModel.onEvent(WishListsEvent.NameChanged("Nueva lista"))
        viewModel.onEvent(WishListsEvent.DescriptionChanged("Descripción nueva"))

        // Mock de la recarga de listas posterior a crearla
        coEvery { wishListRepository.loadWishLists() } returns Result.success(listOf(wishList1))

        viewModel.onEvent(WishListsEvent.ConfirmCreateList)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isAddDialogVisible)
        assertEquals(listOf(wishList1), viewModel.state.value.lists)
        assertEquals("Lista creada correctamente.", viewModel.state.value.successMessage)

        coVerify(exactly = 1) { wishListRepository.createWishList(eq("Nueva lista"), eq("Descripción nueva"), any(), any()) }
        coVerify(exactly = 2) { wishListRepository.loadWishLists() }
    }

    @Test
    fun onCreateListWithEmptyNameShowsError() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.loadWishLists() } returns Result.success(emptyList())
        coEvery { friendRepository.loadFriends() } returns Result.success(emptyList())

        val viewModel = WishListsViewModel(wishListRepository, friendRepository)
        advanceUntilIdle()

        viewModel.onEvent(WishListsEvent.AddListClicked)
        viewModel.onEvent(WishListsEvent.NameChanged(""))
        viewModel.onEvent(WishListsEvent.ConfirmCreateList)
        advanceUntilIdle()

        assertEquals("El nombre de la lista es obligatorio.", viewModel.state.value.newListNameError)
        coVerify(exactly = 0) { wishListRepository.createWishList(any(), any(), any(), any()) }
    }

    @Test
    fun onDeleteListClickedShowsDialog() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.loadWishLists() } returns Result.success(sampleLists)
        val viewModel = WishListsViewModel(wishListRepository, friendRepository)
        advanceUntilIdle()

        viewModel.onEvent(WishListsEvent.DeleteListClicked(wishList1))

        assertEquals(wishList1, viewModel.state.value.listToDelete)
    }

    @Test
    fun onConfirmDeleteListSuccessUpdatesLists() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.loadWishLists() } returns Result.success(sampleLists)
        coEvery { wishListRepository.deleteWishList(any()) } returns Result.success(Unit)

        val viewModel = WishListsViewModel(wishListRepository, friendRepository)
        advanceUntilIdle()

        viewModel.onEvent(WishListsEvent.DeleteListClicked(wishList1))
        viewModel.onEvent(WishListsEvent.ConfirmDeleteList)
        advanceUntilIdle()

        assertEquals(listOf(wishList2), viewModel.state.value.lists)
        assertNull(viewModel.state.value.listToDelete)
        assertEquals("Lista eliminada correctamente.", viewModel.state.value.successMessage)

        coVerify(exactly = 1) { wishListRepository.deleteWishList(eq(wishList1.id)) }
    }
}
