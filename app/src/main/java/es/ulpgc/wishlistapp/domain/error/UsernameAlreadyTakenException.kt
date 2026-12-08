package es.ulpgc.wishlistapp.domain.error

class UsernameAlreadyTakenException :
    Exception("Este nombre de usuario ya está en uso. Elige otro.")
