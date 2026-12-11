package es.ulpgc.wishlistapp.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Transaction
import es.ulpgc.wishlistapp.data.service.NetworkConnectivityChecker
import es.ulpgc.wishlistapp.domain.error.CannotAddYourselfException
import es.ulpgc.wishlistapp.domain.error.FriendAlreadyAddedException
import es.ulpgc.wishlistapp.domain.error.FriendCodeNotFoundException
import es.ulpgc.wishlistapp.domain.error.InvalidFriendCodeFormatException
import es.ulpgc.wishlistapp.domain.error.InvalidFriendIdException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.model.Friend
import es.ulpgc.wishlistapp.util.completeTransactionImmediately
import es.ulpgc.wishlistapp.util.failureTask
import es.ulpgc.wishlistapp.util.neverCompletingTask
import es.ulpgc.wishlistapp.util.successTask
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FriendRepositoryImplTest {

    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var connectivityChecker: NetworkConnectivityChecker
    private lateinit var currentUser: FirebaseUser
    private lateinit var usersCollection: CollectionReference
    private lateinit var friendCodesCollection: CollectionReference
    private lateinit var ownerDocument: DocumentReference
    private lateinit var friendsCollection: CollectionReference
    private lateinit var friendsQuery: Query

    private lateinit var repository: FriendRepositoryImpl

    @Before
    fun setUp() {
        firebaseAuth = mockk()
        firestore = mockk()
        connectivityChecker = mockk()
        currentUser = mockk()
        usersCollection = mockk()
        friendCodesCollection = mockk()
        ownerDocument = mockk()
        friendsCollection = mockk()
        friendsQuery = mockk()

        every { firebaseAuth.currentUser } returns currentUser
        every { currentUser.uid } returns OWNER_UID
        every { connectivityChecker.hasValidatedInternetConnection() } returns true
        every { firestore.collection("users") } returns usersCollection
        every { firestore.collection("friendCodes") } returns friendCodesCollection
        every { usersCollection.document(OWNER_UID) } returns ownerDocument
        every { ownerDocument.collection("friends") } returns friendsCollection
        every {
            friendsCollection.orderBy("addedAt", Query.Direction.DESCENDING)
        } returns friendsQuery
        every { friendCodesCollection.document(any()) } returns mockk()

        repository = FriendRepositoryImpl(firebaseAuth, firestore, connectivityChecker)
    }

    @Test
    fun loadFriendsWithoutSessionFailsAndDoesNotAccessFirestore() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.loadFriends()

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun loadFriendsWithNoFriendDocumentsReturnsEmptyList() = runTest {
        stubFriendList()

        val result = repository.loadFriends()

        assertEquals(emptyList<Friend>(), result.getOrThrow())
    }

    @Test
    fun loadFriendsPreservesDocumentOrderAndOmitsMissingProfiles() = runTest {
        stubFriendList("friend-2", "missing", "friend-1")
        stubFriendProfile("friend-1", name = "Ana", username = "ana", avatarId = "avatar-1")
        stubFriendProfile("friend-2", name = "Luis", username = "luis", avatarId = "avatar-2")
        stubMissingFriendProfile("missing")

        val result = repository.loadFriends()

        assertEquals(
            listOf(
                Friend("friend-2", "Luis", "luis", "avatar-2"),
                Friend("friend-1", "Ana", "ana", "avatar-1")
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun loadFriendsFirestoreFailureReturnsFailure() = runTest {
        val exception = IllegalStateException("read failed")
        every { friendsQuery.get() } returns failureTask(exception)

        val result = repository.loadFriends()

        assertEquals(exception, result.exceptionOrNull())
    }

    @Test
    fun addFriendWithoutSessionFailsAndDoesNotAccessFirestore() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.addFriendByCode(VALID_CODE)

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun addFriendWithInvalidCodeFailsWithoutAccessingFirestore() = runTest {
        val result = repository.addFriendByCode("123")

        assertTrue(result.exceptionOrNull() is InvalidFriendCodeFormatException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun addFriendNormalizesCodeBeforeLookingItUp() = runTest {
        val transaction = mockk<Transaction>()
        val codeDocument = mockk<DocumentSnapshot>()
        val friendshipDocument = mockk<DocumentSnapshot>()
        val codeReference = mockk<DocumentReference>()
        val friendReference = mockk<DocumentReference>()
        val friendUid = "friend-uid"
        every { friendCodesCollection.document(VALID_CODE) } returns codeReference
        every { usersCollection.document(friendUid) } returns mockk {
            every { collection("friends") } returns mockk {
                every { document(friendUid) } returns friendReference
            }
        }
        every { transaction.get(codeReference) } returns codeDocument
        every { codeDocument.getString("uid") } returns friendUid
        every { transaction.get(friendReference) } returns friendshipDocument
        every { friendshipDocument.exists() } returns false
        every { transaction.set(friendReference, any<Any>()) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.addFriendByCode(VALID_CODE.lowercase())

        assertTrue(result.isSuccess)
    }

    @Test
    fun addFriendWithUnknownCodeReturnsFriendCodeNotFound() = runTest {
        val transaction = mockk<Transaction>()
        val codeDocument = mockk<DocumentSnapshot>()
        val codeReference = mockk<DocumentReference>()
        every { friendCodesCollection.document(VALID_CODE) } returns codeReference
        every { transaction.get(codeReference) } returns codeDocument
        every { codeDocument.getString("uid") } returns null
        firestore.completeTransactionImmediately(transaction)

        val result = repository.addFriendByCode(VALID_CODE)

        assertTrue(result.exceptionOrNull() is FriendCodeNotFoundException)
    }

    @Test
    fun addFriendWithOwnCodeReturnsCannotAddYourself() = runTest {
        val transaction = mockk<Transaction>()
        val codeDocument = mockk<DocumentSnapshot>()
        val codeReference = mockk<DocumentReference>()
        every { friendCodesCollection.document(VALID_CODE) } returns codeReference
        every { transaction.get(codeReference) } returns codeDocument
        every { codeDocument.getString("uid") } returns OWNER_UID
        firestore.completeTransactionImmediately(transaction)

        val result = repository.addFriendByCode(VALID_CODE)

        assertTrue(result.exceptionOrNull() is CannotAddYourselfException)
    }

    @Test
    fun addFriendAlreadyInListReturnsFailureWithoutWriting() = runTest {
        val transaction = mockk<Transaction>()
        val codeDocument = mockk<DocumentSnapshot>()
        val friendshipDocument = mockk<DocumentSnapshot>()
        val codeReference = mockk<DocumentReference>()
        val friendReference = mockk<DocumentReference>()
        val friendUid = "friend-uid"
        every { friendCodesCollection.document(VALID_CODE) } returns codeReference
        every { usersCollection.document(friendUid) } returns mockk {
            every { collection("friends") } returns mockk {
                every { document(friendUid) } returns friendReference
            }
        }
        every { transaction.get(codeReference) } returns codeDocument
        every { codeDocument.getString("uid") } returns friendUid
        every { transaction.get(friendReference) } returns friendshipDocument
        every { friendshipDocument.exists() } returns true
        firestore.completeTransactionImmediately(transaction)

        val result = repository.addFriendByCode(VALID_CODE)

        assertTrue(result.exceptionOrNull() is FriendAlreadyAddedException)
        verify(exactly = 0) { transaction.set(any(), any<Any>()) }
    }

    @Test
    fun addFriendSuccessWritesFriendUidToFriendDocument() = runTest {
        val transaction = mockk<Transaction>()
        val codeDocument = mockk<DocumentSnapshot>()
        val friendshipDocument = mockk<DocumentSnapshot>()
        val codeReference = mockk<DocumentReference>()
        val friendReference = mockk<DocumentReference>()
        val friendUid = "friend-uid"
        every { friendCodesCollection.document(VALID_CODE) } returns codeReference
        every { usersCollection.document(friendUid) } returns mockk {
            every { collection("friends") } returns mockk {
                every { document(friendUid) } returns friendReference
            }
        }
        every { transaction.get(codeReference) } returns codeDocument
        every { codeDocument.getString("uid") } returns friendUid
        every { transaction.get(friendReference) } returns friendshipDocument
        every { friendshipDocument.exists() } returns false
        every { transaction.set(friendReference, any<Any>()) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.addFriendByCode(VALID_CODE)

        assertTrue(result.isSuccess)
        val writtenData = slot<Any>()
        verify(exactly = 1) { transaction.set(friendReference, capture(writtenData)) }
        assertTrue(writtenData.captured is Map<*, *>)
        assertEquals(friendUid, (writtenData.captured as Map<*, *>)["uid"])
    }

    @Test
    fun removeFriendWithoutInternetReturnsNoInternetAndDoesNotAccessFirestore() = runTest {
        every { connectivityChecker.hasValidatedInternetConnection() } returns false

        val result = repository.removeFriend(FRIEND_UID)

        assertTrue(result.exceptionOrNull() is NoInternetException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun removeFriendWithoutSessionReturnsUnauthenticatedFailure() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.removeFriend(FRIEND_UID)

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun removeFriendWithBlankOrOwnUidReturnsInvalidFriendIdWithoutFirestore() = runTest {
        val blankResult = repository.removeFriend(" ")
        val ownUidResult = repository.removeFriend(OWNER_UID)

        assertTrue(blankResult.exceptionOrNull() is InvalidFriendIdException)
        assertTrue(ownUidResult.exceptionOrNull() is InvalidFriendIdException)
        verify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun removeFriendDeletesSelectedRelationship() = runTest {
        val friendDocument = mockk<DocumentReference>()
        every { friendsCollection.document(FRIEND_UID) } returns friendDocument
        every { friendDocument.delete() } returns successTask<Void>(null)

        val result = repository.removeFriend(FRIEND_UID)

        assertTrue(result.isSuccess)
        verify(exactly = 1) { friendDocument.delete() }
    }

    @Test
    fun removeFriendDeleteFailureReturnsFailure() = runTest {
        val friendDocument = mockk<DocumentReference>()
        val exception = IllegalStateException("delete failed")
        every { friendsCollection.document(FRIEND_UID) } returns friendDocument
        every { friendDocument.delete() } returns failureTask(exception)

        val result = repository.removeFriend(FRIEND_UID)

        assertEquals(exception, result.exceptionOrNull())
    }

    @Test
    fun removeFriendTaskTimeoutReturnsNoInternet() = runTest {
        val friendDocument = mockk<DocumentReference>()
        every { friendsCollection.document(FRIEND_UID) } returns friendDocument
        every { friendDocument.delete() } returns neverCompletingTask()

        val result = repository.removeFriend(FRIEND_UID)

        assertTrue(result.exceptionOrNull() is NoInternetException)
    }

    private fun stubFriendList(vararg friendUids: String) {
        val querySnapshot = mockk<QuerySnapshot>()
        every { friendsQuery.get() } returns successTask(querySnapshot)
        every { querySnapshot.documents } returns friendUids.map { uid ->
            mockk<DocumentSnapshot>().also { document ->
                every { document.getString("uid") } returns uid
            }
        }
    }

    private fun stubFriendProfile(
        uid: String,
        name: String,
        username: String,
        avatarId: String
    ) {
        val profileReference = mockk<DocumentReference>()
        val profileSnapshot = mockk<DocumentSnapshot>()
        every { usersCollection.document(uid) } returns profileReference
        every { profileReference.get() } returns successTask(profileSnapshot)
        every { profileSnapshot.exists() } returns true
        every { profileSnapshot.id } returns uid
        every { profileSnapshot.getString("name") } returns name
        every { profileSnapshot.getString("username") } returns username
        every { profileSnapshot.getString("avatarId") } returns avatarId
        every { profileSnapshot.getString("birthDate") } returns ""
    }

    private fun stubMissingFriendProfile(uid: String) {
        val profileReference = mockk<DocumentReference>()
        val profileSnapshot = mockk<DocumentSnapshot>()
        every { usersCollection.document(uid) } returns profileReference
        every { profileReference.get() } returns successTask(profileSnapshot)
        every { profileSnapshot.exists() } returns false
        every { profileSnapshot.id } returns uid
    }

    private companion object {
        const val OWNER_UID = "owner-uid"
        const val FRIEND_UID = "friend-uid"
        const val VALID_CODE = "ABCDEFGH"
    }
}
