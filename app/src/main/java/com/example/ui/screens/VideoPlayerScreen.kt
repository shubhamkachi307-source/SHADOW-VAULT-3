package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.PlayerView
import com.example.data.local.VaultItemEntity
import com.example.media.EncryptedVaultDataSource
import com.example.security.CryptoVaultManager
import com.example.ui.VaultViewModel
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.MoveToAlbumDialog
import com.example.ui.components.RestoreConfirmDialog
import com.example.ui.components.formatDuration
import com.example.ui.components.RenameDialog
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.GoldWash
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnyxElevated
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.VaultCrimson
import kotlinx.coroutines.delay
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    itemId: String,
    vaultViewModel: VaultViewModel,
    cryptoVaultManager: CryptoVaultManager,
    onBack: () -> Unit,
    onRequestSafRestore: (VaultItemEntity, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val item by vaultViewModel.observeItem(itemId).collectAsStateWithLifecycle(initialValue = null)
    val albums by vaultViewModel.albums.collectAsStateWithLifecycle()

    val currentItem = item
    if (currentItem == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading encrypted video...", color = PlatinumMuted)
        }
        return
    }

    val exoPlayer = remember(currentItem.id, currentItem.encryptedBlobPath) {
        val dataSourceFactory = EncryptedVaultDataSource.Factory(cryptoVaultManager)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, DefaultExtractorsFactory())
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.fromFile(File(currentItem.encryptedBlobPath)))
                    .setMimeType(currentItem.mimeType)
                    .build()
                setMediaItem(mediaItem)
                prepare()
                playWhenReady = true
            }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(currentItem.durationMs) }
    var isSeeking by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = exoPlayer.duration
                if (dur > 0L) durationMs = dur
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            if (!isSeeking) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration
                if (dur > 0L) durationMs = dur
            }
            delay(250L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { controlsVisible = !controlsVisible }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("video_player_back")) {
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
                        text = "Streaming In-Memory • AES-256-GCM",
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidGold
                    )
                }
                IconButton(
                    onClick = { vaultViewModel.toggleFavorite(currentItem.id, !currentItem.isFavorite) },
                    modifier = Modifier.testTag("video_favorite_button")
                ) {
                    Icon(
                        imageVector = if (currentItem.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (currentItem.isFavorite) "Remove from Starred" else "Add to Starred",
                        tint = if (currentItem.isFavorite) LiquidGold else PlatinumMuted
                    )
                }
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        exoPlayer.volume = if (isMuted) 0f else 1f
                    },
                    modifier = Modifier.testTag("video_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = LiquidGold
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                modifier = Modifier
                    .size(72.dp)
                    .testTag("video_play_pause_button"),
                shape = CircleShape,
                color = GoldWash,
                border = BorderStroke(1.5.dp, GoldBorder),
                onClick = {
                    if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                    } else {
                        if (exoPlayer.playbackState == Player.STATE_ENDED) {
                            exoPlayer.seekTo(0L)
                        }
                        exoPlayer.play()
                    }
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = LiquidGold,
                        modifier = Modifier.size(36.dp)
                    )
                }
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    Slider(
                        value = currentPosMs.coerceIn(0L, safeDuration).toFloat(),
                        onValueChange = { pos ->
                            isSeeking = true
                            currentPosMs = pos.toLong()
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(currentPosMs)
                            isSeeking = false
                        },
                        valueRange = 0f..safeDuration.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = LiquidGold,
                            activeTrackColor = ChampagneGold,
                            inactiveTrackColor = OnyxElevated
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(currentPosMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = IvoryText
                        )
                        Text(
                            text = formatDuration(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = PlatinumMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ViewerActionButton(
                            icon = Icons.Filled.Edit,
                            label = "Rename",
                            tint = IvoryText,
                            onClick = { showRenameDialog = true }
                        )
                        ViewerActionButton(
                            icon = Icons.Filled.DriveFileMove,
                            label = "Album",
                            tint = IvoryText,
                            onClick = { showMoveDialog = true }
                        )
                        ViewerActionButton(
                            icon = Icons.Filled.Restore,
                            label = "Restore",
                            tint = LiquidGold,
                            onClick = { showRestoreDialog = true }
                        )
                        ViewerActionButton(
                            icon = Icons.Filled.Delete,
                            label = "Delete",
                            tint = VaultCrimson,
                            onClick = { showDeleteDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        RenameDialog(
            title = "Rename Encrypted Video",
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
                    onCompleted = { if (deleteFromVault) onBack() }
                )
            }
        )
    }

    if (showDeleteDialog) {
        DeleteConfirmDialog(
            count = 1,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                exoPlayer.stop()
                vaultViewModel.deleteItems(listOf(currentItem.id)) {
                    onBack()
                }
                showDeleteDialog = false
            }
        )
    }
}
