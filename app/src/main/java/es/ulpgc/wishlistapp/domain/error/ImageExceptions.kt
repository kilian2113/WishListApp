package es.ulpgc.wishlistapp.domain.error

class InvalidImageException(
    mimeType: String,
    cause: Throwable? = null
) : AppException("El archivo seleccionado no es una imagen válida ($mimeType).", cause)

class ImageTooLargeException(
    cause: Throwable? = null
) : AppException("La imagen supera el tamaño máximo permitido de 10 MB.", cause)

class ImageOpenException(
    cause: Throwable? = null
) : AppException("No se pudo abrir la imagen seleccionada.", cause)

class ImageUploadException(
    cause: Throwable? = null
) : AppException("No se pudo subir la imagen.", cause)
