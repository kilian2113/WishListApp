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
import es.ulpgc.wishlistapp.domain.error.BackendPermissionDeniedException
import es.ulpgc.wishlistapp.domain.error.NoInternetException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.error.WishListNotFoundException
import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftPriority
import es.ulpgc.wishlistapp.domain.model.WishListVisibility
import es.ulpgc.wishlistapp.util.completeTransactionImmediately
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
class WishListRepositoryImplTest {

    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var connectivityChecker: NetworkConnectivityChecker
    private lateinit var currentUser: FirebaseUser
    private lateinit var usersCollection: CollectionReference
    private lateinit var userDoc: DocumentReference
    private lateinit var wishListsCollection: CollectionReference
    private lateinit var wishListsQuery: Query

    private lateinit var repository: WishListRepositoryImpl

    @Before
    fun setUp() {
        firebaseAuth = mockk()
        firestore = mockk()
        connectivityChecker = mockk()
        currentUser = mockk()
        usersCollection = mockk()
        userDoc = mockk()
        wishListsCollection = mockk()
        wishListsQuery = mockk()

        every { firebaseAuth.currentUser } returns currentUser
        every { currentUser.uid } returns MY_UID
        every { connectivityChecker.hasValidatedInternetConnection() } returns true
        every { firestore.collection("users") } returns usersCollection
        every { usersCollection.document(MY_UID) } returns userDoc
        every { userDoc.collection("wishlists") } returns wishListsCollection
        every {
            wishListsCollection.orderBy("createdAt", Query.Direction.DESCENDING)
        } returns wishListsQuery

        repository = WishListRepositoryImpl(firebaseAuth, firestore, connectivityChecker)
    }

