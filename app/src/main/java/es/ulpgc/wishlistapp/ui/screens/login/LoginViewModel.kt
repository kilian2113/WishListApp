package es.ulpgc.wishlistapp.ui.screens.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.repository.AuthRepository
import es.ulpgc.wishlistapp.ui.error.ErrorMessageMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    private val emailPattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$")

    fun onEmailChanged(email: String) {
        _state.update { it.copy(email = email.take(80), emailError = null) }
    }

    fun onPasswordChanged(password: String) {
        _state.update { it.copy(password = password.take(50), passwordError = null) }
    }

    fun togglePasswordVisibility() {
        _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun login() {
        val currentState = _state.value
        var hasError = false

        var emailErr: String? = null
        var passErr: String? = null

        if (currentState.email.isBlank()) {
            emailErr = "El correo electrónico es obligatorio"
            hasError = true
        } else if (!emailPattern.matches(currentState.email.trim())) {
            emailErr = "El correo electrónico no tiene un formato válido"
            hasError = true
        }

        if (currentState.password.isBlank()) {
            passErr = "La contraseña es obligatoria"
            hasError = true
        }

        if (hasError) {
            _state.update {
                it.copy(
                    emailError = emailErr,
                    passwordError = passErr,
                    error = null
                )
            }
            return
        }

        _state.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = authRepository.signInWithEmail(
                email = currentState.email.trim(),
                password = currentState.password
            )

            result.onSuccess { user ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = true,
                        loggedInUserName = if (user.name.isNotBlank()) user.name else user.email
                    )
                }
            }.onFailure { exception ->
                val errorMessage = ErrorMessageMapper.toSpanishMessage(
                    exception = exception,
                    defaultFallback = "Error al iniciar sesión. Revisa tus credenciales."
                )
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = errorMessage
                    )
                }
            }
        }
    }
}
