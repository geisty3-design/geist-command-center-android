package com.geist.commandcenter.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.JournalEntryEntity
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.VehicleEntity
import com.geist.commandcenter.ui.theme.Forest500
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val EmeraldAccent = Color(0xFF34D399)
private val CoralWarn = Color(0xFFF87171)

/**
 * Circular radial gauge used across Time Clock (40h week / 8h shift) and Vehicle Oil/Tire health.
 */
@Composable
fun RadialArcGauge(
    progress: Float,
    centerPrimary: String,
    centerSecondary: String,
    accentColor: Color = EmeraldAccent,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    diameter: Dp = 92.dp,
    strokeWidth: Dp = 9.dp,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcDim = size.minDimension - inset * 2f
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(arcDim, arcDim),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (clamped > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = 135f,
                    sweepAngle = 270f * clamped,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(arcDim, arcDim),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = centerSecondary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 14-Day Hours Sparkline + Weekly 40h Radial Ring for Time Clock.
 */
@Composable
fun FourteenDayHoursVisualCard(
    entries: List<TimeEntryEntity>,
    nowEpochMs: Long,
    weekTotalHours: Double,
    biWeeklyTotalHours: Double,
) {
    val today = remember(nowEpochMs / 60_000L) { LocalDate.now() }
    val dayLetterFmt = remember { DateTimeFormatter.ofPattern("EEEEE", Locale.US) }

    val dailyHours = remember(entries, nowEpochMs / 15_000L) {
        (13 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val iso = date.toString()
            val sec = entries
                .filter { it.dateIso == iso }
                .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
            val hrs = (sec / 3600.0)
            Triple(date, date.format(dayLetterFmt), hrs)
        }
    }
    val maxDayHours = (dailyHours.maxOfOrNull { it.third } ?: 8.0).coerceAtLeast(10.0)

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Pay-Period Rhythm",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", biWeeklyTotalHours)}h across last 14 days",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RadialArcGauge(
                progress = (weekTotalHours / 40.0).toFloat(),
                centerPrimary = "${String.format(Locale.US, "%.1f", weekTotalHours)}h",
                centerSecondary = "of 40h wk",
                accentColor = if (weekTotalHours > 40.0) Gold500 else EmeraldAccent,
                diameter = 84.dp,
                strokeWidth = 8.dp,
            )
        }

        // 14-Bar Sparkline
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            dailyHours.forEach { (date, letter, hrs) ->
                val isToday = date == today
                val ratio = if (hrs <= 0.05) 0.06f else (hrs / maxDayHours).toFloat().coerceIn(0.12f, 1f)
                val barColor = when {
                    hrs >= 8.5 -> Gold500
                    hrs > 0.05 -> EmeraldAccent
                    isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .fillMaxHeight(ratio)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(barColor),
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = letter,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Dual Circular Arc Gauges for Kia Soul Oil & Tire Interval Health + Reimbursable vs Local Split Bar.
 */
@Composable
fun VehicleAndMileageCraftCard(
    vehicle: VehicleEntity,
    shifts: List<ShiftEntity>,
    deductionMiles: Double,
    ratePerMile: Double,
    settings: Map<String, String> = emptyMap(),
    datePredicate: (String) -> Boolean = { true },
) {
    val milesSinceOil = (vehicle.odometer - vehicle.lastOilOdometer).coerceAtLeast(0)
    val oilRemaining = (vehicle.oilIntervalMiles - milesSinceOil).coerceAtLeast(0)
    val oilHealthPct = if (vehicle.oilIntervalMiles > 0) {
        (oilRemaining.toFloat() / vehicle.oilIntervalMiles.toFloat()).coerceIn(0f, 1f)
    } else 1f

    val milesSinceTire = (vehicle.odometer - vehicle.lastTireOdometer).coerceAtLeast(0)
    val tireRemaining = (vehicle.tireIntervalMiles - milesSinceTire).coerceAtLeast(0)
    val tireHealthPct = if (vehicle.tireIntervalMiles > 0) {
        (tireRemaining.toFloat() / vehicle.tireIntervalMiles.toFloat()).coerceIn(0f, 1f)
    } else 1f

    val summary = com.geist.commandcenter.data.ReimbursementLedgerEngine.summarizeScope(
        shifts = shifts,
        settings = settings,
        datePredicate = datePredicate,
    )
    val reimbMiles = summary.totalReimbMiles
    val totalMiles = shifts.sumOf { it.roundTripMiles }
    val localNonReimbMiles = (totalMiles - reimbMiles).coerceAtLeast(0.0)
    val totalPayout = summary.totalPayoutUsd
    val reimbShare = if (totalMiles > 0.1) (reimbMiles / totalMiles).toFloat().coerceIn(0.08f, 0.92f) else 0.5f

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "${vehicle.name} Health",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${String.format(Locale.US, "%,d", vehicle.odometer)} mi odometer · Insp ${vehicle.inspectionDue}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = "${CommuteMath.formatUsd(totalPayout)} reimb",
                containerColor = Gold500,
                contentColor = Color(0xFF0F241A),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RadialArcGauge(
                    progress = oilHealthPct,
                    centerPrimary = "${(oilHealthPct * 100).toInt()}%",
                    centerSecondary = "Oil Life",
                    accentColor = when {
                        oilRemaining <= 400 -> CoralWarn
                        oilRemaining <= 1000 -> Gold500
                        else -> EmeraldAccent
                    },
                    diameter = 92.dp,
                )
                Text(
                    text = "${String.format(Locale.US, "%,d", oilRemaining)} mi left",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RadialArcGauge(
                    progress = tireHealthPct,
                    centerPrimary = "${(tireHealthPct * 100).toInt()}%",
                    centerSecondary = "Tire Rot.",
                    accentColor = when {
                        tireRemaining <= 500 -> CoralWarn
                        tireRemaining <= 1200 -> Gold500
                        else -> EmeraldAccent
                    },
                    diameter = 92.dp,
                )
                Text(
                    text = "${String.format(Locale.US, "%,d", tireRemaining)} mi left",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Reimbursable Travel vs 5-Office Local Miles Stacked Bar
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Reimbursable ${String.format(Locale.US, "%.1f", reimbMiles)} mi",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = EmeraldAccent,
                )
                Text(
                    text = "Local / Deducted ${String.format(Locale.US, "%.1f", localNonReimbMiles)} mi",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (totalMiles > 0.1) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(reimbShare)
                            .background(EmeraldAccent),
                    )
                    Spacer(Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight((1f - reimbShare).coerceAtLeast(0.05f))
                            .background(Forest500.copy(alpha = 0.45f)),
                    )
                }
            }
        }
    }
}

