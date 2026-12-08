package es.ulpgc.wishlistapp.ui.screens.wishlistdetail.friend

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import es.ulpgc.wishlistapp.domain.model.Gift
import es.ulpgc.wishlistapp.domain.model.GiftPriority
import es.ulpgc.wishlistapp.domain.model.GiftReservationStatus
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendWishListDetailScreen(
    friendUid: String,
    listId: String,
    viewModel: FriendWishListDetailViewModel,
    onBackClick: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(friendUid, listId) {
        viewModel.initDetail(friendUid, listId)
    }

    LaunchedEffect(state.actionError) {
        state.actionError?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearActionError()
        }
    }

    val wishList = state.wishList
    val error = state.error

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = wishList?.name ?: "Lista del amigo",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                error != null && wishList == null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = error, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { viewModel.retry() }) {
                            Text("Reintentar")
                        }
                    }
                }
                wishList != null -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Tarjeta de información de la lista
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                if (wishList.description.isNotBlank()) {
                                    Text(
                                        text = wishList.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    val formattedDate = wishList.eventDate.ifBlank { "Sin fecha de evento" }
                                    Text(
                                        text = "Fecha del evento: $formattedDate",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        // Sección de Regalos
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (state.gifts.isEmpty()) {
                                Text(
                                    text = "Este amigo aún no ha añadido regalos a esta lista.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        top = 8.dp,
                                        end = 16.dp,
                                        bottom = 16.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(
                                        items = state.gifts,
                                        key = { gift -> gift.id }
                                    ) { gift ->
                                        val reservationStatus = state.reservationMap[gift.id] ?: GiftReservationStatus.AVAILABLE
                                        val isOperating = state.operatingGiftId == gift.id

                                        FriendGiftRow(
                                            gift = gift,
                                            reservationStatus = reservationStatus,
                                            isOperating = isOperating,
                                            onClick = { viewModel.selectGift(gift) },
                                            onReserveClick = { viewModel.reserveGift(gift.id) },
                                            onCancelReservationClick = { viewModel.cancelReservation(gift.id) },
                                            onOpenUrlClick = { url ->
                                                try {
                                                    val formattedUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) {
                                                        "https://$url"
                                                    } else {
                                                        url
                                                    }
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(formattedUrl))
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal de Detalle de Regalo (Modo Lectura)
    state.selectedGift?.let { gift ->
        val reservationStatus = state.reservationMap[gift.id] ?: GiftReservationStatus.AVAILABLE
        val isOperating = state.operatingGiftId == gift.id

        AlertDialog(
            onDismissRequest = { viewModel.selectGift(null) },
            title = { Text(text = gift.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (gift.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = gift.imageUrl,
                            contentDescription = gift.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    if (gift.price > 0.0) {
                        Text(
                            text = "Precio estimado: ${String.format(Locale.getDefault(), "%.2f €", gift.price)}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Prioridad: ", style = MaterialTheme.typography.bodyMedium)
                        val chipColors = when (gift.priority) {
                            GiftPriority.HIGH -> SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                labelColor = MaterialTheme.colorScheme.primary
                            )
                            GiftPriority.MEDIUM -> SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                labelColor = MaterialTheme.colorScheme.primary
                            )
                            GiftPriority.LOW -> SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                labelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                            )
                        }
                        SuggestionChip(
                            onClick = {},
                            label = { Text(gift.priority.label, style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors
                        )
                    }

                    if (gift.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Descripción / Notas:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = gift.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    // Indicador de Reserva en la Modal
                    when (reservationStatus) {
                        GiftReservationStatus.AVAILABLE -> {
                            Button(
                                onClick = { viewModel.reserveGift(gift.id) },
                                enabled = !isOperating,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isOperating) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Reservar regalo")
                                }
                            }
                        }
                        GiftReservationStatus.RESERVED_BY_ME -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "✓ Has reservado este regalo",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    onClick = { viewModel.cancelReservation(gift.id) },
                                    enabled = !isOperating,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (isOperating) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Cancelar mi reserva")
                                    }
                                }
                            }
                        }
                        GiftReservationStatus.RESERVED_BY_OTHER -> {
                            SuggestionChip(
                                onClick = {},
                                label = { Text("No disponible - Reservado por otro amigo") },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (gift.productUrl.isNotBlank()) {
                    Button(
                        onClick = {
                            try {
                                val url = gift.productUrl
                                val formattedUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) {
                                    "https://$url"
                                } else {
                                    url
                                }
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(formattedUrl))
                                context.startActivity(intent)
                            } catch (_: Exception) {
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Ver producto en la web")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.selectGift(null) }) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
private fun FriendGiftRow(
    gift: Gift,
    reservationStatus: GiftReservationStatus,
    isOperating: Boolean,
    onClick: () -> Unit,
    onReserveClick: () -> Unit,
    onCancelReservationClick: () -> Unit,
    onOpenUrlClick: (String) -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Fila Superior: Imagen (opcional) + Información del regalo + Enlace web
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (gift.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = gift.imageUrl,
                        contentDescription = gift.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.size(12.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = gift.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        val chipColors = when (gift.priority) {
                            GiftPriority.HIGH -> SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                labelColor = MaterialTheme.colorScheme.primary
                            )
                            GiftPriority.MEDIUM -> SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                labelColor = MaterialTheme.colorScheme.primary
                            )
                            GiftPriority.LOW -> SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                labelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                            )
                        }
                        SuggestionChip(
                            onClick = {},
                            label = { Text(gift.priority.label, style = MaterialTheme.typography.labelSmall) },
                            colors = chipColors
                        )
                    }

                    if (gift.price > 0.0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = String.format(Locale.getDefault(), "%.2f €", gift.price),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (gift.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = gift.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (gift.productUrl.isNotBlank()) {
                    IconButton(onClick = { onOpenUrlClick(gift.productUrl) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Abrir enlace del producto"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Fila Inferior Dedicada: Botón y Estado de Reserva (Posición fija independiente de la imagen)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isOperating) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    when (reservationStatus) {
                        GiftReservationStatus.AVAILABLE -> {
                            Button(
                                onClick = onReserveClick,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Reservar", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        GiftReservationStatus.RESERVED_BY_ME -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SuggestionChip(
                                    onClick = {},
                                    label = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("Reservado por ti", style = MaterialTheme.typography.labelSmall)
                                        }
                                    },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                TextButton(
                                    onClick = onCancelReservationClick,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(
                                        "Cancelar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        GiftReservationStatus.RESERVED_BY_OTHER -> {
                            SuggestionChip(
                                onClick = {},
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("No disponible", style = MaterialTheme.typography.labelSmall)
                                    }
                                },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
