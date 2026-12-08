package es.ulpgc.wishlistapp.domain.error

class FriendCodeNotFoundException :
    AppException("No se encontró ningún amigo con ese código.")

class FriendAlreadyAddedException :
    AppException("Este amigo ya está en tu lista.")

class CannotAddYourselfException :
    AppException("No puedes añadirte a ti mismo como amigo.")

class FriendProfileNotFoundException :
    AppException("No se pudo encontrar el perfil de uno de tus amigos.")

class FriendRelationshipNotFoundException :
    AppException("Este usuario ya no está en tu lista de amigos.")
