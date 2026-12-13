package es.ulpgc.wishlistapp.ui.screens.profile.friend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.ui.components.ProfileAvatar
import es.ulpgc.wishlistapp.ui.screens.profile.components.ProfileIdentityText
import es.ulpgc.wishlistapp.ui.screens.profile.components.ProfileReadOnlyDetails
import es.ulpgc.wishlistapp.ui.screens.profile.components.ProfileSection

private const val MAX_VISIBLE_FRIEND_WISHLISTS = 5
private val FRIEND_WISHLIST_CARD_HEIGHT = 72.dp
private val FRIEND_WISHLIST_ITEM_SPACING = 8.dp
private val FRIEND_WISHLIST_PANEL_HEIGHT =
    FRIEND_WISHLIST_CARD_HEIGHT * MAX_VISIBLE_FRIEND_WISHLISTS.toFloat() +
        FRIEND_WISHLIST_ITEM_SPACING * (MAX_VISIBLE_FRIEND_WISHLISTS - 1).toFloat()

@Composable
internal fun FriendProfileContent(
    profile: UserProfile,
    wishLists: List<WishList> = emptyList(),
    isLoadingLists: Boolean = false,
    onWishListClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(
                    avatarId = profile.avatarId,
                    modifier = Modifier.size(80.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProfileIdentityText(
                        username = profile.username,
                        name = profile.name
                    )
                }
            }
        }

        ProfileReadOnlyDetails(profile)

        ProfileSection(title = "Listas de deseos") {
            when {
                isLoadingLists -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                wishLists.isEmpty() -> {
                    Text(
                        text = "Este amigo aún no tiene listas creadas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> FriendWishLists(
                    wishLists = wishLists,
                    onWishListClick = onWishListClick
                )
            }
        }
    }
}

@Composable
private fun FriendWishLists(
    wishLists: List<WishList>,
    onWishListClick: (String) -> Unit
) {
    if (wishLists.size > MAX_VISIBLE_FRIEND_WISHLISTS) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(FRIEND_WISHLIST_PANEL_HEIGHT),
            verticalArrangement = Arrangement.spacedBy(FRIEND_WISHLIST_ITEM_SPACING)
        ) {
            items(
                items = wishLists,
                key = WishList::id
            ) { wishList ->
                FriendWishListCard(
                    wishList = wishList,
                    onClick = { onWishListClick(wishList.id) }
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(FRIEND_WISHLIST_ITEM_SPACING)
        ) {
            wishLists.forEach { wishList ->
                FriendWishListCard(
                    wishList = wishList,
                    onClick = { onWishListClick(wishList.id) }
                )
            }
        }
    }
}

@Composable
private fun FriendWishListCard(
    wishList: WishList,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(FRIEND_WISHLIST_CARD_HEIGHT),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = wishList.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (wishList.itemCount == 1) {
                        "1 elemento"
                    } else {
                        "${wishList.itemCount} elementos"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (wishList.description.isNotBlank()) {
                Text(
                    text = wishList.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
