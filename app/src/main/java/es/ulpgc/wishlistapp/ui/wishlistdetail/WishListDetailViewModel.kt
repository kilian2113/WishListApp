package es.ulpgc.wishlistapp.ui.wishlistdetail

import android.webkit.URLUtil
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.model.ErrorMessageMapper
import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftPriority
import es.ulpgc.wishlistapp.domain.model.WishListVisibility
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
import es.ulpgc.wishlistapp.domain.repository.ImageRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class WishListDetailViewModel(
    private val wishListRepository: WishListRepository,
    private val imageRepository: ImageRepository? = null,
    private val friendRepository: FriendRepository? = null
) : ViewModel() {

    private val _state = MutableStateFlow(WishListDetailState())
    val state: StateFlow<WishListDetailState> = _state.asStateFlow()

    private var currentListId: String = ""

    fun initList(listId: String) {
        if (currentListId != listId) {
            currentListId = listId
            loadDetail()
        }
    }

    fun onEvent(event: WishListDetailEvent) {
        when (event) {
            WishListDetailEvent.RetryLoading -> loadDetail()
            WishListDetailEvent.EditHeaderClicked -> showEditHeaderDialog()
            WishListDetailEvent.DismissEditHeaderDialog -> dismissEditHeaderDialog()
            is WishListDetailEvent.EditNameChanged -> _state.update {
                it.copy(editName = event.value.take(40), editNameError = null)
            }
            is WishListDetailEvent.EditDescriptionChanged -> _state.update {
                it.copy(editDescription = event.value.take(150))
            }
            is WishListDetailEvent.EditEventDateChanged -> _state.update {
                it.copy(editEventDate = event.value.take(10), editEventDateError = null)
            }
            is WishListDetailEvent.EditVisibilityChanged -> _state.update {
                it.copy(editVisibility = event.visibility)
            }
            is WishListDetailEvent.EditAllowedFriendToggled -> _state.update { state ->
                val currentList = state.editAllowedFriendUids
                val updatedList = if (currentList.contains(event.friendUid)) {
                    currentList - event.friendUid
                } else {
                    currentList + event.friendUid
                }
                state.copy(editAllowedFriendUids = updatedList)
            }
            WishListDetailEvent.ConfirmSaveHeader -> saveHeader()

            WishListDetailEvent.AddGiftClicked -> showAddGiftDialog()
            is WishListDetailEvent.EditGiftClicked -> showEditGiftDialog(event.gift)
            WishListDetailEvent.DismissGiftDialog -> dismissGiftDialog()
            is WishListDetailEvent.GiftNameChanged -> _state.update {
                it.copy(giftName = event.value.take(50), giftNameError = null)
            }
            is WishListDetailEvent.GiftPriceChanged -> _state.update {
                it.copy(giftPrice = event.value.take(10), giftPriceError = null)
            }
            is WishListDetailEvent.GiftPriorityChanged -> _state.update {
                it.copy(giftPriority = event.value)
            }
            is WishListDetailEvent.GiftDescriptionChanged -> _state.update {
                it.copy(giftDescription = event.value.take(200))
            }
            is WishListDetailEvent.GiftProductUrlChanged -> _state.update {
                it.copy(giftProductUrl = event.value.take(250), giftUrlError = null)
            }
            is WishListDetailEvent.GiftImageUrlChanged -> _state.update {
                it.copy(giftImageUrl = event.value)
            }
            is WishListDetailEvent.GiftImageSelected -> _state.update {
                it.copy(selectedImageUri = event.uri)
            }
            WishListDetailEvent.ConfirmSaveGift -> saveGift()

            is WishListDetailEvent.DeleteGiftClicked -> _state.update {
                it.copy(giftToDelete = event.gift)
            }
            WishListDetailEvent.DismissDeleteGiftDialog -> _state.update {
                if (it.isDeletingGift) it else it.copy(giftToDelete = null)
            }
            WishListDetailEvent.ConfirmDeleteGift -> deleteGift()

            WishListDetailEvent.SuccessMessageShown -> _state.update {
                it.copy(successMessage = null)
            }
        }
    }

    private fun loadDetail() {
        if (currentListId.isBlank()) return
        _state.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val listResult = wishListRepository.getWishList(currentListId)
            val giftsResult = wishListRepository.loadGifts(currentListId)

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
                                defaultFallback = "No se pudieron cargar los regalos de la lista."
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
                            defaultFallback = "No se pudo cargar la información de la lista."
                        )
                    )
                }
            }
        }
    }

    private fun showEditHeaderDialog() {
        val currentWishList = _state.value.wishList ?: return
        _state.update {
            it.copy(
                isEditHeaderDialogVisible = true,
                editName = currentWishList.name,
                editDescription = currentWishList.description,
                editEventDate = currentWishList.eventDate,
                editVisibility = currentWishList.visibility,
                editAllowedFriendUids = currentWishList.allowedFriendUids,
                editNameError = null,
                editEventDateError = null
            )
        }
        if (friendRepository != null) {
            viewModelScope.launch {
                friendRepository.loadFriends()
                    .onSuccess { friends ->
                        _state.update { it.copy(availableFriends = friends) }
                    }
            }
        }
    }

    private fun dismissEditHeaderDialog() {
        _state.update {
            if (it.isSavingHeader) it else it.copy(isEditHeaderDialogVisible = false)
        }
    }

    private fun validateEventDate(eventDateStr: String): String? {
        val trimmed = eventDateStr.trim()
        if (trimmed.isBlank()) return null

        val dateRegex = Regex("^\\d{2}/\\d{2}/\\d{4}\$")
        if (!dateRegex.matches(trimmed)) {
            return "Introduce una fecha válida (DD/MM/AAAA)"
        }

        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            isLenient = false
        }

        val parsedDate: Date = try {
            sdf.parse(trimmed) ?: return "Fecha no válida"
        } catch (_: Exception) {
            return "Fecha no válida"
        }

        val eventCal = Calendar.getInstance().apply {
            time = parsedDate
        }
        val todayEnd = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }

        if (!eventCal.after(todayEnd)) {
            return "La fecha del evento debe ser posterior al día actual."
        }

        return null
    }

    private fun saveHeader() {
        val currentState = _state.value
        val name = currentState.editName.trim()
        val description = currentState.editDescription.trim()
        val eventDateStr = currentState.editEventDate.trim()
        val visibility = currentState.editVisibility
        val allowedFriendUids = currentState.editAllowedFriendUids

        var hasError = false
        var nameErr: String? = null
        var dateErr: String? = null

        if (name.isBlank()) {
            nameErr = "El nombre de la lista es obligatorio."
            hasError = true
        }

        val dateValidation = validateEventDate(eventDateStr)
        if (dateValidation != null) {
            dateErr = dateValidation
            hasError = true
        }

        if (hasError) {
            _state.update {
                it.copy(
                    editNameError = nameErr,
                    editEventDateError = dateErr
                )
            }
            return
        }

        _state.update { it.copy(isSavingHeader = true, editNameError = null, editEventDateError = null) }

        viewModelScope.launch {
            wishListRepository.updateWishList(currentListId, name, description, eventDateStr, visibility, allowedFriendUids)
                .onSuccess {
                    _state.update {
                        val updatedWishList = it.wishList?.copy(
                            name = name,
                            description = description,
                            eventDate = eventDateStr,
                            visibility = visibility,
                            allowedFriendUids = allowedFriendUids
                        )
                        it.copy(
                            wishList = updatedWishList,
                            isEditHeaderDialogVisible = false,
                            isSavingHeader = false,
                            successMessage = "Información de la lista actualizada."
                        )
                    }
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isSavingHeader = false,
                            error = ErrorMessageMapper.toSpanishMessage(
                                exception = exception,
                                defaultFallback = "No se pudo actualizar la lista."
                            )
                        )
                    }
                }
        }
    }

    private fun showAddGiftDialog() {
        _state.update {
            it.copy(
                isGiftDialogVisible = true,
                editingGift = null,
                giftName = "",
                giftPrice = "",
                giftPriority = GiftPriority.MEDIUM,
                giftDescription = "",
                giftProductUrl = "",
                giftImageUrl = "",
                selectedImageUri = null,
                giftNameError = null,
                giftPriceError = null,
                giftUrlError = null
            )
        }
    }

    private fun showEditGiftDialog(gift: Gift) {
        _state.update {
            it.copy(
                isGiftDialogVisible = true,
                editingGift = gift,
                giftName = gift.name,
                giftPrice = if (gift.price > 0) gift.price.toString() else "",
                giftPriority = gift.priority,
                giftDescription = gift.description,
                giftProductUrl = gift.productUrl,
                giftImageUrl = gift.imageUrl,
                selectedImageUri = null,
                giftNameError = null,
                giftPriceError = null,
                giftUrlError = null
            )
        }
    }

    private fun dismissGiftDialog() {
        _state.update {
            if (it.isSavingGift) it else it.copy(isGiftDialogVisible = false)
        }
    }

    private fun saveGift() {
        val currentState = _state.value
        val name = currentState.giftName.trim()
        val priceStr = currentState.giftPrice.trim()
        val description = currentState.giftDescription.trim()
        val productUrl = currentState.giftProductUrl.trim()
        val priority = currentState.giftPriority
        val selectedImageUri = currentState.selectedImageUri

        var hasError = false
        var nameErr: String? = null
        var priceErr: String? = null
        var urlErr: String? = null

        if (name.isBlank()) {
            nameErr = "El nombre del regalo es obligatorio."
            hasError = true
        }

        val price = if (priceStr.isNotBlank()) {
            val parsed = priceStr.replace(',', '.').toDoubleOrNull()
            if (parsed == null || parsed < 0.0) {
                priceErr = "Introduce un precio numérico válido (no negativo)."
                hasError = true
                0.0
            } else {
                parsed
            }
        } else {
            0.0
        }

        if (productUrl.isNotBlank() && !URLUtil.isValidUrl(productUrl)) {
            urlErr = "El enlace debe ser una URL válida (ej. https://...)."
            hasError = true
        }

        if (hasError) {
            _state.update {
                it.copy(
                    giftNameError = nameErr,
                    giftPriceError = priceErr,
                    giftUrlError = urlErr
                )
            }
            return
        }

        _state.update { it.copy(isSavingGift = true) }

        val editingGift = currentState.editingGift
        viewModelScope.launch {
            // Subir la imagen a Cloudinary si se seleccionó una imagen nueva
            val finalImageUrl = if (selectedImageUri != null && imageRepository != null) {
                val uploadResult = imageRepository.uploadImage(selectedImageUri)
                if (uploadResult.isFailure) {
                    val uploadEx = uploadResult.exceptionOrNull()
                    _state.update {
                        it.copy(
                            isSavingGift = false,
                            error = if (uploadEx != null) {
                                ErrorMessageMapper.toSpanishMessage(
                                    exception = uploadEx,
                                    defaultFallback = "No se pudo subir la imagen."
                                )
                            } else {
                                "No se pudo subir la imagen."
                            }
                        )
                    }
                    return@launch
                }
                uploadResult.getOrDefault(currentState.giftImageUrl)
            } else {
                currentState.giftImageUrl
            }

            if (editingGift == null) {
                val newGift = Gift(
                    name = name,
                    price = price,
                    priority = priority,
                    description = description,
                    productUrl = productUrl,
                    imageUrl = finalImageUrl
                )
                wishListRepository.createGift(currentListId, newGift)
                    .onSuccess { created ->
                        _state.update {
                            it.copy(
                                gifts = listOf(created) + it.gifts,
                                isGiftDialogVisible = false,
                                isSavingGift = false,
                                successMessage = "Regalo añadido a la lista."
                            )
                        }
                    }
                    .onFailure { exception ->
                        _state.update {
                            it.copy(
                                isSavingGift = false,
                                error = ErrorMessageMapper.toSpanishMessage(
                                    exception = exception,
                                    defaultFallback = "No se pudo añadir el regalo."
                                )
                            )
                        }
                    }
            } else {
                val updatedGift = editingGift.copy(
                    name = name,
                    price = price,
                    priority = priority,
                    description = description,
                    productUrl = productUrl,
                    imageUrl = finalImageUrl
                )
                wishListRepository.updateGift(currentListId, updatedGift)
                    .onSuccess {
                        _state.update {
                            val updatedList = it.gifts.map { current ->
                                if (current.id == updatedGift.id) updatedGift else current
                            }
                            it.copy(
                                gifts = updatedList,
                                isGiftDialogVisible = false,
                                isSavingGift = false,
                                successMessage = "Regalo actualizado."
                            )
                        }
                    }
                    .onFailure { exception ->
                        _state.update {
                            it.copy(
                                isSavingGift = false,
                                error = ErrorMessageMapper.toSpanishMessage(
                                    exception = exception,
                                    defaultFallback = "No se pudo actualizar el regalo."
                                )
                            )
                        }
                    }
            }
        }
    }

    private fun deleteGift() {
        val gift = _state.value.giftToDelete ?: return
        _state.update { it.copy(isDeletingGift = true) }

        viewModelScope.launch {
            wishListRepository.deleteGift(currentListId, gift.id)
                .onSuccess {
                    _state.update {
                        val filteredGifts = it.gifts.filterNot { current -> current.id == gift.id }
                        it.copy(
                            gifts = filteredGifts,
                            giftToDelete = null,
                            isDeletingGift = false,
                            successMessage = "Regalo eliminado."
                        )
                    }
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isDeletingGift = false,
                            error = ErrorMessageMapper.toSpanishMessage(
                                exception = exception,
                                defaultFallback = "No se pudo eliminar el regalo."
                            )
                        )
                    }
                }
        }
    }
}
