package es.ulpgc.wishlistapp.domain.model

data class Friend(
    val uid: String,
    val name: String,
    val username: String,
    val avatarId: String,
    val birthDate: String = ""
)
