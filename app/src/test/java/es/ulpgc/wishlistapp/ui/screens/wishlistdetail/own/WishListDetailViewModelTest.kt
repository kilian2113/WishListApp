package es.ulpgc.wishlistapp.ui.screens.wishlistdetail.own

import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftPriority
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
import es.ulpgc.wishlistapp.domain.repository.ImageRepository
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

/**
 * Pruebas unitarias para [WishListDetailViewModel].
 *
 * Utilizando MockK evalúa:
 * - Carga de los detalles de la lista y sus regalos.
 * - Edición de la cabecera de la lista (validación de nombre, fecha de evento y actualización exitosa).
 * - Añadir/Editar un regalo (validación de nombre, precio, URL y guardado exitoso).
 * - Eliminación de un regalo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WishListDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val wishList = WishList(id = "list-1", name = "Navidad", eventDate = "25/12/2030")
    private val gift1 = Gift(id = "gift-1", name = "PS5", price = 499.99, priority = GiftPriority.HIGH)
    private val gift2 = Gift(id = "gift-2", name = "Libro", price = 20.0, priority = GiftPriority.LOW)
    private val sampleGifts = listOf(gift1, gift2)

    private val wishListRepository: WishListRepository = mockk()
    private val imageRepository: ImageRepository = mockk()
    private val friendRepository: FriendRepository = mockk()

    private fun getFutureDate(): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.YEAR, 1)
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return sdf.format(calendar.time)
    }

    private fun getPastDate(): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.YEAR, -1)
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return sdf.format(calendar.time)
    }

    @Test
    fun loadDetailSuccessUpdatesState() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)

        viewModel.initList("list-1")
        advanceUntilIdle()

        assertEquals(wishList, viewModel.state.value.wishList)
        assertEquals(sampleGifts, viewModel.state.value.gifts)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)

        coVerify(exactly = 1) { wishListRepository.getWishList(eq("list-1")) }
        coVerify(exactly = 1) { wishListRepository.loadGifts(eq("list-1")) }
    }

    @Test
    fun loadDetailFailureUpdatesStateWithError() = runTest(mainDispatcherRule.testDispatcher) {
        val exception = Exception("Not found")
        coEvery { wishListRepository.getWishList(any()) } returns Result.failure(exception)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)

        viewModel.initList("list-1")
        advanceUntilIdle()

        assertNull(viewModel.state.value.wishList)
        assertTrue(viewModel.state.value.gifts.isEmpty())
        assertFalse(viewModel.state.value.isLoading)
        assertTrue(viewModel.state.value.error?.contains("No se pudo cargar la información") == true)
    }

    @Test
    fun saveHeaderWithEmptyNameShowsError() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)
        coEvery { friendRepository.loadFriends() } returns Result.success(emptyList())

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)
        viewModel.initList("list-1")
        advanceUntilIdle()

        viewModel.onEvent(WishListDetailEvent.EditHeaderClicked)
        viewModel.onEvent(WishListDetailEvent.EditNameChanged(""))
        viewModel.onEvent(WishListDetailEvent.ConfirmSaveHeader)
        advanceUntilIdle()

        assertEquals("El nombre de la lista es obligatorio.", viewModel.state.value.editNameError)
        coVerify(exactly = 0) { wishListRepository.updateWishList(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun saveHeaderWithPastDateShowsError() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)
        coEvery { friendRepository.loadFriends() } returns Result.success(emptyList())

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)
        viewModel.initList("list-1")
        advanceUntilIdle()

        viewModel.onEvent(WishListDetailEvent.EditHeaderClicked)
        viewModel.onEvent(WishListDetailEvent.EditEventDateChanged(getPastDate()))
        viewModel.onEvent(WishListDetailEvent.ConfirmSaveHeader)
        advanceUntilIdle()

        assertEquals("La fecha del evento debe ser posterior al día actual.", viewModel.state.value.editEventDateError)
        coVerify(exactly = 0) { wishListRepository.updateWishList(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun saveHeaderSuccessUpdatesState() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)
        coEvery { friendRepository.loadFriends() } returns Result.success(emptyList())
        coEvery { wishListRepository.updateWishList(any(), any(), any(), any(), any(), any()) } returns Result.success(Unit)

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)
        viewModel.initList("list-1")
        advanceUntilIdle()

        viewModel.onEvent(WishListDetailEvent.EditHeaderClicked)
        viewModel.onEvent(WishListDetailEvent.EditNameChanged("Navidad 2030"))
        val futureDate = getFutureDate()
        viewModel.onEvent(WishListDetailEvent.EditEventDateChanged(futureDate))
        viewModel.onEvent(WishListDetailEvent.ConfirmSaveHeader)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isEditHeaderDialogVisible)
        assertEquals("Navidad 2030", viewModel.state.value.wishList?.name)
        assertEquals(futureDate, viewModel.state.value.wishList?.eventDate)
        assertEquals("Información de la lista actualizada.", viewModel.state.value.successMessage)

        coVerify(exactly = 1) { wishListRepository.updateWishList(eq("list-1"), eq("Navidad 2030"), any(), eq(futureDate), any(), any()) }
    }

    @Test
    fun saveGiftWithEmptyNameShowsError() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)
        viewModel.initList("list-1")
        advanceUntilIdle()

        viewModel.onEvent(WishListDetailEvent.AddGiftClicked)
        viewModel.onEvent(WishListDetailEvent.GiftNameChanged(""))
        viewModel.onEvent(WishListDetailEvent.ConfirmSaveGift)
        advanceUntilIdle()

        assertEquals("El nombre del regalo es obligatorio.", viewModel.state.value.giftNameError)
        coVerify(exactly = 0) { wishListRepository.createGift(any(), any()) }
    }

    @Test
    fun saveGiftWithInvalidPriceShowsError() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)
        viewModel.initList("list-1")
        advanceUntilIdle()

        viewModel.onEvent(WishListDetailEvent.AddGiftClicked)
        viewModel.onEvent(WishListDetailEvent.GiftNameChanged("Regalo"))
        viewModel.onEvent(WishListDetailEvent.GiftPriceChanged("abc"))
        viewModel.onEvent(WishListDetailEvent.ConfirmSaveGift)
        advanceUntilIdle()

        assertEquals("Introduce un precio numérico válido (no negativo).", viewModel.state.value.giftPriceError)
        coVerify(exactly = 0) { wishListRepository.createGift(any(), any()) }
    }

    @Test
    fun saveGiftSuccessAddsGiftToState() = runTest(mainDispatcherRule.testDispatcher) {
        val newGift = Gift(id = "gift-3", name = "Bicicleta", price = 200.0)
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)
        coEvery { wishListRepository.createGift(any(), any()) } returns Result.success(newGift)

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)
        viewModel.initList("list-1")
        advanceUntilIdle()

        viewModel.onEvent(WishListDetailEvent.AddGiftClicked)
        viewModel.onEvent(WishListDetailEvent.GiftNameChanged("Bicicleta"))
        viewModel.onEvent(WishListDetailEvent.GiftPriceChanged("200.0"))
        viewModel.onEvent(WishListDetailEvent.ConfirmSaveGift)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isGiftDialogVisible)
        assertEquals(3, viewModel.state.value.gifts.size)
        assertEquals("Bicicleta", viewModel.state.value.gifts[0].name)
        assertEquals("Regalo añadido a la lista.", viewModel.state.value.successMessage)

        coVerify(exactly = 1) { wishListRepository.createGift(eq("list-1"), any()) }
    }

    @Test
    fun updateGiftSuccessUpdatesState() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)
        coEvery { wishListRepository.updateGift(any(), any()) } returns Result.success(Unit)

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)
        viewModel.initList("list-1")
        advanceUntilIdle()

        viewModel.onEvent(WishListDetailEvent.EditGiftClicked(gift1))
        viewModel.onEvent(WishListDetailEvent.GiftNameChanged("PS5 Pro"))
        viewModel.onEvent(WishListDetailEvent.ConfirmSaveGift)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isGiftDialogVisible)
        val updatedGifts = viewModel.state.value.gifts
        assertEquals("PS5 Pro", updatedGifts.find { it.id == gift1.id }?.name)
        assertEquals("Regalo actualizado.", viewModel.state.value.successMessage)

        coVerify(exactly = 1) { wishListRepository.updateGift(eq("list-1"), any()) }
    }

    @Test
    fun confirmDeleteGiftSuccessRemovesGift() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { wishListRepository.getWishList(any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadGifts(any()) } returns Result.success(sampleGifts)
        coEvery { wishListRepository.deleteGift(any(), any()) } returns Result.success(Unit)

        val viewModel = WishListDetailViewModel(wishListRepository, imageRepository, friendRepository)
        viewModel.initList("list-1")
        advanceUntilIdle()

        viewModel.onEvent(WishListDetailEvent.DeleteGiftClicked(gift1))
        viewModel.onEvent(WishListDetailEvent.ConfirmDeleteGift)
        advanceUntilIdle()

        assertNull(viewModel.state.value.giftToDelete)
        assertEquals(listOf(gift2), viewModel.state.value.gifts)
        assertEquals("Regalo eliminado.", viewModel.state.value.successMessage)

        coVerify(exactly = 1) { wishListRepository.deleteGift(eq("list-1"), eq(gift1.id)) }
    }
}
