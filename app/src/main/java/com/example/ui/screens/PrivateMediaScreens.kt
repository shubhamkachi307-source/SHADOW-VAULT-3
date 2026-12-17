package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MediaType
import com.example.data.local.VaultItemEntity
import com.example.ui.VaultViewModel
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.MoveToAlbumDialog
import com.example.ui.components.RestoreConfirmDialog
import com.example.ui.components.VaultMediaThumbnailCard
import com.example.ui.components.vaultTextFieldColors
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

private enum class VaultSortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    LARGEST("Largest"),
    NAME("Name A-Z")
}

@Composable
fun PrivatePhotosScreen(
    vaultViewModel: VaultViewModel,
    onOpenPhotoViewer: (String) -> Unit,
    onRequestSafRestore: (VaultItemEntity, Boolean) -> Unit
) {
    val photos by vaultViewModel.photos.collectAsStateWithLifecycle()
    PrivateMediaVaultScreen(
        title = "Private Photos",
        emptyTitle = "No Encrypted Photos Yet",
        emptySubtitle = "Import photos from the Android Photo Picker. Copies are encrypted with AES-256-GCM while originals remain untouched.",
        emptyIcon = Icons.Filled.PhotoLibrary,
        mediaType = MediaType.PHOTO,
        items = photos,
        vaultViewModel = vaultViewModel,
        onItemClick = onOpenPhotoViewer,
        onRequestSafRestore = onRequestSafRestore
    )
}

@Composable
fun PrivateVideosScreen(
    vaultViewModel: VaultViewModel,
    onOpenVideoPlayer: (String) -> Unit,
    onRequestSafRestore: (VaultItemEntity, Boolean) -> Unit
) {
    val videos by vaultViewModel.videos.collectAsStateWithLifecycle()
    PrivateMediaVaultScreen(
        title = "Private Videos",
        emptyTitle = "No Encrypted Videos Yet",
        emptySubtitle = "Import private videos via the zero-permission Photo Picker. Playback streams decrypted chunks in memory only.",
        emptyIcon = Icons.Filled.VideoLibrary,
        mediaType = MediaType.VIDEO,
        items = videos,
        vaultViewModel = vaultViewModel,
        onItemClick = onOpenVideoPlayer,
        onRequestSafRestore = onRequestSafRestore
    )
}

