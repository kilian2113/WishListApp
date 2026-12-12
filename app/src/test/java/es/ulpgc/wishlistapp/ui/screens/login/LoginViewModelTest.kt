package es.ulpgc.wishlistapp.ui.screens.login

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

/**
 * Pruebas unitarias para [LoginViewModel].
 *
 * Utilizando MockK evalúa:
 * - Actualización del estado inicial.
 * - Restricciones de longitud y limpieza de errores en los campos.
 * - Alternancia de visibilidad de la contraseña.
 * - Validación de email (vacío o formato incorrecto).
 * - Validación de contraseña (vacía).
 * - Flujo de inicio de sesión exitoso.
 * - Manejo de errores durante el inicio de sesión.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val user = User(
        uid = "user-1",
        name = "Carlos",
        username = "carlos_123",
        email = "carlos@example.com",
        birthDate = "01/01/1990"
    )

    private val authRepository: AuthRepository = mockk()

    @Test
    fun initialStateIsCorrect() {
        val viewModel = LoginViewModel(authRepository)
        val state = viewModel.state.value

        assertEquals("", state.email)
        assertEquals("", state.password)
        assertFalse(state.isPasswordVisible)
        assertNull(state.emailError)
        assertNull(state.passwordError)
        assertNull(state.error)
        assertFalse(state.isLoading)
        assertFalse(state.isLoggedIn)
    }

    @Test
    fun onEmailChangedUpdatesEmailAndClearsError() {
        val viewModel = LoginViewModel(authRepository)
        viewModel.login()
        assertTrue(viewModel.state.value.emailError != null)

        viewModel.onEmailChanged("test@test.com")

        val state = viewModel.state.value
        assertEquals("test@test.com", state.email)
        assertNull(state.emailError)
    }

    @Test
    fun onEmailChangedLimitsTo80Characters() {
        val viewModel = LoginViewModel(authRepository)
        val longEmail = "a".repeat(81)

        viewModel.onEmailChanged(longEmail)

        assertEquals(80, viewModel.state.value.email.length)
        assertEquals(longEmail.take(80), viewModel.state.value.email)
    }

    @Test
    fun onPasswordChangedUpdatesPasswordAndClearsError() {
        val viewModel = LoginViewModel(authRepository)
        viewModel.login()
        assertTrue(viewModel.state.value.passwordError != null)

        viewModel.onPasswordChanged("securePassword123")

        val state = viewModel.state.value
        assertEquals("securePassword123", state.password)
        assertNull(state.passwordError)
    }

    @Test
    fun onPasswordChangedLimitsTo50Characters() {
        val viewModel = LoginViewModel(authRepository)
        val longPassword = "p".repeat(51)

        viewModel.onPasswordChanged(longPassword)

        assertEquals(50, viewModel.state.value.password.length)
        assertEquals(longPassword.take(50), viewModel.state.value.password)
    }

    @Test
    fun togglePasswordVisibilityChangesState() {
        val viewModel = LoginViewModel(authRepository)
        assertFalse(viewModel.state.value.isPasswordVisible)

        viewModel.togglePasswordVisibility()
        assertTrue(viewModel.state.value.isPasswordVisible)

        viewModel.togglePasswordVisibility()
        assertFalse(viewModel.state.value.isPasswordVisible)
    }

    @Test
    fun loginWithEmptyEmailShowsErrorAndDoesNotCallRepository() = runTest {
        val viewModel = LoginViewModel(authRepository)

        viewModel.onEmailChanged("")
        viewModel.onPasswordChanged("password")

        viewModel.login()

        assertEquals("El correo electrónico es obligatorio", viewModel.state.value.emailError)
        coVerify(exactly = 0) { authRepository.signInWithEmail(any(), any()) }
    }

    @Test
    fun loginWithInvalidEmailShowsErrorAndDoesNotCallRepository() = runTest {
        val viewModel = LoginViewModel(authRepository)

        viewModel.onEmailChanged("invalid-email")
        viewModel.onPasswordChanged("password")

        viewModel.login()

        assertEquals("El correo electrónico no tiene un formato válido", viewModel.state.value.emailError)
        coVerify(exactly = 0) { authRepository.signInWithEmail(any(), any()) }
    }

    @Test
    fun loginWithEmptyPasswordShowsErrorAndDoesNotCallRepository() = runTest {
        val viewModel = LoginViewModel(authRepository)

        viewModel.onEmailChanged("test@example.com")
        viewModel.onPasswordChanged("")

        viewModel.login()

        assertEquals("La contraseña es obligatoria", viewModel.state.value.passwordError)
        coVerify(exactly = 0) { authRepository.signInWithEmail(any(), any()) }
    }

    @Test
    fun loginSuccessfulUpdatesState() = runTest(mainDispatcherRule.testDispatcher) {
        coEvery { authRepository.signInWithEmail(any(), any()) } returns Result.success(user)
        val viewModel = LoginViewModel(authRepository)

        viewModel.onEmailChanged("carlos@example.com")
        viewModel.onPasswordChanged("password123")

        viewModel.login()
        assertTrue(viewModel.state.value.isLoading)

        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertTrue(state.isLoggedIn)
        assertEquals(user.name, state.loggedInUserName)
        assertNull(state.error)

        coVerify(exactly = 1) { authRepository.signInWithEmail(eq("carlos@example.com"), eq("password123")) }
    }

    @Test
    fun loginSuccessfulWithEmptyNameUsesEmailAsFallback() = runTest(mainDispatcherRule.testDispatcher) {
        val userWithoutName = user.copy(name = "")
        coEvery { authRepository.signInWithEmail(any(), any()) } returns Result.success(userWithoutName)

        val viewModel = LoginViewModel(authRepository)

        viewModel.onEmailChanged("carlos@example.com")
        viewModel.onPasswordChanged("password123")

        viewModel.login()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.isLoggedIn)
        assertEquals(userWithoutName.email, state.loggedInUserName)
    }

    @Test
    fun loginFailureShowsErrorMessage() = runTest(mainDispatcherRule.testDispatcher) {
        val exception = Exception("Invalid credentials")
        coEvery { authRepository.signInWithEmail(any(), any()) } returns Result.failure(exception)

        val viewModel = LoginViewModel(authRepository)

        viewModel.onEmailChanged("carlos@example.com")
        viewModel.onPasswordChanged("wrongpassword")

        viewModel.login()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertFalse(state.isLoggedIn)
        assertTrue(state.error?.contains("Error al iniciar sesión") == true || state.error != null)
        coVerify(exactly = 1) { authRepository.signInWithEmail(eq("carlos@example.com"), eq("wrongpassword")) }
    }
}
