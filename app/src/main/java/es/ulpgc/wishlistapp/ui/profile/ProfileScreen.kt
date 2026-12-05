package es.ulpgc.wishlistapp.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.wishlistapp.domain.model.EditableProfile
import es.ulpgc.wishlistapp.domain.model.UserProfile
import es.ulpgc.wishlistapp.domain.model.WishList
import es.ulpgc.wishlistapp.ui.components.AvatarOption
import es.ulpgc.wishlistapp.ui.components.AvatarPickerItem
import es.ulpgc.wishlistapp.ui.components.ProfileAvatar
import es.ulpgc.wishlistapp.ui.components.avatarOptions

private val hobbies = listOf(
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

private val shirtSizes = listOf("XS", "S", "M", "L", "XL", "XXL")
private val pantsSizes = (34..56 step 2).map(Int::toString)
private val shoeSizes = (35..48).map(Int::toString)
private const val MAX_VISIBLE_FRIEND_WISHLISTS = 5
private val FRIEND_WISHLIST_CARD_HEIGHT = 72.dp
private val FRIEND_WISHLIST_ITEM_SPACING = 8.dp
private val FRIEND_WISHLIST_PANEL_HEIGHT =
    FRIEND_WISHLIST_CARD_HEIGHT * MAX_VISIBLE_FRIEND_WISHLISTS.toFloat() +
        FRIEND_WISHLIST_ITEM_SPACING * (MAX_VISIBLE_FRIEND_WISHLISTS - 1).toFloat()

@Composable
fun ProfileScreen(viewModel: ProfileViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    when {
        state.isLoading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }

        state.profile == null -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = state.error ?: "No se pudo cargar el perfil.",
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = { viewModel.onEvent(ProfileEvent.RetryLoading) }) {
                Text("Reintentar")
            }
        }

        else -> ProfileContent(
            state = state,
            onEvent = viewModel::onEvent
        )
    }
}

