package es.ulpgc.wishlistapp.ui.screens.register

import es.ulpgc.wishlistapp.domain.error.UsernameAlreadyTakenException
import es.ulpgc.wishlistapp.domain.model.User
import es.ulpgc.wishlistapp.domain.repository.AuthRepository
import es.ulpgc.wishlistapp.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Pruebas unitarias para [RegisterViewModel].
 *
 * Utilizando MockK evalúa:
 * - Cambio en los campos del formulario con restricciones de longitud.
 * - Alternancia de visibilidad de contraseñas.
 * - Validación del nombre, nombre de usuario y correo electrónico.
 * - Validación de la fecha de nacimiento (formato, fecha futura, edad mínima).
 * - Validación de contraseña (longitud mínima y coincidencia con la confirmación).
 * - Aceptación de términos y condiciones.
 * - Flujo de registro exitoso y fallido, incluyendo el manejo de usuario ya registrado.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val validUser = User(
        uid = "user-2",
        name = "Maria",
        username = "maria_89",
        email = "maria@example.com",
        birthDate = "15/06/1995"
    )

    private val authRepository: AuthRepository = mockk()

    private fun getValidBirthDate(): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.YEAR, -20) // 20 años de edad
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return sdf.format(calendar.time)
    }

    private fun getFutureBirthDate(): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.YEAR, 1) // 1 año en el futuro
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return sdf.format(calendar.time)
    }

    private fun getUnderageBirthDate(): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.YEAR, -10) // 10 años (menor que el mínimo de 14)
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return sdf.format(calendar.time)
    }

    @Test
    fun initialStateIsCorrect() {
        val viewModel = RegisterViewModel(authRepository)
        val state = viewModel.state.value

        assertEquals("", state.name)
        assertEquals("", state.username)
        assertEquals("", state.email)
        assertEquals("", state.birthDate)
        assertEquals("", state.password)
        assertEquals("", state.confirmPassword)
        assertFalse(state.termsAccepted)
        assertFalse(state.isPasswordVisible)
        assertFalse(state.isConfirmPasswordVisible)
        assertFalse(state.isLoading)
        assertFalse(state.isRegistered)
    }

    @Test
    fun fieldChangesUpdateStateAndClearErrors() {
        val viewModel = RegisterViewModel(authRepository)
        viewModel.register() // Fails everything and sets errors

        viewModel.onNameChanged("Maria")
        assertEquals("Maria", viewModel.state.value.name)
        assertNull(viewModel.state.value.nameError)

        viewModel.onUsernameChanged("maria_89")
        assertEquals("maria_89", viewModel.state.value.username)
        assertNull(viewModel.state.value.usernameError)

        viewModel.onEmailChanged("maria@example.com")
        assertEquals("maria@example.com", viewModel.state.value.email)
        assertNull(viewModel.state.value.emailError)

        viewModel.onBirthDateChanged("15/06/1995")
        assertEquals("15/06/1995", viewModel.state.value.birthDate)
        assertNull(viewModel.state.value.birthDateError)

        viewModel.onPasswordChanged("password123")
        assertEquals("password123", viewModel.state.value.password)
        assertNull(viewModel.state.value.passwordError)

        viewModel.onConfirmPasswordChanged("password123")
        assertEquals("password123", viewModel.state.value.confirmPassword)
        assertNull(viewModel.state.value.confirmPasswordError)

        viewModel.onTermsAcceptedChanged(true)
        assertTrue(viewModel.state.value.termsAccepted)
        assertNull(viewModel.state.value.termsError)
    }

    @Test
    fun fieldsLimitLengthCorrectly() {
        val viewModel = RegisterViewModel(authRepository)

        val longName = "n".repeat(51)
        viewModel.onNameChanged(longName)
        assertEquals(50, viewModel.state.value.name.length)

        val longUsername = "u".repeat(21)
        viewModel.onUsernameChanged(longUsername)
        assertEquals(20, viewModel.state.value.username.length)

        val longEmail = "e".repeat(81)
        viewModel.onEmailChanged(longEmail)
        assertEquals(80, viewModel.state.value.email.length)

        val longBirthDate = "1".repeat(11)
        viewModel.onBirthDateChanged(longBirthDate)
        assertEquals(10, viewModel.state.value.birthDate.length)
    }

    @Test
    fun toggleVisibilitiesChangeState() {
        val viewModel = RegisterViewModel(authRepository)

        viewModel.togglePasswordVisibility()
        assertTrue(viewModel.state.value.isPasswordVisible)

        viewModel.toggleConfirmPasswordVisibility()
        assertTrue(viewModel.state.value.isConfirmPasswordVisible)
    }

    @Test
    fun registerWithEmptyFieldsShowsErrorsAndDoesNotCallRepository() = runTest {
        val viewModel = RegisterViewModel(authRepository)

        viewModel.register()

        val state = viewModel.state.value
        assertEquals("El nombre es obligatorio", state.nameError)
        assertEquals("El nombre de usuario es obligatorio", state.usernameError)
        assertEquals("El correo electrónico es obligatorio", state.emailError)
        assertEquals("La fecha de nacimiento es obligatoria", state.birthDateError)
        assertEquals("La contraseña es obligatoria", state.passwordError)
        assertEquals("Debes confirmar la contraseña", state.confirmPasswordError)
        assertEquals("Debes aceptar los Términos y Condiciones", state.termsError)
        coVerify(exactly = 0) { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) }
    }

    @Test
    fun registerWithInvalidUsernameShowsError() = runTest {
        val viewModel = RegisterViewModel(authRepository)
        viewModel.onUsernameChanged("ab") // Too short
        viewModel.register()
        assertEquals("Usa entre 3 y 20 letras, números o guiones bajos.", viewModel.state.value.usernameError)
        coVerify(exactly = 0) { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) }
    }

    @Test
    fun registerWithInvalidEmailShowsError() = runTest {
        val viewModel = RegisterViewModel(authRepository)
        viewModel.onEmailChanged("invalid-email")
        viewModel.register()
        assertEquals("El correo electrónico no tiene un formato válido", viewModel.state.value.emailError)
        coVerify(exactly = 0) { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) }
    }

    @Test
    fun registerWithInvalidBirthDateFormatShowsError() = runTest {
        val viewModel = RegisterViewModel(authRepository)
        viewModel.onBirthDateChanged("99/99/9999") // Invalid format logically
        viewModel.register()
        assertTrue(viewModel.state.value.birthDateError != null)
        coVerify(exactly = 0) { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) }
    }

    @Test
    fun registerWithFutureBirthDateShowsError() = runTest {
        val viewModel = RegisterViewModel(authRepository)
        viewModel.onBirthDateChanged(getFutureBirthDate())
        viewModel.register()
        assertEquals("La fecha de nacimiento no puede ser futura", viewModel.state.value.birthDateError)
        coVerify(exactly = 0) { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) }
    }

    @Test
    fun registerWithUnderageBirthDateShowsError() = runTest {
        val viewModel = RegisterViewModel(authRepository)
        viewModel.onBirthDateChanged(getUnderageBirthDate())
        viewModel.register()
        assertTrue(viewModel.state.value.birthDateError?.contains("al menos 14 años") == true)
        coVerify(exactly = 0) { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) }
    }

    @Test
    fun registerWithShortPasswordShowsError() = runTest {
        val viewModel = RegisterViewModel(authRepository)
        viewModel.onPasswordChanged("12345")
        viewModel.register()
        assertEquals("La contraseña debe tener al menos 6 caracteres", viewModel.state.value.passwordError)
        coVerify(exactly = 0) { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) }
    }

    @Test
    fun registerWithMismatchedPasswordsShowsError() = runTest {
        val viewModel = RegisterViewModel(authRepository)
        viewModel.onPasswordChanged("password123")
        viewModel.onConfirmPasswordChanged("password456")
        viewModel.register()
        assertEquals("Las contraseñas no coinciden", viewModel.state.value.confirmPasswordError)
        coVerify(exactly = 0) { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) }
    }

    @Test
    fun registerSuccessfulUpdatesState() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) } returns Result.success(validUser)
        val viewModel = RegisterViewModel(authRepository)

        viewModel.onNameChanged("Maria")
        viewModel.onUsernameChanged("maria_89")
        viewModel.onEmailChanged("maria@example.com")
        val validDate = getValidBirthDate()
        viewModel.onBirthDateChanged(validDate)
        viewModel.onPasswordChanged("securePassword")
        viewModel.onConfirmPasswordChanged("securePassword")
        viewModel.onTermsAcceptedChanged(true)

        viewModel.register()
        assertTrue(viewModel.state.value.isLoading)

        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertTrue(state.isRegistered)
        assertEquals(validUser.name, state.registeredUserName)
        assertNull(state.error)

        coVerify(exactly = 1) { authRepository.signUpWithEmail(eq("Maria"), eq("maria_89"), eq("maria@example.com"), eq(validDate), eq("securePassword")) }
    }

    @Test
    fun registerFailsWithUsernameAlreadyTaken() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) } returns Result.failure(UsernameAlreadyTakenException())
        val viewModel = RegisterViewModel(authRepository)

        viewModel.onNameChanged("Maria")
        viewModel.onUsernameChanged("maria_89")
        viewModel.onEmailChanged("maria@example.com")
        viewModel.onBirthDateChanged(getValidBirthDate())
        viewModel.onPasswordChanged("securePassword")
        viewModel.onConfirmPasswordChanged("securePassword")
        viewModel.onTermsAcceptedChanged(true)

        viewModel.register()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertFalse(state.isRegistered)
        assertEquals("El nombre de usuario ya está registrado por otra persona.", state.usernameError)
        assertNull(state.error)
    }

    @Test
    fun registerFailsWithGenericException() = runTest(mainDispatcherRule.testDispatcher) {
        val exception = Exception("Network error")
        coEvery { authRepository.signUpWithEmail(any(), any(), any(), any(), any()) } returns Result.failure(exception)
        val viewModel = RegisterViewModel(authRepository)

        viewModel.onNameChanged("Maria")
        viewModel.onUsernameChanged("maria_89")
        viewModel.onEmailChanged("maria@example.com")
        viewModel.onBirthDateChanged(getValidBirthDate())
        viewModel.onPasswordChanged("securePassword")
        viewModel.onConfirmPasswordChanged("securePassword")
        viewModel.onTermsAcceptedChanged(true)

        viewModel.register()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertFalse(state.isRegistered)
        assertTrue(state.error?.contains("Error al procesar el registro") == true || state.error != null)
    }
}
