package es.ulpgc.wishlistapp.ui.screens.wishlistdetail.friend

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftReservationStatus
import es.ulpgc.wishlistapp.domain.repository.AuthRepository
import es.ulpgc.wishlistapp.domain.repository.ReservationRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import es.ulpgc.wishlistapp.ui.error.ErrorMessageMapper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FriendWishListDetailViewModel(
    private val wishListRepository: WishListRepository,
    private val reservationRepository: ReservationRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(FriendWishListDetailState())
    val state: StateFlow<FriendWishListDetailState> = _state.asStateFlow()

    private var currentFriendUid: String = ""
    private var currentListId: String = ""
    private var reservationsJob: Job? = null

    fun initDetail(friendUid: String, listId: String) {
        if (currentFriendUid != friendUid || currentListId != listId) {
            currentFriendUid = friendUid
            currentListId = listId
            loadDetail()
            observeReservations()
        }
    }

    fun selectGift(gift: Gift?) {
        _state.update { it.copy(selectedGift = gift) }
    }

    fun clearActionError() {
        _state.update { it.copy(actionError = null) }
    }

    fun retry() {
        loadDetail()
        observeReservations()
    }

    fun reserveGift(giftId: String) {
        if (currentFriendUid.isBlank() || currentListId.isBlank() || giftId.isBlank()) return
        _state.update { it.copy(operatingGiftId = giftId, actionError = null) }

        viewModelScope.launch {
            val result = reservationRepository.reserveGift(currentFriendUid, currentListId, giftId)
            result.onSuccess {
                _state.update { it.copy(operatingGiftId = null) }
            }.onFailure { exception ->
                _state.update {
                    it.copy(
                        operatingGiftId = null,
                        actionError = ErrorMessageMapper.toSpanishMessage(
                            exception = exception,
                            defaultFallback = "No se pudo realizar la reserva."
                        )
                    )
                }
            }
        }
    }

    fun cancelReservation(giftId: String) {
        if (giftId.isBlank()) return
        _state.update { it.copy(operatingGiftId = giftId, actionError = null) }

        viewModelScope.launch {
            val result = reservationRepository.cancelReservation(giftId)
            result.onSuccess {
                _state.update { it.copy(operatingGiftId = null) }
            }.onFailure { exception ->
                _state.update {
                    it.copy(
                        operatingGiftId = null,
                        actionError = ErrorMessageMapper.toSpanishMessage(
                            exception = exception,
                            defaultFallback = "No se pudo cancelar la reserva."
                        )
                    )
                }
            }
        }
    }

    private fun observeReservations() {
        reservationsJob?.cancel()
        if (currentListId.isBlank()) return

        reservationsJob = viewModelScope.launch {
            reservationRepository.observeReservationsForList(currentListId)
                .catch { exception ->
                    _state.update {
                        it.copy(
                            actionError = ErrorMessageMapper.toSpanishMessage(
                                exception,
                                "No se pudieron actualizar las reservas."
                            )
                        )
                    }
                }
                .collect { reservations ->
                    val myUid = authRepository.currentUserId.orEmpty()
                    val map = mutableMapOf<String, GiftReservationStatus>()

                    reservations.forEach { res ->
                        map[res.giftId] = if (res.reserverUid == myUid) {
                            GiftReservationStatus.RESERVED_BY_ME
                        } else {
                            GiftReservationStatus.RESERVED_BY_OTHER
                        }
                    }

                    _state.update { it.copy(reservationMap = map) }
                }
        }
    }

    private fun loadDetail() {
        if (currentFriendUid.isBlank() || currentListId.isBlank()) return
        _state.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val listResult = wishListRepository.getUserWishList(currentFriendUid, currentListId)
            val giftsResult = wishListRepository.loadUserGifts(currentFriendUid, currentListId)

            listResult.onSuccess { wishList ->
                giftsResult.onSuccess { gifts ->
                    _state.update {
                        it.copy(
                            wishList = wishList,
                            gifts = gifts,
                            isLoading = false,
                            error = null
                        )
                    }
                }.onFailure { giftsError ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = ErrorMessageMapper.toSpanishMessage(
                                exception = giftsError,
                                defaultFallback = "No se pudieron cargar los regalos del amigo."
                            )
                        )
                    }
                }
            }.onFailure { listError ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = ErrorMessageMapper.toSpanishMessage(
                            exception = listError,
                            defaultFallback = "No se pudo cargar la lista del amigo."
                        )
                    )
                }
            }
        }
    }
}
