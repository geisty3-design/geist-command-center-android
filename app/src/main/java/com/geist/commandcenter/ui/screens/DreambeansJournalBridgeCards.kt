package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.DreambeansIdeaItem
import com.geist.commandcenter.data.DreambeansPixelJournalBridge
import com.geist.commandcenter.data.IncomingShareDraft
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.components.formatFriendlyDateLabel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate

// ============================================================================
// WAVE 9 (v3.4.0) — GOOGLE DREAMBEANS & PIXEL JOURNAL BRIDGE UI
// ============================================================================

fun isPackageInstalledOnPixel(context: Context, packageName: String): Boolean =
    runCatching { context.packageManager.getLaunchIntentForPackage(packageName) != null }
        .getOrDefault(false)

fun openDreambeansOnPixel(context: Context) {
    val launch = runCatching {
        context.packageManager.getLaunchIntentForPackage(DreambeansPixelJournalBridge.DREAMBEANS_PACKAGE)
    }.getOrNull()
    if (launch != null) {
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(launch) }.onSuccess { return }
    }
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(DreambeansPixelJournalBridge.DREAMBEANS_WEB_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(webIntent) }
}

fun openPixelJournalApp(context: Context) {
    val launch = runCatching {
        context.packageManager.getLaunchIntentForPackage(DreambeansPixelJournalBridge.PIXEL_JOURNAL_PACKAGE)
    }.getOrNull()
    if (launch != null) {
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(launch) }.onSuccess { return }
    }
    val playIntent = Intent(Intent.ACTION_VIEW, Uri.parse(DreambeansPixelJournalBridge.PIXEL_JOURNAL_PLAY_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(playIntent) }
}

/**
 * Formats the 5-prompt Morning Anchor or Evening Reflection, copies it cleanly to the Pixel
 * clipboard, attempts a direct ACTION_SEND to Google Pixel Journal (`com.google.android.apps.pixel.aurelius`),
 * and falls back gracefully to opening Pixel Journal (ready to paste in 1 tap) or Android's Share Sheet.
 */
fun crossPostAnchorToPixelJournal(
    context: Context,
    dateIso: String,
    mode: String,
    p1: String,
    p2: String,
    p3: String,
    p4: String,
    p5: String,
    forceSystemShareChooser: Boolean = false,
) {
    val (title, body) = DreambeansPixelJournalBridge.formatAnchorForPixelJournal(
        dateIso = dateIso,
        mode = mode,
        p1 = p1,
        p2 = p2,
        p3 = p3,
        p4 = p4,
        p5 = p5,
    )

    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(title, body))

    if (!forceSystemShareChooser) {
        // 1. Try direct ACTION_SEND into Pixel Journal if it exposes a SEND receiver
        val directShare = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            `package` = DreambeansPixelJournalBridge.PIXEL_JOURNAL_PACKAGE
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val canDirectSend = runCatching {
            directShare.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
        if (canDirectSend) {
            runCatching { context.startActivity(directShare) }.onSuccess {
                Toast.makeText(context, "Sharing reflection to Pixel Journal…", Toast.LENGTH_SHORT).show()
                return
            }
        }

        // 2. If Pixel Journal is installed (sandboxed without ACTION_SEND receiver), open it directly with reflection on clipboard!
        val launchJournal = runCatching {
            context.packageManager.getLaunchIntentForPackage(DreambeansPixelJournalBridge.PIXEL_JOURNAL_PACKAGE)
        }.getOrNull()
        if (launchJournal != null) {
            launchJournal.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launchJournal) }.onSuccess {
                Toast.makeText(
                    context,
                    "Copied reflection to clipboard — tap + in Pixel Journal & paste!",
                    Toast.LENGTH_LONG,
                ).show()
                return
            }
        }
    }

    // 3. Fallback: Open Android Share Sheet so user can pick Pixel Journal, Dreambeans, Keep, or Drive
    val shareChooser = Intent.createChooser(
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        },
        "Share Anchor Reflection",
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(shareChooser) }
}

// ============================================================================
// 1. COMPACT TODAY-VIEW QUICK LAUNCH BAR (DREAMBEANS + PIXEL JOURNAL)
// ============================================================================

