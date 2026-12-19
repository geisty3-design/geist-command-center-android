package com.geist.commandcenter.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.FamilyProfile
import com.geist.commandcenter.data.HeadingHomeEtaBuilder
import com.geist.commandcenter.data.HouseholdBinderCardItem
import com.geist.commandcenter.data.HouseholdBinderCatalog
import com.geist.commandcenter.data.QrMatrixEncoder
import com.geist.commandcenter.data.YouthScoutAdvancement
import com.geist.commandcenter.ui.GeistTab
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.UUID

private const val LIVE_PWA_BASE_URL = "https://geisty3-design.github.io/geist-command-center/"
private const val LIVE_PIXEL_APK_URL = "https://github.com/geisty3-design/geist-command-center-android/releases/latest"

// ============================================================================
// 1. NATIVE PIXEL BIOMETRIC (FINGERPRINT / FACE) + 4-DIGIT PIN VAULT HELPER
// ============================================================================

object PixelVaultAuthenticator {
    fun canUseDeviceBiometricOrLock(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isDeviceSecure == true && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
    }

    fun promptPixelBiometric(
        context: Context,
        title: String = "Unlock Geist Private Vault",
        subtitle: String = "Touch Pixel Fingerprint sensor or look at screen to unlock your Journal & Vault",
        onSuccess: () -> Unit,
        onFallbackToPin: () -> Unit,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !canUseDeviceBiometricOrLock(context)) {
            onFallbackToPin()
            return
        }
        runCatching {
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Modern Android 11–16 Class 3 Fingerprint / Face + Device Credential authenticators
                builder.setAllowedAuthenticators(
                    android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            } else {
                builder.setNegativeButton(
                    "Use PIN",
                    context.mainExecutor,
                ) { _, _ -> onFallbackToPin() }
            }
            val prompt = builder.build()
            prompt.authenticate(
                CancellationSignal(),
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onFallbackToPin()
                    }
                },
            )
        }.onFailure {
            onFallbackToPin()
        }
    }
}

// ============================================================================
// 2. PRIVATE VAULT LOCK SCREEN / GATE CARD (AUTO-TRIGGERS PIXEL FINGERPRINT)
// ============================================================================

