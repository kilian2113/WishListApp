package es.ulpgc.wishlistapp.domain.error

class FriendCodeGenerationFailedException(
    cause: Throwable? = null
) : AppException("No se pudo generar un código de amigo único.", cause)

class InvalidProfileIdException(
    cause: Throwable? = null
) : AppException("El identificador del perfil no es válido.", cause)

class InvalidUsernameException(
    cause: Throwable? = null
) : AppException(
    "El nombre de usuario debe tener entre 3 y 20 caracteres: letras, números o guion bajo.",
    cause
)

class UserProfileNotFoundException(
    cause: Throwable? = null
) : AppException("No se encontró el perfil del usuario.", cause)

class InvalidFriendCodeFormatException(
    cause: Throwable? = null
) : AppException("El código de amigo no tiene un formato válido.", cause)

class InvalidFriendIdException(
    cause: Throwable? = null
) : AppException("El identificador del amigo no es válido.", cause)
