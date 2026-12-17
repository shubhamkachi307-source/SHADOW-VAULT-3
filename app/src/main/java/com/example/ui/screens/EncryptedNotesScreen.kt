package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DecryptedVaultNote
import com.example.ui.VaultViewModel
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.ObsidianCard
import com.example.ui.components.vaultTextFieldColors
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.GoldWash
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.VaultCrimson
import java.text.DateFormat
import java.util.Date

@Composable
fun EncryptedNotesScreen(
    vaultViewModel: VaultViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val notes by vaultViewModel.notes.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var editingNote by remember { mutableStateOf<DecryptedVaultNote?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingNote by remember { mutableStateOf<DecryptedVaultNote?>(null) }

    Scaffold(
        containerColor = ObsidianVoid,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingNote = null
                    showEditor = true
                },
                containerColor = ChampagneGold,
                contentColor = ObsidianVoid,
                modifier = Modifier.testTag("add_encrypted_note_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create Encrypted Note")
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
                        contentDescription = "Back",
                        tint = IvoryText
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Encrypted Notes",
                        style = MaterialTheme.typography.headlineMedium,
                        color = IvoryText
                    )
                    Text(
                        text = "AES-256-GCM encrypted in local vault",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PlatinumMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (notes.isEmpty()) {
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
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = LiquidGold,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("No Encrypted Notes Yet", style = MaterialTheme.typography.titleLarge, color = IvoryText)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Store seed phrases, private keys, PINs, or confidential memos encrypted with Android Keystore.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        GoldPrimaryButton(
                            text = "Create Encrypted Note",
                            onClick = {
                                editingNote = null
                                showEditor = true
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        ObsidianCard(
                            goldHighlight = note.isPinned,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    editingNote = note
                                    showEditor = true
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (note.isPinned) LiquidGold else IvoryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                            .format(Date(note.updatedAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlatinumMuted
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        vaultViewModel.saveNote(note.id, note.title, note.body, !note.isPinned)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = if (note.isPinned) "Unpin note" else "Pin note",
                                        tint = if (note.isPinned) LiquidGold else PlatinumMuted
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(note.body))
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy note body",
                                        tint = ChampagneGold
                                    )
                                }
                                IconButton(onClick = { deletingNote = note }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Delete note",
                                        tint = VaultCrimson
                                    )
                                }
                            }
                            if (note.body.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = note.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PlatinumMuted,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        var title by remember(editingNote) { mutableStateOf(editingNote?.title ?: "") }
        var body by remember(editingNote) { mutableStateOf(editingNote?.body ?: "") }
        var pinned by remember(editingNote) { mutableStateOf(editingNote?.isPinned ?: false) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            containerColor = ObsidianSurface,
            titleContentColor = IvoryText,
            title = { Text(if (editingNote == null) "New Encrypted Note" else "Edit Encrypted Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        colors = vaultTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input")
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Confidential Content") },
                        minLines = 4,
                        maxLines = 8,
                        colors = vaultTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_body_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vaultViewModel.saveNote(editingNote?.id, title, body, pinned)
                        showEditor = false
                    },
                    enabled = title.isNotBlank() || body.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianVoid),
                    modifier = Modifier.testTag("note_save_button")
                ) {
                    Text("Encrypt & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) {
                    Text("Cancel", color = PlatinumMuted)
                }
            }
        )
    }

    deletingNote?.let { note ->
        AlertDialog(
            onDismissRequest = { deletingNote = null },
            containerColor = ObsidianSurface,
            titleContentColor = IvoryText,
            textContentColor = PlatinumMuted,
            title = { Text("Delete \"${note.title}\"?") },
            text = { Text("This permanently deletes the encrypted note from Shadow Vault.") },
            confirmButton = {
                Button(
                    onClick = {
                        vaultViewModel.deleteNote(note.id)
                        deletingNote = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VaultCrimson, contentColor = IvoryText)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingNote = null }) {
                    Text("Cancel", color = PlatinumMuted)
                }
            }
        )
    }
}
