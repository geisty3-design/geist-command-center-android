package com.geist.commandcenter.ocr

import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.util.Locale

data class ParsedShiftCandidate(
    val dateIso: String,
    val clinicId: String,
    val clinicName: String,
    val startTime: String,
    val endTime: String,
    val roundTripMiles: Double,
    val isReimbursable: Boolean,
    val sourceLine: String,
)

data class ParsedServiceCandidate(
    val dateIso: String,
    val serviceType: String,
    val odometer: Int,
    val notes: String,
)

data class ParsedCredentialCandidate(
    val title: String,
    val category: String, // Clinical | Scouting
    val credentialNumber: String,
    val expirationDateIso: String,
    val notes: String,
)

object OcrScheduleParser {

    private val isoDateRegex = Regex("""\b(20\d{2})[-/](\d{1,2})[-/](\d{1,2})\b""")
    private val slashDateRegex = Regex("""\b(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?\b""")
    private val monthNameRegex = Regex(
        """\b(Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\.?\s+(\d{1,2})(?:,?\s*(20\d{2}))?\b""",
        RegexOption.IGNORE_CASE,
    )
    private val weekdayRegex = Regex(
        """\b(Mon(?:day)?|Tue(?:s(?:day)?)?|Wed(?:nesday)?|Thu(?:r(?:s(?:day)?)?)?|Fri(?:day)?|Sat(?:urday)?|Sun(?:day)?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val timeRangeRegex = Regex(
        """\b(\d{1,2})(?::(\d{2}))?\s*([ap]\.?(?:m\.?)?)?\s*(?:-|–|—|to)\s*(\d{1,2})(?::(\d{2}))?\s*([ap]\.?(?:m\.?)?)?(?=\b|\s|$)""",
        RegexOption.IGNORE_CASE,
    )

    fun parseClinicShifts(
        rawText: String,
        clinics: List<ClinicEntity>,
        referenceDate: LocalDate = LocalDate.now(),
    ): List<ParsedShiftCandidate> {
        if (rawText.isBlank() || clinics.isEmpty()) return emptyList()

        // Sort longer clinic names first so "West Lawn" matches before shorter substrings
        val sortedClinics = clinics.sortedByDescending { it.name.length }
        val lines = rawText
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val results = mutableListOf<ParsedShiftCandidate>()
        var rollingDate: LocalDate? = null

        for (line in lines) {
            val detectedDate = extractDateFromLine(line, referenceDate)
            if (detectedDate != null) {
                rollingDate = detectedDate
            }

            val matchedClinic = matchClinicInLine(line, sortedClinics) ?: continue
            val effectiveDate = detectedDate ?: rollingDate ?: referenceDate
            val (startHhMm, endHhMm) = extractTimeRange(line) ?: ("08:00" to "16:30")
            val rtMiles = Math.round(matchedClinic.oneWayMiles * 2.0 * 10.0) / 10.0

            val candidate = ParsedShiftCandidate(
                dateIso = effectiveDate.toString(),
                clinicId = matchedClinic.id,
                clinicName = matchedClinic.name,
                startTime = startHhMm,
                endTime = endHhMm,
                roundTripMiles = rtMiles,
                isReimbursable = CommuteMath.isClinicReimbursable(matchedClinic.id),
                sourceLine = line.take(90),
            )
            // Deduplicate same date + clinic in one scan
            if (results.none { it.dateIso == candidate.dateIso && it.clinicId == candidate.clinicId }) {
                results.add(candidate)
            }
        }

        return results.sortedBy { it.dateIso }
    }

    fun parseServiceStickerOrReceipt(
        rawText: String,
        referenceDate: LocalDate = LocalDate.now(),
    ): ParsedServiceCandidate {
        val normalized = rawText.replace(",", "")
        // Look for 4 to 6 digit mileage numbers (e.g. 18450, 112400) excluding 4-digit years 2020-2035 or zip 19508
        val mileageRegex = Regex("""\b(\d{4,6})\s*(?:mi(?:les)?|km)?\b""", RegexOption.IGNORE_CASE)
        val odoCandidates = mileageRegex.findAll(normalized)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it in 2500..350000 && it !in 2020..2035 && it != 19508 }
            .toList()
        val bestOdometer = odoCandidates.maxOrNull() ?: 0

        val lower = rawText.lowercase(Locale.US)
        val serviceType = when {
            lower.contains("oil") && (lower.contains("tire") || lower.contains("rotat")) -> "Oil + Tire Rotation"
            lower.contains("tire") || lower.contains("rotat") -> "Tire Rotation"
            lower.contains("inspect") || lower.contains("emission") -> "PA State Inspection"
            lower.contains("brake") -> "Brake Service"
            lower.contains("battery") -> "Battery Check / Replace"
            else -> "Oil Change"
        }

        val detectedDate = rawText.lines().firstNotNullOfOrNull { extractDateFromLine(it, referenceDate) }
            ?: referenceDate

        return ParsedServiceCandidate(
            dateIso = detectedDate.toString(),
            serviceType = serviceType,
            odometer = bestOdometer,
            notes = "Scanned via Pixel Camera OCR",
        )
    }

    fun parseCredentialCard(
        rawText: String,
        referenceDate: LocalDate = LocalDate.now(),
    ): ParsedCredentialCandidate {
        val lower = rawText.lowercase(Locale.US)
        val isScouting = lower.contains("scout") ||
            lower.contains("ypt") ||
            lower.contains("youth protection") ||
            lower.contains("bsa") ||
            lower.contains("hawk mountain") ||
            lower.contains("merit badge") ||
            lower.contains("wood badge")

        val title = when {
            lower.contains("ccma") || lower.contains("clinical medical assistant") ->
                "NHA Certified Clinical Medical Assistant (CCMA)"
            lower.contains("bls") || lower.contains("cpr") || lower.contains("basic life support") ->
                "AHA BLS / CPR Healthcare Provider"
            lower.contains("youth protection") || lower.contains("ypt") ->
                "Scouting America Youth Protection Training (YPT)"
            lower.contains("clearances") || lower.contains("child abuse") ->
                "PA Youth Volunteer Clearances"
            else -> rawText.lines().map { it.trim() }.firstOrNull { it.length in 5..55 }
                ?: if (isScouting) "Scouting America Credential" else "Clinical Credential"
        }

        // Look for ID / Certificate / Member # token
        val idRegex = Regex("""(?:ID|Cert(?:ificate)?|License|Member|No\.?|#)\s*[:#-]?\s*([A-Z0-9-]{5,20})""", RegexOption.IGNORE_CASE)
        val credNumber = idRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        // Prefer dates after "Exp" / "Valid" / "Thru", otherwise latest date found in text
        val expLine = rawText.lines().firstOrNull {
            val l = it.lowercase(Locale.US)
            l.contains("exp") || l.contains("thru") || l.contains("through") || l.contains("valid") || l.contains("renew")
        }
        val expDate = expLine?.let { extractDateFromLine(it, referenceDate) }
            ?: rawText.lines().mapNotNull { extractDateFromLine(it, referenceDate) }.maxOrNull()
            ?: referenceDate.plusYears(2)

        return ParsedCredentialCandidate(
            title = title,
            category = if (isScouting) "Scouting" else "Clinical",
            credentialNumber = credNumber,
            expirationDateIso = expDate.toString(),
            notes = "Scanned via Pixel Camera OCR",
        )
    }

    private fun matchClinicInLine(line: String, sortedClinics: List<ClinicEntity>): ClinicEntity? {
        val lower = line.lowercase(Locale.US)
        for (clinic in sortedClinics) {
            val cleanName = clinic.name
                .replace(Regex("""\s*\([A-Z]{2}\)\s*"""), "")
                .trim()
                .lowercase(Locale.US)
            if (cleanName.length >= 4 && lower.contains(cleanName)) {
                return clinic
            }
            val slugWords = clinic.id.replace("-", " ").lowercase(Locale.US)
            if (slugWords.length >= 4 && lower.contains(slugWords)) {
                return clinic
            }
        }
        return null
    }

    fun extractDateFromLine(line: String, referenceDate: LocalDate = LocalDate.now()): LocalDate? {
        isoDateRegex.find(line)?.let { m ->
            val y = m.groupValues[1].toIntOrNull()
            val mo = m.groupValues[2].toIntOrNull()
            val d = m.groupValues[3].toIntOrNull()
            if (y != null && mo != null && d != null) {
                runCatching { return LocalDate.of(y, mo, d) }
            }
        }

        monthNameRegex.find(line)?.let { m ->
            val mo = parseMonthPrefix(m.groupValues[1])
            val d = m.groupValues[2].toIntOrNull()
            val yRaw = m.groupValues[3].toIntOrNull()
            if (mo != null && d != null) {
                val yr = yRaw ?: inferYearForMonth(mo.value, referenceDate)
                runCatching { return LocalDate.of(yr, mo, d) }
            }
        }

        slashDateRegex.find(line)?.let { m ->
            val mo = m.groupValues[1].toIntOrNull()
            val d = m.groupValues[2].toIntOrNull()
            val yStr = m.groupValues[3]
            if (mo != null && d != null && mo in 1..12 && d in 1..31) {
                val yr = when {
                    yStr.length == 4 -> yStr.toIntOrNull() ?: referenceDate.year
                    yStr.length == 2 -> 2000 + (yStr.toIntOrNull() ?: (referenceDate.year % 100))
                    else -> inferYearForMonth(mo, referenceDate)
                }
                runCatching { return LocalDate.of(yr, mo, d) }
            }
        }

        weekdayRegex.find(line)?.let { m ->
            val dow = parseWeekdayPrefix(m.groupValues[1]) ?: return@let
            var cursor = referenceDate
            repeat(7) {
                if (cursor.dayOfWeek == dow) return cursor
                cursor = cursor.plusDays(1)
            }
        }

        return null
    }

    fun extractTimeRange(line: String): Pair<String, String>? {
        val m = timeRangeRegex.find(line) ?: return null
        val h1 = m.groupValues[1].toIntOrNull() ?: return null
        val min1 = m.groupValues[2].toIntOrNull() ?: 0
        val ampm1 = m.groupValues[3].lowercase(Locale.US)
        val h2 = m.groupValues[4].toIntOrNull() ?: return null
        val min2 = m.groupValues[5].toIntOrNull() ?: 0
        val ampm2 = m.groupValues[6].lowercase(Locale.US)

        if (h1 > 23 || h2 > 23 || min1 > 59 || min2 > 59) return null

        val start24 = to24Hour(h1, ampm1, isStart = true, otherHour = h2)
        val end24 = to24Hour(h2, ampm2, isStart = false, otherHour = start24)
        return String.format(Locale.US, "%02d:%02d", start24, min1) to
            String.format(Locale.US, "%02d:%02d", end24, min2)
    }

    private fun to24Hour(hour: Int, ampm: String, isStart: Boolean, otherHour: Int): Int {
        if (ampm.startsWith("p")) return if (hour == 12) 12 else (hour + 12).coerceAtMost(23)
        if (ampm.startsWith("a")) return if (hour == 12) 0 else hour
        if (hour in 13..23) return hour
        // Smart clinic shift heuristic when AM/PM is omitted (e.g. "7:30 - 4:00" or "8 - 4:30")
        return if (isStart) {
            if (hour in 6..11) hour else if (hour in 1..5) hour + 12 else hour
        } else {
            if (hour in 1..7 && otherHour >= 6) hour + 12 else hour
        }
    }

    private fun inferYearForMonth(month: Int, ref: LocalDate): Int {
        return if (month < ref.monthValue - 2) ref.year + 1 else ref.year
    }

    private fun parseMonthPrefix(token: String): Month? = when (token.take(3).lowercase(Locale.US)) {
        "jan" -> Month.JANUARY
        "feb" -> Month.FEBRUARY
        "mar" -> Month.MARCH
        "apr" -> Month.APRIL
        "may" -> Month.MAY
        "jun" -> Month.JUNE
        "jul" -> Month.JULY
        "aug" -> Month.AUGUST
        "sep" -> Month.SEPTEMBER
        "oct" -> Month.OCTOBER
        "nov" -> Month.NOVEMBER
        "dec" -> Month.DECEMBER
        else -> null
    }

    private fun parseWeekdayPrefix(token: String): DayOfWeek? = when (token.take(3).lowercase(Locale.US)) {
        "mon" -> DayOfWeek.MONDAY
        "tue" -> DayOfWeek.TUESDAY
        "wed" -> DayOfWeek.WEDNESDAY
        "thu" -> DayOfWeek.THURSDAY
        "fri" -> DayOfWeek.FRIDAY
        "sat" -> DayOfWeek.SATURDAY
        "sun" -> DayOfWeek.SUNDAY
        else -> null
    }
}
