package es.ulpgc.wishlistapp.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Transaction
import es.ulpgc.wishlistapp.domain.error.CannotCancelAnotherUsersReservationException
import es.ulpgc.wishlistapp.domain.error.GiftAlreadyReservedByYouException
import es.ulpgc.wishlistapp.domain.error.GiftReservedByAnotherUserException
import es.ulpgc.wishlistapp.domain.error.OwnListReservationNotAllowedException
import es.ulpgc.wishlistapp.domain.error.ReservationNotFoundException
import es.ulpgc.wishlistapp.domain.error.UserNotAuthenticatedException
import es.ulpgc.wishlistapp.domain.model.GiftReservation
import es.ulpgc.wishlistapp.util.completeTransactionImmediately
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReservationRepositoryImplTest {

    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var currentUser: FirebaseUser
    private lateinit var reservationsCollection: CollectionReference
    private lateinit var repository: ReservationRepositoryImpl

    @Before
    fun setUp() {
        firebaseAuth = mockk()
        firestore = mockk()
        currentUser = mockk()
        reservationsCollection = mockk()

        every { firebaseAuth.currentUser } returns currentUser
        every { currentUser.uid } returns CURRENT_USER_UID
        every { firestore.collection("reservations") } returns reservationsCollection

        repository = ReservationRepositoryImpl(firebaseAuth, firestore)
    }

    @Test
    fun reserveGiftWithoutSessionFails() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.reserveGift(OWNER_UID, LIST_ID, GIFT_ID)

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
    }

    @Test
    fun reserveGiftOnOwnListFails() = runTest {
        val result = repository.reserveGift(CURRENT_USER_UID, LIST_ID, GIFT_ID)

        assertTrue(result.exceptionOrNull() is OwnListReservationNotAllowedException)
    }

    @Test
    fun reserveGiftAlreadyReservedByYouFails() = runTest {
        val transaction = mockk<Transaction>()
        val reservationRef = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()

        every { reservationsCollection.document(GIFT_ID) } returns reservationRef
        every { transaction.get(reservationRef) } returns snapshot
        every { snapshot.exists() } returns true
        every { snapshot.getString("reserverUid") } returns CURRENT_USER_UID
        firestore.completeTransactionImmediately(transaction)

        val result = repository.reserveGift(OWNER_UID, LIST_ID, GIFT_ID)

        assertTrue(result.exceptionOrNull() is GiftAlreadyReservedByYouException)
    }

    @Test
    fun reserveGiftAlreadyReservedByAnotherUserFails() = runTest {
        val transaction = mockk<Transaction>()
        val reservationRef = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()

        every { reservationsCollection.document(GIFT_ID) } returns reservationRef
        every { transaction.get(reservationRef) } returns snapshot
        every { snapshot.exists() } returns true
        every { snapshot.getString("reserverUid") } returns "other-user-uid"
        firestore.completeTransactionImmediately(transaction)

        val result = repository.reserveGift(OWNER_UID, LIST_ID, GIFT_ID)

        assertTrue(result.exceptionOrNull() is GiftReservedByAnotherUserException)
    }

    @Test
    fun reserveGiftSuccessCreatesReservationInTransaction() = runTest {
        val transaction = mockk<Transaction>()
        val reservationRef = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()

        every { reservationsCollection.document(GIFT_ID) } returns reservationRef
        every { transaction.get(reservationRef) } returns snapshot
        every { snapshot.exists() } returns false
        every { transaction.set(reservationRef, any<Any>()) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.reserveGift(OWNER_UID, LIST_ID, GIFT_ID)

        assertTrue(result.isSuccess)
        val dataSlot = slot<Any>()
        verify(exactly = 1) { transaction.set(reservationRef, capture(dataSlot)) }
        assertTrue(dataSlot.captured is HashMap<*, *>)
        val map = dataSlot.captured as HashMap<*, *>
        assertEquals(GIFT_ID, map["giftId"])
        assertEquals(LIST_ID, map["listId"])
        assertEquals(OWNER_UID, map["ownerUid"])
        assertEquals(CURRENT_USER_UID, map["reserverUid"])
    }

    @Test
    fun cancelReservationWithoutSessionFails() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.cancelReservation(GIFT_ID)

        assertTrue(result.exceptionOrNull() is UserNotAuthenticatedException)
    }

    @Test
    fun cancelReservationNotFoundFails() = runTest {
        val transaction = mockk<Transaction>()
        val reservationRef = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()

        every { reservationsCollection.document(GIFT_ID) } returns reservationRef
        every { transaction.get(reservationRef) } returns snapshot
        every { snapshot.exists() } returns false
        firestore.completeTransactionImmediately(transaction)

        val result = repository.cancelReservation(GIFT_ID)

        assertTrue(result.exceptionOrNull() is ReservationNotFoundException)
    }

    @Test
    fun cancelReservationOfAnotherUserFails() = runTest {
        val transaction = mockk<Transaction>()
        val reservationRef = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()

        every { reservationsCollection.document(GIFT_ID) } returns reservationRef
        every { transaction.get(reservationRef) } returns snapshot
        every { snapshot.exists() } returns true
        every { snapshot.getString("reserverUid") } returns "other-user-uid"
        firestore.completeTransactionImmediately(transaction)

        val result = repository.cancelReservation(GIFT_ID)

        assertTrue(result.exceptionOrNull() is CannotCancelAnotherUsersReservationException)
    }

    @Test
    fun cancelReservationSuccessDeletesReservationInTransaction() = runTest {
        val transaction = mockk<Transaction>()
        val reservationRef = mockk<DocumentReference>()
        val snapshot = mockk<DocumentSnapshot>()

        every { reservationsCollection.document(GIFT_ID) } returns reservationRef
        every { transaction.get(reservationRef) } returns snapshot
        every { snapshot.exists() } returns true
        every { snapshot.getString("reserverUid") } returns CURRENT_USER_UID
        every { transaction.delete(reservationRef) } returns transaction
        firestore.completeTransactionImmediately(transaction)

        val result = repository.cancelReservation(GIFT_ID)

        assertTrue(result.isSuccess)
        verify(exactly = 1) { transaction.delete(reservationRef) }
    }

    @Test
    fun observeReservationsForListEmitsMappedReservations() = runTest(UnconfinedTestDispatcher()) {
        val query = mockk<Query>()
        val registration = mockk<ListenerRegistration>(relaxed = true)
        val listenerSlot = slot<EventListener<QuerySnapshot>>()

        every { reservationsCollection.whereEqualTo("listId", LIST_ID) } returns query
        every { query.addSnapshotListener(capture(listenerSlot)) } returns registration

        val results = mutableListOf<List<GiftReservation>>()
        val job = launch {
            repository.observeReservationsForList(LIST_ID).collect { results.add(it) }
        }

        val snapshot = mockk<QuerySnapshot>()
        val doc = mockk<DocumentSnapshot>()
        every { snapshot.documents } returns listOf(doc)
        every { doc.getString("giftId") } returns GIFT_ID
        every { doc.getString("listId") } returns LIST_ID
        every { doc.getString("ownerUid") } returns OWNER_UID
        every { doc.getString("reserverUid") } returns "friend-1"
        every { doc.getLong("reservedAt") } returns 123456L

        listenerSlot.captured.onEvent(snapshot, null)

        assertEquals(1, results.size)
        val reservations = results.first()
        assertEquals(1, reservations.size)
        assertEquals(GIFT_ID, reservations.first().giftId)
        assertEquals("friend-1", reservations.first().reserverUid)
        assertEquals(123456L, reservations.first().reservedAt)

        job.cancel()
        verify(exactly = 1) { registration.remove() }
    }

    @Test
    fun observeMyReservationsWithoutSessionEmitsEmptyListAndCloses() = runTest {
        every { firebaseAuth.currentUser } returns null

        val result = repository.observeMyReservations().toList()

        assertEquals(listOf(emptyList<GiftReservation>()), result)
    }

    @Test
    fun observeMyReservationsEmitsUserReservations() = runTest(UnconfinedTestDispatcher()) {
        val query = mockk<Query>()
        val registration = mockk<ListenerRegistration>(relaxed = true)
        val listenerSlot = slot<EventListener<QuerySnapshot>>()

        every { reservationsCollection.whereEqualTo("reserverUid", CURRENT_USER_UID) } returns query
        every { query.addSnapshotListener(capture(listenerSlot)) } returns registration

        val results = mutableListOf<List<GiftReservation>>()
        val job = launch {
            repository.observeMyReservations().collect { results.add(it) }
        }

        val snapshot = mockk<QuerySnapshot>()
        val doc = mockk<DocumentSnapshot>()
        every { snapshot.documents } returns listOf(doc)
        every { doc.getString("giftId") } returns GIFT_ID
        every { doc.getString("listId") } returns LIST_ID
        every { doc.getString("ownerUid") } returns OWNER_UID
        every { doc.getString("reserverUid") } returns CURRENT_USER_UID
        every { doc.getLong("reservedAt") } returns 9999L

        listenerSlot.captured.onEvent(snapshot, null)

        assertEquals(1, results.size)
        val reservations = results.first()
        assertEquals(1, reservations.size)
        assertEquals(CURRENT_USER_UID, reservations.first().reserverUid)

        job.cancel()
        verify(exactly = 1) { registration.remove() }
    }

    private companion object {
        const val CURRENT_USER_UID = "current-user-uid"
        const val OWNER_UID = "owner-uid"
        const val LIST_ID = "list-id"
        const val GIFT_ID = "gift-id"
    }
}