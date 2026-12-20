package com.geist.commandcenter.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Entity(tableName = "app_settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Entity(tableName = "merit_badges")
data class MeritBadgeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isEagle: Boolean,
    val category: String,
    val prerequisitesPipe: String, // pipe-delimited list
    val notes: String,
) {
    fun prerequisitesList(): List<String> =
        if (prerequisitesPipe.isBlank()) emptyList() else prerequisitesPipe.split("||")
}

@Entity(tableName = "scout_badge_progress")
data class ScoutProgressEntity(
    @PrimaryKey val id: String,
    val badgeId: String,
    val scoutName: String,
    val troop: String,
    val status: String,
    val prereqsDonePipe: String,
    val notes: String,
    val updatedAt: Long,
) {
    fun doneList(): List<String> =
        if (prereqsDonePipe.isBlank()) emptyList() else prereqsDonePipe.split("||")
}

@Entity(tableName = "mb_sessions")
data class MbSessionEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val startTime: String,
    val endTime: String,
    val scoutName: String,
    val badgeId: String,
    val format: String, // Virtual | In-Person
    val locationOrLink: String,
    val notes: String,
)

@Entity(tableName = "council_events")
data class CouncilEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val dateIso: String,
    val time: String,
    val location: String,
    val district: String,
    val roleTag: String,
    val notes: String,
)

@Entity(tableName = "clinics")
data class ClinicEntity(
    @PrimaryKey val id: String,
    val name: String,
    val oneWayMiles: Double,
    val estDriveMinutes: Int,
    val routeNote: String,
    val address: String = "",
    val state: String = "PA",
)

@Entity(tableName = "shifts")
data class ShiftEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val clinicId: String,
    val startTime: String,
    val endTime: String,
    val bufferMinutes: Int,
    val vehicleId: String,
    val roundTripMiles: Double,
    val leaveBy: String,
    val mileageApplied: Boolean,
    val notes: String,
)

@Entity(tableName = "vehicles")
data class VehicleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val owner: String,
    val year: Int,
    val odometer: Int,
    val lastOilOdometer: Int,
    val oilIntervalMiles: Int,
    val lastTireOdometer: Int,
    val tireIntervalMiles: Int,
    val inspectionDue: String,
    val notes: String,
)

@Entity(tableName = "vehicle_service_logs")
data class ServiceLogEntity(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val dateIso: String,
    val serviceType: String,
    val odometer: Int,
    val notes: String,
)

@Entity(tableName = "family_items")
data class FamilyItemEntity(
    @PrimaryKey val id: String,
    val lane: String, // alyssa | aubree | chase | donna | danny | football
    val title: String,
    val subtag: String,
    val dueDateIso: String,
    val completed: Boolean,
    val notes: String,
    val createdAt: Long,
)

@Entity(
    tableName = "journal_entries",
    indices = [Index(value = ["entryDateIso", "mode"], unique = true)]
)
data class JournalEntryEntity(
    @PrimaryKey val id: String,
    val entryDateIso: String,
    val mode: String, // morning | evening
    val prompt1: String,
    val prompt2: String,
    val prompt3: String,
    val prompt4: String,
    val prompt5: String,
    val updatedAt: Long,
)

@Entity(tableName = "downtime_games")
data class DowntimeGameEntity(
    @PrimaryKey val id: String,
    val title: String,
    val modeLabel: String,
    val teamName: String,
    val seasonLabel: String,
    val record: String,
    val notes: String,
)

@Entity(tableName = "philly_teams")
data class PhillyTeamEntity(
    @PrimaryKey val id: String,
    val name: String,
    val league: String,
    val record: String,
    val lastScore: String,
    val nextGame: String,
    val notes: String,
)

@Entity(tableName = "google_accounts")
data class GoogleAccountEntity(
    @PrimaryKey val email: String,
    val displayName: String,
    val roleLabel: String, // Personal | Scouting / Frontier | Work / Clinic | Family
    val source: String, // pixel | oauth
    val accessToken: String,
    val refreshToken: String,
    val tokenExpiresAt: Long,
    val syncCalendar: Boolean,
    val syncDrive: Boolean,
    val syncTasks: Boolean,
    val syncGmail: Boolean,
    val addedAt: Long,
)

