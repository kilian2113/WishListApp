package es.ulpgc.wishlistapp.domain.repository

import android.net.Uri

interface ImageRepository {
    suspend fun uploadImage(imageUri: Uri): Result<String>
}