@Composable
fun FriendProfileContent(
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

@Composable
fun ProfileContent(
    state: ProfileState,
    onEvent: (ProfileEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.profile ?: return
    val isEditing = state.isEditing
    val displayedProfile = if (isEditing) {
        state.draft ?: profile.toEditableProfile()
    } else {
        profile.toEditableProfile()
    }
    var menuExpanded by remember { mutableStateOf(false) }
    var showRegenerateConfirmation by remember { mutableStateOf(false) }
    val context = LocalContext.current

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
                    avatarId = displayedProfile.avatarId,
                    modifier = Modifier.size(80.dp)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProfileIdentityText(
                        username = displayedProfile.username,
                        name = displayedProfile.name
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Opciones del perfil")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (isEditing) {
                            DropdownMenuItem(
                                text = { Text("Guardar cambios") },
                                enabled = !state.isSaving,
                                onClick = {
                                    menuExpanded = false
                                    onEvent(ProfileEvent.SaveChanges)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Cancelar edición") },
                                enabled = !state.isSaving,
                                onClick = {
                                    menuExpanded = false
                                    onEvent(ProfileEvent.CancelEditing)
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Editar perfil") },
                                onClick = {
                                    menuExpanded = false
                                    onEvent(ProfileEvent.StartEditing)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (isEditing) {
            ProfileSection(title = "Datos personales") {
                OutlinedTextField(
                    value = displayedProfile.username,
                    onValueChange = { onEvent(ProfileEvent.UsernameChanged(it)) },
                    label = { Text("Nombre de usuario") },
                    singleLine = true,
                    isError = state.usernameError != null,
                    supportingText = state.usernameError?.let { message ->
                        { Text(message) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = displayedProfile.name,
                    onValueChange = { onEvent(ProfileEvent.NameChanged(it)) },
                    label = { Text("Nombre") },
                    singleLine = true,
                    isError = state.nameError != null,
                    supportingText = state.nameError?.let { message ->
                        { Text(message) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            ProfileSection(title = "Avatar") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    avatarOptions.forEach { option ->
                        AvatarPickerItem(
                            option = option,
                            selected = displayedProfile.avatarId == option.id,
                            onClick = { onEvent(ProfileEvent.AvatarChanged(option.id)) }
                        )
                    }
                }
            }
        }

        ProfileSection(title = "Código de amigo", contentSpacing = 4.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = profile.friendCode,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val clipboardManager = context.getSystemService(
                            Context.CLIPBOARD_SERVICE
                        ) as ClipboardManager
                        clipboardManager.setPrimaryClip(
                            ClipData.newPlainText("Código de amigo", profile.friendCode)
                        )
                        Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copiar código de amigo"
                    )
                }
                IconButton(
                    onClick = { showRegenerateConfirmation = true },
                    enabled = !state.isRegeneratingFriendCode && !isEditing
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Regenerar código de amigo"
                    )
                }
                if (state.isRegeneratingFriendCode) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
            Text(
                text = "Comparte este código para que puedan agregarte.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isEditing) {
            EditableProfileDetails(
                profile = displayedProfile,
                onEvent = onEvent
            )
        } else {
            ProfileReadOnlyDetails(profile)
        }

        state.error?.let { error ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = error,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (isEditing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = { onEvent(ProfileEvent.CancelEditing) },
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = { onEvent(ProfileEvent.SaveChanges) },
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Guardar")
                    }
                }
            }
        }
    }

    if (showRegenerateConfirmation) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirmation = false },
            title = { Text("Regenerar código") },
            text = {
                Text("El código actual dejará de funcionar. ¿Quieres generar uno nuevo?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRegenerateConfirmation = false
                        onEvent(ProfileEvent.RegenerateFriendCode)
                    }
                ) {
                    Text("Regenerar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateConfirmation = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun EditableProfileDetails(
    profile: EditableProfile,
    onEvent: (ProfileEvent) -> Unit
) {
    ProfileSection(title = "Descripción") {
        OutlinedTextField(
            value = profile.description,
            onValueChange = { onEvent(ProfileEvent.DescriptionChanged(it)) },
            placeholder = { Text("Cuéntales algo sobre ti") },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                keyboardType = KeyboardType.Text,
                hintLocales = LocaleList(Locale("es"))
            ),
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )
    }

    ProfileSection(title = "Aficiones") {
        ProfileTagSection(
            options = hobbies,
            selectedOptions = profile.hobbies,
            enabled = true,
            onToggle = { onEvent(ProfileEvent.HobbyToggled(it)) }
        )
    }

    ProfileSection(title = "Tallas") {
        ProfileSizeField(
            label = "Camiseta",
            value = profile.shirtSize,
            options = shirtSizes,
            enabled = true,
            onValueSelected = { onEvent(ProfileEvent.ShirtSizeChanged(it)) }
        )
        ProfileSizeField(
            label = "Pantalones (EU)",
            value = profile.pantsSize,
            options = pantsSizes,
            enabled = true,
            onValueSelected = { onEvent(ProfileEvent.PantsSizeChanged(it)) }
        )
        ProfileSizeField(
            label = "Zapatos (EU)",
            value = profile.shoeSize,
            options = shoeSizes,
            enabled = true,
            onValueSelected = { onEvent(ProfileEvent.ShoeSizeChanged(it)) }
        )
    }
}

@Composable
private fun ProfileReadOnlyDetails(profile: UserProfile) {
    ProfileSection(title = "Descripción") {
        Text(
            text = profile.description.ifBlank { "Sin descripción." },
            style = MaterialTheme.typography.bodyLarge
        )
    }

    ProfileSection(title = "Aficiones") {
        ProfileTagSection(
            options = hobbies,
            selectedOptions = profile.hobbies,
            enabled = false,
            onToggle = {}
        )
    }

    ProfileSection(title = "Tallas") {
        ProfileSizeField(
            label = "Camiseta",
            value = profile.shirtSize,
            options = shirtSizes,
            enabled = false,
            onValueSelected = {}
        )
        ProfileSizeField(
            label = "Pantalones (EU)",
            value = profile.pantsSize,
            options = pantsSizes,
            enabled = false,
            onValueSelected = {}
        )
        ProfileSizeField(
            label = "Zapatos (EU)",
            value = profile.shoeSize,
            options = shoeSizes,
            enabled = false,
            onValueSelected = {}
        )
    }
}

@Composable
private fun ProfileIdentityText(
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
private fun ProfileSection(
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
private fun ProfileTagSection(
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
private fun ProfileSizeField(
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

private fun UserProfile.toEditableProfile() = EditableProfile(
    username = username,
    name = name,
    description = description,
    hobbies = hobbies,
    avatarId = avatarId,
    shirtSize = shirtSize,
    pantsSize = pantsSize,
    shoeSize = shoeSize
)
