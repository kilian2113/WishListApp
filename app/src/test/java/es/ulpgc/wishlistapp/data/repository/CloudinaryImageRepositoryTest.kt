package es.ulpgc.wishlistapp.data.repository

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import es.ulpgc.wishlistapp.domain.error.ImageOpenException
import es.ulpgc.wishlistapp.domain.error.ImageTooLargeException
import es.ulpgc.wishlistapp.domain.error.ImageUploadException
import es.ulpgc.wishlistapp.domain.error.InvalidImageException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalCoroutinesApi::class)
class CloudinaryImageRepositoryTest {

    private lateinit var context: Context
    private lateinit var contentResolver: ContentResolver
    private lateinit var okHttpClient: OkHttpClient
    private lateinit var repository: CloudinaryImageRepository
    private lateinit var uri: Uri
    private lateinit var call: Call

    private val cloudName = "test_cloud"
    private val uploadPreset = "test_preset"
    private val validImageData = "dummy_image_data".toByteArray()

    @Before
    fun setup() {
        context = mockk()
        contentResolver = mockk()
        okHttpClient = mockk()
        uri = mockk()
        call = mockk()

        every { context.contentResolver } returns contentResolver
        every { uri.lastPathSegment } returns "test_image.jpg"
        every { okHttpClient.newCall(any()) } returns call

        mockkConstructor(JSONObject::class)

        repository = CloudinaryImageRepository(context, okHttpClient, cloudName, uploadPreset)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun mockOkHttpResponse(code: Int, bodyString: String) {
        val responseBody = bodyString.toResponseBody("application/json".toMediaTypeOrNull())
        val response = Response.Builder()
            .request(Request.Builder().url("https://api.cloudinary.com/").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .body(responseBody)
            .build()
        every { call.execute() } returns response
    }

    @Test
    fun `uploadImage with non-image mimeType returns InvalidImageException`() = runTest {
        every { contentResolver.getType(uri) } returns "application/pdf"

        val result = repository.uploadImage(uri)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is InvalidImageException)
    }

    @Test
    fun `uploadImage when openInputStream returns null returns ImageOpenException`() = runTest {
        every { contentResolver.getType(uri) } returns "image/jpeg"
        every { contentResolver.openInputStream(uri) } returns null

        val result = repository.uploadImage(uri)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ImageOpenException)
    }

    @Test
    fun `uploadImage when openInputStream throws Exception returns ImageOpenException`() = runTest {
        every { contentResolver.getType(uri) } returns "image/png"
        every { contentResolver.openInputStream(uri) } throws RuntimeException("Cannot open")

        val result = repository.uploadImage(uri)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ImageOpenException)
    }

    @Test
    fun `uploadImage when image exceeds size limit returns ImageTooLargeException`() = runTest {
        every { contentResolver.getType(uri) } returns "image/jpeg"
        val largeData = ByteArray(10 * 1024 * 1024 + 1) // 10MB + 1 byte
        every { contentResolver.openInputStream(uri) } returns ByteArrayInputStream(largeData)

        val result = repository.uploadImage(uri)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ImageTooLargeException)
    }

    @Test
    fun `uploadImage successful upload returns secure_url`() = runTest {
        every { contentResolver.getType(uri) } returns "image/jpeg"
        every { contentResolver.openInputStream(uri) } returns ByteArrayInputStream(validImageData)

        val expectedUrl = "https://res.cloudinary.com/test_cloud/image/upload/v1/test_image.jpg"
        every { anyConstructed<JSONObject>().getString("secure_url") } returns expectedUrl

        mockOkHttpResponse(200, """{"secure_url":"$expectedUrl"}""")

        val result = repository.uploadImage(uri)

        assertTrue(result.isSuccess)
        assertEquals(expectedUrl, result.getOrNull())
    }

    @Test
    fun `uploadImage unsuccessful response code returns ImageUploadException`() = runTest {
        every { contentResolver.getType(uri) } returns "image/jpeg"
        every { contentResolver.openInputStream(uri) } returns ByteArrayInputStream(validImageData)

        mockOkHttpResponse(400, "{\"error\": \"Bad request\"}")

        val result = repository.uploadImage(uri)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ImageUploadException)
    }

    @Test
    fun `uploadImage network failure throws NoInternetException`() = runTest {
        every { contentResolver.getType(uri) } returns "image/jpeg"
        every { contentResolver.openInputStream(uri) } returns ByteArrayInputStream(validImageData)

        every { call.execute() } throws IOException("Network down")

        val result = repository.uploadImage(uri)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is NoInternetException)
    }

    @Test
    fun `uploadImage generic exception throws ImageUploadException`() = runTest {
        every { contentResolver.getType(uri) } returns "image/jpeg"
        every { contentResolver.openInputStream(uri) } returns ByteArrayInputStream(validImageData)

        every { call.execute() } throws RuntimeException("Unexpected error")

        val result = repository.uploadImage(uri)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ImageUploadException)
    }

    @Test(expected = CancellationException::class)
    fun `uploadImage network cancellation propagates CancellationException`() = runTest {
        every { contentResolver.getType(uri) } returns "image/jpeg"
        every { contentResolver.openInputStream(uri) } returns ByteArrayInputStream(validImageData)

        every { call.execute() } throws CancellationException("Job cancelled")

        repository.uploadImage(uri)
    }
}