/**
 * 30-Day Consistency Heatmap Grid for Morning & Evening Anchor Journal.
 * Empty = soft container, 1 session (AM or PM) = Forest Emerald, Both AM + PM = Warm Gold glow.
 */
@Composable
fun ThirtyDayAnchorHeatmapCard(
    entries: List<JournalEntryEntity>,
    currentStreak: Int,
    bestStreak: Int,
) {
    val today = remember { LocalDate.now() }
    val dayMap = remember(entries) {
        val grouped = entries.groupBy { it.entryDateIso }
        (29 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val list = grouped[d.toString()].orEmpty()
            val hasAm = list.any { it.mode == "morning" }
            val hasPm = list.any { it.mode == "evening" }
            val level = when {
                hasAm && hasPm -> 2
                hasAm || hasPm -> 1
                else -> 0
            }
            d to level
        }
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "30-Day Reflection Rhythm",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Current ${currentStreak}d streak · Best ${bestStreak}d",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LegendDot(color = EmeraldAccent, label = "1x")
                LegendDot(color = Gold400, label = "AM+PM")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            dayMap.chunked(10).forEach { rowChunk ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowChunk.forEach { (date, level) ->
                        val isToday = date == today
                        val tileColor = when (level) {
                            2 -> Gold500
                            1 -> EmeraldAccent.copy(alpha = 0.82f)
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = tileColor,
                            modifier = Modifier
                                .weight(1f)
                                .height(24.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = if (isToday || level > 0) FontWeight.ExtraBold else FontWeight.Normal,
                                    color = if (level > 0) Color(0xFF0A1A13) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
