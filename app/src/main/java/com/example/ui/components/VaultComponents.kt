package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AlbumSummary
import com.example.data.local.MediaType
import com.example.data.local.VaultItemEntity
import com.example.media.VaultImageRequest
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepBronzeGold
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnyxBorder
import com.example.ui.theme.OnyxElevated
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.SmokedGraphite
import com.example.ui.theme.VaultCrimson
import java.util.Locale

@Composable
fun ObsidianCard(
    modifier: Modifier = Modifier,
    goldHighlight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = SmokedGraphite,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = if (goldHighlight) {
                    listOf(ChampagneGold.copy(alpha = 0.65f), GoldBorder, OnyxBorder)
                } else {
                    listOf(OnyxBorder, OnyxBorder.copy(alpha = 0.45f))
                }
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

@Composable
fun GoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGold,
            contentColor = ObsidianVoid,
            disabledContainerColor = OnyxElevated,
            disabledContentColor = PlatinumMuted
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
fun VaultMediaThumbnailCard(
    item: VaultItemEntity,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = OnyxElevated,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) LiquidGold else OnyxBorder
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = VaultImageRequest(itemId = item.id, thumbnailOnly = true),
                contentDescription = item.displayName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianVoid.copy(alpha = 0f),
                                ObsidianVoid.copy(alpha = 0.88f)
                            )
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.mediaType == MediaType.VIDEO && item.durationMs > 0L) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formatDuration(item.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidGold
                        )
                    }
                }
            }

            if (item.mediaType == MediaType.VIDEO) {
                Icon(
                    imageVector = Icons.Filled.PlayCircleFilled,
                    contentDescription = "Encrypted Video",
                    tint = LiquidGold.copy(alpha = 0.92f),
                    modifier = Modifier
                        .size(40.dp)
                        .align(Alignment.Center)
                )
            }

            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) ObsidianVoid else ObsidianVoid.copy(alpha = 0.6f))
                        .border(1.5.dp, if (isSelected) LiquidGold else IvoryText, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Selected",
                            tint = LiquidGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianVoid.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (item.isFavorite) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianVoid.copy(alpha = 0.72f))
                                .padding(horizontal = 5.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Starred",
                                tint = LiquidGold,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RenameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = IvoryText,
        textContentColor = PlatinumMuted,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name") },
                colors = vaultTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_input_field")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGold,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier.testTag("rename_confirm_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PlatinumMuted)
            }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = IvoryText,
        textContentColor = PlatinumMuted,
        title = {
            Text(
                text = if (count == 1) "Delete Encrypted File?" else "Delete $count Encrypted Files?",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = "This permanently shreds the encrypted copy inside Shadow Vault. Original gallery files remain untouched.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = IvoryText
                ),
                modifier = Modifier.testTag("delete_confirm_button")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PlatinumMuted)
            }
        }
    )
}

@Composable
fun RestoreConfirmDialog(
    itemName: String,
    onDismiss: () -> Unit,
    onConfirm: (deleteFromVault: Boolean) -> Unit
) {
    var removeFromVault by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = IvoryText,
        textContentColor = PlatinumMuted,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Restore,
                contentDescription = null,
                tint = ChampagneGold,
                modifier = Modifier.size(30.dp)
            )
        },
        title = { Text("Restore to Gallery?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "\"$itemName\" will be decrypted and exported back to your device Gallery.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { removeFromVault = !removeFromVault }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = removeFromVault,
                        onCheckedChange = { removeFromVault = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = ChampagneGold,
                            checkmarkColor = ObsidianVoid,
                            uncheckedColor = PlatinumMuted
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Remove encrypted copy from Shadow Vault after restore",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IvoryText
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(removeFromVault) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGold,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier.testTag("restore_confirm_button")
            ) {
                Text("Restore")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PlatinumMuted)
            }
        }
    )
}

@Composable
fun MoveToAlbumDialog(
    albums: List<AlbumSummary>,
    currentAlbumId: String?,
    onDismiss: () -> Unit,
    onSelectAlbum: (String?) -> Unit
) {
    var selected by remember(currentAlbumId) { mutableStateOf(currentAlbumId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = IvoryText,
        textContentColor = PlatinumMuted,
        title = { Text("Move to Private Album", style = MaterialTheme.typography.titleLarge) },
        text = {
            if (albums.isEmpty()) {
                Text(
                    text = "Create an album in the Albums tab first to organize your encrypted media.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selected = null }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected == null,
                                onClick = { selected = null },
                                colors = RadioButtonDefaults.colors(selectedColor = ChampagneGold)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Unassigned (Main Vault)", color = IvoryText)
                        }
                    }
                    items(albums, key = { it.id }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selected = album.id }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected == album.id,
                                onClick = { selected = album.id },
                                colors = RadioButtonDefaults.colors(selectedColor = ChampagneGold)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(album.name, color = IvoryText, modifier = Modifier.weight(1f))
                            Text("${album.itemCount}", color = PlatinumMuted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectAlbum(selected) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGold,
                    contentColor = ObsidianVoid
                )
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PlatinumMuted)
            }
        }
    )
}

@Composable
fun CreateAlbumDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = IvoryText,
        textContentColor = PlatinumMuted,
        title = { Text("New Private Album", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Album Name") },
                placeholder = { Text("e.g. Travel Documents") },
                colors = vaultTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("album_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name.trim()) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGold,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier.testTag("create_album_confirm")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PlatinumMuted)
            }
        }
    )
}

@Composable
fun vaultTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ChampagneGold,
    unfocusedBorderColor = OnyxBorder,
    focusedLabelColor = LiquidGold,
    unfocusedLabelColor = PlatinumMuted,
    focusedTextColor = IvoryText,
    unfocusedTextColor = IvoryText,
    cursorColor = LiquidGold
)

fun formatDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val hours = mins / 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins % 60L, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}
