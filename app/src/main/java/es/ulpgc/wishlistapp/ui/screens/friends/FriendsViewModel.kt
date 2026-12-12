package es.ulpgc.wishlistapp.ui.screens.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.error.CannotAddYourselfException
import es.ulpgc.wishlistapp.domain.error.FriendAlreadyAddedException
import es.ulpgc.wishlistapp.domain.error.FriendCodeNotFoundException
import es.ulpgc.wishlistapp.domain.error.InvalidFriendCodeFormatException
import es.ulpgc.wishlistapp.domain.policy.FriendCodePolicy
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
import es.ulpgc.wishlistapp.ui.error.ErrorMessageMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FriendsViewModel(
    private val friendRepository: FriendRepository
) : ViewModel() {

    private val _state = MutableStateFlow(FriendsState())
    val state: StateFlow<FriendsState> = _state.asStateFlow()

    init {
        loadFriends()
    }

    fun onEvent(event: FriendsEvent) {
        when (event) {
            is FriendsEvent.SearchQueryChanged -> _state.update {
                it.copy(searchQuery = event.value)
            }
            FriendsEvent.RetryLoadingFriends -> loadFriends()
            FriendsEvent.AddFriendClicked -> showAddDialog()
            FriendsEvent.DismissAddDialog -> dismissAddDialog()
            FriendsEvent.ConfirmAddFriend -> addFriend()
            FriendsEvent.SuccessMessageShown -> _state.update {
                it.copy(successMessage = null)
            }
            is FriendsEvent.FriendCodeChanged -> _state.update {
                it.copy(
                    friendCode = FriendCodePolicy.normalize(event.value).take(8),
                    friendCodeError = null,
                    operationError = null
                )
            }
            is FriendsEvent.RemoveFriendClicked -> _state.update {
                it.copy(friendToRemove = event.friend, removeFriendError = null)
            }
            FriendsEvent.DismissRemoveFriendDialog -> _state.update {
                if (it.isRemovingFriend) {
                    it
                } else {
                    it.copy(friendToRemove = null, removeFriendError = null)
                }
            }
            FriendsEvent.ConfirmRemoveFriend -> removeFriend()
        }
    }

    private fun showAddDialog() {
        _state.update {
            it.copy(
                isAddDialogVisible = true,
                friendCode = "",
                friendCodeError = null,
                operationError = null,
                successMessage = null
            )
        }
    }

    private fun loadFriends() {
        _state.update {
            it.copy(isLoadingFriends = true, friendsError = null)
        }
        viewModelScope.launch {
            friendRepository.loadFriends()
                .onSuccess { friends ->
                    _state.update {
                        it.copy(
                            friends = friends,
                            isLoadingFriends = false,
                            friendsError = null
                        )
                    }
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isLoadingFriends = false,
                            friendsError = ErrorMessageMapper.toSpanishMessage(
                                exception,
                                "No se pudo cargar la lista de amigos."
                            )
                        )
                    }
                }
        }
    }

    private fun dismissAddDialog() {
        _state.update {
            if (it.isAddingFriend) {
                it
            } else {
                it.copy(
                    isAddDialogVisible = false,
                    friendCode = "",
                    friendCodeError = null,
                    operationError = null
                )
            }
        }
    }

    private fun addFriend() {
        val code = _state.value.friendCode
        val codeError = when {
            code.isBlank() -> "Introduce el código de amigo."
            !FriendCodePolicy.isValid(code) -> "El código debe tener 8 caracteres válidos."
            else -> null
        }
        if (codeError != null) {
            _state.update { it.copy(friendCodeError = codeError, operationError = null) }
            return
        }

        _state.update {
            it.copy(
                isAddingFriend = true,
                friendCodeError = null,
                operationError = null
            )
        }
        viewModelScope.launch {
            friendRepository.addFriendByCode(code)
                .onSuccess {
                    _state.update {
                        it.copy(
                            isAddDialogVisible = false,
                            friendCode = "",
                            isAddingFriend = false,
                            successMessage = "Amigo añadido correctamente."
                        )
                    }
                    loadFriends()
                }
                .onFailure { exception ->
                    _state.update {
                        val fieldError = when (exception) {
                            is FriendCodeNotFoundException,
                            is FriendAlreadyAddedException,
                            is CannotAddYourselfException,
                            is InvalidFriendCodeFormatException ->
                                ErrorMessageMapper.toSpanishMessage(
                                    exception,
                                    "No se pudo añadir al amigo. Inténtalo de nuevo más tarde."
                                )
                            else -> null
                        }
                        it.copy(
                            isAddingFriend = false,
                            friendCodeError = fieldError,
                            operationError = if (fieldError == null) {
                                ErrorMessageMapper.toSpanishMessage(
                                    exception,
                                    "No se pudo añadir al amigo. Inténtalo de nuevo más tarde."
                                )
                            } else {
                                null
                            }
                        )
                    }
                }
        }
    }

    private fun removeFriend() {
        val friend = _state.value.friendToRemove ?: return
        _state.update {
            it.copy(isRemovingFriend = true, removeFriendError = null)
        }
        viewModelScope.launch {
            friendRepository.removeFriend(friend.uid)
                .onSuccess {
                    _state.update {
                        it.copy(
                            friends = it.friends.filterNot { currentFriend ->
                                currentFriend.uid == friend.uid
                            },
                            friendToRemove = null,
                            isRemovingFriend = false,
                            removeFriendError = null,
                            successMessage = "Amigo eliminado correctamente."
                        )
                    }
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isRemovingFriend = false,
                            removeFriendError = ErrorMessageMapper.toSpanishMessage(
                                exception,
                                "No se pudo eliminar a ${friend.name}. Inténtalo de nuevo."
                            )
                        )
                    }
                }
        }
    }
}
