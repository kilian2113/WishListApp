package es.ulpgc.wishlistapp.ui.screens.profile.friend

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.repository.ProfileRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import es.ulpgc.wishlistapp.ui.error.ErrorMessageMapper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FriendProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val wishListRepository: WishListRepository
) : ViewModel() {

    private val _state = MutableStateFlow(FriendProfileState())
    val state: StateFlow<FriendProfileState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun loadFriendProfile(uid: String) {
        loadJob?.cancel()
        _state.update { FriendProfileState(isLoading = true, isLoadingLists = true) }
        loadJob = viewModelScope.launch {
            val profileResult = profileRepository.loadFriendProfile(uid)
            val listsResult = wishListRepository.loadUserWishLists(uid)

            profileResult.onSuccess { profile ->
                val wishLists = listsResult.getOrDefault(emptyList())
                _state.update {
                    FriendProfileState(
                        profile = profile,
                        wishLists = wishLists,
                        isLoading = false,
                        isLoadingLists = false
                    )
                }
            }.onFailure { exception ->
                _state.update {
                    FriendProfileState(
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
}