// Domain helpers — pure Kotlin for clean unit testing

data class GuardrailRule(
    val allowed: Boolean,
    val label: String,
    val shortLabel: String,
    val reason: String,
)

object WeeklyGuardrails {
    fun ruleFor(dayOfWeek: DayOfWeek): GuardrailRule = when (dayOfWeek) {
        DayOfWeek.MONDAY -> GuardrailRule(
            allowed = true,
            label = "Open for Merit Badges",
            shortLabel = "MB Open",
            reason = "Monday is open for virtual or in-person Merit Badge counseling."
        )
        DayOfWeek.TUESDAY -> GuardrailRule(
            allowed = true,
            label = "Open for Merit Badges",
            shortLabel = "MB Open",
            reason = "Tuesday is open for virtual or in-person Merit Badge counseling."
        )
        DayOfWeek.WEDNESDAY -> GuardrailRule(
            allowed = false,
            label = "Frontier District Roundtable",
            shortLabel = "Roundtable",
            reason = "Wednesday is locked for Frontier District Roundtable. Merit Badge sessions cannot be booked on Wednesdays."
        )
        DayOfWeek.THURSDAY -> GuardrailRule(
            allowed = false,
            label = "Scouts Night",
            shortLabel = "Scouts Night",
            reason = "Thursday is locked for Scouts Night. Merit Badge sessions cannot be booked on Thursdays."
        )
        DayOfWeek.FRIDAY -> GuardrailRule(
            allowed = false,
            label = "Rest Day",
            shortLabel = "Rest Day",
            reason = "Friday is locked as a Rest Day. Merit Badge sessions cannot be booked on Fridays."
        )
        DayOfWeek.SATURDAY -> GuardrailRule(
            allowed = true,
            label = "Open for Merit Badges",
            shortLabel = "MB Open",
            reason = "Saturday is open for virtual or in-person Merit Badge counseling."
        )
        DayOfWeek.SUNDAY -> GuardrailRule(
            allowed = false,
            label = "Family Day",
            shortLabel = "Family Day",
            reason = "Sunday is locked as Family Day. Merit Badge sessions cannot be booked on Sundays."
        )
    }

    fun ruleForDate(isoDate: String): GuardrailRule =
        ruleFor(LocalDate.parse(isoDate).dayOfWeek)
}

object CommuteMath {
    const val DEFAULT_DEDUCTION_MILES = 6.9
    const val DEFAULT_RATE_PER_MILE = 0.76
    const val DEFAULT_HOURLY_RATE_USD = 21.96

    val NON_REIMBURSABLE_CLINIC_IDS: Set<String> = setOf(
        "pottstown",
        "douglassville",
        "exeter",
        "wyomissing",
        "west-lawn",
    )

    fun isClinicReimbursable(clinicIdOrName: String?): Boolean {
        if (clinicIdOrName.isNullOrBlank()) return true
        val norm = clinicIdOrName.trim().lowercase(java.util.Locale.US)
        if (norm in NON_REIMBURSABLE_CLINIC_IDS) return false
        return listOf("pottstown", "douglassville", "exeter", "wyomissing", "west lawn", "west-lawn")
            .none { norm.startsWith(it) || norm == it }
    }

    private val fmt24 = DateTimeFormatter.ofPattern("HH:mm")
    private val fmt12 = DateTimeFormatter.ofPattern("h:mm a")

    fun roundTripMiles(oneWayMiles: Double): Double =
        Math.round(oneWayMiles * 2.0 * 10.0) / 10.0

    fun reimbursableMiles(
        roundTripMiles: Double,
        deductionMiles: Double = DEFAULT_DEDUCTION_MILES,
        clinicId: String? = null,
    ): Double {
        if (!isClinicReimbursable(clinicId)) return 0.0
        return Math.round((roundTripMiles - deductionMiles).coerceAtLeast(0.0) * 10.0) / 10.0
    }