@Composable
fun PrivateVaultGateCard(
    title: String = "Private Vault Locked",
    subtitle: String = "Anchor Journal, hourly pay & clinic door codes stay private when sharing your phone or Family Hub.",
    savedPin: String,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    val canBiometric = remember(context) { PixelVaultAuthenticator.canUseDeviceBiometricOrLock(context) }

    // Instant zero-extra-tap Biometric Fingerprint / Face prompt when opening locked Journal
    androidx.compose.runtime.LaunchedEffect(biometricEnabled, canBiometric) {
        if (biometricEnabled && canBiometric) {
            PixelVaultAuthenticator.promptPixelBiometric(
                context = context,
                onSuccess = onUnlocked,
                onFallbackToPin = {},
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BentoCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Gold500, modifier = Modifier.size(32.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (canBiometric) {
                Button(
                    onClick = {
                        PixelVaultAuthenticator.promptPixelBiometric(
                            context = context,
                            onSuccess = onUnlocked,
                            onFallbackToPin = {},
                        )
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Gold400, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock with Pixel Fingerprint / Face", fontWeight = FontWeight.Bold)
                }
            }

            if (savedPin.isNotBlank()) {
                ModernTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = it.filter(Char::isDigit).take(6)
                        pinError = false
                        if (pinInput == savedPin) {
                            onUnlocked()
                        }
                    },
                    label = "Enter Vault PIN",
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (pinError) {
                    Text(
                        "Incorrect Vault PIN.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (pinInput == savedPin) onUnlocked() else pinError = true
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unlock with PIN")
                }
            } else if (!biometricEnabled || !PixelVaultAuthenticator.canUseDeviceBiometricOrLock(context)) {
                Button(
                    onClick = onUnlocked,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Unlock Vault")
                }
            }
        }
    }
}

// ============================================================================
// 3. FAMILY PROFILE SWITCHER, QR BEAM, SHARED SYNC & LIFETIME BACKUP DIALOG
// ============================================================================

private data class QrShareTarget(
    val id: String,
    val label: String,
    val url: String,
    val caption: String,
)

@Composable
fun FamilyPortabilityCenterDialog(
    state: GeistUiState,
    viewModel: GeistViewModel,
    activeProfile: FamilyProfile,
    vaultUnlocked: Boolean,
    onSelectProfile: (FamilyProfile) -> Unit,
    onSetVaultUnlocked: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var section by remember { mutableStateOf("profiles") } // profiles | qr | sync | vault
    var statusBanner by remember { mutableStateOf("") }

    val savedPin = state.settings["vaultPin"].orEmpty()
    val biometricOn = state.settings["vaultBiometricEnabled"] == "true"
    val vaultProtectionConfigured = biometricOn || savedPin.isNotBlank()

    var pendingAdminSwitchPinPrompt by remember { mutableStateOf(false) }
    var switchPinInput by remember { mutableStateOf("") }
    var switchPinError by remember { mutableStateOf(false) }

    var newPinDraft by remember(savedPin) { mutableStateOf(savedPin) }

    // SAF launchers for Lifetime Portable .geistbackup.json & Family .geistfamily.json
    val exportFullLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPortableBackupToUri(context, uri, familyOnly = false) { msg ->
                statusBanner = msg
            }
        }
    }
    val exportFamilyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPortableBackupToUri(context, uri, familyOnly = true) { msg ->
                statusBanner = msg
            }
        }
    }
    val importPortableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPortableBackupFromUri(context, uri) { msg ->
                statusBanner = msg
            }
        }
    }

    val qrTargets = remember {
        listOf(
            QrShareTarget(
                id = "pixel",
                label = "New Pixel APK",
                url = LIVE_PIXEL_APK_URL,
                caption = "Scan on any new Android phone to install the latest signed Geist Command Center APK.",
            ),
            QrShareTarget(
                id = "alyssa",
                label = "Alyssa",
                url = "${LIVE_PWA_BASE_URL}?profile=alyssa",
                caption = "Opens Alyssa's Co-Captain Mode (Family Hub, 2016 Kia Soul Garage & Today's Clinic Town).",
            ),
            QrShareTarget(
                id = "aubree",
                label = "Aubree",
                url = "${LIVE_PWA_BASE_URL}?profile=aubree",
                caption = "Opens Aubree's Star-to-Life/Eagle Advancement, Softball & Marching Band Hub.",
            ),
            QrShareTarget(
                id = "chase",
                label = "Chase",
                url = "${LIVE_PWA_BASE_URL}?profile=chase",
                caption = "Opens Chase's Scout Rank Tracker, Baseball Pitch Counter & BICYFL Football Hub.",
            ),
            QrShareTarget(
                id = "donna",
                label = "Mom (Donna)",
                url = "${LIVE_PWA_BASE_URL}?profile=donna",
                caption = "Opens Mom (Donna)'s Simple Big-Button Errand & Support View on any iPhone or Android.",
            ),
        )
    }
    var selectedQrTarget by remember { mutableStateOf(qrTargets[0]) }

    fun handleRequestProfile(target: FamilyProfile) {
        if (target == FamilyProfile.YOU && activeProfile != FamilyProfile.YOU && vaultProtectionConfigured && !vaultUnlocked) {
            if (biometricOn && PixelVaultAuthenticator.canUseDeviceBiometricOrLock(context)) {
                PixelVaultAuthenticator.promptPixelBiometric(
                    context = context,
                    title = "Switch to Full Command (Admin)",
                    subtitle = "Authenticate to unlock private CCMA, Pay & Journal tabs",
                    onSuccess = {
                        onSetVaultUnlocked(true)
                        onSelectProfile(FamilyProfile.YOU)
                    },
                    onFallbackToPin = {
                        if (savedPin.isNotBlank()) pendingAdminSwitchPinPrompt = true
                    },
                )
            } else if (savedPin.isNotBlank()) {
                pendingAdminSwitchPinPrompt = true
            } else {
                onSelectProfile(target)
            }
        } else {
            if (target != FamilyProfile.YOU && vaultProtectionConfigured) {
                onSetVaultUnlocked(false)
            }
            onSelectProfile(target)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Family & Future-Phone Hub", fontWeight = FontWeight.ExtraBold)
                Text(
                    text = "Active Mode: ${activeProfile.badgeTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.height(470.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        listOf(
                            "profiles" to "Profiles",
                            "qr" to "QR Beam",
                            "sync" to "Phone & Family Sync",
                            "vault" to "Private Vault",
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = section == key,
                                onClick = { section = key },
                                label = { Text(label, fontWeight = FontWeight.Bold) },
                            )
                        }
                    }
                }

                if (statusBanner.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = statusBanner,
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                if (pendingAdminSwitchPinPrompt) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Enter Private Vault PIN for Full Command", fontWeight = FontWeight.Bold)
                                ModernTextField(
                                    value = switchPinInput,
                                    onValueChange = {
                                        switchPinInput = it.filter(Char::isDigit).take(6)
                                        switchPinError = false
                                    },
                                    label = "Vault PIN",
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (switchPinError) {
                                    Text("Incorrect PIN", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (switchPinInput == savedPin) {
                                                pendingAdminSwitchPinPrompt = false
                                                switchPinInput = ""
                                                onSetVaultUnlocked(true)
                                                onSelectProfile(FamilyProfile.YOU)
                                            } else {
                                                switchPinError = true
                                            }
                                        },
                                        shape = CircleShape,
                                    ) { Text("Unlock") }
                                    TextButton(onClick = { pendingAdminSwitchPinPrompt = false }) { Text("Cancel") }
                                }
                            }
                        }
                    }
                }

                if (section == "profiles") {
                    item {
                        Text(
                            "Switch profiles when sharing this device or setting up a phone for Alyssa, Aubree, Chase, or Mom (Donna). Non-admin profiles hide your private journal, hourly pay, and clinic door codes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(FamilyProfile.entries.size) { idx ->
                        val prof = FamilyProfile.entries[idx]
                        val selected = prof == activeProfile
                        TonalListTile(
                            onClick = { handleRequestProfile(prof) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prof.badgeTitle, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold)
                                    Text(prof.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected) {
                                    StatusCapsule(text = "Active", containerColor = Gold500, contentColor = Color(0xFF14221B))
                                }
                            }
                        }
                    }
                }

                if (section == "qr") {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Point any future Pixel, iPhone, or tablet camera at this offline QR code to install or open directly in that family member's profile:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                qrTargets.forEach { t ->
                                    FilterChip(
                                        selected = selectedQrTarget.id == t.id,
                                        onClick = { selectedQrTarget = t },
                                        label = { Text(t.label) },
                                    )
                                }
                            }

                            val matrix = remember(selectedQrTarget.url) {
                                QrMatrixEncoder.encode(selectedQrTarget.url)
                            }

                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color.White,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Canvas(modifier = Modifier.size(196.dp)) {
                                        val n = matrix.size
                                        val quiet = 2
                                        val total = n + quiet * 2
                                        val cell = size.minDimension / total.toFloat()
                                        drawRect(Color.White)
                                        for (r in 0 until n) {
                                            for (c in 0 until n) {
                                                if (matrix[r][c]) {
                                                    drawRect(
                                                        color = Color(0xFF0F241A),
                                                        topLeft = Offset((c + quiet) * cell, (r + quiet) * cell),
                                                        size = Size(cell * 1.03f, cell * 1.03f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = selectedQrTarget.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFF0F241A),
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = selectedQrTarget.caption,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF334155),
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Geist Command Center (${selectedQrTarget.label})")
                                            putExtra(Intent.EXTRA_TEXT, "${selectedQrTarget.caption}\n${selectedQrTarget.url}")
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Geist Link"))
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share Link")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("Geist Link", selectedQrTarget.url))
                                        statusBanner = "Copied ${selectedQrTarget.label} link to clipboard!"
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy URL")
                                }
                            }
                        }
                    }
                }

                if (section == "sync") {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("1. Zero-Setup New Phone Auto-Restore", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text(
                                "Encrypted Android Cloud Backup + automatic Google Drive restore from Geisty3@gmail.com brings all 51 clinic playbooks, Kia Soul miles, hours, Merit Badges & journals to every future phone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    viewModel.runNewPhoneAutoRestoreNow { msg -> statusBanner = msg }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("1-Tap Restore from Google Drive Now", fontWeight = FontWeight.Bold)
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Text("2. \$0/mo Shared Family Board (geist-family-shared.json)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text(
                                "Syncs ONLY shared family schedules, Donna's errands, 2023 & 2016 Kia Soul maintenance, Aubree/Chase Scout checklists, and today's clinic town — never your private journal, pay, or door codes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { viewModel.pushFamilySharedDriveNow { statusBanner = it } },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Push Family")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.pullFamilySharedDriveNow { statusBanner = it } },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Pull Family")
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Text("3. Lifetime Portable Offline Backup (.geistbackup)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            if (activeProfile.isVaultOwner) {
                                OutlinedButton(
                                    onClick = {
                                        exportFullLauncher.launch("geist-full-vault-${LocalDate.now()}.geistbackup.json")
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Export Full Personal Vault (.geistbackup.json)")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        exportFamilyLauncher.launch("geist-family-shared-${LocalDate.now()}.geistfamily.json")
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Export Family File")
                                }
                                OutlinedButton(
                                    onClick = {
                                        importPortableLauncher.launch(arrayOf("application/json", "*/*"))
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Import Backup")
                                }
                            }
                        }
                    }
                }

                if (section == "vault") {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Protect your Anchor Journal, hourly wage rate, clinic door codes, and Full Command switcher with Pixel Fingerprint / Face Unlock and/or a 4-digit PIN.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pixel Biometric / Screen Lock", fontWeight = FontWeight.Bold)
                                    Text(
                                        if (PixelVaultAuthenticator.canUseDeviceBiometricOrLock(context))
                                            "Use Pixel Fingerprint or Face Unlock"
                                        else
                                            "Set a Pixel screen lock in Android Settings to enable biometrics",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = biometricOn,
                                    onCheckedChange = { enabled ->
                                        viewModel.saveSetting("vaultBiometricEnabled", if (enabled) "true" else "false")
                                        if (enabled) onSetVaultUnlocked(true)
                                    },
                                )
                            }

                            ModernTextField(
                                value = newPinDraft,
                                onValueChange = { newPinDraft = it.filter(Char::isDigit).take(6) },
                                label = "Optional 4–6 Digit Vault PIN (leave blank to clear)",
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        viewModel.saveSetting("vaultPin", newPinDraft.trim())
                                        if (newPinDraft.isNotBlank()) onSetVaultUnlocked(true)
                                        statusBanner = if (newPinDraft.isBlank()) "Cleared Vault PIN." else "Saved Private Vault PIN!"
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Save Vault PIN")
                                }
                                if (vaultProtectionConfigured && vaultUnlocked) {
                                    OutlinedButton(
                                        onClick = {
                                            onSetVaultUnlocked(false)
                                            statusBanner = "Private Vault locked."
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Lock Now")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.Bold) }
        },
    )
}

// ============================================================================
// 4. 1-TAP "TEXT HEADING-HOME ETA TO ALYSSA" BUTTON (TIME CLOCK & CLINIC)
// ============================================================================

@Composable
fun HeadingHomeEtaRow(
    clinic: ClinicEntity?,
    savedAlyssaPhone: String,
    onSaveAlyssaPhone: (String) -> Unit,
) {
    val context = LocalContext.current
    var showPhoneEditor by remember { mutableStateOf(false) }
    var phoneDraft by remember(savedAlyssaPhone) { mutableStateOf(savedAlyssaPhone) }
    val summary = remember(clinic?.id) { HeadingHomeEtaBuilder.build(clinic) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    val uri = if (savedAlyssaPhone.isNotBlank()) {
                        Uri.parse("smsto:${Uri.encode(savedAlyssaPhone)}")
                    } else {
                        Uri.parse("smsto:")
                    }
                    val smsIntent = Intent(Intent.ACTION_SENDTO, uri).apply {
                        putExtra("sms_body", summary.smsBody)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(smsIntent) }.onFailure {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, summary.smsBody)
                        }
                        context.startActivity(Intent.createChooser(share, "Send Heading-Home ETA"))
                    }
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Text Alyssa ETA (~${summary.etaLabel12h})",
                    fontWeight = FontWeight.Bold,
                )
            }
            IconButton(onClick = { showPhoneEditor = !showPhoneEditor }) {
                Icon(Icons.Default.Edit, contentDescription = "Set Alyssa SMS Number", modifier = Modifier.size(18.dp))
            }
        }

        if (showPhoneEditor) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModernTextField(
                    value = phoneDraft,
                    onValueChange = { phoneDraft = it },
                    label = "Alyssa Mobile # (optional)",
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onSaveAlyssaPhone(phoneDraft.trim())
                        showPhoneEditor = false
                    },
                    shape = CircleShape,
                ) { Text("Save") }
            }
        }
    }
}

