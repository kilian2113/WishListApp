package es.ulpgc.wishlistapp.data.mapper

import com.google.firebase.firestore.DocumentSnapshot
import es.ulpgc.wishlistapp.domain.model.GiftPriority
import es.ulpgc.wishlistapp.domain.model.WishListVisibility
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirestoreMapperTest {

    @Test
    fun `toUser returns null if document does not exist`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns false
        assertNull(doc.toUser())
    }

    @Test
    fun `toUser correctly maps data`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns true
        every { doc.id } returns "user1"
        every { doc.getString("name") } returns "John"
        every { doc.getString("username") } returns "john_doe"
        every { doc.getString("email") } returns "john@example.com"
        every { doc.getString("birthDate") } returns "01/01/2000"

        val user = doc.toUser()!!

        assertEquals("user1", user.uid)
        assertEquals("John", user.name)
        assertEquals("john_doe", user.username)
        assertEquals("john@example.com", user.email)
        assertEquals("01/01/2000", user.birthDate)
    }

    @Test
    fun `toUserProfile returns null if document does not exist`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns false
        assertNull(doc.toUserProfile())
    }

    @Test
    fun `toUserProfile correctly maps data with hobbies and avatar`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns true
        every { doc.id } returns "user1"
        every { doc.getString("username") } returns "john_doe"
        every { doc.getString("name") } returns "John"
        every { doc.getString("friendCode") } returns "ABC12345"
        every { doc.getString("description") } returns "Hello"
        every { doc.getString("avatarId") } returns "avatar1"
        every { doc.get("hobbies") } returns listOf("Reading")
        every { doc.getString("shirtSize") } returns "M"
        every { doc.getString("pantsSize") } returns "32"
        every { doc.getString("shoeSize") } returns "10"

        val profile = doc.toUserProfile()!!

        assertEquals("user1", profile.uid)
        assertEquals("john_doe", profile.username)
        assertEquals("John", profile.name)
        assertEquals("ABC12345", profile.friendCode)
        assertEquals("Hello", profile.description)
        assertEquals(listOf("Reading"), profile.hobbies)
        assertEquals("avatar1", profile.avatarId)
        assertEquals("M", profile.shirtSize)
        assertEquals("32", profile.pantsSize)
        assertEquals("10", profile.shoeSize)
    }

    @Test
    fun `toUserProfile uses default values for null fields`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns true
        every { doc.id } returns "user1"
        every { doc.getString(any()) } returns null
        every { doc.get(any<String>()) } returns null

        val profile = doc.toUserProfile()!!

        assertEquals("user1", profile.uid)
        assertEquals("", profile.username)
        assertEquals("", profile.name)
        assertEquals("", profile.friendCode)
        assertEquals("", profile.description)
        assertEquals(emptyList<String>(), profile.hobbies)
        assertEquals("avatar_default", profile.avatarId)
        assertEquals("", profile.shirtSize)
        assertEquals("", profile.pantsSize)
        assertEquals("", profile.shoeSize)
    }

    @Test
    fun `toFriend returns null if document does not exist`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns false
        assertNull(doc.toFriend())
    }

    @Test
    fun `toFriend correctly maps data`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns true
        every { doc.id } returns "user1"
        every { doc.getString("name") } returns "John"
        every { doc.getString("username") } returns "john_doe"
        every { doc.getString("avatarId") } returns "avatar1"
        every { doc.getString("birthDate") } returns "01/01/2000"

        val friend = doc.toFriend()!!

        assertEquals("user1", friend.uid)
        assertEquals("John", friend.name)
        assertEquals("john_doe", friend.username)
        assertEquals("avatar1", friend.avatarId)
        assertEquals("01/01/2000", friend.birthDate)
    }

    @Test
    fun `toWishList returns null if document does not exist`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns false
        assertNull(doc.toWishList())
    }

    @Test
    fun `toWishList correctly maps data`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns true
        every { doc.id } returns "list1"
        every { doc.getString("userId") } returns "user1"
        every { doc.getString("ownerUid") } returns null
        every { doc.getString("name") } returns "My List"
        every { doc.getString("description") } returns "Desc"
        every { doc.getString("eventDate") } returns "12/12/2025"
        every { doc.getLong("itemCount") } returns 5L
        every { doc.getString("visibility") } returns "PUBLIC"
        every { doc.get("allowedFriendUids") } returns listOf("friend1")
        every { doc.getLong("createdAt") } returns 1000L

        val wishList = doc.toWishList()!!

        assertEquals("list1", wishList.id)
        assertEquals("user1", wishList.userId)
        assertEquals("My List", wishList.name)
        assertEquals("Desc", wishList.description)
        assertEquals("12/12/2025", wishList.eventDate)
        assertEquals(5, wishList.itemCount)
        assertEquals(WishListVisibility.PUBLIC, wishList.visibility)
        assertEquals(listOf("friend1"), wishList.allowedFriendUids)
        assertEquals(1000L, wishList.createdAt)
    }

    @Test
    fun `toWishList falls back to ownerUid if userId is missing`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns true
        every { doc.id } returns "list1"
        every { doc.getString("userId") } returns null
        every { doc.getString("ownerUid") } returns "owner1"
        every { doc.getString("name") } returns null
        every { doc.getString("description") } returns null
        every { doc.getString("eventDate") } returns null
        every { doc.getLong("itemCount") } returns null
        every { doc.getString("visibility") } returns null
        every { doc.get("allowedFriendUids") } returns null
        every { doc.getLong("createdAt") } returns null

        val wishList = doc.toWishList()!!
        assertEquals("owner1", wishList.userId)
        assertEquals(WishListVisibility.PUBLIC, wishList.visibility)
        assertEquals(0, wishList.itemCount)
    }

    @Test
    fun `toGift returns null if document does not exist`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns false
        assertNull(doc.toGift())
    }

    @Test
    fun `toGift correctly maps data`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns true
        every { doc.id } returns "gift1"
        every { doc.getString("listId") } returns "list1"
        every { doc.getString("name") } returns "Gift Name"
        every { doc.getDouble("price") } returns 15.5
        every { doc.getString("priority") } returns "HIGH"
        every { doc.getString("description") } returns "Gift Desc"
        every { doc.getString("productUrl") } returns "http://url"
        every { doc.getString("imageUrl") } returns "http://img"
        every { doc.getLong("createdAt") } returns 2000L

        val gift = doc.toGift()!!

        assertEquals("gift1", gift.id)
        assertEquals("list1", gift.listId)
        assertEquals("Gift Name", gift.name)
        assertEquals(15.5, gift.price, 0.0)
        assertEquals(GiftPriority.HIGH, gift.priority)
        assertEquals("Gift Desc", gift.description)
        assertEquals("http://url", gift.productUrl)
        assertEquals("http://img", gift.imageUrl)
        assertEquals(2000L, gift.createdAt)
    }

    @Test
    fun `toGift uses default values for null fields`() {
        val doc = mockk<DocumentSnapshot>()
        every { doc.exists() } returns true
        every { doc.id } returns "gift1"
        every { doc.getString(any()) } returns null
        every { doc.getDouble(any()) } returns null
        every { doc.getLong(any()) } returns null

        val gift = doc.toGift()!!

        assertEquals("gift1", gift.id)
        assertEquals("", gift.listId)
        assertEquals("", gift.name)
        assertEquals(0.0, gift.price, 0.0)
        assertEquals(GiftPriority.MEDIUM, gift.priority)
    }
}