@Composable
private fun PrivateMediaVaultScreen(
    title: String,
    emptyTitle: String,
    emptySubtitle: String,
    emptyIcon: ImageVector,
    mediaType: MediaType,
    items: List<VaultItemEntity>,
    vaultViewModel: VaultViewModel,
    onItemClick: (String) -> Unit,
    onRequestSafRestore: (VaultItemEntity, Boolean) -> Unit
) {
    val albums by vaultViewModel.albums.collectAsStateWithLifecycle()
    val importProgress by vaultViewModel.importProgress.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var starredOnly by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(VaultSortOrder.NEWEST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMoveAlbumDialog by remember { mutableStateOf(false) }
    var restoreCandidate by remember { mutableStateOf<VaultItemEntity?>(null) }

    val filteredItems = remember(items, searchQuery, starredOnly, sortOrder) {
        val base = items.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.displayName.contains(searchQuery.trim(), ignoreCase = true)
            val matchesStar = !starredOnly || item.isFavorite
            matchesQuery && matchesStar
        }
        when (sortOrder) {
            VaultSortOrder.NEWEST -> base.sortedByDescending { it.createdAt }
            VaultSortOrder.OLDEST -> base.sortedBy { it.createdAt }
            VaultSortOrder.LARGEST -> base.sortedByDescending { it.originalSizeBytes }
            VaultSortOrder.NAME -> base.sortedBy { it.displayName.lowercase() }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        vaultViewModel.setSystemPickerActive(false)
        if (uris.isNotEmpty()) vaultViewModel.importMedia(uris)
    }

    fun launchImport() {
        vaultViewModel.setSystemPickerActive(true)
        val visualType = if (mediaType == MediaType.PHOTO) {
            ActivityResultContracts.PickVisualMedia.ImageOnly
        } else {
            ActivityResultContracts.PickVisualMedia.VideoOnly
        }
        mediaPicker.launch(PickVisualMediaRequest(visualType))
    }

    Scaffold(
        containerColor = ObsidianVoid,
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(
                    onClick = { launchImport() },
                    containerColor = ChampagneGold,
                    contentColor = ObsidianVoid,
                    modifier = Modifier.testTag("media_import_fab_${mediaType.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Import $title"
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = IvoryText
                    )
                    Text(
                        text = if (selectionMode) "${selectedIds.size} selected" else "${items.size} encrypted files",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PlatinumMuted
                    )
                }

                if (items.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            IconButton(onClick = { sortMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort media",
                                    tint = LiquidGold
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                                containerColor = ObsidianSurface
                            ) {
                                VaultSortOrder.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                color = if (sortOrder == option) LiquidGold else IvoryText
                                            )
                                        },
                                        onClick = {
                                            sortOrder = option
                                            sortMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                selectionMode = !selectionMode
                                if (!selectionMode) selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("media_select_mode_button")
                        ) {
                            Icon(
                                imageVector = if (selectionMode) Icons.Filled.Close else Icons.Filled.Checklist,
                                contentDescription = if (selectionMode) "Exit Selection" else "Select Items",
                                tint = LiquidGold
                            )
                        }
                    }
                }
            }

            if (importProgress != null) {
                val p = importProgress!!
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { if (p.total > 0) p.completed.toFloat() / p.total else 0f },
                    color = ChampagneGold,
                    trackColor = OnyxElevated,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search encrypted files...") },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = PlatinumMuted)
                    },
                    singleLine = true,
                    colors = vaultTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !starredOnly,
                        onClick = { starredOnly = false },
                        label = { Text("All (${items.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldWash,
                            selectedLabelColor = LiquidGold,
                            labelColor = PlatinumMuted
                        )
                    )
                    FilterChip(
                        selected = starredOnly,
                        onClick = { starredOnly = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Starred (${items.count { it.isFavorite }})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldWash,
                            selectedLabelColor = LiquidGold,
                            selectedLeadingIconColor = LiquidGold,
                            labelColor = PlatinumMuted
                        )
                    )
                }
            }

            AnimatedVisibility(visible = selectionMode && selectedIds.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, GoldBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(
                            onClick = { showMoveAlbumDialog = true },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.DriveFileMove, contentDescription = null, tint = LiquidGold, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Album", color = LiquidGold)
                        }
                        if (selectedIds.size == 1) {
                            TextButton(
                                onClick = {
                                    restoreCandidate = items.firstOrNull { it.id == selectedIds.first() }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore", color = ChampagneGold)
                            }
                        }
                        TextButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = VaultCrimson, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete", color = VaultCrimson)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            modifier = Modifier.size(72.dp),
                            shape = RoundedCornerShape(22.dp),
                            color = GoldWash,
                            border = BorderStroke(1.dp, GoldBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (starredOnly) Icons.Filled.Star else emptyIcon,
                                    contentDescription = null,
                                    tint = LiquidGold,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (starredOnly) "No Starred Items" else emptyTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = IvoryText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (starredOnly) "Tap the star icon in the viewer to mark important encrypted files." else emptySubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumMuted,
                            textAlign = TextAlign.Center
                        )
                        if (!starredOnly) {
                            Spacer(modifier = Modifier.height(20.dp))
                            GoldPrimaryButton(
                                text = "Import from Photo Picker",
                                onClick = { launchImport() }
                            )
                        }
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = when {
                        maxWidth >= 900.dp -> 5
                        maxWidth >= 600.dp -> 3
                        else -> 2
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredItems, key = { it.id }) { item ->
                            val isSelected = item.id in selectedIds
                            VaultMediaThumbnailCard(
                                item = item,
                                isSelected = isSelected,
                                selectionMode = selectionMode,
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (isSelected) {
                                            selectedIds - item.id
                                        } else {
                                            selectedIds + item.id
                                        }
                                    } else {
                                        onItemClick(item.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            count = selectedIds.size,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                vaultViewModel.deleteItems(selectedIds.toList())
                selectedIds = emptySet()
                selectionMode = false
                showDeleteConfirm = false
            }
        )
    }

    if (showMoveAlbumDialog) {
        MoveToAlbumDialog(
            albums = albums,
            currentAlbumId = null,
            onDismiss = { showMoveAlbumDialog = false },
            onSelectAlbum = { albumId ->
                vaultViewModel.moveItemsToAlbum(selectedIds.toList(), albumId)
                selectedIds = emptySet()
                selectionMode = false
                showMoveAlbumDialog = false
            }
        )
    }

    restoreCandidate?.let { candidate ->
        RestoreConfirmDialog(
            itemName = candidate.displayName,
            onDismiss = { restoreCandidate = null },
            onConfirm = { deleteFromVault ->
                restoreCandidate = null
                vaultViewModel.restoreItem(
                    item = candidate,
                    deleteFromVault = deleteFromVault,
                    onRequiresSafDestination = onRequestSafRestore
                )
                selectedIds = emptySet()
                selectionMode = false
            }
        )
    }
}
