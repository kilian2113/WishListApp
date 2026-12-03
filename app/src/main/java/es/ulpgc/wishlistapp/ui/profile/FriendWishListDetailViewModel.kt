package es.ulpgc.wishlistapp.ui.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import es.ulpgc.wishlistapp.domain.model.ErrorMessageMapper
import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftReservationStatus
import es.ulpgc.wishlistapp.domain.repository.ReservationRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class FriendWishListDetailViewModel(
    private val wishListRepository: WishListRepository,
    private val reservationRepository: ReservationRepository,
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _state = MutableLiveData(FriendWishListDetailState())
    val state: LiveData<FriendWishListDetailState> = _state

    private var currentFriendUid: String = ""
    private var currentListId: String = ""
    private var reservationsJob: Job? = null

    private val currentUserId: String?
        get() = firebaseAuth.currentUser?.uid

    fun initDetail(friendUid: String, listId: String) {
        if (currentFriendUid != friendUid || currentListId != listId) {
            currentFriendUid = friendUid
            currentListId = listId
            loadDetail()
            observeReservations()
        }
    }

    fun selectGift(gift: Gift?) {
        _state.value = _state.value?.copy(selectedGift = gift)
    }

    fun clearActionError() {
        _state.value = _state.value?.copy(actionError = null)
    }

    fun retry() {
        loadDetail()
        observeReservations()
    }

    fun reserveGift(giftId: String) {
        if (currentFriendUid.isBlank() || currentListId.isBlank() || giftId.isBlank()) return
        _state.value = _state.value?.copy(operatingGiftId = giftId, actionError = null)

        viewModelScope.launch {
            val result = reservationRepository.reserveGift(currentFriendUid, currentListId, giftId)
            result.onSuccess {
                _state.value = _state.value?.copy(operatingGiftId = null)
            }.onFailure { exception ->
                _state.value = _state.value?.copy(
                    operatingGiftId = null,
                    actionError = ErrorMessageMapper.toSpanishMessage(
                        exception = exception,
                        defaultFallback = "No se pudo realizar la reserva."
                    )
                )
            }
        }
    }

    fun cancelReservation(giftId: String) {
        if (giftId.isBlank()) return
        _state.value = _state.value?.copy(operatingGiftId = giftId, actionError = null)

        viewModelScope.launch {
            val result = reservationRepository.cancelReservation(giftId)
            result.onSuccess {
                _state.value = _state.value?.copy(operatingGiftId = null)
            }.onFailure { exception ->
                _state.value = _state.value?.copy(
                    operatingGiftId = null,
                    actionError = ErrorMessageMapper.toSpanishMessage(
                        exception = exception,
                        defaultFallback = "No se pudo cancelar la reserva."
                    )
                )
            }
        }
    }

    private fun observeReservations() {
        reservationsJob?.cancel()
        if (currentListId.isBlank()) return

        reservationsJob = viewModelScope.launch {
            reservationRepository.observeReservationsForList(currentListId)
                .catch {
                    // Silently ignore snapshot observation errors
                }
                .collect { reservations ->
                    val myUid = currentUserId.orEmpty()
                    val map = mutableMapOf<String, GiftReservationStatus>()

                    reservations.forEach { res ->
                        map[res.giftId] = if (res.reserverUid == myUid) {
                            GiftReservationStatus.RESERVED_BY_ME
                        } else {
                            GiftReservationStatus.RESERVED_BY_OTHER
                        }
                    }

                    _state.value = _state.value?.copy(reservationMap = map)
                }
        }
    }

    private fun loadDetail() {
        if (currentFriendUid.isBlank() || currentListId.isBlank()) return
        _state.value = _state.value?.copy(isLoading = true, error = null) ?: FriendWishListDetailState(isLoading = true)

        viewModelScope.launch {
            val listResult = wishListRepository.getUserWishList(currentFriendUid, currentListId)
            val giftsResult = wishListRepository.loadUserGifts(currentFriendUid, currentListId)

            listResult.onSuccess { wishList ->
                giftsResult.onSuccess { gifts ->
                    _state.value = _state.value?.copy(
                        wishList = wishList,
                        gifts = gifts,
                        isLoading = false,
                        error = null
                    ) ?: FriendWishListDetailState(
                        wishList = wishList,
                        gifts = gifts,
                        isLoading = false,
                        error = null
                    )
                }.onFailure { giftsError ->
                    _state.value = _state.value?.copy(
                        isLoading = false,
                        error = ErrorMessageMapper.toSpanishMessage(
                            exception = giftsError,
                            defaultFallback = "No se pudieron cargar los regalos del amigo."
                        )
                    )
                }
            }.onFailure { listError ->
                _state.value = _state.value?.copy(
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
