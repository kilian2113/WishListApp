package es.ulpgc.wishlistapp.ui.error

import es.ulpgc.wishlistapp.domain.error.AppException
import es.ulpgc.wishlistapp.domain.error.FriendCodeNotFoundException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.error.UsernameAlreadyTakenException
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorMessageMapperTest {

    @Test
    fun domainExceptionReturnsItsOwnMessage() {
        assertEquals(
            "Sin conexión a Internet. Comprueba tu red e inténtalo de nuevo.",
            ErrorMessageMapper.toSpanishMessage(NoInternetException(), "Fallback")
        )
        assertEquals(
            "No se encontró ningún amigo con ese código.",
            ErrorMessageMapper.toSpanishMessage(FriendCodeNotFoundException(), "Fallback")
        )
        assertEquals(
            "Este nombre de usuario ya está en uso. Elige otro.",
            ErrorMessageMapper.toSpanishMessage(UsernameAlreadyTakenException(), "Fallback")
        )
    }

    @Test
    fun domainExceptionIgnoresTheMessageOfItsOriginalCause() {
        val firebaseLikeCause = RuntimeException("Unable to resolve host firestore.googleapis.com")
        val exception = NoInternetException(cause = firebaseLikeCause)

        assertEquals(
            "Sin conexión a Internet. Comprueba tu red e inténtalo de nuevo.",
            ErrorMessageMapper.toSpanishMessage(exception, "Fallback")
        )
    }

    @Test
    fun anyAppExceptionSubclassIsRecognized() {
        val customException = object : AppException("Mensaje propio de la app.") {}

        assertEquals(
            "Mensaje propio de la app.",
            ErrorMessageMapper.toSpanishMessage(customException, "Fallback")
        )
    }

    @Test
    fun nonDomainExceptionReturnsFallbackAndDoesNotLeakItsMessage() {
        val exception = IllegalStateException("Internal error in English")

        assertEquals(
            "No se pudo guardar.",
            ErrorMessageMapper.toSpanishMessage(exception, "No se pudo guardar.")
        )
    }

    @Test
    fun withoutExplicitFallbackUsesDefaultMessage() {
        assertEquals(
            "Ha ocurrido un error. Inténtalo de nuevo.",
            ErrorMessageMapper.toSpanishMessage(IllegalStateException("boom"))
        )
    }
}