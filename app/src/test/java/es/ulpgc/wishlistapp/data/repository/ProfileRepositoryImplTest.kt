package es.ulpgc.wishlistapp.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction
import es.ulpgc.wishlistapp.domain.error.FriendCodeGenerationFailedException
import es.ulpgc.wishlistapp.domain.error.FriendProfileNotFoundException
import es.ulpgc.wishlistapp.domain.error.FriendRelationshipNotFoundException
import es.ulpgc.wishlistapp.domain.error.InvalidProfileIdException
import es.ulpgc.wishlistapp.domain.error.InvalidUsernameException
import es.ulpgc.wishlistapp.domain.error.UsernameAlreadyTakenException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.error.UserProfileNotFoundException
import es.ulpgc.wishlistapp.domain.model.EditableProfile
import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.domain.policy.FriendCodePolicy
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileRepositoryImplTest {

    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var firebaseUser: FirebaseUser
    private lateinit var usersCollection: CollectionReference
    private lateinit var friendCodesCollection: CollectionReference
    private lateinit var usernamesCollection: CollectionReference
    private lateinit var ownUserReference: DocumentReference
    private lateinit var friendRelationships: CollectionReference
    private lateinit var repository: ProfileRepositoryImpl

    private val userReferences = mutableMapOf<String, DocumentReference>()
    private val friendCodeReferences = mutableMapOf<String, DocumentReference>()
    private val usernameReferences = mutableMapOf<String, DocumentReference>()

    @Before
    fun setUp() {
        firebaseAuth = mockk()
        firestore = mockk()
        firebaseUser = mockk()
        usersCollection = mockk()
        friendCodesCollection = mockk()
        usernamesCollection = mockk()
        ownUserReference = mockk()
        friendRelationships = mockk()

        userReferences.clear()
        friendCodeReferences.clear()
        usernameReferences.clear()
        userReferences[OWNER_UID] = ownUserReference

        every { firebaseAuth.currentUser } returns firebaseUser
        every { firebaseUser.uid } returns OWNER_UID
        every { firebaseUser.displayName } returns DISPLAY_NAME
        every { firestore.collection("users") } returns usersCollection
        every { firestore.collection("friendCodes") } returns friendCodesCollection
        every { firestore.collection("usernames") } returns usernamesCollection
        every { usersCollection.document(any()) } answers {
            userReferences.getOrPut(firstArg()) { mockk() }
        }
        every { friendCodesCollection.document(any()) } answers {
            friendCodeReferences.getOrPut(firstArg()) { mockk() }
        }
        every { usernamesCollection.document(any()) } answers {
            usernameReferences.getOrPut(firstArg()) { mockk() }
        }
        every { ownUserReference.collection("friends") } returns friendRelationships

        repository = ProfileRepositoryImpl(firebaseAuth, firestore)
    }

    @Test
    fun loadOwnProfileWithoutSessionFailsWithoutAccessingFirestore() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.loadOwnProfile()

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun loadOwnProfileReturnsExistingProfileFromTransaction() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument(
            username = "alicia",
            name = "Alicia",
            friendCode = EXISTING_FRIEND_CODE
        )
        val friendCodeDocument = mockk<DocumentSnapshot>()
        val friendCodeReference = friendCodesCollection.document(EXISTING_FRIEND_CODE)
        every { userDocument.exists() } returns true
        every { transaction.get(ownUserReference) } returns userDocument
        every { transaction.get(friendCodeReference) } returns friendCodeDocument
        every { friendCodeDocument.getString("uid") } returns OWNER_UID
        firestore.completeTransactionImmediately(transaction)

        val result = repository.loadOwnProfile()

        assertEquals(
            expectedProfile(
                username = "alicia",
                name = "Alicia",
                friendCode = EXISTING_FRIEND_CODE
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun loadOwnProfileRetriesTakenFriendCodeAndLoadsProfileAfterRetry() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument(name = DISPLAY_NAME)
        val takenCodeDocument = mockk<DocumentSnapshot>()
        val availableCodeDocument = mockk<DocumentSnapshot>()
        var candidateReadCount = 0
        every { userDocument.exists() } returns false
        every { userDocument.getString("friendCode") } returns ""
        every { transaction.get(any<DocumentReference>()) } answers {
            if (firstArg<DocumentReference>() == ownUserReference) {
                userDocument
            } else {
                candidateReadCount++
                if (candidateReadCount == 1) takenCodeDocument else availableCodeDocument
            }
        }
        every { takenCodeDocument.exists() } returns true
        every { takenCodeDocument.getString("uid") } returns OTHER_UID
        every { availableCodeDocument.exists() } returns false
        every { transaction.set(any<DocumentReference>(), any<Any>()) } returns transaction
        every {
            transaction.set(any<DocumentReference>(), any<Any>(), any<SetOptions>())
        } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.loadOwnProfile()
        val profile = result.getOrThrow()

        assertEquals(OWNER_UID, profile.uid)
        assertEquals(DISPLAY_NAME, profile.name)
        assertTrue(FriendCodePolicy.isValid(profile.friendCode))
        assertEquals(2, candidateReadCount)
    }

    @Test
    fun loadOwnProfileReturnsFriendCodeGenerationFailureAfterAllCodesAreTaken() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument()
        val takenCodeDocument = mockk<DocumentSnapshot>()
        every { userDocument.exists() } returns false
        every { userDocument.getString("friendCode") } returns ""
        every { transaction.get(any<DocumentReference>()) } answers {
            if (firstArg<DocumentReference>() == ownUserReference) userDocument else takenCodeDocument
        }
        every { takenCodeDocument.exists() } returns true
        every { takenCodeDocument.getString("uid") } returns OTHER_UID
        firestore.completeTransactionImmediately(transaction)

        val result = repository.loadOwnProfile()

        assertTrue(result.exceptionOrNull() is FriendCodeGenerationFailedException)
    }

    @Test
    fun loadOwnProfileFirestoreFailureReturnsSameTypeAndMessage() = runTest {
        val exception = IllegalStateException("profile load failed")
        every { firestore.runTransaction<Any?>(any()) } returns failureTask(exception)

        val result = repository.loadOwnProfile()

        assertFailureTypeAndMessage(result.exceptionOrNull(), exception)
    }

    @Test
    fun loadFriendProfileWithoutSessionFailsWithoutAccessingFirestore() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.loadFriendProfile(FRIEND_UID)

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun loadFriendProfileWithBlankOrOwnUidFailsBeforeFirestoreAccess() = runTest {
        val blankResult = repository.loadFriendProfile(" ")
        val ownUidResult = repository.loadFriendProfile(OWNER_UID)

        assertTrue(blankResult.exceptionOrNull() is InvalidProfileIdException)
        assertTrue(ownUidResult.exceptionOrNull() is InvalidProfileIdException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun loadFriendProfileWithoutFriendshipReturnsRelationshipNotFound() = runTest {
        val friendshipReference = mockk<DocumentReference>()
        val friendshipDocument = mockk<DocumentSnapshot>()
        every { friendRelationships.document(FRIEND_UID) } returns friendshipReference
        every { friendshipReference.get() } returns successTask(friendshipDocument)
        every { friendshipDocument.exists() } returns false

        val result = repository.loadFriendProfile(FRIEND_UID)

        assertTrue(result.exceptionOrNull() is FriendRelationshipNotFoundException)
    }

    @Test
    fun loadFriendProfileWithMissingFriendDocumentReturnsProfileNotFound() = runTest {
        stubExistingFriendship()
        val friendReference = usersCollection.document(FRIEND_UID)
        val friendDocument = mockk<DocumentSnapshot>()
        every { friendReference.get() } returns successTask(friendDocument)
        every { friendDocument.exists() } returns false

        val result = repository.loadFriendProfile(FRIEND_UID)

        assertTrue(result.exceptionOrNull() is FriendProfileNotFoundException)
    }

    @Test
    fun loadFriendProfileReturnsMappedProfile() = runTest {
        stubExistingFriendship()
        val friendReference = usersCollection.document(FRIEND_UID)
        val friendDocument = profileDocument(
            username = "friend_user",
            name = "Friend",
            friendCode = FRIEND_CODE,
            description = "Hello",
            hobbies = listOf("Reading", "Cycling"),
            avatarId = "avatar-2",
            shirtSize = "M",
            pantsSize = "32",
            shoeSize = "9"
        )
        every { friendDocument.exists() } returns true
        every { friendReference.get() } returns successTask(friendDocument)

        val result = repository.loadFriendProfile(FRIEND_UID)

        assertEquals(
            UserProfile(
                uid = FRIEND_UID,
                username = "friend_user",
                name = "Friend",
                friendCode = FRIEND_CODE,
                description = "Hello",
                hobbies = listOf("Reading", "Cycling"),
                avatarId = "avatar-2",
                shirtSize = "M",
                pantsSize = "32",
                shoeSize = "9"
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun loadFriendProfileFirestoreFailureReturnsSameTypeAndMessage() = runTest {
        val friendshipReference = mockk<DocumentReference>()
        val exception = IllegalStateException("friend profile read failed")
        every { friendRelationships.document(FRIEND_UID) } returns friendshipReference
        every { friendshipReference.get() } returns failureTask(exception)

        val result = repository.loadFriendProfile(FRIEND_UID)

        assertFailureTypeAndMessage(result.exceptionOrNull(), exception)
    }

    @Test
    fun updateOwnProfileWithoutSessionFailsWithoutAccessingFirestore() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.updateOwnProfile(editableProfile())

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun updateOwnProfileWithInvalidUsernameFailsBeforeFirestoreAccess() = runTest {
        val result = repository.updateOwnProfile(editableProfile(username = "not valid"))

        assertTrue(result.exceptionOrNull() is InvalidUsernameException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun updateOwnProfileWhenProfileDoesNotExistReturnsProfileNotFound() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument()
        every { userDocument.exists() } returns false
        every { transaction.get(ownUserReference) } returns userDocument
        firestore.completeTransactionImmediately(transaction)

        val result = repository.updateOwnProfile(editableProfile())

        assertTrue(result.exceptionOrNull() is UserProfileNotFoundException)
    }

    @Test
    fun updateOwnProfileWhenUsernameIsTakenReturnsUsernameAlreadyTaken() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument(username = "old_name")
        val usernameDocument = mockk<DocumentSnapshot>()
        val usernameReference = usernamesCollection.document(NEW_USERNAME)
        val oldUsernameReference = usernamesCollection.document("old_name")
        val oldUsernameDocument = mockk<DocumentSnapshot>()
        every { userDocument.exists() } returns true
        every { userDocument.getString("username") } returns "old_name"
        every { transaction.get(ownUserReference) } returns userDocument
        every { transaction.get(usernameReference) } returns usernameDocument
        every { transaction.get(oldUsernameReference) } returns oldUsernameDocument
        every { usernameDocument.exists() } returns true
        every { usernameDocument.getString("uid") } returns OTHER_UID
        firestore.completeTransactionImmediately(transaction)

        val result = repository.updateOwnProfile(editableProfile(username = NEW_USERNAME))

        assertTrue(result.exceptionOrNull() is UsernameAlreadyTakenException)
    }

    @Test
    fun updateOwnProfileReservesUsernameAndReturnsSuccess() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument(username = "")
        val usernameDocument = mockk<DocumentSnapshot>()
        val usernameReference = usernamesCollection.document(NEW_USERNAME)
        every { userDocument.exists() } returns true
        every { userDocument.getString("username") } returns ""
        every { transaction.get(ownUserReference) } returns userDocument
        every { transaction.get(usernameReference) } returns usernameDocument
        every { usernameDocument.exists() } returns false
        every { transaction.set(usernameReference, any<Any>()) } returns transaction
        every { transaction.update(ownUserReference, any<Map<String, Any>>()) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.updateOwnProfile(editableProfile(username = "  $NEW_USERNAME  "))

        assertTrue(result.isSuccess)

        val writtenFields = slot<Map<String, Any>>()
        verify(exactly = 1) { transaction.update(ownUserReference, capture(writtenFields)) }
        assertEquals(NEW_USERNAME, writtenFields.captured["username"])
        assertEquals("Profile Name", writtenFields.captured["name"])
    }

    @Test
    fun updateOwnProfileFirestoreFailureReturnsSameTypeAndMessage() = runTest {
        val exception = IllegalStateException("profile update failed")
        every { firestore.runTransaction<Any?>(any()) } returns failureTask(exception)

        val result = repository.updateOwnProfile(editableProfile())

        assertFailureTypeAndMessage(result.exceptionOrNull(), exception)
    }

    @Test
    fun regenerateFriendCodeWithoutSessionFailsWithoutAccessingFirestore() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.regenerateFriendCode()

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun regenerateFriendCodeWhenProfileDoesNotExistReturnsProfileNotFound() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument()
        every { userDocument.exists() } returns false
        every { transaction.get(ownUserReference) } returns userDocument
        firestore.completeTransactionImmediately(transaction)

        val result = repository.regenerateFriendCode()

        assertTrue(result.exceptionOrNull() is UserProfileNotFoundException)
    }

    @Test
    fun regenerateFriendCodeRetriesUsedCodeAndReturnsAvailableCode() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument(friendCode = "")
        val usedCodeDocument = mockk<DocumentSnapshot>()
        val availableCodeDocument = mockk<DocumentSnapshot>()
        var candidateReadCount = 0
        every { userDocument.exists() } returns true
        every { userDocument.getString("friendCode") } returns ""
        every { transaction.get(any<DocumentReference>()) } answers {
            if (firstArg<DocumentReference>() == ownUserReference) {
                userDocument
            } else {
                candidateReadCount++
                if (candidateReadCount == 1) usedCodeDocument else availableCodeDocument
            }
        }
        every { usedCodeDocument.exists() } returns true
        every { usedCodeDocument.getString("uid") } returns OTHER_UID
        every { availableCodeDocument.exists() } returns false
        every { transaction.set(any<DocumentReference>(), any<Any>()) } returns transaction
        every {
            transaction.update(ownUserReference, "friendCode", any<String>())
        } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.regenerateFriendCode()
        val generatedCode = result.getOrThrow()

        assertTrue(FriendCodePolicy.isValid(generatedCode))
        assertEquals(2, candidateReadCount)
        verify(exactly = 1) { transaction.update(ownUserReference, "friendCode", generatedCode) }
    }

    @Test
    fun regenerateFriendCodeReturnsFriendCodeGenerationFailureAfterAllCodesAreUsed() = runTest {
        val transaction = mockk<Transaction>()
        val userDocument = profileDocument(friendCode = "")
        val usedCodeDocument = mockk<DocumentSnapshot>()
        every { userDocument.exists() } returns true
        every { userDocument.getString("friendCode") } returns ""
        every { transaction.get(any<DocumentReference>()) } answers {
            if (firstArg<DocumentReference>() == ownUserReference) userDocument else usedCodeDocument
        }
        every { usedCodeDocument.exists() } returns true
        every { usedCodeDocument.getString("uid") } returns OTHER_UID
        firestore.completeTransactionImmediately(transaction)

        val result = repository.regenerateFriendCode()

        assertTrue(result.exceptionOrNull() is FriendCodeGenerationFailedException)
    }

    @Test
    fun regenerateFriendCodeFirestoreFailureReturnsSameTypeAndMessage() = runTest {
        val exception = IllegalStateException("friend code regeneration failed")
        every { firestore.runTransaction<Any?>(any()) } returns failureTask(exception)

        val result = repository.regenerateFriendCode()

        assertFailureTypeAndMessage(result.exceptionOrNull(), exception)
    }

    private fun stubExistingFriendship() {
        val friendshipReference = mockk<DocumentReference>()
        val friendshipDocument = mockk<DocumentSnapshot>()
        every { friendRelationships.document(FRIEND_UID) } returns friendshipReference
        every { friendshipReference.get() } returns successTask(friendshipDocument)
        every { friendshipDocument.exists() } returns true
    }

    private fun profileDocument(
        username: String = "",
        name: String = "",
        friendCode: String = "",
        description: String = "",
        hobbies: List<String> = emptyList(),
        avatarId: String? = "avatar_default",
        shirtSize: String = "",
        pantsSize: String = "",
        shoeSize: String = ""
    ): DocumentSnapshot {
        val document = mockk<DocumentSnapshot>()
        every { document.getString("username") } returns username
        every { document.getString("name") } returns name
        every { document.getString("friendCode") } returns friendCode
        every { document.getString("description") } returns description
        every { document.getString("avatarId") } returns avatarId
        every { document.getString("shirtSize") } returns shirtSize
        every { document.getString("pantsSize") } returns pantsSize
        every { document.getString("shoeSize") } returns shoeSize
        every { document.get("hobbies") } returns hobbies
        return document
    }

    private fun editableProfile(username: String = NEW_USERNAME) = EditableProfile(
        username = username,
        name = "Profile Name",
        description = "Description",
        hobbies = listOf("Reading"),
        avatarId = "avatar-1",
        shirtSize = "M",
        pantsSize = "32",
        shoeSize = "9"
    )

    private fun expectedProfile(
        username: String = "",
        name: String = "",
        friendCode: String = "",
        description: String = "",
        hobbies: List<String> = emptyList(),
        avatarId: String = "avatar_default",
        shirtSize: String = "",
        pantsSize: String = "",
        shoeSize: String = ""
    ) = UserProfile(
        uid = OWNER_UID,
        username = username,
        name = name,
        friendCode = friendCode,
        description = description,
        hobbies = hobbies,
        avatarId = avatarId,
        shirtSize = shirtSize,
        pantsSize = pantsSize,
        shoeSize = shoeSize
    )

    private fun assertFailureTypeAndMessage(actual: Throwable?, expected: Throwable) {
        assertTrue(actual != null)
        assertEquals(expected::class.java, actual!!::class.java)
        assertEquals(expected.message, actual.message)
    }

    private companion object {
        const val OWNER_UID = "owner-uid"
        const val FRIEND_UID = "friend-uid"
        const val OTHER_UID = "other-uid"
        const val DISPLAY_NAME = "Test User"
        const val EXISTING_FRIEND_CODE = "ABCDEFGH"
        const val FRIEND_CODE = "BCDEFGHJ"
        const val NEW_USERNAME = "new_user"
    }
}
