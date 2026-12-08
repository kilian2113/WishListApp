package es.ulpgc.wishlistapp.domain.error

class UsernameAlreadyTakenException :
    AppException("Este nombre de usuario ya está en uso. Elige otro.")
