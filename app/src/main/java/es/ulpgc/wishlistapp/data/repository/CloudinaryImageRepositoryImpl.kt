package es.ulpgc.wishlistapp.data.repository

import android.content.Context
import android.net.Uri
import es.ulpgc.wishlistapp.BuildConfig
import es.ulpgc.wishlistapp.domain.error.ImageOpenException
import es.ulpgc.wishlistapp.domain.error.ImageTooLargeException
import es.ulpgc.wishlistapp.domain.error.ImageUploadException
import es.ulpgc.wishlistapp.domain.error.InvalidImageException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.repository.ImageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

class CloudinaryImageRepository(
    private val context: Context,
    private val okHttpClient: OkHttpClient = OkHttpClient(),
    private val cloudName: String = BuildConfig.CLOUDINARY_CLOUD_NAME,
    private val uploadPreset: String = BuildConfig.CLOUDINARY_UPLOAD_PRESET
) : ImageRepository {

    private companion object {
        const val MAX_IMAGE_SIZE_BYTES = 10 * 1024 * 1024 // 10 MB
    }

    override suspend fun uploadImage(imageUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val mimeType = context.contentResolver.getType(imageUri) ?: "image/jpeg"

            if (!mimeType.startsWith("image/")) {
                return@withContext Result.failure(InvalidImageException(mimeType))
            }

            val imageBytes = try {
                val inputStream: InputStream = context.contentResolver.openInputStream(imageUri)
                    ?: return@withContext Result.failure(ImageOpenException())

                inputStream.use { stream ->
                    val buffer = ByteArrayOutputStream()
                    val data = ByteArray(16384)
                    var count: Int
                    while (stream.read(data, 0, data.size).also { count = it } != -1) {
                        buffer.write(data, 0, count)
                    }
                    buffer.toByteArray()
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                return@withContext Result.failure(ImageOpenException(cause = exception))
            }

            if (imageBytes.size > MAX_IMAGE_SIZE_BYTES) {
                return@withContext Result.failure(ImageTooLargeException())
            }

            val fileName = imageUri.lastPathSegment ?: "photo_${System.currentTimeMillis()}.jpg"
            val mediaType = mimeType.toMediaTypeOrNull()
            val fileRequestBody = imageBytes.toRequestBody(mediaType)

            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("file", fileName, fileRequestBody)
                .build()

            val uploadUrl = "https://api.cloudinary.com/v1_1/$cloudName/image/upload"
            val request = Request.Builder()
                .url(uploadUrl)
                .post(requestBody)
                .build()

            try {
                okHttpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val responseBodyText = response.body?.string().orEmpty()
                        val secureUrl = JSONObject(responseBodyText).getString("secure_url")
                        Result.success(secureUrl)
                    } else {
                        Result.failure(ImageUploadException())
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: IOException) {
                Result.failure(NoInternetException(cause = exception))
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (e: Exception) {
            Result.failure(ImageUploadException(cause = e))
        }
    }
}