    @Test
    fun loadWishListsWithoutSessionReturnsUnauthenticated() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.loadWishLists()

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
    }

    @Test
    fun loadWishListsSuccessReturnsMappedWishLists() = runTest {
        val querySnapshot = mockk<QuerySnapshot>()
        val docSnapshot = mockk<DocumentSnapshot>()

        every { wishListsQuery.get() } returns successTask(querySnapshot)
        every { querySnapshot.documents } returns listOf(docSnapshot)
        every { docSnapshot.exists() } returns true
        every { docSnapshot.id } returns "list-1"
        every { docSnapshot.getString("userId") } returns MY_UID
        every { docSnapshot.getString("ownerUid") } returns null
        every { docSnapshot.getString("name") } returns "Mis Regalos"
        every { docSnapshot.getString("description") } returns "Mi descripción"
        every { docSnapshot.getString("eventDate") } returns "2026-12-25"
        every { docSnapshot.getLong("itemCount") } returns 3L
        every { docSnapshot.getString("visibility") } returns "PUBLIC"
        every { docSnapshot.get("allowedFriendUids") } returns emptyList<String>()
        every { docSnapshot.getLong("createdAt") } returns 1000L

        val result = repository.loadWishLists()

        assertTrue(result.isSuccess)
        val wishLists = result.getOrThrow()
        assertEquals(1, wishLists.size)
        assertEquals("list-1", wishLists.first().id)
        assertEquals("Mis Regalos", wishLists.first().name)
    }

    @Test
    fun createWishListWithoutInternetReturnsNoInternet() = runTest {
        every { connectivityChecker.hasValidatedInternetConnection() } returns false

        val result = repository.createWishList("Lista", "Desc")

        assertTrue(result.exceptionOrNull() is NoInternetException)
    }

    @Test
    fun createWishListWithoutSessionReturnsUnauthenticated() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.createWishList("Lista", "Desc")

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
    }

    @Test
    fun createWishListSuccessCreatesDocumentInTransaction() = runTest {
        val transaction = mockk<Transaction>()
        val newDocRef = mockk<DocumentReference>()

        every { wishListsCollection.document() } returns newDocRef
        every { newDocRef.id } returns "new-list-id"
        every { transaction.set(newDocRef, any<Any>()) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.createWishList(
            name = "Nueva Lista",
            description = "Descripción",
            visibility = WishListVisibility.PUBLIC,
            allowedFriendUids = emptyList()
        )

        assertTrue(result.isSuccess)
        val created = result.getOrThrow()
        assertEquals("new-list-id", created.id)
        assertEquals("Nueva Lista", created.name)

        val dataSlot = slot<Any>()
        verify(exactly = 1) { transaction.set(newDocRef, capture(dataSlot)) }
        assertTrue(dataSlot.captured is HashMap<*, *>)
        val map = dataSlot.captured as HashMap<*, *>
        assertEquals("new-list-id", map["id"])
        assertEquals("Nueva Lista", map["name"])
    }

    @Test
    fun deleteWishListWithoutInternetReturnsNoInternet() = runTest {
        every { connectivityChecker.hasValidatedInternetConnection() } returns false

        val result = repository.deleteWishList("list-id")

        assertTrue(result.exceptionOrNull() is NoInternetException)
    }

    @Test
    fun deleteWishListSuccessDeletesDocument() = runTest {
        val listDocRef = mockk<DocumentReference>()
        every { wishListsCollection.document("list-id") } returns listDocRef
        every { listDocRef.delete() } returns successTask(null)

        val result = repository.deleteWishList("list-id")

        assertTrue(result.isSuccess)
        verify(exactly = 1) { listDocRef.delete() }
    }

    @Test
    fun getUserWishListNotFoundThrowsWishListNotFoundException() = runTest {
        val otherUserDoc = mockk<DocumentReference>()
        val otherWishlistsColl = mockk<CollectionReference>()
        val listDocRef = mockk<DocumentReference>()
        val docSnapshot = mockk<DocumentSnapshot>()

        every { usersCollection.document("other-uid") } returns otherUserDoc
        every { otherUserDoc.collection("wishlists") } returns otherWishlistsColl
        every { otherWishlistsColl.document("list-id") } returns listDocRef
        every { listDocRef.get() } returns successTask(docSnapshot)
        every { docSnapshot.exists() } returns false

        val result = repository.getUserWishList("other-uid", "list-id")

        assertTrue(result.exceptionOrNull() is WishListNotFoundException)
    }

    @Test
    fun getUserWishListPrivateFriendsWithoutPermissionThrowsPermissionDenied() = runTest {
        val otherUserDoc = mockk<DocumentReference>()
        val otherWishlistsColl = mockk<CollectionReference>()
        val listDocRef = mockk<DocumentReference>()
        val docSnapshot = mockk<DocumentSnapshot>()

        every { usersCollection.document("other-uid") } returns otherUserDoc
        every { otherUserDoc.collection("wishlists") } returns otherWishlistsColl
        every { otherWishlistsColl.document("list-id") } returns listDocRef
        every { listDocRef.get() } returns successTask(docSnapshot)
        every { docSnapshot.exists() } returns true
        every { docSnapshot.id } returns "list-id"
        every { docSnapshot.getString("userId") } returns "other-uid"
        every { docSnapshot.getString("ownerUid") } returns null
        every { docSnapshot.getString("name") } returns "Lista Privada"
        every { docSnapshot.getString("description") } returns ""
        every { docSnapshot.getString("eventDate") } returns ""
        every { docSnapshot.getLong("itemCount") } returns 0L
        every { docSnapshot.getString("visibility") } returns "PRIVATE_FRIENDS"
        every { docSnapshot.get("allowedFriendUids") } returns listOf("friend-2") // Yo NO estoy en la lista
        every { docSnapshot.getLong("createdAt") } returns 1000L

        val result = repository.getUserWishList("other-uid", "list-id")

        assertTrue(result.exceptionOrNull() is BackendPermissionDeniedException)
    }

    @Test
    fun getUserWishListPrivateFriendsWithPermissionReturnsWishList() = runTest {
        val otherUserDoc = mockk<DocumentReference>()
        val otherWishlistsColl = mockk<CollectionReference>()
        val listDocRef = mockk<DocumentReference>()
        val docSnapshot = mockk<DocumentSnapshot>()

        every { usersCollection.document("other-uid") } returns otherUserDoc
        every { otherUserDoc.collection("wishlists") } returns otherWishlistsColl
        every { otherWishlistsColl.document("list-id") } returns listDocRef
        every { listDocRef.get() } returns successTask(docSnapshot)
        every { docSnapshot.exists() } returns true
        every { docSnapshot.id } returns "list-id"
        every { docSnapshot.getString("userId") } returns "other-uid"
        every { docSnapshot.getString("ownerUid") } returns null
        every { docSnapshot.getString("name") } returns "Lista Privada Compartida"
        every { docSnapshot.getString("description") } returns ""
        every { docSnapshot.getString("eventDate") } returns ""
        every { docSnapshot.getLong("itemCount") } returns 0L
        every { docSnapshot.getString("visibility") } returns "PRIVATE_FRIENDS"
        every { docSnapshot.get("allowedFriendUids") } returns listOf(MY_UID) // Yo estoy permitido
        every { docSnapshot.getLong("createdAt") } returns 1000L

        val result = repository.getUserWishList("other-uid", "list-id")

        assertTrue(result.isSuccess)
        assertEquals("Lista Privada Compartida", result.getOrThrow().name)
    }

    @Test
    fun createGiftSuccessAddsGiftAndIncrementsItemCountInTransaction() = runTest {
        val transaction = mockk<Transaction>()
        val listDocRef = mockk<DocumentReference>()
        val giftsColl = mockk<CollectionReference>()
        val giftDocRef = mockk<DocumentReference>()

        every { wishListsCollection.document("list-id") } returns listDocRef
        every { listDocRef.collection("gifts") } returns giftsColl
        every { giftsColl.document() } returns giftDocRef
        every { giftDocRef.id } returns "gift-123"

        every { transaction.set(giftDocRef, any<Any>()) } returns transaction
        every { transaction.update(listDocRef, "itemCount", any()) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val giftToCreate = Gift(
            id = "",
            listId = "list-id",
            name = "Zapatillas",
            price = 50.0,
            priority = GiftPriority.HIGH,
            description = "Talla 42",
            productUrl = "",
            imageUrl = ""
        )

        val result = repository.createGift("list-id", giftToCreate)

        assertTrue(result.isSuccess)
        val createdGift = result.getOrThrow()
        assertEquals("gift-123", createdGift.id)
        assertEquals("Zapatillas", createdGift.name)

        verify(exactly = 1) { transaction.set(giftDocRef, any<Any>()) }
        verify(exactly = 1) { transaction.update(listDocRef, "itemCount", any()) }
    }

    @Test
    fun deleteGiftSuccessRemovesGiftAndDecrementsItemCountInTransaction() = runTest {
        val transaction = mockk<Transaction>()
        val listDocRef = mockk<DocumentReference>()
        val giftsColl = mockk<CollectionReference>()
        val giftDocRef = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()

        every { wishListsCollection.document("list-id") } returns listDocRef
        every { listDocRef.collection("gifts") } returns giftsColl
        every { giftsColl.document("gift-123") } returns giftDocRef
        every { transaction.get(giftDocRef) } returns snapshot
        every { snapshot.exists() } returns true

        every { transaction.delete(giftDocRef) } returns transaction
        every { transaction.update(listDocRef, "itemCount", any()) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.deleteGift("list-id", "gift-123")

        assertTrue(result.isSuccess)
        verify(exactly = 1) { transaction.delete(giftDocRef) }
        verify(exactly = 1) { transaction.update(listDocRef, "itemCount", any()) }
    }

    private companion object {
        const val MY_UID = "my-uid"
    }
}