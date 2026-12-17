package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.AlbumSummary
import com.example.data.local.MediaType
import com.example.media.VaultImageRequest
import com.example.ui.VaultViewModel
import com.example.ui.components.CreateAlbumDialog
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.RenameDialog
import com.example.ui.components.VaultMediaThumbnailCard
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

@Composable
fun AlbumsScreen(
    vaultViewModel: VaultViewModel,
    onOpenAlbumDetail: (String) -> Unit
) {
    val albums by vaultViewModel.albums.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingAlbum by remember { mutableStateOf<AlbumSummary?>(null) }
    var deletingAlbum by remember { mutableStateOf<AlbumSummary?>(null) }

    Scaffold(
        containerColor = ObsidianVoid,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = ChampagneGold,
                contentColor = ObsidianVoid,
                modifier = Modifier.testTag("create_album_fab")
            ) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = "Create Private Album")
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
            Text("Private Albums", style = MaterialTheme.typography.headlineLarge, color = IvoryText)
            Text(
                text = "${albums.size} encrypted collection(s)",
                style = MaterialTheme.typography.bodyMedium,
                color = PlatinumMuted
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (albums.isEmpty()) {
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
                                    imageVector = Icons.Filled.FolderSpecial,
                                    contentDescription = null,
                                    tint = LiquidGold,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("No Private Albums", style = MaterialTheme.typography.titleLarge, color = IvoryText)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Group encrypted photos and videos into dedicated private albums.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        GoldPrimaryButton(
                            text = "Create First Album",
                            onClick = { showCreateDialog = true }
                        )
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = when {
                        maxWidth >= 840.dp -> 4
                        maxWidth >= 600.dp -> 3
                        else -> 2
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(albums, key = { it.id }) { album ->
                            AlbumCard(
                                album = album,
                                onClick = { onOpenAlbumDetail(album.id) },
                                onRename = { renamingAlbum = album },
                                onDelete = { deletingAlbum = album }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateAlbumDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name ->
                vaultViewModel.createAlbum(name)
                showCreateDialog = false
            }
        )
    }

    renamingAlbum?.let { album ->
        RenameDialog(
            title = "Rename Private Album",
            initialName = album.name,
            onDismiss = { renamingAlbum = null },
            onConfirm = { newName ->
                vaultViewModel.renameAlbum(album.id, newName)
                renamingAlbum = null
            }
        )
    }

    deletingAlbum?.let { album ->
        AlertDialog(
            onDismissRequest = { deletingAlbum = null },
            containerColor = ObsidianSurface,
            titleContentColor = IvoryText,
            textContentColor = PlatinumMuted,
            title = { Text("Delete \"${album.name}\"?") },
            text = { Text("The album folder will be removed. Encrypted photos and videos inside it stay safely in your vault.") },
            confirmButton = {
                Button(
                    onClick = {
                        vaultViewModel.deleteAlbum(album.id)
                        deletingAlbum = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VaultCrimson, contentColor = IvoryText)
                ) { Text("Delete Album") }
            },
            dismissButton = {
                TextButton(onClick = { deletingAlbum = null }) {
                    Text("Cancel", color = PlatinumMuted)
                }
            }
        )
    }
}

@Composable
private fun AlbumCard(
    album: AlbumSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = OnyxElevated,
        border = BorderStroke(1.dp, OnyxBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .background(ObsidianSurface),
                contentAlignment = Alignment.Center
            ) {
                val coverId = album.coverItemId ?: album.latestItemId
                if (coverId != null) {
                    AsyncImage(
                        model = VaultImageRequest(itemId = coverId, thumbnailOnly = true),
                        contentDescription = album.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = ChampagneGold.copy(alpha = 0.7f),
                        modifier = Modifier.size(44.dp)
                    )
                }

                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Album options",
                            tint = IvoryText
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = ObsidianSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rename", color = IvoryText) },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = LiquidGold) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Album", color = VaultCrimson) },
                            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = VaultCrimson) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${album.itemCount} item(s)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlatinumMuted
                )
            }
        }
    }
}

@Composable
fun AlbumDetailScreen(
    albumId: String,
    vaultViewModel: VaultViewModel,
    onBack: () -> Unit,
    onOpenPhotoViewer: (String) -> Unit,
    onOpenVideoPlayer: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val album by vaultViewModel.observeAlbum(albumId).collectAsStateWithLifecycle(initialValue = null)
    val items by vaultViewModel.observeAlbumItems(albumId).collectAsStateWithLifecycle(initialValue = emptyList())

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        vaultViewModel.setSystemPickerActive(false)
        if (uris.isNotEmpty()) vaultViewModel.importMedia(uris, targetAlbumId = albumId)
    }

    Scaffold(
        containerColor = ObsidianVoid,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    vaultViewModel.setSystemPickerActive(true)
                    mediaPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                containerColor = ChampagneGold,
                contentColor = ObsidianVoid
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Import into Album")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Albums",
                        tint = IvoryText
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = album?.name ?: "Private Album",
                        style = MaterialTheme.typography.headlineMedium,
                        color = IvoryText
                    )
                    Text(
                        text = "${items.size} encrypted item(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PlatinumMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "This private album is empty",
                            style = MaterialTheme.typography.titleLarge,
                            color = IvoryText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Import media directly here or move existing vaulted items into this album.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = if (maxWidth >= 600.dp) 3 else 2
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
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
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