    fun reimbursementDollars(
        roundTripMiles: Double,
        deductionMiles: Double = DEFAULT_DEDUCTION_MILES,
        ratePerMile: Double = DEFAULT_RATE_PER_MILE,
        clinicId: String? = null,
    ): Double {
        if (!isClinicReimbursable(clinicId)) return 0.0
        return Math.round(reimbursableMiles(roundTripMiles, deductionMiles, clinicId) * ratePerMile * 100.0) / 100.0
    }

    fun formatUsd(amount: Double): String =
        java.lang.String.format(java.util.Locale.US, "$%.2f", amount)

    fun computeLeaveBy24(startTime24: String, driveMinutes: Int, bufferMinutes: Int = 15): String {
        val parsed = runCatching { LocalTime.parse(startTime24, fmt24) }.getOrDefault(LocalTime.of(8, 0))
        return parsed.minusMinutes((driveMinutes + bufferMinutes).toLong()).format(fmt24)
    }

    fun formatTime12h(time24: String): String =
        runCatching { LocalTime.parse(time24, fmt24).format(fmt12) }.getOrDefault(time24)
}

object JournalPrompts {
    val morning = listOf(
        "What am I grateful for today?",
        "What do I want to accomplish today?",
        "How do I want to feel today?",
        "What can I do today to take care of myself?",
        "What am I looking forward to today?",
    )

    val evening = listOf(
        "What went well today?",
        "What challenged me today, and what did I learn from it?",
        "What do I need to let go of from today?",
        "What am I grateful for today?",
        "What can I do differently tomorrow to improve my day?",
    )
}

data class StreakStats(val currentStreak: Int, val bestStreak: Int)

object JournalMath {
    fun computeStreaks(entryDatesIso: List<String>, today: LocalDate = LocalDate.now()): StreakStats {
        val uniqueDates = entryDatesIso.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .distinct()
            .sorted()
        if (uniqueDates.isEmpty()) return StreakStats(0, 0)

        var best = 1
        var run = 1
        for (i in 1 until uniqueDates.size) {
            if (ChronoUnit.DAYS.between(uniqueDates[i - 1], uniqueDates[i]) == 1L) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }

        val set = uniqueDates.toSet()
        var cursor: LocalDate? = when {
            set.contains(today) -> today
            set.contains(today.minusDays(1)) -> today.minusDays(1)
            else -> null
        }
        var current = 0
        while (cursor != null && set.contains(cursor)) {
            current++
            cursor = cursor.minusDays(1)
        }
        return StreakStats(current, best)
    }
}

@Entity(tableName = "time_entries")
data class TimeEntryEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val clinicId: String,
    val clockInTime: String,
    val clockOutTime: String,
    val clockInEpochMs: Long,
    val clockOutEpochMs: Long,
    val breakMinutes: Int,
    val breakStartEpochMs: Long,
    val notes: String,
) {
    val isActive: Boolean get() = clockOutEpochMs == 0L && clockOutTime.isBlank()
    val isOnBreak: Boolean get() = isActive && breakStartEpochMs > 0L
}

object TimeClockMath {
    private val fmt24 = DateTimeFormatter.ofPattern("HH:mm")

    fun parseDateAndHhMmToEpochMs(
        dateIso: String,
        hhMm: String,
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    ): Long {
        val d = runCatching { LocalDate.parse(dateIso) }.getOrDefault(LocalDate.now())
        val t = runCatching { LocalTime.parse(hhMm, fmt24) }.getOrDefault(LocalTime.of(8, 0))
        return d.atTime(t).atZone(zoneId).toInstant().toEpochMilli()
    }