@Composable
fun DreambeansAndPixelJournalQuickBar(
    onJumpToJournalTab: () -> Unit,
) {
    val context = LocalContext.current
    val hasDreambeans = remember(context) {
        isPackageInstalledOnPixel(context, DreambeansPixelJournalBridge.DREAMBEANS_PACKAGE)
    }
    val hasPixelJournal = remember(context) {
        isPackageInstalledOnPixel(context, DreambeansPixelJournalBridge.PIXEL_JOURNAL_PACKAGE)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = Forest800,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { openDreambeansOnPixel(context) },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Default.FreeBreakfast,
                    contentDescription = null,
                    tint = Gold400,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (hasDreambeans) "Brew Dreambeans" else "Dreambeans Web",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { openPixelJournalApp(context) },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Default.Book,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (hasPixelJournal) "Open Pixel Journal" else "Get Pixel Journal",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { onJumpToJournalTab() },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    Icons.Default.Share,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Anchor ⇄ Journal Sync",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// ============================================================================
// 2. FULL TWO-WAY BRIDGE BENTO CARD IN ANCHOR JOURNAL SCREEN
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DreambeansAndPixelJournalBridgeCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    activeDateIso: String,
    activeMode: String,
    p1: String,
    p2: String,
    p3: String,
    p4: String,
    p5: String,
    onFillPromptSlot: (Int, String) -> Unit,
) {
    val context = LocalContext.current
    val hasDreambeans = remember(context) {
        isPackageInstalledOnPixel(context, DreambeansPixelJournalBridge.DREAMBEANS_PACKAGE)
    }
    val hasPixelJournal = remember(context) {
        isPackageInstalledOnPixel(context, DreambeansPixelJournalBridge.PIXEL_JOURNAL_PACKAGE)
    }

    val shelfItems = remember(state.settings[DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON]) {
        DreambeansPixelJournalBridge.parseShelfJson(
            state.settings[DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON]
        )
    }

    var importStatusBanner by remember { mutableStateOf("") }
    var showAddIdeaForm by remember { mutableStateOf(false) }
    var ideaTitleDraft by remember { mutableStateOf("") }
    var ideaBodyDraft by remember { mutableStateOf("") }
    var ideaTagDraft by remember { mutableStateOf("Anchor") }

    val zipOrHtmlPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importStatusBanner = "Reading Pixel Journal archive…"
            viewModel.importPixelJournalFromUri(context, uri) { msg ->
                importStatusBanner = msg
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    CollapsibleBentoCard(
        title = "Dreambeans & Pixel Journal Bridge",
        subtitle = "Two-way Share Sheet, Pixel journals.zip importer & 1-tap cross-post",
        icon = Icons.Default.FreeBreakfast,
        badgeText = if (shelfItems.isEmpty()) "Connected" else "${shelfItems.size} saved",
        initiallyExpanded = true,
    ) {
        // Detected Pixel App Status Strip
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusCapsule(
                text = if (hasDreambeans) "☕ Dreambeans Installed ✓" else "☕ Dreambeans (Web / Play)",
                containerColor = if (hasDreambeans) Color(0x2210B981) else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (hasDreambeans) Color(0xFF10B981) else MaterialTheme.colorScheme.onSecondaryContainer,
            )
            StatusCapsule(
                text = if (hasPixelJournal) "📓 Pixel Journal Installed ✓" else "📓 Pixel Journal (Play Store)",
                containerColor = if (hasPixelJournal) Color(0x2210B981) else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (hasPixelJournal) Color(0xFF10B981) else MaterialTheme.colorScheme.onSecondaryContainer,
            )
            StatusCapsule(
                text = "Android Share Target Active ✓",
                containerColor = Gold500.copy(alpha = 0.22f),
                contentColor = MaterialTheme.colorScheme.primary,
            )
        }

        // Primary 2-Way Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { openDreambeansOnPixel(context) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Forest800,
                    contentColor = Color.White,
                ),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.FreeBreakfast, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Dreambeans", fontWeight = FontWeight.ExtraBold)
            }

            Button(
                onClick = {
                    crossPostAnchorToPixelJournal(
                        context = context,
                        dateIso = activeDateIso,
                        mode = activeMode,
                        p1 = p1,
                        p2 = p2,
                        p3 = p3,
                        p4 = p4,
                        p5 = p5,
                    )
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold500,
                    contentColor = Color(0xFF14221B),
                ),
                modifier = Modifier.weight(1.08f),
            ) {
                Icon(Icons.Default.Book, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Send → Pixel Journal", fontWeight = FontWeight.ExtraBold)
            }
        }

        // Pixel Journal journals.zip Importer + System Share Sheet Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    zipOrHtmlPicker.launch(
                        arrayOf(
                            "application/zip",
                            "application/x-zip-compressed",
                            "text/html",
                            "text/plain",
                            "*/*",
                        )
                    )
                },
                shape = CircleShape,
                modifier = Modifier.weight(1.25f),
            ) {
                Text("📥 Import Pixel journals.zip", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    crossPostAnchorToPixelJournal(
                        context = context,
                        dateIso = activeDateIso,
                        mode = activeMode,
                        p1 = p1,
                        p2 = p2,
                        p3 = p3,
                        p4 = p4,
                        p5 = p5,
                        forceSystemShareChooser = true,
                    )
                },
                shape = CircleShape,
                modifier = Modifier.weight(0.75f),
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Share", fontWeight = FontWeight.Bold)
            }
        }

        if (importStatusBanner.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = importStatusBanner,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        TonalListTile {
            Text(
                text = "How two-way sharing works on your Pixel",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "• From Dreambeans or Pixel Journal → Geist: tap Share inside either app and pick \"Save to Geist Command Center\" on your Pixel Share Sheet.\n" +
                    "• From Pixel Journal full archive → Geist: in Pixel Journal Settings → Export your journal (journals.zip), then tap Import Pixel journals.zip above.\n" +
                    "• From Geist → Dreambeans: Dreambeans reads your connected Geisty3@gmail.com Google Calendar — any shift, Frontier event, or family plan you tap + GCal on feeds your daily brew automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Dreambeans Brew & Ideas Shelf
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dreambeans Brew & Ideas Shelf",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Stories & ideas shared from Dreambeans ready to drop into Anchor or Family Hub",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { showAddIdeaForm = !showAddIdeaForm },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(
                        if (showAddIdeaForm) "Close" else "+ Save Idea",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (showAddIdeaForm) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModernTextField(
                        value = ideaTitleDraft,
                        onValueChange = { ideaTitleDraft = it },
                        label = "Dreambeans Story / Idea Title",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = ideaBodyDraft,
                        onValueChange = { ideaBodyDraft = it },
                        label = "Details, link, or takeaway",
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        listOf("Anchor", "Family", "Scouting", "Idea").forEach { tag ->
                            FilterChip(
                                selected = ideaTagDraft == tag,
                                onClick = { ideaTagDraft = tag },
                                label = { Text(tag) },
                            )
                        }
                    }
                    ExpressivePrimaryButton(
                        text = "Save to Dreambeans Shelf",
                        icon = Icons.Default.Check,
                        onClick = {
                            if (ideaTitleDraft.isNotBlank() || ideaBodyDraft.isNotBlank()) {
                                viewModel.saveDreambeansIdea(
                                    title = ideaTitleDraft,
                                    body = ideaBodyDraft,
                                    source = "Dreambeans",
                                    categoryTag = ideaTagDraft,
                                )
                                ideaTitleDraft = ""
                                ideaBodyDraft = ""
                                showAddIdeaForm = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (shelfItems.isEmpty()) {
            TonalListTile {
                Text(
                    text = "Your Dreambeans shelf is clean — share any daily story from Dreambeans (or tap + Save Idea) and promote it into your Morning Anchor or Family Hub in 1 tap.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                shelfItems.forEach { idea ->
                    DreambeansShelfRow(
                        idea = idea,
                        onSendToActivePrompt5 = {
                            val snippet = buildString {
                                append("[${idea.source}")
                                if (idea.title.isNotBlank()) append(" · ${idea.title}")
                                append("] ")
                                append(idea.body.ifBlank { idea.title })
                            }
                            onFillPromptSlot(5, snippet)
                            viewModel.routeSharedOrShelfTextToAnchor(
                                title = idea.title,
                                body = idea.body,
                                source = idea.source,
                                dateIso = activeDateIso,
                                mode = activeMode,
                                promptSlot = 5,
                                markShelfItemId = idea.id,
                                navigateToJournal = false,
                            )
                            Toast.makeText(context, "Added to Prompt #5!", Toast.LENGTH_SHORT).show()
                        },
                        onPromoteToFamily = {
                            viewModel.promoteDreambeansIdeaToFamilyHub(idea, lane = "alyssa")
                            Toast.makeText(context, "Added to Alyssa & Family Hub!", Toast.LENGTH_SHORT).show()
                        },
                        onDelete = { viewModel.deleteDreambeansIdea(idea.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DreambeansShelfRow(
    idea: DreambeansIdeaItem,
    onSendToActivePrompt5: () -> Unit,
    onPromoteToFamily: () -> Unit,
    onDelete: () -> Unit,
) {
    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusCapsule(
                        text = idea.source,
                        containerColor = Gold500.copy(alpha = 0.24f),
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = formatFriendlyDateLabel(idea.dateIso),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = idea.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (idea.body.isNotBlank()) {
                    Text(
                        text = idea.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete idea", modifier = Modifier.size(17.dp))
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onSendToActivePrompt5,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Forest800,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (idea.promotedToAnchor) "✓ In Anchor (#5)" else "→ Prompt #5 (Looking Forward)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            OutlinedButton(
                onClick = onPromoteToFamily,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (idea.promotedToFamily) "✓ In Family Hub" else "→ Family Hub",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// ============================================================================
// 3. GLOBAL INCOMING SHARE ROUTER SHEET (DREAMBEANS / PIXEL JOURNAL -> GEIST)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomingDreambeansJournalShareSheet(
    draft: IncomingShareDraft,
    viewModel: GeistViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleText by remember(draft) { mutableStateOf(draft.title) }
    var bodyText by remember(draft) { mutableStateOf(draft.body) }
    var selectedLane by remember { mutableStateOf("alyssa") }
    val todayIso = remember { LocalDate.now().toString() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 12.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusCapsule(
                    text = "Shared from ${draft.sourceLabel}",
                    containerColor = Gold500,
                    contentColor = Color(0xFF14221B),
                )
                Text(
                    text = todayIso,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = "Route into Geist Command Center",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )

            ModernTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = "Title / Headline",
                modifier = Modifier.fillMaxWidth(),
            )

            ModernTextField(
                value = bodyText,
                onValueChange = { bodyText = it },
                label = "Story / Reflection Content",
                singleLine = false,
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            // 1. Morning Anchor Prompt 5 ("What am I looking forward to today?")
            ExpressivePrimaryButton(
                text = "☀ Add to Today's Morning Anchor (#5 Looking Forward)",
                icon = Icons.Default.FreeBreakfast,
                onClick = {
                    viewModel.routeSharedOrShelfTextToAnchor(
                        title = titleText,
                        body = bodyText,
                        source = draft.sourceLabel,
                        dateIso = todayIso,
                        mode = "morning",
                        promptSlot = 5,
                        alsoSaveToShelf = true,
                        navigateToJournal = true,
                    )
                    Toast.makeText(context, "Saved to Today's Morning Anchor & Dreambeans Shelf!", Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )

            // 2. Evening Reflection Prompt 1 ("What went well today?")
            Button(
                onClick = {
                    viewModel.routeSharedOrShelfTextToAnchor(
                        title = titleText,
                        body = bodyText,
                        source = draft.sourceLabel,
                        dateIso = todayIso,
                        mode = "evening",
                        promptSlot = 1,
                        alsoSaveToShelf = true,
                        navigateToJournal = true,
                    )
                    Toast.makeText(context, "Saved to Today's Evening Reflection!", Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Forest800,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Default.Book, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("☾ Add to Evening Reflection (#1 Went Well)", fontWeight = FontWeight.ExtraBold)
            }

            // 3. Save to Dreambeans Shelf Only
            OutlinedButton(
                onClick = {
                    viewModel.saveDreambeansIdea(
                        title = titleText,
                        body = bodyText,
                        source = draft.sourceLabel,
                        categoryTag = "Idea",
                        dateIso = todayIso,
                    )
                    viewModel.requestNavigateTab("JOURNAL")
                    Toast.makeText(context, "Saved to Dreambeans Brew Shelf!", Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
            ) {
                Text("☕ Save to Dreambeans Brew Shelf", fontWeight = FontWeight.Bold)
            }

            // 3B. Wave 10.2: Auto-Split Multi-Topic Transcript (Pixel Recorder / Voice Memo -> 4 Modules)
            val splitActions = remember(bodyText) {
                com.geist.commandcenter.data.BrainDumpSmartRouterEngine.parseTranscript(
                    rawTranscript = bodyText,
                    clinics = emptyList(),
                    defaultClinicId = "exeter",
                )
            }
            if (splitActions.size >= 2) {
                OutlinedButton(
                    onClick = {
                        viewModel.applyRoutedBrainDumpActions(
                            actions = splitActions,
                            dateIso = todayIso,
                        ) { count ->
                            Toast.makeText(
                                context,
                                "Smart-routed $count topics across Playbook, Family, Scouting & Anchor!",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        onDismiss()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                ) {
                    Text("⚡ Smart-Split ${splitActions.size} Topics Across App", fontWeight = FontWeight.ExtraBold)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 4. Route to Family & Support Hub Lane
            Text(
                text = "Or add as a Family & Support Hub plan:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                listOf(
                    "alyssa" to "Alyssa",
                    "aubree" to "Aubree",
                    "chase" to "Chase",
                    "donna" to "Mom (Donna)",
                    "danny" to "Danny (SC)",
                    "football" to "Football",
                ).forEach { (laneId, label) ->
                    FilterChip(
                        selected = selectedLane == laneId,
                        onClick = { selectedLane = laneId },
                        label = { Text(label) },
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    viewModel.addFamilyItem(
                        lane = selectedLane,
                        title = titleText.ifBlank { "${draft.sourceLabel} Plan" },
                        subtag = draft.sourceLabel,
                        dueDateIso = "",
                        notes = bodyText,
                    )
                    viewModel.requestNavigateTab("FAMILY")
                    Toast.makeText(context, "Added to Family Hub!", Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add to Selected Family Lane", fontWeight = FontWeight.Bold)
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Cancel")
            }
        }
    }
}
