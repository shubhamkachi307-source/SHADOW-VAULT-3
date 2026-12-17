package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AuthViewModel
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.ObsidianCard
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.GoldWash
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OnyxBorder
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald

@Composable
fun BiometricSetupScreen(
    authViewModel: AuthViewModel,
    activity: FragmentActivity?,
    onComplete: () -> Unit
) {
    BackHandler {
        authViewModel.skipBiometricSetup(onComplete)
    }

    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val caps = uiState.biometricCapabilities

    LaunchedEffect(Unit) {
        authViewModel.refreshBiometricCapabilities()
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
                .widthIn(max = 540.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "STEP 3 OF 3",
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidGold
                )

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    modifier = Modifier.size(72.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = GoldWash,
                    border = BorderStroke(1.dp, GoldBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = "Biometric Security",
                            tint = LiquidGold,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Biometric Unlock",
                    style = MaterialTheme.typography.headlineLarge,
                    color = IvoryText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Shadow Vault inspects your device's real Android BiometricPrompt hardware before enabling fingerprint or face unlock.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlatinumMuted,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            ObsidianCard(goldHighlight = true, modifier = Modifier.fillMaxWidth()) {
                val isReady = caps?.isAvailable == true && caps.isEnrolled
                BiometricCapabilityRow(
                    icon = Icons.Filled.Fingerprint,
                    title = "Fingerprint Hardware",
                    status = when {
                        caps?.hasFingerprintHardware == true && caps.isEnrolled -> "Supported & Enrolled"
                        caps?.hasFingerprintHardware == true -> "Hardware detected (not enrolled)"
                        else -> "Not detected on this device"
                    },
                    isActive = caps?.hasFingerprintHardware == true && caps.isEnrolled
                )

                Spacer(modifier = Modifier.height(14.dp))

                BiometricCapabilityRow(
                    icon = Icons.Filled.Face,
                    title = "Face Recognition Hardware",
                    status = when {
                        caps?.hasFaceHardware == true && caps.isEnrolled -> "Supported & Enrolled"
                        caps?.hasFaceHardware == true -> "Hardware detected (not enrolled)"
                        else -> "Not supported on this device"
                    },
                    isActive = caps?.hasFaceHardware == true && caps.isEnrolled
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid,
                    border = BorderStroke(1.dp, OnyxBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isReady) Icons.Filled.CheckCircle else Icons.Filled.Info,
                            contentDescription = null,
                            tint = if (isReady) VaultEmerald else VaultAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = caps?.statusMessage ?: "Checking device biometric status...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = IvoryText
                        )
                    }
                }
            }

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = uiState.errorMessage!!,
                    color = VaultCrimson,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val canEnroll = caps?.isAvailable == true && caps.isEnrolled && activity != null
                if (canEnroll) {
                    GoldPrimaryButton(
                        text = "Enable Biometric Unlock",
                        onClick = {
                            authViewModel.testAndEnableBiometric(activity!!, onComplete)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enable_biometric_button")
                    )

                    OutlinedButton(
                        onClick = { authViewModel.skipBiometricSetup(onComplete) },
                        border = BorderStroke(1.dp, OnyxBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("skip_biometric_button")
                    ) {
                        Text("Use 6-Digit PIN Only", color = PlatinumMuted)
                    }
                } else {
                    GoldPrimaryButton(
                        text = "Continue with 6-Digit PIN",
                        onClick = { authViewModel.skipBiometricSetup(onComplete) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("continue_pin_only_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun BiometricCapabilityRow(
    icon: ImageVector,
    title: String,
    status: String,
    isActive: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(12.dp),
            color = GoldWash,
            border = BorderStroke(1.dp, GoldBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) LiquidGold else PlatinumMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = IvoryText
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isActive) VaultEmerald else PlatinumMuted
            )
        }
    }
}
