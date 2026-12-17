package com.geist.commandcenter.ui.screens

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500

private const val RELEASE_SHA1 = "A7:27:23:73:4D:F0:20:FE:4B:32:BB:69:E8:74:25:38:C4:9E:EF:F4"
private const val APP_PACKAGE = "com.geist.commandcenter"

@Composable
fun GoogleHubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()

    var subTab by remember { mutableStateOf("calendar") } // calendar | drive | tasks | gmail
    var showOAuthSetup by remember { mutableStateOf(false) }
    var clientIdInput by remember(state.settings["googleOAuthClientId"]) {
        mutableStateOf(state.settings["googleOAuthClientId"].orEmpty())
    }

    // 1. Pixel System Google Account Picker (Zero permissions required!)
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

    // 2. Runtime Calendar Permission Launcher (Zero-setup multi-account Pixel Calendar discovery)
    val calendarPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAllGoogleServices(context, silent = false)
    }

    // 3. Google Drive SAF Create / Save Launcher (Works across ALL Pixel Google Drive accounts)
    val driveCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.saveSyncBackupToSafUri(context, uri)
        }
    }

    // 4. Google Drive SAF Open / Restore Launcher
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "MULTI-ACCOUNT GOOGLE WORKSPACE & PIXEL HUB",
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold500,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("Connected Google Accounts", style = MaterialTheme.typography.headlineMedium)
                }
                TextButton(onClick = onClose) { Text("Done") }
            }
        }

        // Status & Quick Action Bar
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = hubState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { viewModel.refreshAllGoogleServices(context, silent = false) },
                            enabled = !hubState.syncing,
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Sync all Google accounts")
                        }
                    }

                    // Zero-Setup Pixel Buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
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
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Link Pixel Account")
                        }

                        OutlinedButton(
                            onClick = {
                                calendarPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR,
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scan All Calendars")
                        }
                    }

                    // Optional OAuth Sign-In for Gmail + Google Tasks + Direct Drive REST API
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (clientIdInput.isBlank()) {
                                    showOAuthSetup = true
                                } else {
                                    viewModel.startGoogleOAuthFlow(context, clientIdInput)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("+ Authorize Gmail / Tasks / Drive API")
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { showOAuthSetup = !showOAuthSetup }) {
                            Text(if (showOAuthSetup) "Hide Setup" else "API Setup")
                        }
                    }

                    if (showOAuthSetup) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Optional: For direct Gmail inbox digest & Google Tasks API sync across accounts, create a free Android OAuth 2.0 Client ID in Google Cloud Console (APIs: Calendar, Drive, Tasks, Gmail):",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                CopyableFieldRow(context, "Package", APP_PACKAGE)
                                CopyableFieldRow(context, "SHA-1", RELEASE_SHA1)
                                OutlinedTextField(
                                    value = clientIdInput,
                                    onValueChange = {
                                        clientIdInput = it
                                        viewModel.saveSetting("googleOAuthClientId", it.trim())
                                    },
                                    label = { Text("Android OAuth Client ID (...apps.googleusercontent.com)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = { viewModel.startGoogleOAuthFlow(context, clientIdInput) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                ) {
                                    Text("Sign In & Add Google Account")
                                }
                            }
                        }
                    }

                    // Connected Accounts List
                    if (state.googleAccounts.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            "CONNECTED GOOGLE ACCOUNTS (${state.googleAccounts.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold500,
                            fontWeight = FontWeight.Bold,
                        )
                        state.googleAccounts.forEach { acc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Forest800)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(acc.email, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    if (acc.source == "oauth") "Full OAuth API + Pixel Sync" else "Pixel On-Device Sync (Calendar & Drive)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Surface(
                                            color = Gold500,
                                            shape = RoundedCornerShape(99.dp),
                                            modifier = Modifier.clickable { viewModel.cycleGoogleAccountRole(acc) },
                                        ) {
                                            Text(
                                                acc.roleLabel,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF14221B),
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        IconButton(onClick = { viewModel.removeGoogleAccount(acc.email) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove account", modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    // Per-Account Service Toggles & Quick Launchers
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    ) {
                                        FilterChip(
                                            selected = acc.syncCalendar,
                                            onClick = { viewModel.toggleGoogleAccountService(acc, "calendar") },
                                            label = { Text("Calendar") },
                                        )
                                        FilterChip(
                                            selected = acc.syncDrive,
                                            onClick = { viewModel.toggleGoogleAccountService(acc, "drive") },
                                            label = { Text("Drive") },
                                        )
                                        FilterChip(
                                            selected = acc.syncTasks,
                                            onClick = { viewModel.toggleGoogleAccountService(acc, "tasks") },
                                            label = { Text("Tasks") },
                                        )
                                        FilterChip(
                                            selected = acc.syncGmail,
                                            onClick = { viewModel.toggleGoogleAccountService(acc, "gmail") },
                                            label = { Text("Gmail") },
                                        )
                                        if (acc.source != "oauth" && clientIdInput.isNotBlank()) {
                                            TextButton(onClick = { viewModel.startGoogleOAuthFlow(context, clientIdInput, acc.email) }) {
                                                Text("Upgrade OAuth")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4 Google Service Switcher Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(
                    selected = subTab == "calendar",
                    onClick = { subTab = "calendar" },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Calendars (${hubState.unifiedEvents.size})") },
                )
                FilterChip(
                    selected = subTab == "drive",
                    onClick = { subTab = "drive" },
                    leadingIcon = { Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Google Drive") },
                )
                FilterChip(
                    selected = subTab == "tasks",
                    onClick = { subTab = "tasks" },
                    leadingIcon = { Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Tasks (${hubState.googleTasks.size})") },
                )
                FilterChip(
                    selected = subTab == "gmail",
                    onClick = { subTab = "gmail" },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Gmail (${hubState.gmailMessages.size})") },
                )
            }
        }

        // Sub-Tab 1: Multi-Account Google Calendar
        if (subTab == "calendar") {
            item {
                val autoSyncOn = state.settings["autoSyncToGoogleCalendar"] != "false"
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Two-Way Command Center Calendar Sync", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Automatically adds Merit Badge counseling sessions, Frontier District events, Dermatology Partners clinic shifts (with Leave-By alerts), and dated Family items directly to your linked Google Calendars — and merges all your real Google Calendar events into the Weekly Rhythm & Today Briefing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        FilterChip(
                            selected = autoSyncOn,
                            onClick = { viewModel.saveSetting("autoSyncToGoogleCalendar", if (autoSyncOn) "false" else "true") },
                            leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (autoSyncOn) "Auto-Add New MBs & Shifts to Google Calendar: ON" else "Auto-Add New MBs & Shifts to Google Calendar: OFF") },
                        )

                        val writableCalendars = hubState.pixelCalendars.filter { it.canWrite }
                        if (writableCalendars.isEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    calendarPermLauncher.launch(
                                        arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Grant Pixel Calendar Permission to Enable Two-Way Sync")
                            }
                        } else {
                            Button(
                                onClick = { viewModel.pushAllSchedulesToPixelCalendar(context, null) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync All Existing MBs, Shifts & Frontier Events Now")
                            }

                            // Target calendar routing per category when multiple calendars exist
                            listOf(
                                Triple("scouting", "Scouting & Merit Badges Target:", "scoutingCalendarId"),
                                Triple("clinic", "Derm Partners Shifts Target:", "clinicCalendarId"),
                                Triple("family", "Family & Sports Target:", "familyCalendarId"),
                            ).forEach { (cat, label, settingKey) ->
                                val resolved = viewModel.resolveTargetPixelCalendar(context, cat)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "$label ${resolved?.let { "${it.displayName} (${it.accountEmail})" } ?: "Auto"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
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

                            HorizontalDivider()
                            Text("Or Push Everything to One Specific Calendar:", style = MaterialTheme.typography.labelMedium)
                            writableCalendars.forEach { cal ->
                                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cal.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                            Text(cal.accountEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.pushAllSchedulesToPixelCalendar(context, cal) },
                                        ) { Text("Push All Here") }
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        val upcomingEvents = remember(hubState.unifiedEvents) {
                            val todayIso = java.time.LocalDate.now().toString()
                            hubState.unifiedEvents.filter { it.dateIso >= todayIso }
                        }
                        Text("Live Google Calendar Feed (${upcomingEvents.size} upcoming)", style = MaterialTheme.typography.titleMedium)
                        if (upcomingEvents.isEmpty()) {
                            Text(
                                "No upcoming Google Calendar events loaded yet. Tap 'Scan All Calendars' above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            upcomingEvents.take(40).forEach { ev ->
                                val timeSpan = if (ev.endTimeLabel.isNotBlank() && !ev.allDay) "${ev.timeLabel}–${ev.endTimeLabel}" else ev.timeLabel
                                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                "${ev.dateIso} · $timeSpan",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = Gold500,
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
                                            Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            if (ev.geistSyncKey.isNotBlank()) {
                                                Surface(color = Forest800, shape = RoundedCornerShape(99.dp)) {
                                                    Text(
                                                        "Geist Synced",
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                    )
                                                }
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
            }
        }

        // Sub-Tab 2: Multi-Account Google Drive Backup & Cross-Device Sync
        if (subTab == "drive") {
            item {
                val hasPersistedUri = !state.settings["persistedDriveUri"].isNullOrBlank()
                val lastDriveSync = state.settings["lastDriveSyncLabel"] ?: "No Google Drive backup saved yet"

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Google Drive Backup & Cross-Device Sync", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Syncs all 5 modules (Merit Badges, Clinic Shifts, Family Hub, Anchor Journal & Downtime Locker) with any Google Drive account on your Pixel — 100% compatible with the Web PWA.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(lastDriveSync, style = MaterialTheme.typography.labelMedium, color = Gold500, fontWeight = FontWeight.SemiBold)

                        if (hasPersistedUri) {
                            Button(
                                onClick = { viewModel.quickSyncToPersistedDriveUri(context) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("1-Tap Quick Sync to Linked Google Drive File")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { driveCreateLauncher.launch(GoogleWorkspaceRestClient.SYNC_FILENAME) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save to Drive...")
                            }
                            OutlinedButton(
                                onClick = { driveOpenLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restore from Drive")
                            }
                        }

                        if (oauthAccounts.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Direct OAuth Google Drive Cloud Sync", style = MaterialTheme.typography.titleSmall)
                            oauthAccounts.forEach { acc ->
                                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(acc.email, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(onClick = { viewModel.pullCloudDriveOAuth(acc) }) { Text("Pull") }
                                            Button(
                                                onClick = { viewModel.pushCloudDriveOAuth(acc) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                            ) { Text("Push") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tab 3: Multi-Account Google Tasks
        if (subTab == "tasks") {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Google Tasks Across Accounts", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = {
                                val intent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.tasks")
                                    ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://tasks.google.com"))
                                context.startActivity(intent)
                            }) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open Tasks App")
                            }
                        }

                        if (oauthAccounts.isNotEmpty()) {
                            Text("Push Open Family & Scouting Checklists to Google Tasks:", style = MaterialTheme.typography.labelMedium)
                            oauthAccounts.forEach { acc ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(acc.email, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = { viewModel.pushOpenFamilyTasksToGoogleTasks(acc) }) {
                                        Text("Push Open Tasks")
                                    }
                                }
                            }
                            HorizontalDivider()
                        }

                        if (hubState.googleTasks.isEmpty()) {
                            Text(
                                if (oauthAccounts.isEmpty())
                                    "Connect your Google accounts via '+ Authorize Gmail / Tasks / Drive API' above to pull & sync Google Tasks inline, or tap 'Open Tasks App' to open Pixel Google Tasks."
                                else
                                    "No open Google Tasks found across your authorized accounts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            hubState.googleTasks.forEach { task ->
                                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(task.accountEmail, style = MaterialTheme.typography.labelSmall, color = Gold500, fontWeight = FontWeight.SemiBold)
                                            if (task.dueIso.isNotBlank()) {
                                                Text("Due ${task.dueIso}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                                            }
                                        }
                                        Text(task.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        if (task.notes.isNotBlank()) Text(task.notes, style = MaterialTheme.typography.bodySmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            TextButton(onClick = { viewModel.completeRemoteGoogleTask(task) }) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Complete")
                                            }
                                            TextButton(onClick = { viewModel.importGoogleTaskIntoLane(task, "alyssa") }) { Text("-> Family") }
                                            TextButton(onClick = { viewModel.importGoogleTaskIntoLane(task, "donna") }) { Text("-> Donna") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tab 4: Multi-Account Gmail Triage
        if (subTab == "gmail") {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Unified Gmail Inbox Digest", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = {
                                val intent = context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
                                    ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://mail.google.com"))
                                context.startActivity(intent)
                            }) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open Pixel Gmail")
                            }
                        }

                        // Quick account switcher buttons into Gmail
                        if (state.googleAccounts.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                state.googleAccounts.forEach { acc ->
                                    OutlinedButton(onClick = {
                                        val url = "https://mail.google.com/mail/u/?authuser=${Uri.encode(acc.email)}"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }) {
                                        Text("Inbox: ${acc.email.substringBefore("@")}")
                                    }
                                }
                            }
                        }

                        if (hubState.gmailMessages.isEmpty()) {
                            Text(
                                if (oauthAccounts.isEmpty())
                                    "Use the quick Inbox buttons above to jump straight to any Google account in Gmail, or tap '+ Authorize Gmail / Tasks / Drive API' above to view unread & starred threads from all accounts right here."
                                else
                                    "All caught up — no unread or starred threads across your authorized Gmail accounts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            hubState.gmailMessages.forEach { msg ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable {
                                        val url = "https://mail.google.com/mail/u/?authuser=${Uri.encode(msg.accountEmail)}#inbox/${msg.threadId}"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    },
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(msg.from.ifBlank { "Sender" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            Text(msg.accountEmail, style = MaterialTheme.typography.labelSmall, color = Gold500)
                                        }
                                        Text(msg.subject, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(msg.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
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
