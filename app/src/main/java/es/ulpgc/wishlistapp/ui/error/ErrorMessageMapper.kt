package es.ulpgc.wishlistapp.ui.error

import es.ulpgc.wishlistapp.domain.error.AppException

object ErrorMessageMapper {
    fun toSpanishMessage(
        exception: Throwable,
        defaultFallback: String = "Ha ocurrido un error. Inténtalo de nuevo."
    ): String {
        return (exception as? AppException)?.userMessage ?: defaultFallback
    }
}
