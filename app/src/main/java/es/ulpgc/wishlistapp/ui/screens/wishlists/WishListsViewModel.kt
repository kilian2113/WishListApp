package es.ulpgc.wishlistapp.ui.screens.wishlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.model.WishListVisibility
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import es.ulpgc.wishlistapp.ui.error.ErrorMessageMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WishListsViewModel(
    private val wishListRepository: WishListRepository,
    private val friendRepository: FriendRepository
) : ViewModel() {

    private val _state = MutableStateFlow(WishListsState())
    val state: StateFlow<WishListsState> = _state.asStateFlow()

    init {
        loadLists()
    }

    fun onEvent(event: WishListsEvent) {
        when (event) {
            is WishListsEvent.SearchQueryChanged -> _state.update {
                it.copy(searchQuery = event.value)
            }
            WishListsEvent.RetryLoadingLists -> loadLists()
            WishListsEvent.AddListClicked -> showAddDialog()
            WishListsEvent.DismissAddDialog -> dismissAddDialog()
            is WishListsEvent.NameChanged -> _state.update {
                it.copy(newListName = event.value.take(40), newListNameError = null, operationError = null)
            }
            is WishListsEvent.DescriptionChanged -> _state.update {
                it.copy(newListDescription = event.value.take(150))
            }
            is WishListsEvent.VisibilityChanged -> _state.update {
                it.copy(newListVisibility = event.visibility)
            }
            is WishListsEvent.AllowedFriendToggled -> _state.update { state ->
                val currentList = state.newListAllowedFriendUids
                val updatedList = if (currentList.contains(event.friendUid)) {
                    currentList - event.friendUid
                } else {
                    currentList + event.friendUid
                }
                state.copy(newListAllowedFriendUids = updatedList)
            }
            WishListsEvent.ConfirmCreateList -> createList()
            WishListsEvent.SuccessMessageShown -> _state.update {
                it.copy(successMessage = null)
            }
            is WishListsEvent.DeleteListClicked -> _state.update {
                it.copy(listToDelete = event.wishList, deleteListError = null)
            }
            WishListsEvent.DismissDeleteDialog -> _state.update {
                if (it.isDeletingList) it else it.copy(listToDelete = null, deleteListError = null)
            }
            WishListsEvent.ConfirmDeleteList -> deleteList()
        }
    }

    private fun loadLists() {
        _state.update { it.copy(isLoadingLists = true, listsError = null) }
        viewModelScope.launch {
            wishListRepository.loadWishLists()
                .onSuccess { lists ->
                    _state.update {
                        it.copy(
                            lists = lists,
                            isLoadingLists = false,
                            listsError = null
                        )
                    }
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isLoadingLists = false,
                            listsError = ErrorMessageMapper.toSpanishMessage(
                                exception = exception,
                                defaultFallback = "No se pudieron cargar las listas de deseos."
                            )
                        )
                    }
                }
        }
    }

    private fun showAddDialog() {
        _state.update {
            it.copy(
                isAddDialogVisible = true,
                newListName = "",
                newListDescription = "",
                newListVisibility = WishListVisibility.PUBLIC,
                newListAllowedFriendUids = emptyList(),
                newListNameError = null,
                operationError = null,
                successMessage = null
            )
        }
        viewModelScope.launch {
            friendRepository.loadFriends()
                .onSuccess { friends ->
                    _state.update { it.copy(availableFriends = friends) }
                }
        }
    }

    private fun dismissAddDialog() {
        _state.update {
            if (it.isCreatingList) {
                it
            } else {
                it.copy(
                    isAddDialogVisible = false,
                    newListName = "",
                    newListDescription = "",
                    newListVisibility = WishListVisibility.PUBLIC,
                    newListAllowedFriendUids = emptyList(),
                    newListNameError = null,
                    operationError = null
                )
            }
        }
    }

    private fun createList() {
        val currentState = _state.value
        val name = currentState.newListName.trim()
        val description = currentState.newListDescription.trim()
        val visibility = currentState.newListVisibility
        val allowedFriendUids = currentState.newListAllowedFriendUids

        if (name.isBlank()) {
            _state.update { it.copy(newListNameError = "El nombre de la lista es obligatorio.") }
            return
        }

        _state.update {
            it.copy(
                isCreatingList = true,
                newListNameError = null,
                operationError = null
            )
        }

        viewModelScope.launch {
            wishListRepository.createWishList(name, description, visibility, allowedFriendUids)
                .onSuccess {
                    _state.update {
                        it.copy(
                            isAddDialogVisible = false,
                            newListName = "",
                            newListDescription = "",
                            newListVisibility = WishListVisibility.PUBLIC,
                            newListAllowedFriendUids = emptyList(),
                            isCreatingList = false,
                            successMessage = "Lista creada correctamente."
                        )
                    }
                    loadLists()
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isCreatingList = false,
                            operationError = ErrorMessageMapper.toSpanishMessage(
                                exception = exception,
                                defaultFallback = "No se pudo crear la lista."
                            )
                        )
                    }
                }
        }
    }

    private fun deleteList() {
        val list = _state.value.listToDelete ?: return
        _state.update { it.copy(isDeletingList = true, deleteListError = null) }
        viewModelScope.launch {
            wishListRepository.deleteWishList(list.id)
                .onSuccess {
                    _state.update {
                        it.copy(
                            lists = it.lists.filterNot { current -> current.id == list.id },
                            listToDelete = null,
                            isDeletingList = false,
                            deleteListError = null,
                            successMessage = "Lista eliminada correctamente."
                        )
                    }
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isDeletingList = false,
                            deleteListError = ErrorMessageMapper.toSpanishMessage(
                                exception = exception,
                                defaultFallback = "No se pudo eliminar la lista. Inténtalo de nuevo."
                            )
                        )
                    }
                }
        }
    }
}
