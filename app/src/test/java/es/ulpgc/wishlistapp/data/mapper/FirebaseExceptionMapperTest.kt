package es.ulpgc.wishlistapp.data.mapper

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
import es.ulpgc.wishlistapp.domain.error.AppException
import es.ulpgc.wishlistapp.domain.error.BackendPermissionDeniedException
import es.ulpgc.wishlistapp.domain.error.EmailAlreadyRegisteredException
import es.ulpgc.wishlistapp.domain.error.InvalidCredentialsException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.error.TooManyLoginAttemptsException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.error.UserNotFoundException
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class FirebaseExceptionMapperTest {

    @Test
    fun mapsEveryFirestoreCodeAndPreservesOriginalAsCause() {
        FirebaseFirestoreException.Code.values().forEach { code ->
            val original = mockk<FirebaseFirestoreException>()
            every { original.code } returns code

            val mapped = FirebaseExceptionMapper.toDomainException(original)
            val expectedType = when (code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    BackendPermissionDeniedException::class.java
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    UserNotAuthenticatedException::class.java
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    NoInternetException::class.java
                else -> null
            }

            if (expectedType == null) {
                assertSame("Unexpected mapping for Firestore code $code", original, mapped)
            } else {
                assertMapped(original, mapped, expectedType)
            }
        }
    }

    @Test
    fun mapsEveryRecognizedBaseAuthErrorCodeAndPreservesOriginalAsCause() {
        val cases = listOf(
            "ERROR_NETWORK_REQUEST_FAILED" to NoInternetException::class.java,
            "ERROR_INVALID_CREDENTIAL" to InvalidCredentialsException::class.java,
            "ERROR_INVALID_LOGIN_CREDENTIALS" to InvalidCredentialsException::class.java,
            "ERROR_INVALID_EMAIL" to InvalidCredentialsException::class.java,
            "ERROR_INVALID_PASSWORD" to InvalidCredentialsException::class.java,
            "ERROR_WRONG_PASSWORD" to InvalidCredentialsException::class.java,
            "ERROR_USER_NOT_FOUND" to UserNotFoundException::class.java,
            "ERROR_EMAIL_ALREADY_IN_USE" to EmailAlreadyRegisteredException::class.java,
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" to
                EmailAlreadyRegisteredException::class.java,
            "ERROR_TOO_MANY_REQUESTS" to TooManyLoginAttemptsException::class.java
        )

        cases.forEach { (errorCode, expectedType) ->
            val original = mockk<FirebaseAuthException>()
            every { original.errorCode } returns errorCode

            val mapped = FirebaseExceptionMapper.toDomainException(original)

            assertMapped(original, mapped, expectedType)
        }
    }

    @Test
    fun mapsFirebaseAuthInvalidCredentialsSubclassAndPreservesOriginalAsCause() {
        val original = mockk<FirebaseAuthInvalidCredentialsException>()
        every { original.errorCode } returns "ERROR_INVALID_CREDENTIAL"

        val mapped = FirebaseExceptionMapper.toDomainException(original)

        assertMapped(original, mapped, InvalidCredentialsException::class.java)
    }

    @Test
    fun mapsFirebaseAuthInvalidUserSubclassByErrorCode() {
        val userNotFound = mockk<FirebaseAuthInvalidUserException>()
        every { userNotFound.errorCode } returns "ERROR_USER_NOT_FOUND"

        val mappedUserNotFound = FirebaseExceptionMapper.toDomainException(userNotFound)

        assertMapped(userNotFound, mappedUserNotFound, UserNotFoundException::class.java)

        val unrecognized = mockk<FirebaseAuthInvalidUserException>()
        every { unrecognized.errorCode } returns "ERROR_USER_DISABLED"

        assertSame(
            unrecognized,
            FirebaseExceptionMapper.toDomainException(unrecognized)
        )
    }

    @Test
    fun mapsFirebaseAuthUserCollisionSubclassAndPreservesOriginalAsCause() {
        val original = mockk<FirebaseAuthUserCollisionException>()
        every { original.errorCode } returns "ERROR_EMAIL_ALREADY_IN_USE"

        val mapped = FirebaseExceptionMapper.toDomainException(original)

        assertMapped(original, mapped, EmailAlreadyRegisteredException::class.java)
    }

    @Test
    fun returnsUnrecognizedBaseAuthExceptionUnchanged() {
        val original = mockk<FirebaseAuthException>()
        every { original.errorCode } returns "ERROR_UNRECOGNIZED"

        assertSame(original, FirebaseExceptionMapper.toDomainException(original))
    }

    @Test
    fun mapsFirebaseNetworkExceptionAndPreservesOriginalAsCause() {
        val original = mockk<FirebaseNetworkException>()

        val mapped = FirebaseExceptionMapper.toDomainException(original)

        assertMapped(original, mapped, NoInternetException::class.java)
    }

    @Test
    fun returnsAppExceptionAndCancellationExceptionUnchanged() {
        val appException = NoInternetException()
        val cancellationException = CancellationException("cancelled")

        assertSame(appException, FirebaseExceptionMapper.toDomainException(appException))
        assertSame(
            cancellationException,
            FirebaseExceptionMapper.toDomainException(cancellationException)
        )
    }

    @Test
    fun mappedExceptionUsesSpanishDomainMessageInsteadOfFirebaseMessage() {
        val original = FirebaseFirestoreException(
            "Failed to get document because the client is offline.",
            FirebaseFirestoreException.Code.UNAVAILABLE
        )
        val mapped = FirebaseExceptionMapper.toDomainException(original)

        assertEquals(NoInternetException().message, mapped.message)
    }

    @Test
    fun returnsOtherExceptionUnchanged() {
        val original = IllegalStateException("unexpected failure")

        assertSame(original, FirebaseExceptionMapper.toDomainException(original))
    }

    private fun assertMapped(
        original: Throwable,
        mapped: Throwable,
        expectedType: Class<out Throwable>
    ) {
        assertTrue(
            "Expected ${expectedType.simpleName}, received ${mapped::class.java.simpleName}",
            expectedType.isInstance(mapped)
        )
        assertSame(original, mapped.cause)
    }
}
