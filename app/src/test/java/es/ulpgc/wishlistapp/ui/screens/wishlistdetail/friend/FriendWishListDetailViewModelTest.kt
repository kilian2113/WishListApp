package es.ulpgc.wishlistapp.ui.screens.wishlistdetail.friend

import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftPriority
import es.ulpgc.wishlistapp.domain.model.GiftReservation
import es.ulpgc.wishlistapp.domain.model.GiftReservationStatus
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.domain.repository.AuthRepository
import es.ulpgc.wishlistapp.domain.repository.ReservationRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import es.ulpgc.wishlistapp.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Pruebas unitarias para [FriendWishListDetailViewModel].
 *
 * Evalúa los siguientes comportamientos:
 * - Carga de los detalles de la lista de un amigo y sus regalos.
 * - Flujo de reserva de regalos (éxito y fallo).
 * - Flujo de cancelación de reserva de regalos (éxito y fallo).
 * - Actualización de estado de las reservas observadas en tiempo real.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FriendWishListDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val wishList = WishList(id = "list-1", userId = "friend-1", name = "Navidad")
    private val gift1 = Gift(id = "gift-1", listId = "list-1", name = "PS5", price = 499.99, priority = GiftPriority.HIGH)
    private val gift2 = Gift(id = "gift-2", listId = "list-1", name = "Libro", price = 20.0, priority = GiftPriority.LOW)
    private val sampleGifts = listOf(gift1, gift2)

    private val myUid = "user-me"

    private val wishListRepository: WishListRepository = mockk()
    private val reservationRepository: ReservationRepository = mockk()
    private val authRepository: AuthRepository = mockk()

    private fun setupDefaultMocks() {
        every { authRepository.currentUserId } returns myUid
        every { reservationRepository.observeReservationsForList(any()) } returns MutableStateFlow(emptyList())
    }

    @Test
    fun loadDetailSuccessUpdatesState() = runTest(mainDispatcherRule.testDispatcher) {
        setupDefaultMocks()
        coEvery { wishListRepository.getUserWishList(any(), any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadUserGifts(any(), any()) } returns Result.success(sampleGifts)

        val viewModel = FriendWishListDetailViewModel(wishListRepository, reservationRepository, authRepository)

        viewModel.initDetail("friend-1", "list-1")
        advanceUntilIdle()

        assertEquals(wishList, viewModel.state.value.wishList)
        assertEquals(sampleGifts, viewModel.state.value.gifts)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)

        coVerify(exactly = 1) { wishListRepository.getUserWishList(eq("friend-1"), eq("list-1")) }
        coVerify(exactly = 1) { wishListRepository.loadUserGifts(eq("friend-1"), eq("list-1")) }
    }

    @Test
    fun loadDetailFailureUpdatesStateWithError() = runTest(mainDispatcherRule.testDispatcher) {
        setupDefaultMocks()
        val exception = Exception("Network error")
        coEvery { wishListRepository.getUserWishList(any(), any()) } returns Result.failure(exception)
        coEvery { wishListRepository.loadUserGifts(any(), any()) } returns Result.success(sampleGifts)

        val viewModel = FriendWishListDetailViewModel(wishListRepository, reservationRepository, authRepository)

        viewModel.initDetail("friend-1", "list-1")
        advanceUntilIdle()

        assertNull(viewModel.state.value.wishList)
        assertTrue(viewModel.state.value.gifts.isEmpty())
        assertFalse(viewModel.state.value.isLoading)
        assertTrue(viewModel.state.value.error?.contains("No se pudo cargar la lista del amigo.") == true)
    }

    @Test
    fun reserveGiftSuccessClearsOperatingGiftId() = runTest(mainDispatcherRule.testDispatcher) {
        setupDefaultMocks()
        coEvery { wishListRepository.getUserWishList(any(), any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadUserGifts(any(), any()) } returns Result.success(sampleGifts)
        coEvery { reservationRepository.reserveGift(any(), any(), any()) } returns Result.success(Unit)

        val viewModel = FriendWishListDetailViewModel(wishListRepository, reservationRepository, authRepository)

        viewModel.initDetail("friend-1", "list-1")
        advanceUntilIdle()

        viewModel.reserveGift(gift1.id)
        assertTrue(viewModel.state.value.operatingGiftId == gift1.id)

        advanceUntilIdle()

        coVerify(exactly = 1) { reservationRepository.reserveGift(eq("friend-1"), eq("list-1"), eq(gift1.id)) }
        assertNull(viewModel.state.value.operatingGiftId)
        assertNull(viewModel.state.value.actionError)
    }

    @Test
    fun reserveGiftFailureSetsActionError() = runTest(mainDispatcherRule.testDispatcher) {
        setupDefaultMocks()
        coEvery { wishListRepository.getUserWishList(any(), any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadUserGifts(any(), any()) } returns Result.success(sampleGifts)
        val exception = Exception("Reserva fallida")
        coEvery { reservationRepository.reserveGift(any(), any(), any()) } returns Result.failure(exception)

        val viewModel = FriendWishListDetailViewModel(wishListRepository, reservationRepository, authRepository)

        viewModel.initDetail("friend-1", "list-1")
        advanceUntilIdle()

        viewModel.reserveGift(gift1.id)
        advanceUntilIdle()

        coVerify(exactly = 1) { reservationRepository.reserveGift(any(), any(), any()) }
        assertNull(viewModel.state.value.operatingGiftId)
        assertTrue(viewModel.state.value.actionError?.contains("No se pudo realizar la reserva") == true)
    }

    @Test
    fun cancelReservationSuccessClearsOperatingGiftId() = runTest(mainDispatcherRule.testDispatcher) {
        setupDefaultMocks()
        coEvery { wishListRepository.getUserWishList(any(), any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadUserGifts(any(), any()) } returns Result.success(sampleGifts)
        coEvery { reservationRepository.cancelReservation(any()) } returns Result.success(Unit)

        val viewModel = FriendWishListDetailViewModel(wishListRepository, reservationRepository, authRepository)

        viewModel.initDetail("friend-1", "list-1")
        advanceUntilIdle()

        viewModel.cancelReservation(gift1.id)
        assertTrue(viewModel.state.value.operatingGiftId == gift1.id)

        advanceUntilIdle()

        coVerify(exactly = 1) { reservationRepository.cancelReservation(eq(gift1.id)) }
        assertNull(viewModel.state.value.operatingGiftId)
        assertNull(viewModel.state.value.actionError)
    }

    @Test
    fun observeReservationsUpdatesReservationMap() = runTest(mainDispatcherRule.testDispatcher) {
        every { authRepository.currentUserId } returns myUid
        coEvery { wishListRepository.getUserWishList(any(), any()) } returns Result.success(wishList)
        coEvery { wishListRepository.loadUserGifts(any(), any()) } returns Result.success(sampleGifts)

        val flow = MutableStateFlow<List<GiftReservation>>(emptyList())
        every { reservationRepository.observeReservationsForList(any()) } returns flow

        val viewModel = FriendWishListDetailViewModel(wishListRepository, reservationRepository, authRepository)

        viewModel.initDetail("friend-1", "list-1")
        advanceUntilIdle()

        // Push new reservations
        val reservations = listOf(
            GiftReservation(giftId = gift1.id, listId = "list-1", reserverUid = myUid),
            GiftReservation(giftId = gift2.id, listId = "list-1", reserverUid = "other-user")
        )
        flow.value = reservations
        advanceUntilIdle()

        val map = viewModel.state.value.reservationMap
        assertEquals(2, map.size)
        assertEquals(GiftReservationStatus.RESERVED_BY_ME, map[gift1.id])
        assertEquals(GiftReservationStatus.RESERVED_BY_OTHER, map[gift2.id])
    }
}
