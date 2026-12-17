package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MediaType
import com.example.ui.VaultViewModel
import com.example.ui.components.ObsidianCard
import com.example.ui.components.VaultMediaThumbnailCard
import com.example.ui.components.formatFileSize
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.GoldWash
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnyxBorder
import com.example.ui.theme.OnyxElevated
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald

@Composable
fun HomeScreen(
    vaultViewModel: VaultViewModel,
    onOpenPhotos: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPhotoViewer: (String) -> Unit,
    onOpenVideoPlayer: (String) -> Unit
) {
    val stats by vaultViewModel.dashboardStats.collectAsStateWithLifecycle()
    val allItems by vaultViewModel.allItems.collectAsStateWithLifecycle()
    val importProgress by vaultViewModel.importProgress.collectAsStateWithLifecycle()
    val unreadAlerts by vaultViewModel.unreadSecurityAlerts.collectAsStateWithLifecycle()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        vaultViewModel.setSystemPickerActive(false)
        if (uris.isNotEmpty()) vaultViewModel.importMedia(uris)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        vaultViewModel.setSystemPickerActive(false)
        if (uris.isNotEmpty()) vaultViewModel.importMedia(uris)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val isWide = maxWidth >= 640.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "SHADOW VAULT",
                            style = MaterialTheme.typography.headlineLarge,
                            color = LiquidGold
                        )
                        Text(
                            text = "Offline AES-256-GCM Protected Storage",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumMuted
                        )
                    }
                    IconButton(
                        onClick = { vaultViewModel.lockVaultNow() },
                        modifier = Modifier.testTag("home_lock_now_button")
                    ) {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = GoldWash,
                            border = BorderStroke(1.dp, GoldBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Lock Vault Now",
                                    tint = LiquidGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (unreadAlerts > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VaultCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, VaultCrimson.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = "Security Alert",
                                tint = VaultCrimson,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$unreadAlerts Failed Unlock Attempt(s)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IvoryText
                                )
                                Text(
                                    text = "Recorded in your offline Security Audit Log",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PlatinumMuted
                                )
                            }
                            TextButton(onClick = {
                                vaultViewModel.acknowledgeSecurityAlerts()
                                onOpenSettings()
                            }) {
                                Text("Inspect", color = LiquidGold)
                            }
                        }
                    }
                }
            }

            if (importProgress != null) {
                item {
                    val progress = importProgress!!
                    ObsidianCard(goldHighlight = true, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Encrypting Media (${progress.completed}/${progress.total})...",
                            style = MaterialTheme.typography.titleMedium,
                            color = LiquidGold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (progress.total > 0) {
                                    progress.completed.toFloat() / progress.total.toFloat()
                                } else 0f
                            },
                            color = ChampagneGold,
                            trackColor = OnyxElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp))
                        )
                    }
                }
            }

            item {
                ObsidianCard(goldHighlight = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(44.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = GoldWash,
                                border = BorderStroke(1.dp, GoldBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = LiquidGold,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${stats.totalItems} Encrypted Items",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = IvoryText
                                )
                                Text(
                                    text = "${formatFileSize(stats.totalEncryptedBytes)} protected • ${stats.noteCount} notes",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PlatinumMuted
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = VaultEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, VaultEmerald.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = if (stats.isHardwareBacked) "HARDWARE KEY" else "KEYSTORE AES",
                                style = MaterialTheme.typography.labelMedium,
                                color = VaultEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (stats.totalEncryptedBytes > 0L) {
                        Spacer(modifier = Modifier.height(14.dp))
                        val photoFraction = (stats.photoBytes.toFloat() / stats.totalEncryptedBytes.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(OnyxElevated)
                        ) {
                            if (photoFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(photoFraction)
                                        .height(6.dp)
                                        .background(LiquidGold)
                                )
                            }
                            if (photoFraction < 1f) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .background(ChampagneGold.copy(alpha = 0.4f))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Photos: ${formatFileSize(stats.photoBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidGold
                            )
                            Text(
                                text = "Videos: ${formatFileSize(stats.videoBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PlatinumMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMetricChip("Photos", "${stats.photoCount}", Modifier.weight(1f))
                        HeroMetricChip("Videos", "${stats.videoCount}", Modifier.weight(1f))
                        HeroMetricChip("Starred", "${stats.starredCount}", Modifier.weight(1f))
                        HeroMetricChip("Notes", "${stats.noteCount}", Modifier.weight(1f))
                    }
                }
            }

            item {
                Text(
                    text = "QUICK IMPORT",
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidGold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Filled.AddPhotoAlternate,
                        title = "Import Photos",
                        subtitle = "Photo Picker",
                        onClick = {
                            vaultViewModel.setSystemPickerActive(true)
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_import_photos_button")
                    )
                    QuickActionTile(
                        icon = Icons.Filled.VideoCall,
                        title = "Import Videos",
                        subtitle = "Photo Picker",
                        onClick = {
                            vaultViewModel.setSystemPickerActive(true)
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_import_videos_button")
                    )
                }
            }

            item {
                Text(
                    text = "VAULT COMPARTMENTS",
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidGold
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VaultCategoryCard(
                            icon = Icons.Filled.PhotoLibrary,
                            title = "Private Photos",
                            countText = "${stats.photoCount} files",
                            onClick = onOpenPhotos,
                            modifier = Modifier.weight(1f)
                        )
                        VaultCategoryCard(
                            icon = Icons.Filled.VideoLibrary,
                            title = "Private Videos",
                            countText = "${stats.videoCount} files",
                            onClick = onOpenVideos,
                            modifier = Modifier.weight(1f)
                        )
                        VaultCategoryCard(
                            icon = Icons.Filled.FolderSpecial,
                            title = "Albums",
                            countText = "${stats.albumCount} albums",
                            onClick = onOpenAlbums,
                            modifier = Modifier.weight(1f)
                        )
                        VaultCategoryCard(
                            icon = Icons.Filled.Description,
                            title = "Encrypted Notes",
                            countText = "${stats.noteCount} notes",
                            onClick = onOpenNotes,
                            modifier = Modifier.weight(1f)
                        )
                        VaultCategoryCard(
                            icon = Icons.Filled.Settings,
                            title = "Security",
                            countText = "Audit & Lock",
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VaultCategoryCard(
                                icon = Icons.Filled.PhotoLibrary,
                                title = "Private Photos",
                                countText = "${stats.photoCount} files",
                                onClick = onOpenPhotos,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_photos_card")
                            )
                            VaultCategoryCard(
                                icon = Icons.Filled.VideoLibrary,
                                title = "Private Videos",
                                countText = "${stats.videoCount} files",
                                onClick = onOpenVideos,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_videos_card")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VaultCategoryCard(
                                icon = Icons.Filled.FolderSpecial,
                                title = "Private Albums",
                                countText = "${stats.albumCount} albums",
                                onClick = onOpenAlbums,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_albums_card")
                            )
                            VaultCategoryCard(
                                icon = Icons.Filled.Description,
                                title = "Encrypted Notes",
                                countText = "${stats.noteCount} notes",
                                onClick = onOpenNotes,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_notes_card")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VaultCategoryCard(
                                icon = Icons.Filled.Settings,
                                title = "Security & Audit",
                                countText = "Lock, Logs & Recovery",
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_settings_card")
                            )
                        }
                    }
                }
            }

            if (allItems.isNotEmpty()) {
                item {
                    Text(
                        text = "RECENTLY ENCRYPTED",
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidGold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(allItems.take(10), key = { it.id }) { item ->
                            VaultMediaThumbnailCard(
                                item = item,
                                isSelected = false,
                                selectionMode = false,
                                onClick = {
                                    if (item.mediaType == MediaType.PHOTO) {
                                        onOpenPhotoViewer(item.id)
                                    } else {
                                        onOpenVideoPlayer(item.id)
                                    }
                                },
                                modifier = Modifier.size(132.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ObsidianVoid,
        border = BorderStroke(1.dp, OnyxBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = LiquidGold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PlatinumMuted
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(listOf(ChampagneGold.copy(alpha = 0.6f), OnyxBorder))
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(12.dp),
                color = GoldWash,
                border = BorderStroke(1.dp, GoldBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = LiquidGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = IvoryText)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = PlatinumMuted)
            }
        }
    }
}

@Composable
private fun VaultCategoryCard(
    icon: ImageVector,
    title: String,
    countText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = OnyxElevated,
        border = BorderStroke(1.dp, OnyxBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = GoldWash,
                border = BorderStroke(1.dp, GoldBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = LiquidGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = IvoryText)
            Spacer(modifier = Modifier.height(2.dp))
            Text(countText, style = MaterialTheme.typography.bodyMedium, color = PlatinumMuted)
        }
    }
}
