package es.ulpgc.wishlistapp.data.repository

import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Transaction
import es.ulpgc.wishlistapp.domain.error.BackendPermissionDeniedException
import es.ulpgc.wishlistapp.domain.error.InvalidCredentialsException
import es.ulpgc.wishlistapp.domain.error.InvalidUsernameException
import es.ulpgc.wishlistapp.domain.error.UsernameAlreadyTakenException
import es.ulpgc.wishlistapp.domain.model.User
import es.ulpgc.wishlistapp.util.completeTransactionImmediately
import es.ulpgc.wishlistapp.util.failureTask
import es.ulpgc.wishlistapp.util.successTask
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepositoryImplTest {

    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var firebaseUser: FirebaseUser
    private lateinit var usersCollection: CollectionReference
    private lateinit var usernamesCollection: CollectionReference
    private lateinit var repository: AuthRepositoryImpl

    private val userReferences = mutableMapOf<String, DocumentReference>()
    private val usernameReferences = mutableMapOf<String, DocumentReference>()

    @Before
    fun setUp() {
        firebaseAuth = mockk()
        firestore = mockk()
        firebaseUser = mockk()
        usersCollection = mockk()
        usernamesCollection = mockk()

        userReferences.clear()
        usernameReferences.clear()
        every { firebaseUser.uid } returns USER_UID
        every { firebaseUser.displayName } returns FIREBASE_DISPLAY_NAME
        every { firestore.collection("users") } returns usersCollection
        every { firestore.collection("usernames") } returns usernamesCollection
        every { usersCollection.document(any()) } answers {
            userReferences.getOrPut(firstArg()) { mockk() }
        }
        every { usernamesCollection.document(any()) } answers {
            usernameReferences.getOrPut(firstArg()) { mockk() }
        }
        every { firebaseAuth.currentUser } returns firebaseUser

        repository = AuthRepositoryImpl(firebaseAuth, firestore)
    }

    @Test
    fun currentUserIdReturnsUidWhenSessionExists() {
        assertEquals(USER_UID, repository.currentUserId)
    }

    @Test
    fun currentUserIdReturnsNullWithoutSession() {
        every { firebaseAuth.currentUser } returns null

        assertEquals(null, repository.currentUserId)
    }

    @Test
    fun currentUserDisplayNameReturnsNameWhenSessionExists() {
        assertEquals(FIREBASE_DISPLAY_NAME, repository.currentUserDisplayName)
    }

    @Test
    fun currentUserDisplayNameReturnsNullWithoutSession() {
        every { firebaseAuth.currentUser } returns null

        assertEquals(null, repository.currentUserDisplayName)
    }

    @Test
    fun signOutCallsFirebaseAuthSignOut() {
        every { firebaseAuth.signOut() } returns Unit

        repository.signOut()

        verify(exactly = 1) { firebaseAuth.signOut() }
    }

    @Test
    fun sessionPersistsConsistentlyAcrossMultipleAccesses() {
        assertEquals(USER_UID, repository.currentUserId)
        assertEquals(USER_UID, repository.currentUserId)
        verify(exactly = 2) { firebaseAuth.currentUser }
    }

    @Test
    fun signOutClearsActiveUserSession() {
        every { firebaseAuth.signOut() } answers {
            every { firebaseAuth.currentUser } returns null
        }

        assertEquals(USER_UID, repository.currentUserId)
        repository.signOut()

        assertEquals(null, repository.currentUserId)
        verify(exactly = 1) { firebaseAuth.signOut() }
    }

    @Test
    fun signUpWithInvalidUsernameFailsBeforeCallingFirebase() = runTest {
        val result = repository.signUpWithEmail(
            name = NAME,
            username = "invalid name",
            email = EMAIL,
            birthDate = BIRTH_DATE,
            password = PASSWORD
        )

        assertTrue(result.exceptionOrNull() is InvalidUsernameException)
        verify(exactly = 0) { firebaseAuth.createUserWithEmailAndPassword(any(), any()) }
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun signUpWithEmailReturnsUserWithNormalizedUsername() = runTest {
        stubCreatedFirebaseUser()
        val transaction = mockk<Transaction>()
        val userReference = usersCollection.document(USER_UID)
        val usernameReference = usernamesCollection.document(NORMALIZED_USERNAME)
        val profileDocument = document(exists = false)
        val usernameDocument = document(exists = false)
        every { transaction.get(userReference) } returns profileDocument
        every { transaction.get(usernameReference) } returns usernameDocument
        every { transaction.set(any<DocumentReference>(), any<Any>()) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.signUpWithEmail(
            name = NAME,
            username = "  $NORMALIZED_USERNAME  ",
            email = EMAIL,
            birthDate = BIRTH_DATE,
            password = PASSWORD
        )

        assertEquals(
            User(
                uid = USER_UID,
                name = NAME,
                username = NORMALIZED_USERNAME,
                email = EMAIL,
                birthDate = BIRTH_DATE
            ),
            result.getOrThrow()
        )

        val writtenProfile = slot<Any>()
        verify(exactly = 1) { transaction.set(userReference, capture(writtenProfile)) }
        val fields = writtenProfile.captured as Map<*, *>
        assertEquals(NORMALIZED_USERNAME, fields["username"])
        assertEquals(EMAIL, fields["email"])
    }

    @Test
    fun signUpWithTakenUsernameDeletesCreatedAccount() = runTest {
        stubCreatedFirebaseUser()
        val transaction = mockk<Transaction>()
        val userReference = usersCollection.document(USER_UID)
        val usernameReference = usernamesCollection.document(NORMALIZED_USERNAME)
        val profileDocument = document(exists = false)
        val usernameDocument = document(exists = true, uid = OTHER_UID)
        every { transaction.get(userReference) } returns profileDocument
        every { transaction.get(usernameReference) } returns usernameDocument
        firestore.completeTransactionImmediately(transaction)

        val result = repository.signUpWithEmail(
            NAME,
            NORMALIZED_USERNAME,
            EMAIL,
            BIRTH_DATE,
            PASSWORD
        )

        assertTrue(result.exceptionOrNull() is UsernameAlreadyTakenException)
        verify(exactly = 1) { firebaseUser.delete() }
    }

    @Test
    fun signUpWithExistingProfileDeletesCreatedAccount() = runTest {
        stubCreatedFirebaseUser()
        val transaction = mockk<Transaction>()
        val userReference = usersCollection.document(USER_UID)
        every { transaction.get(userReference) } returns document(exists = true)
        firestore.completeTransactionImmediately(transaction)

        val result = repository.signUpWithEmail(
            NAME,
            NORMALIZED_USERNAME,
            EMAIL,
            BIRTH_DATE,
            PASSWORD
        )

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertEquals(
            "Ya existe un perfil para la cuenta creada.",
            result.exceptionOrNull()?.message
        )
        verify(exactly = 1) { firebaseUser.delete() }
    }

    @Test
    fun signUpWithPermissionDeniedFirestoreErrorMapsAndDeletesCreatedAccount() = runTest {
        stubCreatedFirebaseUser()
        val firestoreException = mockk<FirebaseFirestoreException>()
        every { firestoreException.code } returns
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        every { firestore.runTransaction<Any?>(any()) } returns failureTask(firestoreException)

        val result = repository.signUpWithEmail(
            NAME,
            NORMALIZED_USERNAME,
            EMAIL,
            BIRTH_DATE,
            PASSWORD
        )

        assertTrue(result.exceptionOrNull() is BackendPermissionDeniedException)
        assertSame(firestoreException, result.exceptionOrNull()?.cause)
        verify(exactly = 1) { firebaseUser.delete() }
    }

    @Test
    fun signUpReturnsCleanupFailureWhenDeletingAccountAlsoFails() = runTest {
        stubCreatedFirebaseUser()
        val firestoreException = IllegalStateException("Firestore registration failed")
        val cleanupException = IllegalStateException("Account cleanup failed")
        every { firestore.runTransaction<Any?>(any()) } returns failureTask(firestoreException)
        every { firebaseUser.delete() } returns failureTask(cleanupException)

        val result = repository.signUpWithEmail(
            NAME,
            NORMALIZED_USERNAME,
            EMAIL,
            BIRTH_DATE,
            PASSWORD
        )

        val failure = result.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertEquals(
            "No se pudo completar el registro ni eliminar la cuenta recién creada.",
            failure?.message
        )
        assertEquals(cleanupException::class.java, failure?.cause?.javaClass)
        assertEquals(cleanupException.message, failure?.cause?.message)
        assertEquals(1, failure?.suppressed?.size)
        assertEquals(firestoreException::class.java, failure?.suppressed?.single()?.javaClass)
        assertEquals(firestoreException.message, failure?.suppressed?.single()?.message)
    }

    @Test
    fun signInWithEmailReturnsUserUsingFirestoreProfileData() = runTest {
        val authTask = successTask(mockk<AuthResult>())
        val profileDocument = document(
            exists = true,
            name = "Firestore Name",
            username = "firestore_user",
            birthDate = "01/02/2000"
        )
        val userReference = usersCollection.document(USER_UID)
        every { firebaseAuth.signInWithEmailAndPassword(EMAIL, PASSWORD) } returns authTask
        every { firebaseAuth.currentUser } returns firebaseUser
        every { userReference.get() } returns successTask(profileDocument)

        val result = repository.signInWithEmail(EMAIL, PASSWORD)

        assertEquals(
            User(
                uid = USER_UID,
                name = "Firestore Name",
                username = "firestore_user",
                email = EMAIL,
                birthDate = "01/02/2000"
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun signInWithEmailFallsBackToFirebaseUserWhenProfileReadFails() = runTest {
        val authTask = successTask(mockk<AuthResult>())
        val profileReadException = IllegalStateException("profile read failed")
        val userReference = usersCollection.document(USER_UID)
        every { firebaseAuth.signInWithEmailAndPassword(EMAIL, PASSWORD) } returns authTask
        every { firebaseAuth.currentUser } returns firebaseUser
        every { userReference.get() } returns failureTask(profileReadException)

        val result = repository.signInWithEmail(EMAIL, PASSWORD)

        assertEquals(
            User(
                uid = USER_UID,
                name = FIREBASE_DISPLAY_NAME,
                username = "",
                email = EMAIL,
                birthDate = ""
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun signInWithIncorrectCredentialsReturnsTranslatedError() = runTest {
        val authException = mockk<FirebaseAuthInvalidCredentialsException>()
        every { firebaseAuth.signInWithEmailAndPassword(EMAIL, PASSWORD) } returns
            failureTask(authException)

        val result = repository.signInWithEmail(EMAIL, PASSWORD)

        assertTrue(result.exceptionOrNull() is InvalidCredentialsException)
        assertSame(authException, result.exceptionOrNull()?.cause)
    }

    private fun stubCreatedFirebaseUser() {
        val authResult = mockk<AuthResult>()
        every { authResult.user } returns firebaseUser
        every {
            firebaseAuth.createUserWithEmailAndPassword(EMAIL, PASSWORD)
        } returns successTask(authResult)
        every { firebaseUser.updateProfile(any()) } returns successTask<Void>(null)
        every { firebaseUser.delete() } returns successTask<Void>(null)
    }

    private fun document(
        exists: Boolean,
        name: String? = null,
        username: String? = null,
        birthDate: String? = null,
        uid: String? = null
    ): DocumentSnapshot {
        val snapshot = mockk<DocumentSnapshot>()
        every { snapshot.exists() } returns exists
        every { snapshot.getString("name") } returns name
        every { snapshot.getString("username") } returns username
        every { snapshot.getString("birthDate") } returns birthDate
        every { snapshot.getString("uid") } returns uid
        return snapshot
    }

    private companion object {
        const val USER_UID = "user-uid"
        const val OTHER_UID = "other-uid"
        const val NAME = "Alice Example"
        const val NORMALIZED_USERNAME = "alice_123"
        const val EMAIL = "alice@example.com"
        const val BIRTH_DATE = "01/01/2000"
        const val PASSWORD = "password123"
        const val FIREBASE_DISPLAY_NAME = "Firebase Alice"
    }
}
