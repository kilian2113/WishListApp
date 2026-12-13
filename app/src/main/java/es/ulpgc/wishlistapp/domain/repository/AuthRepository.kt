package es.ulpgc.wishlistapp.domain.repository

import es.ulpgc.wishlistapp.domain.model.User

interface AuthRepository {
    val currentUserId: String?
    val currentUserDisplayName: String?

    fun signOut()

    suspend fun signUpWithEmail(
        name: String,
        username: String,
        email: String,
        birthDate: String,
        password: String
    ): Result<User>

    suspend fun signInWithEmail(
        email: String,
        password: String
    ): Result<User>
}
