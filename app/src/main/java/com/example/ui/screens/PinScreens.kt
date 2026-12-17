package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AuthViewModel
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PinIndicatorDots
import com.example.ui.components.VaultNumericKeypad
import com.example.ui.components.vaultTextFieldColors
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.GoldWash
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnyxBorder
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.SmokedGraphite
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald

@Composable
fun CreatePinScreen(
    authViewModel: AuthViewModel,
    onPinCreated: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var pin by remember { mutableStateOf("") }

    PinEntryScaffold(
        stepLabel = "STEP 1 OF 3",
        title = "Create 6-Digit PIN",
        subtitle = "Your PIN is hashed with PBKDF2-HMAC-SHA256 and never stored in plain text.",
        enteredLength = pin.length,
        errorMessage = null,
        errorPulse = 0,
        onBack = onBack,
        onDigit = { digit ->
            if (pin.length < 6) {
                val updated = pin + digit
                pin = updated
                if (updated.length == 6) {
                    authViewModel.setPendingPin(updated)
                    onPinCreated()
                }
            }
        },
        onBackspace = {
            if (pin.isNotEmpty()) pin = pin.dropLast(1)
        }
    )
}

@Composable
fun ConfirmPinScreen(
    authViewModel: AuthViewModel,
    onPinConfirmed: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    var confirmPin by remember { mutableStateOf("") }

    PinEntryScaffold(
        stepLabel = "STEP 2 OF 3",
        title = "Confirm Your PIN",
        subtitle = "Re-enter your 6-digit vault PIN to verify.",
        enteredLength = confirmPin.length,
        errorMessage = uiState.errorMessage,
        errorPulse = uiState.errorPulse,
        onBack = {
            authViewModel.clearError()
            onBack()
        },
        onDigit = { digit ->
            if (confirmPin.length < 6) {
                val updated = confirmPin + digit
                confirmPin = updated
                if (updated.length == 6) {
                    if (authViewModel.verifyConfirmPin(updated)) {
                        onPinConfirmed()
                    } else {
                        confirmPin = ""
                    }
                }
            }
        },
        onBackspace = {
            authViewModel.clearError()
            if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
        }
    )
}