// ============================================================================
// 5. ROLE-BASED CARDS: ALYSSA CO-CAPTAIN, AUBREE STAR-TO-EAGLE, CHASE RANK,
//    HOUSEHOLD FRIDGE BINDER & MOM (DONNA) SIMPLE BIG-BUTTON SCREEN
// ============================================================================

@Composable
fun AlyssaCoCaptainHeroCard(
    state: GeistUiState,
    onOpenGarage: () -> Unit,
) {
    val todayIso = LocalDate.now().toString()
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val activePunch = state.timeEntries.firstOrNull { it.isActive }
    val todayShift = state.shifts.firstOrNull { it.dateIso == todayIso }
    val alyssaKia = state.vehicles.firstOrNull { it.id == "kia-2016" } ?: state.vehicles.lastOrNull()

    val shiftHeadline = when {
        activePunch != null -> {
            val cName = if (activePunch.clinicId == "admin") "Admin" else clinicMap[activePunch.clinicId]?.name ?: activePunch.clinicId
            "Currently at Dermatology Partners $cName (since ${CommuteMath.formatTime12h(activePunch.clockInTime)})"
        }
        todayShift != null -> {
            val cName = clinicMap[todayShift.clinicId]?.name ?: todayShift.clinicId
            "Today's Clinic: $cName · ${CommuteMath.formatTime12h(todayShift.startTime)} – ${CommuteMath.formatTime12h(todayShift.endTime)}"
        }
        else -> "No clinic shift logged for today — Home / Off Clinic"
    }

    ExpressiveHeroCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusCapsule(text = "ALYSSA · CO-CAPTAIN MODE", containerColor = Gold500, contentColor = Color(0xFF14221B))
            if (alyssaKia != null) {
                val oilLeft = alyssaKia.oilIntervalMiles - (alyssaKia.odometer - alyssaKia.lastOilOdometer).coerceAtLeast(0)
                StatusCapsule(
                    text = "2016 Kia: ${oilLeft} mi to oil",
                    containerColor = Color.White.copy(alpha = 0.16f),
                    contentColor = Color.White,
                )
            }
        }
        Text("Family Co-Captain Overview", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text(shiftHeadline, style = MaterialTheme.typography.bodyMedium, color = Gold400, fontWeight = FontWeight.SemiBold)

        if (alyssaKia != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenGarage),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                        Text(
                            "${alyssaKia.name} · ${alyssaKia.odometer} mi",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text("Garage →", style = MaterialTheme.typography.labelMedium, color = Gold400, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun YouthAdvancementChecklistCard(
    title: String,
    subtitle: String,
    milestones: List<com.geist.commandcenter.data.YouthAdvancementMilestone>,
    donePipe: String?,
    onToggleMilestone: (String) -> Unit,
) {
    val doneIds = remember(donePipe) { YouthScoutAdvancement.parseDoneIds(donePipe) }
    val pct = if (milestones.isEmpty()) 0f else doneIds.count { id -> milestones.any { it.id == id } }.toFloat() / milestones.size.toFloat()
    var expanded by remember { mutableStateOf(true) }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Hide" else "Show (${(pct * 100).toInt()}%)")
            }
        }

        LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier.fillMaxWidth().height(9.dp),
            strokeCap = StrokeCap.Round,
            color = Forest800,
        )

        if (expanded) {
            milestones.forEach { m ->
                val checked = m.id in doneIds
                TonalListTile(onClick = { onToggleMilestone(m.id) }) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(checked = checked, onCheckedChange = { onToggleMilestone(m.id) })
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusCapsule(text = m.rankTag, containerColor = Gold500, contentColor = Color(0xFF14221B))
                                Text(
                                    text = m.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                )
                            }
                            Text(m.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HouseholdFridgeBinderCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val cards = remember(state.settings["householdBinderJson"]) {
        HouseholdBinderCatalog.parseCards(state.settings["householdBinderJson"])
    }
    var editingItem by remember { mutableStateOf<HouseholdBinderCardItem?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var catDraft by remember { mutableStateOf("Household") }
    var titleDraft by remember { mutableStateOf("") }
    var detailDraft by remember { mutableStateOf("") }

    fun openEditor(item: HouseholdBinderCardItem?) {
        editingItem = item
        catDraft = item?.category ?: "Household"
        titleDraft = item?.title ?: ""
        detailDraft = item?.detail ?: ""
        showForm = true
    }

    CollapsibleBentoCard(
        title = "Household \"Fridge Door\" Binder",
        subtitle = "Kia Soul specs, Birdsboro home notes, troop/coach contacts & family sizes",
        badgeText = "${cards.size} cards",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Synced with Shared Family Hub",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { openEditor(null) },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Card", fontWeight = FontWeight.Bold)
            }
        }

        if (showForm) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = catDraft, onValueChange = { catDraft = it }, label = "Category (e.g. Garage, Home, Troop)", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = titleDraft, onValueChange = { titleDraft = it }, label = "Card Title", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = detailDraft, onValueChange = { detailDraft = it }, label = "Details / Specs / Contacts", minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (titleDraft.isNotBlank()) {
                                    val updatedItem = HouseholdBinderCardItem(
                                        id = editingItem?.id ?: "binder-${UUID.randomUUID().toString().take(8)}",
                                        category = catDraft.trim().ifBlank { "Household" },
                                        title = titleDraft.trim(),
                                        detail = detailDraft.trim(),
                                    )
                                    val next = if (editingItem != null) {
                                        cards.map { if (it.id == updatedItem.id) updatedItem else it }
                                    } else {
                                        cards + updatedItem
                                    }
                                    viewModel.saveSetting("householdBinderJson", HouseholdBinderCatalog.serializeCards(next))
                                    showForm = false
                                }
                            },
                            shape = CircleShape,
                        ) { Text("Save Card") }
                        TextButton(onClick = { showForm = false }) { Text("Cancel") }
                    }
                }
            }
        }

        cards.forEach { card ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusCapsule(text = card.category)
                    Row {
                        IconButton(onClick = { openEditor(card) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                val next = cards.filterNot { it.id == card.id }
                                viewModel.saveSetting("householdBinderJson", HouseholdBinderCatalog.serializeCards(next))
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Text(card.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(card.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun MomDonnaSimpleSupportScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    var newRequestText by remember { mutableStateOf("") }
    var newRequestNote by remember { mutableStateOf("") }
    var addedFeedback by remember { mutableStateOf(false) }

    val donnaItems = remember(state.familyItems) {
        state.familyItems.filter { it.lane == "donna" }
    }
    val todayIso = LocalDate.now().toString()
    val todayShift = state.shifts.firstOrNull { it.dateIso == todayIso }
    val clinicName = todayShift?.let { sh -> state.clinics.firstOrNull { it.id == sh.clinicId }?.name ?: sh.clinicId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            ExpressiveHeroCard {
                StatusCapsule(text = "MOM (DONNA) · SIMPLE VIEW", containerColor = Gold500, contentColor = Color(0xFF14221B))
                Text(
                    text = "Hi Mom! Need an Errand or Grocery Pickup?",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
                Text(
                    text = if (todayShift != null && clinicName != null) {
                        "Chad's Clinic Today: $clinicName (${CommuteMath.formatTime12h(todayShift.startTime)} – ${CommuteMath.formatTime12h(todayShift.endTime)})"
                    } else {
                        "Add anything you need below and it goes straight onto our Family Hub list."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Gold400,
                )
            }
        }

        item {
            BentoCard {
                Text("Add Errand, Grocery, or Household Item", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                ModernTextField(
                    value = newRequestText,
                    onValueChange = {
                        newRequestText = it
                        addedFeedback = false
                    },
                    label = "What do you need? (e.g. Milk & pharmacy pickup)",
                    modifier = Modifier.fillMaxWidth(),
                )
                ModernTextField(
                    value = newRequestNote,
                    onValueChange = { newRequestNote = it },
                    label = "Optional day or note",
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        if (newRequestText.isNotBlank()) {
                            viewModel.addFamilyItem(
                                lane = "donna",
                                title = newRequestText.trim(),
                                subtag = "Mom Request",
                                dueDateIso = "",
                                notes = newRequestNote.trim(),
                            )
                            newRequestText = ""
                            newRequestNote = ""
                            addedFeedback = true
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add to Errand List", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                }
                if (addedFeedback) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Forest800)
                        Text("Added to the Family Errand List!", fontWeight = FontWeight.Bold, color = Forest800)
                    }
                }
            }
        }

        item {
            BentoCard {
                Text("Current Errands & Support List (${donnaItems.count { !it.completed }} open)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                if (donnaItems.isEmpty()) {
                    Text("All errands caught up right now!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    donnaItems.forEach { item ->
                        TonalListTile(onClick = { viewModel.toggleFamilyItem(item) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Checkbox(checked = item.completed, onCheckedChange = { viewModel.toggleFamilyItem(item) })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                    if (item.notes.isNotBlank()) {
                                        Text(item.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(50.dp),
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Open Phone", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(50.dp),
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Send Text", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            HouseholdFridgeBinderCard(state = state, viewModel = viewModel)
        }
    }
}
