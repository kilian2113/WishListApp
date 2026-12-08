package es.ulpgc.wishlistapp.ui.screens.profile.own

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.error.UsernameAlreadyTakenException
import es.ulpgc.wishlistapp.domain.model.EditableProfile
import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.domain.policy.UsernamePolicy
import es.ulpgc.wishlistapp.domain.repository.ProfileRepository
import es.ulpgc.wishlistapp.ui.error.ErrorMessageMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    init {
        loadProfile()
    }

    fun onEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.RetryLoading -> loadProfile()
            ProfileEvent.StartEditing -> startEditing()
            ProfileEvent.CancelEditing -> cancelEditing()
            ProfileEvent.SaveChanges -> saveChanges()
            ProfileEvent.RegenerateFriendCode -> regenerateFriendCode()
            is ProfileEvent.UsernameChanged -> updateDraft {
                it.copy(username = event.value.take(20))
            }
            is ProfileEvent.NameChanged -> updateDraft {
                it.copy(name = event.value.take(50))
            }
            is ProfileEvent.DescriptionChanged -> updateDraft {
                it.copy(description = event.value.take(200))
            }
            is ProfileEvent.AvatarChanged -> updateDraft {
                it.copy(avatarId = event.value)
            }
            is ProfileEvent.HobbyToggled -> updateDraft {
                it.copy(hobbies = it.hobbies.toggle(event.value))
            }
            is ProfileEvent.ShirtSizeChanged -> updateDraft {
                it.copy(shirtSize = event.value)
            }
            is ProfileEvent.PantsSizeChanged -> updateDraft {
                it.copy(pantsSize = event.value)
            }
            is ProfileEvent.ShoeSizeChanged -> updateDraft {
                it.copy(shoeSize = event.value)
            }
        }
    }

    private fun loadProfile() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            profileRepository.loadOwnProfile()
                .onSuccess { profile ->
                    _state.update {
                        it.copy(
                            profile = profile,
                            draft = null,
                            isLoading = false,
                            isEditing = false,
                            error = null
                        )
                    }
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = ErrorMessageMapper.toSpanishMessage(
                                exception,
                                "No se pudo cargar el perfil."
                            )
                        )
                    }
                }
        }
    }

    private fun startEditing() {
        val profile = _state.value.profile ?: return
        _state.update {
            it.copy(
                draft = profile.toEditableProfile(),
                isEditing = true,
                nameError = null,
                usernameError = null,
                error = null
            )
        }
    }

    private fun cancelEditing() {
        _state.update {
            it.copy(
                draft = null,
                isEditing = false,
                nameError = null,
                usernameError = null,
                error = null
            )
        }
    }

    private fun saveChanges() {
        val currentState = _state.value
        val draft = currentState.draft ?: return
        val nameError = if (draft.name.isBlank()) "El nombre es obligatorio." else null
        val username = UsernamePolicy.normalize(draft.username)
        val usernameError = when {
            username.isBlank() -> "El nombre de usuario es obligatorio."
            !UsernamePolicy.isValid(username) ->
                "Usa entre 3 y 20 letras, números o guiones bajos."
            else -> null
        }

        if (nameError != null || usernameError != null) {
            _state.update {
                it.copy(nameError = nameError, usernameError = usernameError)
            }
            return
        }

        val updatedDraft = draft.copy(
            name = draft.name.trim(),
            username = draft.username.trim(),
            description = draft.description.trim()
        )
        _state.update { it.copy(isSaving = true, error = null) }

        viewModelScope.launch {
            profileRepository.updateOwnProfile(updatedDraft)
                .onSuccess {
                    _state.update { state ->
                        state.copy(
                            profile = state.profile?.withDetails(updatedDraft),
                            draft = null,
                            isEditing = false,
                            isSaving = false,
                            nameError = null,
                            usernameError = null,
                            error = null
                        )
                    }
                }
                .onFailure { exception ->
                    val errorMessage = ErrorMessageMapper.toSpanishMessage(
                        exception,
                        "No se pudo guardar el perfil."
                    )
                    _state.update {
                        it.copy(
                            isSaving = false,
                            usernameError = if (exception is UsernameAlreadyTakenException) {
                                errorMessage
                            } else {
                                it.usernameError
                            },
                            error = if (exception is UsernameAlreadyTakenException) {
                                null
                            } else {
                                errorMessage
                            }
                        )
                    }
                }
        }
    }

    private fun regenerateFriendCode() {
        val currentState = _state.value
        if (currentState.isEditing || currentState.isRegeneratingFriendCode) return

        _state.update { it.copy(isRegeneratingFriendCode = true, error = null) }
        viewModelScope.launch {
            profileRepository.regenerateFriendCode()
                .onSuccess { friendCode ->
                    _state.update {
                        it.copy(
                            profile = it.profile?.copy(friendCode = friendCode),
                            isRegeneratingFriendCode = false,
                            error = null
                        )
                    }
                }
                .onFailure { exception ->
                    _state.update {
                        it.copy(
                            isRegeneratingFriendCode = false,
                            error = ErrorMessageMapper.toSpanishMessage(
                                exception,
                                "No se pudo regenerar el código de amigo."
                            )
                        )
                    }
                }
        }
    }

    private fun updateDraft(transform: (EditableProfile) -> EditableProfile) {
        _state.update { currentState ->
            val draft = currentState.draft
            if (!currentState.isEditing || draft == null) {
                currentState
            } else {
                currentState.copy(
                    draft = transform(draft),
                    nameError = null,
                    usernameError = null,
                    error = null
                )
            }
        }
    }

    private fun List<String>.toggle(value: String): List<String> =
        if (value in this) filterNot { it == value } else this + value

    private fun UserProfile.toEditableProfile() = EditableProfile(
        username = username,
        name = name,
        description = description,
        hobbies = hobbies,
        avatarId = avatarId,
        shirtSize = shirtSize,
        pantsSize = pantsSize,
        shoeSize = shoeSize
    )

    private fun UserProfile.withDetails(details: EditableProfile) = copy(
        username = details.username,
        name = details.name,
        description = details.description,
        hobbies = details.hobbies,
        avatarId = details.avatarId,
        shirtSize = details.shirtSize,
        pantsSize = details.pantsSize,
        shoeSize = details.shoeSize
    )
}
