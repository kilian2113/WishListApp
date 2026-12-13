package es.ulpgc.wishlistapp.domain.error

class OwnListReservationNotAllowedException(
    cause: Throwable? = null
) : AppException("No puedes reservar regalos de tu propia lista.", cause)

class GiftAlreadyReservedByYouException(
    cause: Throwable? = null
) : AppException("Ya has reservado este regalo.", cause)

class GiftReservedByAnotherUserException(
    cause: Throwable? = null
) : AppException("Este regalo ya ha sido reservado por otro usuario.", cause)

class ReservationNotFoundException(
    cause: Throwable? = null
) : AppException("La reserva ya no existe.", cause)

class CannotCancelAnotherUsersReservationException(
    cause: Throwable? = null
) : AppException("Solo puedes cancelar tus propias reservas.", cause)
