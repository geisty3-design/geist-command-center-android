package com.geist.commandcenter.ui.screens

import android.Manifest
import android.accounts.Account
import android.accounts.AccountManager
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.network.GoogleWorkspaceRestClient
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate

private const val RELEASE_SHA1 = "A7:27:23:73:4D:F0:20:FE:4B:32:BB:69:E8:74:25:38:C4:9E:EF:F4"
private const val APP_PACKAGE = "com.geist.commandcenter"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun GoogleHubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()

    var subTab by remember { mutableStateOf("calendar") }
    var showOAuthSetup by remember { mutableStateOf(false) }
    var clientIdInput by remember(state.settings["googleOAuthClientId"]) {
        mutableStateOf(
            GoogleWorkspaceRestClient.resolveClientId(
                state.settings["googleOAuthClientId"]
            )
        )
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val email = res.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!email.isNullOrBlank()) {
                viewModel.registerPixelGoogleAccount(email)
            }
        }
    }

    val oauthAccountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val email = res.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            val act = context.findActivity()
            if (!email.isNullOrBlank() && act != null) {
                viewModel.authorizePixelAccountNativeOAuth(act, email)
            } else if (!email.isNullOrBlank()) {
                viewModel.registerPixelGoogleAccount(email)
            }
        }
    }

    fun launchNativeGoogleApiAuth(targetEmail: String? = null) {
        val act = context.findActivity()
        val visibleOnDevice = !targetEmail.isNullOrBlank() && runCatching {
            AccountManager.get(context).getAccountsByType("com.google")
                .any { it.name.equals(targetEmail, ignoreCase = true) }
        }.getOrDefault(false)

        if (!targetEmail.isNullOrBlank() && visibleOnDevice && act != null) {
            viewModel.authorizePixelAccountNativeOAuth(act, targetEmail)
        } else {
            val pickerIntent = AccountManager.newChooseAccountIntent(
                targetEmail?.takeIf { it.isNotBlank() }?.let { Account(it, "com.google") },
                null,
                arrayOf("com.google"),
                null,
                null,
                null,
                null,
            )
            oauthAccountPickerLauncher.launch(pickerIntent)
        }
    }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAllGoogleServices(context, silent = false)
    }

    val driveCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.saveSyncBackupToSafUri(context, uri)
        }
    }

    val driveOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreSyncBackupFromSafUri(context, uri)
        }
    }

    val oauthAccounts = state.googleAccounts.filter { it.source == "oauth" && it.accessToken.isNotBlank() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header
        item {
            ExpressiveScreenHeader(
                eyebrow = "Pixel & Google Workspace",
                title = "Google Hub",
                trailing = {
                    Button(onClick = onClose, shape = CircleShape) { Text("Done") }
                },
            )
        }

        // Expressive Multi-Account Connection Hero
        item {
            ExpressiveHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = hubState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5E6DC),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !hubState.syncing) {
                                viewModel.refreshAllGoogleServices(context, silent = false)
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Refresh, contentDescription = "Sync all Google accounts", tint = Gold400, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ExpressivePrimaryButton(
                        text = "Link Pixel Account",
                        icon = Icons.Default.Add,
                        containerColor = Gold500,
                        contentColor = Color(0xFF14221B),
                        onClick = {
                            val intent = AccountManager.newChooseAccountIntent(
                                null,
                                null,
                                arrayOf("com.google"),
                                null,
                                null,
                                null,
                                null,
                            )
                            accountPickerLauncher.launch(intent)
                        },
                        modifier = Modifier.weight(1f),
                    )

                    ExpressivePrimaryButton(
                        text = "Scan Calendars",
                        icon = Icons.Default.CalendarMonth,
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White,
                        onClick = {
                            calendarPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CALENDAR,
                                    Manifest.permission.WRITE_CALENDAR,
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { launchNativeGoogleApiAuth(null) },
                    ) {
                        Text(
                            "+ Authorize Gmail / Tasks / Drive API",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = Gold400,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { showOAuthSetup = !showOAuthSetup }) {
                        Text(if (showOAuthSetup) "Hide API" else "API Info", color = Color.White)
                    }
                }

                if (showOAuthSetup) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "Native Pixel Sign-In uses your Android OAuth 2.0 Client ID directly via Google Play Services (no browser redirect or custom URI scheme needed). Make sure Calendar, Drive, Tasks & Gmail APIs are enabled and your emails are in Audience → Test users:",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            CopyableFieldRow(context, "Package", APP_PACKAGE)
                            CopyableFieldRow(context, "SHA-1", RELEASE_SHA1)
                            ModernTextField(
                                value = clientIdInput,
                                onValueChange = {
                                    clientIdInput = it
                                    viewModel.saveSetting("googleOAuthClientId", it.trim())
                                },
                                label = "Android OAuth Client ID",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            ExpressivePrimaryButton(
                                text = "Authorize Pixel Account (Native In-App)",
                                onClick = { launchNativeGoogleApiAuth(null) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TextButton(
                                onClick = { viewModel.startGoogleOAuthFlow(context, clientIdInput) },
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text(
                                    "Browser PKCE Fallback (requires Custom URI Scheme)",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }

                if (state.googleAccounts.isNotEmpty()) {
                    Text(
                        "CONNECTED ACCOUNTS (${state.googleAccounts.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold400,
                        fontWeight = FontWeight.Bold,
                    )
                    state.googleAccounts.forEach { acc ->
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.White.copy(alpha = 0.11f),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Gold400)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                acc.email,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                if (acc.source == "oauth") "Full OAuth + Pixel Sync" else "Pixel Calendar & Drive Sync",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFD5E6DC),
                                            )
                                        }
                                    }
                                    StatusCapsule(
                                        text = acc.roleLabel,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { viewModel.cycleGoogleAccountRole(acc) },
                                    )
                                    IconButton(onClick = { viewModel.removeGoogleAccount(acc.email) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove account", tint = Color(0xFFD5E6DC), modifier = Modifier.size(17.dp))
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                ) {
                                    listOf(
                                        "calendar" to ("Calendar" to acc.syncCalendar),
                                        "drive" to ("Drive" to acc.syncDrive),
                                        "tasks" to ("Tasks" to acc.syncTasks),
                                        "gmail" to ("Gmail" to acc.syncGmail),
                                    ).forEach { (key, pair) ->
                                        val (label, active) = pair
                                        Surface(
                                            shape = CircleShape,
                                            color = if (active) Gold500 else Color.White.copy(alpha = 0.14f),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { viewModel.toggleGoogleAccountService(acc, key) },
                                        ) {
                                            Text(
                                                label,
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (active) Color(0xFF14221B) else Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    if (acc.source != "oauth") {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.2f),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { launchNativeGoogleApiAuth(acc.email) },
                                        ) {
                                            Text(
                                                "Upgrade OAuth",
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Gold400,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4-Service Capsule Switcher
        item {
            SegmentedPillRow(
                options = listOf(
                    "calendar" to "Cal (${hubState.unifiedEvents.size})",
                    "drive" to "Drive",
                    "tasks" to "Tasks (${hubState.googleTasks.size})",
                    "gmail" to "Mail (${hubState.gmailMessages.size})",
                ),
                selected = subTab,
                onSelect = { subTab = it },
            )
        }

        // Sub-Tab 1: Two-Way Calendar Sync
        if (subTab == "calendar") {
            item {
                val autoSyncOn = state.settings["autoSyncToGoogleCalendar"] != "false"
                BentoCard {
                    Text("Two-Way Calendar Sync", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Automatically adds Merit Badges, Frontier events, Derm Partners shifts (with Leave-By alerts), and dated Family items to your linked Google Calendars.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = CircleShape,
                        color = if (autoSyncOn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .clickable { viewModel.saveSetting("autoSyncToGoogleCalendar", if (autoSyncOn) "false" else "true") },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                if (autoSyncOn) "Auto-Add New MBs & Shifts to Google Calendar: ON" else "Auto-Add New MBs & Shifts to Google Calendar: OFF",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    val writableCalendars = hubState.pixelCalendars.filter { it.canWrite }
                    if (writableCalendars.isEmpty()) {
                        ExpressivePrimaryButton(
                            text = "Grant Pixel Calendar Permission",
                            icon = Icons.Default.CalendarMonth,
                            onClick = {
                                calendarPermLauncher.launch(
                                    arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        ExpressivePrimaryButton(
                            text = "Sync All Existing Items Now",
                            icon = Icons.Default.CalendarMonth,
                            onClick = { viewModel.pushAllSchedulesToPixelCalendar(context, null) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        listOf(
                            Triple("scouting", "Scouting & Merit Badges:", "scoutingCalendarId"),
                            Triple("clinic", "Derm Partners Shifts:", "clinicCalendarId"),
                            Triple("family", "Family & Sports:", "familyCalendarId"),
                        ).forEach { (cat, label, settingKey) ->
                            val resolved = viewModel.resolveTargetPixelCalendar(context, cat)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "$label ${resolved?.let { "${it.displayName} (${it.accountEmail})" } ?: "Auto"}",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                if (writableCalendars.size > 1) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    ) {
                                        writableCalendars.forEach { cal ->
                                            FilterChip(
                                                selected = resolved?.id == cal.id,
                                                onClick = { viewModel.saveSetting(settingKey, cal.id.toString()) },
                                                label = { Text("${cal.displayName} (${cal.accountEmail.substringBefore("@")})") },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Push All Items to One Calendar", style = MaterialTheme.typography.labelLarge)
                        writableCalendars.forEach { cal ->
                            TonalListTile {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cal.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(cal.accountEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.pushAllSchedulesToPixelCalendar(context, cal) },
                                        shape = CircleShape,
                                    ) { Text("Push All") }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val upcomingEvents = remember(hubState.unifiedEvents) {
                        val todayIso = LocalDate.now().toString()
                        hubState.unifiedEvents.filter { it.dateIso >= todayIso }
                    }
                    Text("Live Calendar Feed (${upcomingEvents.size} upcoming)", style = MaterialTheme.typography.titleLarge)
                    if (upcomingEvents.isEmpty()) {
                        Text(
                            "No upcoming Google Calendar events loaded yet. Tap 'Scan Calendars' above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        upcomingEvents.take(40).forEach { ev ->
                            val timeSpan = if (ev.endTimeLabel.isNotBlank() && !ev.allDay) "${ev.timeLabel}–${ev.endTimeLabel}" else ev.timeLabel
                            TonalListTile {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "${ev.dateIso} · $timeSpan",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "${ev.calendarName} · ${ev.accountEmail.substringBefore("@")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(ev.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    if (ev.geistSyncKey.isNotBlank()) {
                                        StatusCapsule(
                                            text = "Geist Synced",
                                            containerColor = Forest800,
                                            contentColor = Color.White,
                                        )
                                    }
                                }
                                if (ev.location.isNotBlank()) {
                                    Text(ev.location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tab 2: Google Drive Sync
        if (subTab == "drive") {
            item {
                val hasPersistedUri = !state.settings["persistedDriveUri"].isNullOrBlank()
                val lastDriveSync = state.settings["lastDriveSyncLabel"] ?: "No Google Drive backup saved yet"

                BentoCard {
                    Text("Google Drive Cloud Backup", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Syncs all 5 modules across any Google Drive account on your Pixel — 100% compatible with the Web PWA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusCapsule(text = lastDriveSync)

                    if (hasPersistedUri) {
                        ExpressivePrimaryButton(
                            text = "1-Tap Quick Sync to Linked Drive File",
                            icon = Icons.Default.CloudUpload,
                            onClick = { viewModel.quickSyncToPersistedDriveUri(context) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        ExpressivePrimaryButton(
                            text = "Save to Drive",
                            icon = Icons.Default.CloudUpload,
                            onClick = { driveCreateLauncher.launch(GoogleWorkspaceRestClient.SYNC_FILENAME) },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = { driveOpenLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).padding(top = 2.dp),
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore")
                        }
                    }

                    if (oauthAccounts.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Direct OAuth Drive Sync", style = MaterialTheme.typography.titleMedium)
                        oauthAccounts.forEach { acc ->
                            TonalListTile {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(acc.email, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { viewModel.pullCloudDriveOAuth(acc) }, shape = CircleShape) { Text("Pull") }
                                        Button(onClick = { viewModel.pushCloudDriveOAuth(acc) }, shape = CircleShape) { Text("Push") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tab 3: Google Tasks
        if (subTab == "tasks") {
            item {
                BentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Google Tasks", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = {
                            val intent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.tasks")
                                ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://tasks.google.com"))
                            context.startActivity(intent)
                        }) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tasks App")
                        }
                    }

                    if (oauthAccounts.isNotEmpty()) {
                        oauthAccounts.forEach { acc ->
                            TonalListTile {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(acc.email, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = { viewModel.pushOpenFamilyTasksToGoogleTasks(acc) }, shape = CircleShape) {
                                        Text("Push Open Tasks")
                                    }
                                }
                            }
                        }
                    }

                    if (hubState.googleTasks.isEmpty()) {
                        Text(
                            if (oauthAccounts.isEmpty())
                                "Authorize your Google accounts via '+ Authorize Gmail / Tasks / Drive API' above to pull & complete Google Tasks inline."
                            else
                                "No open Google Tasks across your authorized accounts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        hubState.googleTasks.forEach { task ->
                            TonalListTile {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(task.accountEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    if (task.dueIso.isNotBlank()) {
                                        Text("Due ${task.dueIso}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                                    }
                                }
                                Text(task.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                if (task.notes.isNotBlank()) Text(task.notes, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { viewModel.completeRemoteGoogleTask(task) }) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Complete")
                                    }
                                    TextButton(onClick = { viewModel.importGoogleTaskIntoLane(task, "alyssa") }) { Text("→ Family") }
                                    TextButton(onClick = { viewModel.importGoogleTaskIntoLane(task, "donna") }) { Text("→ Donna") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tab 4: Gmail Digest
        if (subTab == "gmail") {
            item {
                BentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Gmail Digest", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = {
                            val intent = context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
                                ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://mail.google.com"))
                            context.startActivity(intent)
                        }) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pixel Gmail")
                        }
                    }

                    if (state.googleAccounts.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            state.googleAccounts.forEach { acc ->
                                OutlinedButton(
                                    onClick = {
                                        val url = "https://mail.google.com/mail/u/?authuser=${Uri.encode(acc.email)}"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    },
                                    shape = CircleShape,
                                ) {
                                    Text("Inbox: ${acc.email.substringBefore("@")}")
                                }
                            }
                        }
                    }

                    if (hubState.gmailMessages.isEmpty()) {
                        Text(
                            if (oauthAccounts.isEmpty())
                                "Tap any Inbox capsule above to jump straight to that account in Gmail, or authorize Gmail API above for inline priority threads."
                            else
                                "All caught up — no unread or starred threads across your authorized Gmail accounts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        hubState.gmailMessages.forEach { msg ->
                            TonalListTile(
                                onClick = {
                                    val url = "https://mail.google.com/mail/u/?authuser=${Uri.encode(msg.accountEmail)}#inbox/${msg.threadId}"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(msg.from.ifBlank { "Sender" }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(msg.accountEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(msg.subject, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(msg.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyableFieldRow(context: Context, label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        }
        IconButton(onClick = {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText(label, value))
        }) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(16.dp))
        }
    }
}
