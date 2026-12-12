package es.ulpgc.wishlistapp.domain.error

class BackendPermissionDeniedException(
    cause: Throwable? = null,
    message: String = "No se pudo completar la operación. Inténtalo de nuevo más tarde."
) : AppException(message, cause)