    fun totalBreakMinutes(entry: TimeEntryEntity, nowEpochMs: Long = System.currentTimeMillis()): Int {
        val ongoing = if (entry.isOnBreak && nowEpochMs > entry.breakStartEpochMs) {
            ((nowEpochMs - entry.breakStartEpochMs) / 60_000L).toInt()
        } else {
            0
        }
        return (entry.breakMinutes.coerceAtLeast(0) + ongoing).coerceAtLeast(0)
    }

    fun netWorkedSeconds(entry: TimeEntryEntity, nowEpochMs: Long = System.currentTimeMillis()): Long {
        val breakSec = entry.breakMinutes.coerceAtLeast(0) * 60L
        if (entry.clockInEpochMs > 0L) {
            val endMs = when {
                entry.clockOutEpochMs > 0L -> entry.clockOutEpochMs
                entry.breakStartEpochMs > 0L -> entry.breakStartEpochMs
                else -> nowEpochMs
            }
            val grossSec = ((endMs - entry.clockInEpochMs) / 1000L).coerceAtLeast(0L)
            return (grossSec - breakSec).coerceAtLeast(0L)
        }
        if (entry.clockInTime.isNotBlank() && entry.clockOutTime.isNotBlank()) {
            val start = runCatching { LocalTime.parse(entry.clockInTime, fmt24) }.getOrNull() ?: return 0L
            val end = runCatching { LocalTime.parse(entry.clockOutTime, fmt24) }.getOrNull() ?: return 0L
            var mins = ChronoUnit.MINUTES.between(start, end)
            if (mins < 0) mins += 24 * 60
            return ((mins * 60L) - breakSec).coerceAtLeast(0L)
        }
        return 0L
    }

    fun decimalHours(totalSeconds: Long): Double =
        Math.round((totalSeconds.coerceAtLeast(0L) / 3600.0) * 100.0) / 100.0

    fun formatHhMmSs(totalSeconds: Long): String {
        val clean = totalSeconds.coerceAtLeast(0L)
        val h = clean / 3600L
        val m = (clean % 3600L) / 60L
        val s = clean % 60L
        return java.lang.String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun formatHoursMinutes(totalSeconds: Long): String {
        val totalMin = (totalSeconds.coerceAtLeast(0L) + 30L) / 60L
        val h = totalMin / 60L
        val m = totalMin % 60L
        return "${h}h ${java.lang.String.format(java.util.Locale.US, "%02d", m)}m"
    }

    fun splitRegularAndOvertimeHours(
        totalHours: Double,
        weeklyThresholdHours: Double = 40.0,
    ): Pair<Double, Double> {
        val clean = totalHours.coerceAtLeast(0.0)
        val reg = Math.round(clean.coerceAtMost(weeklyThresholdHours) * 100.0) / 100.0
        val ot = Math.round((clean - weeklyThresholdHours).coerceAtLeast(0.0) * 100.0) / 100.0
        return reg to ot
    }

    fun mondayOfWeek(date: LocalDate): LocalDate =
        date.minusDays((date.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
}

@Entity(tableName = "clinic_playbooks")
data class ClinicPlaybookEntity(
    @PrimaryKey val clinicId: String,
    val doorCodes: String,
    val parkingNote: String,
    val providerPrefs: String,
    val wifiInfo: String,
    val lunchSpot: String,
    val notes: String,
    val updatedAt: Long,
) {
    val hasAnyContent: Boolean
        get() = doorCodes.isNotBlank() ||
            parkingNote.isNotBlank() ||
            providerPrefs.isNotBlank() ||
            wifiInfo.isNotBlank() ||
            lunchSpot.isNotBlank() ||
            notes.isNotBlank()
}

@Entity(tableName = "credentials_vault")
data class CredentialEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String, // Clinical | Scouting
    val credentialNumber: String,
    val expirationDateIso: String,
    val ceuEarned: Double,
    val ceuTarget: Double,
    val referenceUrl: String,
    val notes: String,
)

@Entity(tableName = "commissioner_logs")
data class CommissionerLogEntity(
    @PrimaryKey val id: String,
    val unitName: String,
    val contactDateIso: String,
    val touchpointType: String,
    val healthStatus: String,
    val notes: String,
)


