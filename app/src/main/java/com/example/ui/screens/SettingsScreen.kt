package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.VaultViewModel
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.ObsidianCard
import com.example.ui.components.vaultTextFieldColors
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.GoldWash
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnyxBorder
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    vaultViewModel: VaultViewModel,
    activity: FragmentActivity?
) {
    val settings by vaultViewModel.securitySettings.collectAsStateWithLifecycle()
    val stats by vaultViewModel.dashboardStats.collectAsStateWithLifecycle()
    val securityLogs by vaultViewModel.securityLogs.collectAsStateWithLifecycle()
    val latestRecoveryKey by vaultViewModel.latestRecoveryKey.collectAsStateWithLifecycle()
    val biometricCaps = remember(settings) { vaultViewModel.getBiometricCapabilities() }
    val clipboard = LocalClipboardManager.current

    var showChangePinDialog by remember { mutableStateOf(false) }
    var showAutoLockDialog by remember { mutableStateOf(false) }
    var showSecurityQuestionDialog by remember { mutableStateOf(false) }
    var showSecurityLogDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Security & Settings", style = MaterialTheme.typography.headlineLarge, color = IvoryText)
            Text(
                text = "Zero-knowledge offline vault controls",
                style = MaterialTheme.typography.bodyMedium,
                color = PlatinumMuted
            )
        }

        item {
            ObsidianCard(goldHighlight = true, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = LiquidGold, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("CRYPTOGRAPHIC AUDIT", style = MaterialTheme.typography.labelMedium, color = LiquidGold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                AuditLine("Cipher", "AES-256-GCM (64 KB Chunked + AAD)")
                AuditLine("Key Storage", if (stats.isHardwareBacked) "Android Keystore (Hardware TEE / StrongBox)" else "Android Keystore (UID-Isolated)")
                AuditLine("PIN & Recovery", "PBKDF2-HMAC-SHA256 (120,000 rounds)")
                AuditLine("Network Policy", "100% Offline • No INTERNET Permission")
            }
        }

        item {
            Text("AUTHENTICATION", style = MaterialTheme.typography.labelMedium, color = LiquidGold)
            Spacer(modifier = Modifier.height(8.dp))
            ObsidianCard(modifier = Modifier.fillMaxWidth()) {
                val canBiometric = biometricCaps.isAvailable && biometricCaps.isEnrolled && activity != null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingIconBox(Icons.Filled.Fingerprint)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Biometric Unlock", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text(
                            text = biometricCaps.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (canBiometric) PlatinumMuted else VaultEmerald.copy(alpha = 0.7f)
                        )
                    }
                    Switch(
                        checked = settings.isBiometricEnabled && canBiometric,
                        enabled = canBiometric,
                        onCheckedChange = { checked ->
                            if (activity != null) vaultViewModel.toggleBiometric(activity, checked)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = ChampagneGold
                        ),
                        modifier = Modifier.testTag("settings_biometric_switch")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                SettingsActionRow(
                    icon = Icons.Filled.Password,
                    title = "Change 6-Digit PIN",
                    subtitle = "Update your salted vault unlock PIN",
                    onClick = { showChangePinDialog = true },
                    modifier = Modifier.testTag("settings_change_pin_row")
                )

                Spacer(modifier = Modifier.height(14.dp))

                SettingsActionRow(
                    icon = Icons.Filled.Key,
                    title = "Regenerate 24-Char Recovery Key",
                    subtitle = "Replaces your previous backup recovery key",
                    onClick = { vaultViewModel.regenerateRecoveryKey() },
                    modifier = Modifier.testTag("settings_regenerate_key_row")
                )

                Spacer(modifier = Modifier.height(14.dp))

                SettingsActionRow(
                    icon = Icons.Filled.HelpOutline,
                    title = if (settings.hasSecurityQuestion) "Update Security Question" else "Set Offline Security Question",
                    subtitle = if (settings.hasSecurityQuestion) settings.securityQuestionText else "Optional secondary PIN recovery",
                    onClick = { showSecurityQuestionDialog = true },
                    modifier = Modifier.testTag("settings_security_question_row")
                )
            }
        }

        item {
            Text("PRIVACY & LOCKDOWN", style = MaterialTheme.typography.labelMedium, color = LiquidGold)
            Spacer(modifier = Modifier.height(8.dp))
            ObsidianCard(modifier = Modifier.fillMaxWidth()) {
                SettingsActionRow(
                    icon = Icons.Filled.Timer,
                    title = "Background Auto-Lock",
                    subtitle = when (settings.autoLockDelaySeconds) {
                        0 -> "Immediate when leaving app"
                        else -> "After ${settings.autoLockDelaySeconds} seconds in background"
                    },
                    onClick = { showAutoLockDialog = true },
                    modifier = Modifier.testTag("settings_autolock_row")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingIconBox(Icons.Filled.ScreenshotMonitor)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Block Screenshots & Recents Preview", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text(
                            text = "Enforces FLAG_SECURE on app windows",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumMuted
                        )
                    }
                    Switch(
                        checked = settings.screenCaptureBlocked,
                        onCheckedChange = { vaultViewModel.setScreenCaptureBlocked(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = ChampagneGold
                        ),
                        modifier = Modifier.testTag("settings_flag_secure_switch")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingIconBox(Icons.Filled.VisibilityOff)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Stealth Lock Screen", style = MaterialTheme.typography.titleMedium, color = IvoryText)
                        Text(
                            text = "Hide Shadow Vault branding on the PIN unlock screen",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumMuted
                        )
                    }
                    Switch(
                        checked = settings.stealthLockHeader,
                        onCheckedChange = { vaultViewModel.setStealthLockHeader(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = ChampagneGold
                        ),
                        modifier = Modifier.testTag("settings_stealth_lock_switch")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                SettingsActionRow(
                    icon = Icons.Filled.History,
                    title = "Security & Intruder Log",
                    subtitle = "${securityLogs.size} event(s) recorded locally",
                    onClick = {
                        vaultViewModel.acknowledgeSecurityAlerts()
                        showSecurityLogDialog = true
                    },
                    modifier = Modifier.testTag("settings_security_log_row")
                )
            }
        }

        item {
            GoldPrimaryButton(
                text = "Lock Vault Now",
                onClick = { vaultViewModel.lockVaultNow() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_lock_now_button")
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "SHADOW VAULT v1.0 • Developer: Shubham Kachi",
                style = MaterialTheme.typography.labelMedium,
                color = PlatinumMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAutoLockDialog) {
        val options = listOf(
            0 to "Immediate (Recommended)",
            15 to "After 15 seconds",
            30 to "After 30 seconds",
            60 to "After 1 minute"
        )
        AlertDialog(
            onDismissRequest = { showAutoLockDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = IvoryText,
            title = { Text("Background Auto-Lock") },
            text = {
                Column {
                    options.forEach { (sec, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    vaultViewModel.updateAutoLockDelay(sec)
                                    showAutoLockDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.autoLockDelaySeconds == sec,
                                onClick = {
                                    vaultViewModel.updateAutoLockDelay(sec)
                                    showAutoLockDialog = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = ChampagneGold)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(label, color = IvoryText)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAutoLockDialog = false }) {
                    Text("Close", color = LiquidGold)
                }
            }
        )
    }

    if (showChangePinDialog) {
        var currentPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = IvoryText,
            title = { Text("Change 6-Digit PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) currentPin = it },
                        label = { Text("Current PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = vaultTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New 6-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = vaultTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Confirm New PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = vaultTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vaultViewModel.changePin(currentPin, newPin, confirmPin) {
                            showChangePinDialog = false
                        }
                    },
                    enabled = currentPin.length == 6 && newPin.length == 6 && confirmPin.length == 6,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianVoid)
                ) { Text("Update PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text("Cancel", color = PlatinumMuted)
                }
            }
        )
    }

    if (showSecurityQuestionDialog) {
        var question by remember(settings.securityQuestionText) {
            mutableStateOf(settings.securityQuestionText.ifBlank { "What city were you born in?" })
        }
        var answer by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showSecurityQuestionDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = IvoryText,
            title = { Text("Offline Security Question") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Question") },
                        colors = vaultTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = answer,
                        onValueChange = { answer = it },
                        label = { Text("Answer") },
                        singleLine = true,
                        colors = vaultTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vaultViewModel.updateSecurityQuestion(question, answer) {
                            showSecurityQuestionDialog = false
                        }
                    },
                    enabled = question.isNotBlank() && answer.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianVoid)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSecurityQuestionDialog = false }) {
                    Text("Cancel", color = PlatinumMuted)
                }
            }
        )
    }

    latestRecoveryKey?.let { key ->
        AlertDialog(
            onDismissRequest = { vaultViewModel.clearLatestRecoveryKey() },
            containerColor = ObsidianSurface,
            titleContentColor = IvoryText,
            textContentColor = PlatinumMuted,
            title = { Text("New 24-Char Recovery Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Save this key offline. Your previous key is no longer valid.")
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianVoid,
                        border = BorderStroke(1.dp, GoldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = key,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = LiquidGold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(key)) },
                        border = BorderStroke(1.dp, GoldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = LiquidGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copy Key", color = LiquidGold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { vaultViewModel.clearLatestRecoveryKey() },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianVoid)
                ) { Text("Done") }
            }
        )
    }

    if (showSecurityLogDialog) {
        AlertDialog(
            onDismissRequest = { showSecurityLogDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = IvoryText,
            textContentColor = PlatinumMuted,
            title = { Text("Security & Intruder Log") },
            text = {
                if (securityLogs.isEmpty()) {
                    Text("No unlock or failed attempt events recorded yet.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(securityLogs, key = { it.id }) { log ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianVoid,
                                border = BorderStroke(
                                    1.dp,
                                    if (log.isAlert) VaultCrimson.copy(alpha = 0.55f) else OnyxBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = log.eventType.replace('_', ' '),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (log.isAlert) VaultCrimson else VaultEmerald
                                    )
                                    Text(
                                        text = log.detail,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = IvoryText
                                    )
                                    Text(
                                        text = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                            .format(Date(log.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlatinumMuted
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityLogDialog = false }) {
                    Text("Close", color = LiquidGold)
                }
            },
            dismissButton = {
                if (securityLogs.isNotEmpty()) {
                    TextButton(onClick = { vaultViewModel.clearSecurityLogs() }) {
                        Text("Clear Log", color = VaultCrimson)
                    }
                }
            }
        )
    }
}

@Composable
private fun AuditLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PlatinumMuted)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = IvoryText, textAlign = TextAlign.End)
    }
}

@Composable
private fun SettingIconBox(icon: ImageVector) {
    Surface(
        modifier = Modifier.size(40.dp),
        shape = RoundedCornerShape(12.dp),
        color = GoldWash,
        border = BorderStroke(1.dp, GoldBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = LiquidGold, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingIconBox(icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = IvoryText)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = PlatinumMuted)
        }
    }
}
