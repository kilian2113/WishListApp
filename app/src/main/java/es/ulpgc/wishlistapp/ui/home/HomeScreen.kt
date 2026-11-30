package es.ulpgc.wishlistapp.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import es.ulpgc.wishlistapp.ui.components.ProfileAvatar

@Composable
fun HomeScreen(
    userName: String,
    viewModel: HomeViewModel,
    onWishListsClick: () -> Unit,
    onFriendsClick: () -> Unit
) {
    val state by viewModel.state.observeAsState(HomeState())
    val lifecycleOwner = LocalLifecycleOwner.current
    val friendsError = state.friendsError
    val wishListsError = state.wishListsError

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onScreenResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (state.showWelcome) {
            item {
                Text(
                    text = "¡Hola, ${userName.ifBlank { "Usuario" }}!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SummaryCard(
                    count = state.wishListCount,
                    label = "Listas",
                    icon = Icons.Default.CardGiftcard,
                    isLoading = state.isLoadingWishLists,
                    hasError = state.wishListsError != null,
                    onClick = onWishListsClick,
                    modifier = Modifier.weight(1f)
                )
                SummaryCard(
                    count = state.friendCount,
                    label = "Amigos",
                    icon = Icons.Default.Group,
                    isLoading = state.isLoadingFriends,
                    hasError = state.friendsError != null,
                    onClick = onFriendsClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionTitle("Próximos cumpleaños")
        }
        when {
            state.isLoadingFriends -> item { LoadingIndicator() }
            friendsError != null -> item {
                SectionError(
                    message = friendsError,
                    onRetry = { viewModel.onEvent(HomeEvent.RetryLoading) }
                )
            }
            state.upcomingBirthdays.isEmpty() -> item {
                EmptySectionMessage("No hay cumpleaños próximos.")
            }
            else -> items(
                items = state.upcomingBirthdays,
                key = { item -> "birthday-${item.id}" }
            ) { upcomingBirthday ->
                UpcomingItemCard(
                    item = upcomingBirthday,
                    showAvatar = true
                )
            }
        }

        item {
            SectionTitle("Próximos eventos")
        }
        when {
            state.isLoadingWishLists -> item { LoadingIndicator() }
            wishListsError != null -> item {
                SectionError(
                    message = wishListsError,
                    onRetry = { viewModel.onEvent(HomeEvent.RetryLoading) }
                )
            }
            state.upcomingEvents.isEmpty() -> item {
                EmptySectionMessage("No hay eventos próximos en tus listas.")
            }
            else -> items(
                items = state.upcomingEvents,
                key = { item -> "event-${item.id}" }
            ) { upcomingEvent ->
                UpcomingItemCard(
                    item = upcomingEvent,
                    showAvatar = false
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(
    count: Int,
    label: String,
    icon: ImageVector,
    isLoading: Boolean,
    hasError: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                when {
                    isLoading -> CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp
                    )
                    hasError -> Text(
                        text = "—",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    else -> Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(label, style = MaterialTheme.typography.titleMedium)
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun LoadingIndicator() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun SectionError(
    message: String,
    onRetry: () -> Unit
) {
    Column {
        Text(message, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry) {
            Text("Reintentar")
        }
    }
}

@Composable
private fun EmptySectionMessage(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun UpcomingItemCard(
    item: UpcomingHomeItem,
    showAvatar: Boolean
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showAvatar && item.avatarId != null) {
                ProfileAvatar(
                    avatarId = item.avatarId,
                    modifier = Modifier.size(36.dp)
                )
            } else {
                Spacer(modifier = Modifier.size(36.dp))
            }
            Text(
                text = item.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = item.dateLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
