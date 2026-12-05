package es.ulpgc.wishlistapp.data.repository

import com.google.firebase.firestore.DocumentSnapshot
import es.ulpgc.wishlistapp.domain.model.Friend
import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftPriority
import es.ulpgc.wishlistapp.domain.model.User
import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.domain.model.WishListVisibility

fun DocumentSnapshot.toUser(): User? {
    if (!exists()) return null
    return User(
        uid = id,
        name = getString("name").orEmpty(),
        username = getString("username").orEmpty(),
        email = getString("email").orEmpty(),
        birthDate = getString("birthDate").orEmpty()
    )
}

fun DocumentSnapshot.toUserProfile(): UserProfile? {
    if (!exists()) return null
    @Suppress("UNCHECKED_CAST")
    val hobbiesList = get("hobbies") as? List<String> ?: emptyList()
    return UserProfile(
        uid = id,
        username = getString("username").orEmpty(),
        name = getString("name").orEmpty(),
        friendCode = getString("friendCode").orEmpty(),
        description = getString("description").orEmpty(),
        avatarId = getString("avatarId") ?: "avatar_default",
        hobbies = hobbiesList,
        shirtSize = getString("shirtSize").orEmpty(),
        pantsSize = getString("pantsSize").orEmpty(),
        shoeSize = getString("shoeSize").orEmpty()
    )
}

fun DocumentSnapshot.toFriend(): Friend? {
    if (!exists()) return null
    return Friend(
        uid = id,
        name = getString("name").orEmpty(),
        username = getString("username").orEmpty(),
        avatarId = getString("avatarId") ?: "avatar_default",
        birthDate = getString("birthDate").orEmpty()
    )
}

fun DocumentSnapshot.toWishList(): WishList? {
    if (!exists()) return null
    val visibilityStr = getString("visibility") ?: WishListVisibility.PUBLIC.name
    val visibility = runCatching { WishListVisibility.valueOf(visibilityStr) }
        .getOrDefault(WishListVisibility.PUBLIC)
    @Suppress("UNCHECKED_CAST")
    val allowedFriends = get("allowedFriendUids") as? List<String> ?: emptyList()

    return WishList(
        id = id,
        userId = getString("userId") ?: getString("ownerUid").orEmpty(),
        name = getString("name").orEmpty(),
        description = getString("description").orEmpty(),
        eventDate = getString("eventDate").orEmpty(),
        itemCount = getLong("itemCount")?.toInt() ?: 0,
        visibility = visibility,
        allowedFriendUids = allowedFriends,
        createdAt = getLong("createdAt") ?: System.currentTimeMillis()
    )
}

fun DocumentSnapshot.toGift(): Gift? {
    if (!exists()) return null
    val priorityStr = getString("priority") ?: GiftPriority.MEDIUM.name
    val priority = runCatching { GiftPriority.valueOf(priorityStr) }
        .getOrDefault(GiftPriority.MEDIUM)

    return Gift(
        id = id,
        listId = getString("listId").orEmpty(),
        name = getString("name").orEmpty(),
        price = getDouble("price") ?: 0.0,
        priority = priority,
        description = getString("description").orEmpty(),
        productUrl = getString("productUrl").orEmpty(),
        imageUrl = getString("imageUrl").orEmpty(),
        createdAt = getLong("createdAt") ?: System.currentTimeMillis()
    )
}