@Composable
fun RecoverySetupScreen(
    authViewModel: AuthViewModel,
    onRecoverySaved: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var copiedNotice by remember { mutableStateOf(false) }
    var acknowledgedKey by remember { mutableStateOf(false) }
    var addSecurityQuestion by remember { mutableStateOf(true) }
    var question by remember { mutableStateOf("What is the name of your first school?") }
    var answer by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, ObsidianSurface, ObsidianVoid)))
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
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
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "STEP 2B — OFFLINE PIN RECOVERY",
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidGold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Save Your Recovery Key",
                style = MaterialTheme.typography.headlineLarge,
                color = IvoryText,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Shadow Vault works 100% offline. If you forget your PIN, this 24-character key or your offline security question is the only way to reset it.",
                style = MaterialTheme.typography.bodyMedium,
                color = PlatinumMuted,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(18.dp))

            ObsidianCard(goldHighlight = true, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = LiquidGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "24-CHARACTER BACKUP RECOVERY KEY",
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidGold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianVoid,
                    border = BorderStroke(1.dp, GoldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.generatedRecoveryKey,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
                            letterSpacing = 1.sp
                        ),
                        color = IvoryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 16.dp)
                            .testTag("recovery_key_display")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(uiState.generatedRecoveryKey))
                        copiedNotice = true
                    },
                    border = BorderStroke(1.dp, GoldBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_recovery_key_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = LiquidGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (copiedNotice) "Copied to Clipboard" else "Copy Recovery Key",
                        color = LiquidGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            ObsidianCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { addSecurityQuestion = !addSecurityQuestion },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = addSecurityQuestion,
                        onCheckedChange = { addSecurityQuestion = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = ChampagneGold,
                            checkmarkColor = ObsidianVoid
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Add Offline Security Question",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText
                        )
                        Text(
                            text = "Optional secondary recovery option stored hashed locally",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlatinumMuted
                        )
                    }
                }

                if (addSecurityQuestion) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Security Question") },
                        singleLine = true,
                        colors = vaultTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = answer,
                        onValueChange = { answer = it },
                        label = { Text("Your Answer") },
                        singleLine = true,
                        colors = vaultTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_answer_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { acknowledgedKey = !acknowledgedKey }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = acknowledgedKey,
                    onCheckedChange = { acknowledgedKey = it },
                    colors = CheckboxDefaults.colors(
                        checkedColor = ChampagneGold,
                        checkmarkColor = ObsidianVoid
                    ),
                    modifier = Modifier.testTag("acknowledge_recovery_checkbox")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "I have securely recorded my 24-character recovery key.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryText
                )
            }

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.errorMessage!!,
                    color = VaultCrimson,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            GoldPrimaryButton(
                text = if (uiState.isBusy) "Securing Vault..." else "Continue to Biometrics",
                enabled = acknowledgedKey && !uiState.isBusy && (!addSecurityQuestion || (question.isNotBlank() && answer.isNotBlank())),
                onClick = {
                    authViewModel.savePinAndRecovery(
                        securityQuestion = if (addSecurityQuestion) question else null,
                        securityAnswer = if (addSecurityQuestion) answer else null,
                        onSaved = onRecoverySaved
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_recovery_continue_button")
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun VaultUnlockScreen(
    authViewModel: AuthViewModel,
    activity: FragmentActivity?,
    onForgotPin: () -> Unit
) {
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val settings by authViewModel.securitySettings.collectAsStateWithLifecycle()
    var pin by remember { mutableStateOf("") }
    var autoPrompted by remember { mutableStateOf(false) }

    val caps = uiState.biometricCapabilities
    val canUseBiometric = settings.isBiometricEnabled &&
        caps?.isAvailable == true &&
        caps.isEnrolled &&
        uiState.lockoutRemainingSeconds == 0L

    LaunchedEffect(canUseBiometric, activity) {
        if (canUseBiometric && !autoPrompted && activity != null) {
            autoPrompted = true
            authViewModel.launchBiometricUnlock(activity)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, ObsidianSurface, ObsidianVoid)))
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = GoldWash,
                    border = BorderStroke(1.dp, GoldBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Vault Locked",
                            tint = LiquidGold,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (settings.stealthLockHeader) "PIN REQUIRED" else "SHADOW VAULT",
                    style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 2.5.sp),
                    color = IvoryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (settings.stealthLockHeader) {
                        "Enter your 6-digit security passcode"
                    } else {
                        "Enter your 6-digit PIN to decrypt your vault"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlatinumMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(26.dp))

                PinIndicatorDots(
                    enteredLength = pin.length,
                    isError = uiState.errorMessage != null,
                    errorPulse = uiState.errorPulse
                )

                Spacer(modifier = Modifier.height(14.dp))

                when {
                    uiState.lockoutRemainingSeconds > 0L -> {
                        Text(
                            text = "Too many attempts. Try again in ${uiState.lockoutRemainingSeconds}s.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultAmber,
                            textAlign = TextAlign.Center
                        )
                    }
                    uiState.errorMessage != null -> {
                        Text(
                            text = uiState.errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultCrimson,
                            textAlign = TextAlign.Center
                        )
                    }
                    uiState.isBusy -> {
                        CircularProgressIndicator(
                            color = ChampagneGold,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    else -> {
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            VaultNumericKeypad(
                enabled = !uiState.isBusy && uiState.lockoutRemainingSeconds == 0L,
                showBiometricButton = canUseBiometric && activity != null,
                onBiometricClick = {
                    if (activity != null) authViewModel.launchBiometricUnlock(activity)
                },
                onDigitClick = { digit ->
                    if (pin.length < 6) {
                        val updated = pin + digit
                        pin = updated
                        if (updated.length == 6) {
                            authViewModel.verifyUnlockPin(updated)
                            pin = ""
                        }
                    }
                },
                onBackspaceClick = {
                    authViewModel.clearError()
                    if (pin.isNotEmpty()) pin = pin.dropLast(1)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(
                onClick = {
                    authViewModel.clearError()
                    onForgotPin()
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("forgot_pin_button")
            ) {
                Text(
                    text = "Forgot PIN? Recover Vault",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampagneGold
                )
            }
        }
    }
}

@Composable
fun PinRecoveryScreen(
    authViewModel: AuthViewModel,
    onRecovered: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val settings by authViewModel.securitySettings.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var secretInput by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    val hasQuestionTab = settings.hasSecurityQuestion

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, ObsidianSurface, ObsidianVoid)))
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 540.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    authViewModel.clearError()
                    onBack()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Unlock",
                        tint = IvoryText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "OFFLINE PIN RECOVERY",
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidGold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Reset Vault PIN",
                style = MaterialTheme.typography.headlineLarge,
                color = IvoryText
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Verify your backup recovery key${if (hasQuestionTab) " or offline security question" else ""} to set a new 6-digit PIN.",
                style = MaterialTheme.typography.bodyMedium,
                color = PlatinumMuted
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (hasQuestionTab) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = SmokedGraphite,
                    contentColor = LiquidGold,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = ChampagneGold
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            secretInput = ""
                            authViewModel.clearError()
                        },
                        text = { Text("Recovery Key") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            secretInput = ""
                            authViewModel.clearError()
                        },
                        text = { Text("Security Question") }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            ObsidianCard(goldHighlight = true, modifier = Modifier.fillMaxWidth()) {
                if (selectedTab == 1 && hasQuestionTab) {
                    Text(
                        text = "SECURITY QUESTION",
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidGold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = settings.securityQuestionText,
                        style = MaterialTheme.typography.titleMedium,
                        color = IvoryText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = secretInput,
                        onValueChange = { secretInput = it },
                        label = { Text("Security Answer") },
                        singleLine = true,
                        colors = vaultTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recovery_secret_input")
                    )
                } else {
                    OutlinedTextField(
                        value = secretInput,
                        onValueChange = { secretInput = it.uppercase() },
                        label = { Text("24-Character Recovery Key") },
                        placeholder = { Text("XXXX-XXXX-XXXX-XXXX-XXXX-XXXX") },
                        singleLine = true,
                        colors = vaultTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recovery_secret_input")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) newPin = it },
                    label = { Text("New 6-Digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = vaultTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_new_pin_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) confirmPin = it },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = vaultTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_confirm_pin_input")
                )
            }

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = uiState.errorMessage!!,
                    color = VaultCrimson,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            GoldPrimaryButton(
                text = if (uiState.isBusy) "Verifying..." else "Verify & Reset PIN",
                enabled = !uiState.isBusy && secretInput.isNotBlank() && newPin.length == 6 && confirmPin.length == 6,
                onClick = {
                    authViewModel.recoverPinWithBackup(
                        useSecurityQuestion = selectedTab == 1 && hasQuestionTab,
                        recoveryKeyOrAnswer = secretInput,
                        newPin = newPin,
                        confirmPin = confirmPin,
                        onSuccess = onRecovered
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recovery_submit_button")
            )
        }
    }
}

@Composable
private fun PinEntryScaffold(
    stepLabel: String,
    title: String,
    subtitle: String,
    enteredLength: Int,
    errorMessage: String?,
    errorPulse: Int,
    onBack: () -> Unit,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, ObsidianSurface, ObsidianVoid)))
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 480.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stepLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidGold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    modifier = Modifier.size(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = GoldWash,
                    border = BorderStroke(1.dp, GoldBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = LiquidGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = IvoryText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlatinumMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(28.dp))

                PinIndicatorDots(
                    enteredLength = enteredLength,
                    isError = errorMessage != null,
                    errorPulse = errorPulse
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultCrimson,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = "Enter 6 digits",
                        style = MaterialTheme.typography.labelMedium,
                        color = VaultEmerald.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            VaultNumericKeypad(
                onDigitClick = onDigit,
                onBackspaceClick = onBackspace
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
