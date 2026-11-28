package es.ulpgc.wishlistapp.ui.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import kotlinx.coroutines.launch

class FriendWishListDetailViewModel(
    private val wishListRepository: WishListRepository
) : ViewModel() {

    private val _state = MutableLiveData(FriendWishListDetailState())
    val state: LiveData<FriendWishListDetailState> = _state

    private var currentFriendUid: String = ""
    private var currentListId: String = ""

    fun initDetail(friendUid: String, listId: String) {
        if (currentFriendUid != friendUid || currentListId != listId) {
            currentFriendUid = friendUid
            currentListId = listId
            loadDetail()
        }
    }

    fun selectGift(gift: Gift?) {
        _state.value = _state.value?.copy(selectedGift = gift)
    }

    fun retry() {
        loadDetail()
    }

    private fun loadDetail() {
        if (currentFriendUid.isBlank() || currentListId.isBlank()) return
        _state.value = _state.value?.copy(isLoading = true, error = null) ?: FriendWishListDetailState(isLoading = true)

        viewModelScope.launch {
            val listResult = wishListRepository.getUserWishList(currentFriendUid, currentListId)
            val giftsResult = wishListRepository.loadUserGifts(currentFriendUid, currentListId)

            listResult.onSuccess { wishList ->
                giftsResult.onSuccess { gifts ->
                    _state.value = FriendWishListDetailState(
                        wishList = wishList,
                        gifts = gifts,
                        isLoading = false,
                        error = null
                    )
                }.onFailure { giftsError ->
                    _state.value = FriendWishListDetailState(
                        isLoading = false,
                        error = giftsError.localizedMessage ?: "No se pudieron cargar los regalos del amigo."
                    )
                }
            }.onFailure { listError ->
                _state.value = FriendWishListDetailState(
                    isLoading = false,
                    error = listError.localizedMessage ?: "No se pudo cargar la lista del amigo."
                )
            }
        }
    }
}
