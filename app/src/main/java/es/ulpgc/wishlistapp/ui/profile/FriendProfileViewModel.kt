package es.ulpgc.wishlistapp.ui.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.model.ErrorMessageMapper
import es.ulpgc.wishlistapp.domain.repository.ProfileRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class FriendProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val wishListRepository: WishListRepository
) : ViewModel() {

    private val _state = MutableLiveData(FriendProfileState())
    val state: LiveData<FriendProfileState> = _state
    private var loadJob: Job? = null

    fun loadFriendProfile(uid: String) {
        loadJob?.cancel()
        _state.value = FriendProfileState(isLoading = true, isLoadingLists = true)
        loadJob = viewModelScope.launch {
            val profileResult = profileRepository.loadFriendProfile(uid)
            val listsResult = wishListRepository.loadUserWishLists(uid)

            profileResult.onSuccess { profile ->
                val wishLists = listsResult.getOrDefault(emptyList())
                _state.value = FriendProfileState(
                    profile = profile,
                    wishLists = wishLists,
                    isLoading = false,
                    isLoadingLists = false
                )
            }.onFailure { exception ->
                _state.value = FriendProfileState(
                    isLoading = false,
                    isLoadingLists = false,
                    error = ErrorMessageMapper.toSpanishMessage(
                        exception = exception,
                        defaultFallback = "No se pudo cargar el perfil del amigo."
                    )
                )
            }
        }
    }
}
