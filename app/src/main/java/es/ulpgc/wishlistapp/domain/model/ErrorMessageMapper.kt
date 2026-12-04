package es.ulpgc.wishlistapp.domain.model

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException

object ErrorMessageMapper {
    fun toSpanishMessage(
        exception: Throwable,
        defaultFallback: String = "Ha ocurrido un error. Inténtalo de nuevo."
    ): String {
        if (exception is FirebaseNetworkException) {
            return "Sin conexión a Internet. Comprueba tu red e inténtalo de nuevo."
        }

        val msg = exception.message.orEmpty()
        val lowerMsg = msg.lowercase()

        return when {
            // Errores de red o conexión
            lowerMsg.contains("network") ||
            lowerMsg.contains("connection") ||
            lowerMsg.contains("offline") ||
            lowerMsg.contains("unable to resolve host") ||
            lowerMsg.contains("timeout") ->
                "Sin conexión a Internet. Comprueba tu red e inténtalo de nuevo."

            // Errores de Credenciales e Inicio de Sesión
            exception is FirebaseAuthInvalidCredentialsException ||
            lowerMsg.contains("invalid_login_credentials") ||
            lowerMsg.contains("invalid_password") ||
            lowerMsg.contains("invalid-credential") ||
            lowerMsg.contains("the password is invalid") ||
            lowerMsg.contains("wrong password") ->
                "Correo o contraseña incorrectos. Revisa tus credenciales."

            // Usuario no encontrado
            exception is FirebaseAuthInvalidUserException ||
            lowerMsg.contains("user_not_found") ||
            lowerMsg.contains("there is no user record") ||
            lowerMsg.contains("user-not-found") ->
                "No existe ninguna cuenta registrada con este correo electrónico."

            // Correo ya registrado
            exception is FirebaseAuthUserCollisionException ||
            lowerMsg.contains("email_exists") ||
            lowerMsg.contains("email-already-in-use") ||
            lowerMsg.contains("already in use") ->
                "Ya existe una cuenta registrada con este correo electrónico."

            // Demasiados intentos fallidos
            lowerMsg.contains("too_many_requests") ||
            lowerMsg.contains("too many unsuccessful login attempts") ||
            lowerMsg.contains("blocked all requests") ->
                "Demasiados intentos fallidos. Por seguridad, inténtalo más tarde."

            // Cuenta deshabilitada
            lowerMsg.contains("user_disabled") ||
            lowerMsg.contains("user-disabled") ->
                "Esta cuenta ha sido deshabilitada."

            // Permisos denegados / Firestore
            lowerMsg.contains("permission_denied") ||
            lowerMsg.contains("permission-denied") ->
                "No tienes permisos para realizar esta acción."

            // Código de amigo no encontrado
            lowerMsg.contains("código de amigo no encontrado") ||
            lowerMsg.contains("friend code not found") ->
                "No se encontró ningún usuario con ese código de amigo."

            // Ya agregados como amigos
            lowerMsg.contains("ya es tu amigo") ||
            lowerMsg.contains("already friends") ->
                "Este usuario ya está en tu lista de amigos."

            // No agregarte a ti mismo
            lowerMsg.contains("no puedes añadirte a ti mismo") ||
            lowerMsg.contains("cannot add yourself") ->
                "No puedes añadirte a ti mismo como amigo."

            // Nombre de usuario en uso
            lowerMsg.contains("el nombre de usuario ya está en uso") ||
            lowerMsg.contains("username taken") ->
                "El nombre de usuario ya está registrado por otra persona."

            // Excepciones conocidas con texto explícito en español
            exception.localizedMessage?.contains(Regex("[áéíóúñÁÉÍÓÚÑ]")) == true ->
                exception.localizedMessage!!

            else -> defaultFallback
        }
    }
}
