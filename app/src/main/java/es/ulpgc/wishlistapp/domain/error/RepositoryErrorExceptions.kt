package es.ulpgc.wishlistapp.domain.error

abstract class AppException(
    val userMessage: String,
    cause: Throwable? = null
) : Exception(userMessage, cause)

class NoInternetException(
    message: String = "Sin conexión a Internet. Comprueba tu red e inténtalo de nuevo.",
    cause: Throwable? = null
) : AppException(message, cause)

class InvalidCredentialsException(
    message: String = "Correo o contraseña incorrectos. Revisa tus credenciales.",
    cause: Throwable? = null
) : AppException(message, cause)

class UserNotFoundException(
    message: String = "No existe ninguna cuenta registrada con este correo electrónico.",
    cause: Throwable? = null
) : AppException(message, cause)

class EmailAlreadyRegisteredException(
    message: String = "Ya existe una cuenta registrada con este correo electrónico.",
    cause: Throwable? = null
) : AppException(message, cause)

class TooManyLoginAttemptsException(
    message: String = "Demasiados intentos fallidos. Por seguridad, inténtalo más tarde.",
    cause: Throwable? = null
) : AppException(message, cause)

class UserNotAuthenticatedException(
    message: String = "Usuario no autenticado",
    cause: Throwable? = null
) : AppException(message, cause)

class WishListNotFoundException(
    cause: Throwable? = null
) : AppException("La lista especificada no existe.", cause)
