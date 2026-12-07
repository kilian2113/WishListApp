package es.ulpgc.wishlistapp.domain.repository

class BackendPermissionDeniedException(
    cause: Throwable? = null,
    message: String = "No se pudo completar la operación. Inténtalo de nuevo más tarde."
) : Exception(message, cause)
