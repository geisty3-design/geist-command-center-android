package com.geist.commandcenter.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.ui.theme.Forest950
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val friendlyDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
private val friendlyFullDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)
private val hhMm24Fmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

fun formatFriendlyDateLabel(isoDate: String, emptyPlaceholder: String = "Select date"): String {
    if (isoDate.isBlank()) return emptyPlaceholder
    val parsed = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return isoDate
    val today = LocalDate.now()
    return when (parsed) {
        today -> "Today · ${parsed.format(friendlyDateFmt)}"
        today.plusDays(1) -> "Tomorrow · ${parsed.format(friendlyDateFmt)}"
        today.minusDays(1) -> "Yesterday · ${parsed.format(friendlyDateFmt)}"
        else -> if (parsed.year == today.year) {
            parsed.format(friendlyDateFmt)
        } else {
            parsed.format(friendlyFullDateFmt)
        }
    }
}

/**
 * Native Material 3 Calendar Date Picker Pill — replaces raw "YYYY-MM-DD" text boxes everywhere.
 * When [enforceMeritBadgeGuardrails] is true, locked Wed/Thu/Fri/Sun dates are automatically
 * disabled right inside the calendar grid!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerPill(
    label: String,
    dateIso: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowClear: Boolean = false,
    enforceMeritBadgeGuardrails: Boolean = false,
) {
    val view = LocalView.current
    var open by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                open = true
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatFriendlyDateLabel(dateIso, if (allowClear) "Optional · Tap to pick" else "Tap to pick date"),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (open) {
        val initialDate = runCatching { LocalDate.parse(dateIso) }.getOrDefault(LocalDate.now())
        val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val selectableDates = remember(enforceMeritBadgeGuardrails) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    if (!enforceMeritBadgeGuardrails) return true
                    val candidate = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return WeeklyGuardrails.ruleFor(candidate.dayOfWeek).allowed
                }
            }
        }

        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = selectableDates,
        )

        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            onDateSelected(picked.toString())
                        }
                        open = false
                    },
                ) {
                    Text("Confirm", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                Row {
                    if (allowClear && dateIso.isNotBlank()) {
                        TextButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onDateSelected("")
                                open = false
                            },
                        ) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { open = false }) {
                        Text("Cancel")
                    }
                }
            },
        ) {
            Column {
                if (enforceMeritBadgeGuardrails) {
                    Text(
                        text = "Mon, Tue & Sat open · Wed Roundtable, Thu Scouts, Fri Rest & Sun Family disabled",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
                DatePicker(state = pickerState)
            }
        }
    }
}

/**
 * Native Material 3 Dial Time Picker Pill — replaces raw "08:00" 24-hour text boxes everywhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerPill(
    label: String,
    time24: String,
    onTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowEmpty: Boolean = false,
) {
    val view = LocalView.current
    var open by remember { mutableStateOf(false) }

    val displayLabel = if (time24.isBlank()) {
        if (allowEmpty) "Still Active" else "Pick time"
    } else {
        CommuteMath.formatTime12h(time24)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                open = true
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (open) {
        val parsed = runCatching { LocalTime.parse(time24, hhMm24Fmt) }.getOrDefault(LocalTime.of(8, 0))
        val timeState = rememberTimePickerState(
            initialHour = parsed.hour,
            initialMinute = parsed.minute,
            is24Hour = false,
        )

        AlertDialog(
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(label, fontWeight = FontWeight.ExtraBold) },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = LocalTime.of(timeState.hour, timeState.minute).format(hhMm24Fmt)
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onTimeSelected(chosen)
                        open = false
                    },
                ) {
                    Text("Set Time", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                Row {
                    if (allowEmpty && time24.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onTimeSelected("")
                                open = false
                            },
                        ) {
                            Text("Keep Active")
                        }
                    }
                    TextButton(onClick = { open = false }) {
                        Text("Cancel")
                    }
                }
            },
        )
    }
}

/**
 * Flagship Swipe-to-Complete (right) & Swipe-to-Delete (left) row wrapper.
 * Eliminates tiny red trash-can icon clutter from list rows while keeping gestures effortless & reversible.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeActionTile(
    itemKey: Any,
    onDelete: () -> Unit,
    onToggleComplete: (() -> Unit)? = null,
    completeLabel: String = "Done",
    deleteLabel: String = "Remove",
    cornerRadiusDp: Int = 20,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (onToggleComplete != null) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onToggleComplete()
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    onDelete()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = onToggleComplete != null,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bg by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Color(0xFF1A4D36)
                    SwipeToDismissBoxValue.EndToStart -> Color(0xFF5C1E24)
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                },
                label = "swipeBg",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(cornerRadiusDp.dp))
                    .background(bg)
                    .padding(horizontal = 20.dp),
            ) {
                if (direction == SwipeToDismissBoxValue.StartToEnd && onToggleComplete != null) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = completeLabel,
                            tint = Color(0xFF6EE7B7),
                        )
                        Text(
                            text = completeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFECFDF5),
                        )
                    }
                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = deleteLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFECACA),
                        )
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = deleteLabel,
                            tint = Color(0xFFFCA5A5),
                        )
                    }
                }
            }
        },
        content = { content() },
    )
}

/**
 * Floating "Removed · Undo" capsule banner positioned gracefully above the floating bottom dock.
 */
@Composable
fun FloatingUndoBanner(
    message: String?,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn() + slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            initialOffsetY = { it / 2 },
        ),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = Forest950,
            shadowElevation = 10.dp,
            tonalElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = CircleShape,
                    color = Gold500,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            onUndo()
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Default.Undo,
                            contentDescription = "Undo",
                            tint = Forest950,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Undo",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Forest950,
                        )
                    }
                }
            }
        }
    }
}
