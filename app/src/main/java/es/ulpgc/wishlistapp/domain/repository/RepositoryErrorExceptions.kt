package es.ulpgc.wishlistapp.domain.repository

class NoInternetException(
    message: String = "Sin conexión a Internet. Comprueba tu red e inténtalo de nuevo.",
    cause: Throwable? = null
) : Exception(message, cause)

class InvalidCredentialsException(
    message: String = "Correo o contraseña incorrectos. Revisa tus credenciales.",
    cause: Throwable? = null
) : Exception(message, cause)

class UserNotFoundException(
    message: String = "No existe ninguna cuenta registrada con este correo electrónico.",
    cause: Throwable? = null
) : Exception(message, cause)

class EmailAlreadyRegisteredException(
    message: String = "Ya existe una cuenta registrada con este correo electrónico.",
    cause: Throwable? = null
) : Exception(message, cause)

class TooManyLoginAttemptsException(
    message: String = "Demasiados intentos fallidos. Por seguridad, inténtalo más tarde.",
    cause: Throwable? = null
) : Exception(message, cause)

class AccountDisabledException(
    message: String = "Esta cuenta ha sido deshabilitada.",
    cause: Throwable? = null
) : Exception(message, cause)

class UserNotAuthenticatedException(
    message: String = "Usuario no autenticado",
    cause: Throwable? = null
) : Exception(message, cause)
