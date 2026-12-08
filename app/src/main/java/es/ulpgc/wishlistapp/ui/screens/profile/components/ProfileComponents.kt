package es.ulpgc.wishlistapp.ui.screens.profile.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.ulpgc.wishlistapp.domain.model.UserProfile

internal val profileHobbies = listOf(
    "Leer",
    "Música",
    "Cine y series",
    "Videojuegos",
    "Cocina",
    "Viajar",
    "Fotografía",
    "Jardinería",
    "Escritura",
    "Crochet",
    "Pintar",
    "Dibujar",
    "Cerámica",
    "Senderismo",
)

internal val profileShirtSizes = listOf("XS", "S", "M", "L", "XL", "XXL")
internal val profilePantsSizes = (34..56 step 2).map(Int::toString)
internal val profileShoeSizes = (35..48).map(Int::toString)

@Composable
internal fun ProfileReadOnlyDetails(profile: UserProfile) {
    ProfileSection(title = "Descripción") {
        Text(
            text = profile.description.ifBlank { "Sin descripción." },
            style = MaterialTheme.typography.bodyLarge
        )
    }

    ProfileSection(title = "Aficiones") {
        ProfileTagSection(
            options = profileHobbies,
            selectedOptions = profile.hobbies,
            enabled = false,
            onToggle = {}
        )
    }

    ProfileSection(title = "Tallas") {
        ProfileSizeField(
            label = "Camiseta",
            value = profile.shirtSize,
            options = profileShirtSizes,
            enabled = false,
            onValueSelected = {}
        )
        ProfileSizeField(
            label = "Pantalones (EU)",
            value = profile.pantsSize,
            options = profilePantsSizes,
            enabled = false,
            onValueSelected = {}
        )
        ProfileSizeField(
            label = "Zapatos (EU)",
            value = profile.shoeSize,
            options = profileShoeSizes,
            enabled = false,
            onValueSelected = {}
        )
    }
}

@Composable
internal fun ProfileIdentityText(
    username: String,
    name: String
) {
    Text(
        text = username.takeIf(String::isNotBlank)?.let { "@$it" } ?: "Usuario",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
    Text(
        text = name.ifBlank { "Nombre" },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
internal fun ProfileSection(
    title: String,
    contentSpacing: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Column(verticalArrangement = Arrangement.spacedBy(contentSpacing)) {
                content()
            }
        }
    }
}

@Composable
internal fun ProfileTagSection(
    options: List<String>,
    selectedOptions: List<String>,
    enabled: Boolean,
    onToggle: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!enabled && selectedOptions.isEmpty()) {
            Text(
                text = "Sin seleccionar",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (!enabled) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                selectedOptions.chunked(2).forEach { rowOptions ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowOptions.forEach { option ->
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = option,
                                    modifier = Modifier.padding(
                                        horizontal = 12.dp,
                                        vertical = 10.dp
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (rowOptions.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.chunked(2).forEach { rowOptions ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowOptions.forEach { option ->
                            FilterChip(
                                selected = option in selectedOptions,
                                onClick = { onToggle(option) },
                                enabled = enabled,
                                label = {
                                    Text(
                                        text = option,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowOptions.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProfileSizeField(
    label: String,
    value: String,
    options: List<String>,
    enabled: Boolean,
    onValueSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    if (enabled) {
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "$label: ${value.ifBlank { "Sin especificar" }}",
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Sin especificar") },
                    onClick = {
                        expanded = false
                        onValueSelected("")
                    }
                )
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            expanded = false
                            onValueSelected(option)
                        }
                    )
                }
            }
        }
    } else {
        Text(
            text = "$label: ${value.ifBlank { "Sin especificar" }}",
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
