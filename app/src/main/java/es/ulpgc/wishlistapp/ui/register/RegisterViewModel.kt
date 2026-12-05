package es.ulpgc.wishlistapp.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.ulpgc.wishlistapp.domain.model.ErrorMessageMapper
import es.ulpgc.wishlistapp.domain.model.UsernamePolicy
import es.ulpgc.wishlistapp.domain.repository.AuthRepository
import es.ulpgc.wishlistapp.domain.repository.UsernameAlreadyTakenException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class RegisterViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterState())
    val state: StateFlow<RegisterState> = _state.asStateFlow()

    private val emailPattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$")

    fun onNameChanged(name: String) {
        _state.update { it.copy(name = name.take(50), nameError = null) }
    }

    fun onUsernameChanged(username: String) {
        _state.update { it.copy(username = username.take(20), usernameError = null) }
    }

    fun onEmailChanged(email: String) {
        _state.update { it.copy(email = email.take(80), emailError = null) }
    }

    fun onBirthDateChanged(birthDate: String) {
        _state.update { it.copy(birthDate = birthDate.take(10), birthDateError = null) }
    }

    fun onPasswordChanged(password: String) {
        _state.update { it.copy(password = password.take(50), passwordError = null) }
    }

    fun onConfirmPasswordChanged(confirmPassword: String) {
        _state.update { it.copy(confirmPassword = confirmPassword.take(50), confirmPasswordError = null) }
    }

    fun onTermsAcceptedChanged(accepted: Boolean) {
        _state.update { it.copy(termsAccepted = accepted, termsError = null) }
    }

    fun togglePasswordVisibility() {
        _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun toggleConfirmPasswordVisibility() {
        _state.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }
    }

    private fun validateBirthDate(birthDateStr: String): String? {
        val trimmed = birthDateStr.trim()
        if (trimmed.isBlank()) {
            return "La fecha de nacimiento es obligatoria"
        }

        val dateRegex = Regex("^\\d{2}/\\d{2}/\\d{4}\$")
        if (!dateRegex.matches(trimmed)) {
            return "Introduce una fecha válida (DD/MM/AAAA)"
        }

        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            isLenient = false
        }

        val birthDate: Date = try {
            sdf.parse(trimmed) ?: return "Fecha de nacimiento no válida"
        } catch (_: Exception) {
            return "Fecha de nacimiento no válida"
        }

        val birthCalendar = Calendar.getInstance().apply {
            time = birthDate
        }
        val today = Calendar.getInstance()

        if (birthCalendar.after(today)) {
            return "La fecha de nacimiento no puede ser futura"
        }

        var age = today.get(Calendar.YEAR) - birthCalendar.get(Calendar.YEAR)
        val birthdayHasPassed = today.get(Calendar.MONTH) > birthCalendar.get(Calendar.MONTH) ||
            (today.get(Calendar.MONTH) == birthCalendar.get(Calendar.MONTH) &&
                today.get(Calendar.DAY_OF_MONTH) >= birthCalendar.get(Calendar.DAY_OF_MONTH))
        if (!birthdayHasPassed) {
            age--
        }

        if (age < MINIMUM_REGISTRATION_AGE) {
            return "Debes tener al menos $MINIMUM_REGISTRATION_AGE años para registrarte"
        }

        return null
    }

    fun register() {
        val currentState = _state.value
        var hasError = false

        var nameErr: String? = null
        var usernameErr: String? = null
        var emailErr: String? = null
        var birthDateErr: String? = null
        var passErr: String? = null
        var confirmErr: String? = null
        var termsErr: String? = null

        if (currentState.name.isBlank()) {
            nameErr = "El nombre es obligatorio"
            hasError = true
        }

        val username = UsernamePolicy.normalize(currentState.username)
        when {
            username.isBlank() -> {
                usernameErr = "El nombre de usuario es obligatorio"
                hasError = true
            }
            !UsernamePolicy.isValid(username) -> {
                usernameErr = "Usa entre 3 y 20 letras, números o guiones bajos."
                hasError = true
            }
        }

        if (currentState.email.isBlank()) {
            emailErr = "El correo electrónico es obligatorio"
            hasError = true
        } else if (!emailPattern.matches(currentState.email.trim())) {
            emailErr = "El correo electrónico no tiene un formato válido"
            hasError = true
        }

        val bDateError = validateBirthDate(currentState.birthDate)
        if (bDateError != null) {
            birthDateErr = bDateError
            hasError = true
        }

        if (currentState.password.isBlank()) {
            passErr = "La contraseña es obligatoria"
            hasError = true
        } else if (currentState.password.length < 6) {
            passErr = "La contraseña debe tener al menos 6 caracteres"
            hasError = true
        }

        if (currentState.confirmPassword.isBlank()) {
            confirmErr = "Debes confirmar la contraseña"
            hasError = true
        } else if (currentState.password != currentState.confirmPassword) {
            confirmErr = "Las contraseñas no coinciden"
            hasError = true
        }

        if (!currentState.termsAccepted) {
            termsErr = "Debes aceptar los Términos y Condiciones"
            hasError = true
        }

        if (hasError) {
            _state.update {
                it.copy(
                    nameError = nameErr,
                    usernameError = usernameErr,
                    emailError = emailErr,
                    birthDateError = birthDateErr,
                    passwordError = passErr,
                    confirmPasswordError = confirmErr,
                    termsError = termsErr,
                    error = null
                )
            }
            return
        }

        _state.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val result = authRepository.signUpWithEmail(
                name = currentState.name.trim(),
                username = username,
                email = currentState.email.trim(),
                birthDate = currentState.birthDate.trim(),
                password = currentState.password
            )

            result.onSuccess { user ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        isRegistered = true,
                        registeredUserName = user.name
                    )
                }
            }.onFailure { exception ->
                _state.update {
                    if (exception is UsernameAlreadyTakenException) {
                        it.copy(
                            isLoading = false,
                            usernameError = "El nombre de usuario ya está registrado por otra persona.",
                            error = null
                        )
                    } else {
                        it.copy(
                            isLoading = false,
                            error = ErrorMessageMapper.toSpanishMessage(
                                exception = exception,
                                defaultFallback = "Error al procesar el registro."
                            )
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val MINIMUM_REGISTRATION_AGE = 14
    }
}
