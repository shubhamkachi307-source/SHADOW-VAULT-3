package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.VaultItemEntity
import com.example.media.VaultImageRequest
import com.example.ui.VaultViewModel
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.MoveToAlbumDialog
import com.example.ui.components.RenameDialog
import com.example.ui.components.RestoreConfirmDialog
import com.example.ui.components.formatFileSize
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.VaultCrimson

@Composable
fun PhotoViewerScreen(
    initialItemId: String,
    vaultViewModel: VaultViewModel,
    onBack: () -> Unit,
    onRequestSafRestore: (VaultItemEntity, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    val photos by vaultViewModel.photos.collectAsStateWithLifecycle()
    val albums by vaultViewModel.albums.collectAsStateWithLifecycle()

    val startIndex = remember(photos, initialItemId) {
        photos.indexOfFirst { it.id == initialItemId }.coerceAtLeast(0)
    }

    if (photos.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid),
            contentAlignment = Alignment.Center
        ) {
            Text("No encrypted photos available", color = PlatinumMuted)
        }
        return
    }

    val pagerState = rememberPagerState(initialPage = startIndex, pageCount = { photos.size })
    val currentItem = photos.getOrNull(pagerState.currentPage) ?: photos.first()

    var controlsVisible by remember { mutableStateOf(true) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val photo = photos[page]
            ZoomableEncryptedPhoto(
                item = photo,
                onTap = { controlsVisible = !controlsVisible }
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(ObsidianVoid.copy(alpha = 0.88f), ObsidianVoid.copy(alpha = 0f))
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("photo_viewer_back")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = IvoryText
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentItem.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatFileSize(currentItem.originalSizeBytes)} • AES-256-GCM",
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidGold
                    )
                }
                IconButton(
                    onClick = { vaultViewModel.toggleFavorite(currentItem.id, !currentItem.isFavorite) },
                    modifier = Modifier.testTag("photo_favorite_button")
                ) {
                    Icon(
                        imageVector = if (currentItem.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (currentItem.isFavorite) "Remove from Starred" else "Add to Starred",
                        tint = if (currentItem.isFavorite) LiquidGold else PlatinumMuted
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Encrypted",
                    tint = ChampagneGold,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(18.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = ObsidianVoid.copy(alpha = 0.88f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ViewerActionButton(
                        icon = Icons.Filled.Edit,
                        label = "Rename",
                        tint = IvoryText,
                        onClick = { showRenameDialog = true },
                        modifier = Modifier.testTag("photo_rename_button")
                    )
                    ViewerActionButton(
                        icon = Icons.Filled.DriveFileMove,
                        label = "Album",
                        tint = IvoryText,
                        onClick = { showMoveDialog = true },
                        modifier = Modifier.testTag("photo_album_button")
                    )
                    ViewerActionButton(
                        icon = Icons.Filled.Restore,
                        label = "Restore",
                        tint = LiquidGold,
                        onClick = { showRestoreDialog = true },
                        modifier = Modifier.testTag("photo_restore_button")
                    )
                    ViewerActionButton(
                        icon = Icons.Filled.Delete,
                        label = "Delete",
                        tint = VaultCrimson,
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag("photo_delete_button")
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        RenameDialog(
            title = "Rename Encrypted Photo",
            initialName = currentItem.displayName,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                vaultViewModel.renameItem(currentItem.id, newName)
                showRenameDialog = false
            }
        )
    }

    if (showMoveDialog) {
        MoveToAlbumDialog(
            albums = albums,
            currentAlbumId = currentItem.albumId,
            onDismiss = { showMoveDialog = false },
            onSelectAlbum = { albumId ->
                vaultViewModel.moveItemsToAlbum(listOf(currentItem.id), albumId)
                showMoveDialog = false
            }
        )
    }

    if (showRestoreDialog) {
        RestoreConfirmDialog(
            itemName = currentItem.displayName,
            onDismiss = { showRestoreDialog = false },
            onConfirm = { deleteFromVault ->
                showRestoreDialog = false
                vaultViewModel.restoreItem(
                    item = currentItem,
                    deleteFromVault = deleteFromVault,
                    onRequiresSafDestination = onRequestSafRestore,
                    onCompleted = {
                        if (deleteFromVault && photos.size <= 1) onBack()
                    }
                )
            }
        )
    }

    if (showDeleteDialog) {
        DeleteConfirmDialog(
            count = 1,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                val isLast = photos.size <= 1
                vaultViewModel.deleteItems(listOf(currentItem.id)) {
                    if (isLast) onBack()
                }
                showDeleteDialog = false
            }
        )
    }
}

@Composable
private fun ZoomableEncryptedPhoto(
    item: VaultItemEntity,
    onTap: () -> Unit
) {
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.4f
                        }
                    }
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2 || scale > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                            scale = newScale
                            if (newScale > 1.02f) {
                                offset += panChange
                            } else {
                                offset = Offset.Zero
                            }
                            if (pointerCount >= 2 || scale > 1.02f) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = VaultImageRequest(itemId = item.id, thumbnailOnly = false),
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

@Composable
fun ViewerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.height(56.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}
