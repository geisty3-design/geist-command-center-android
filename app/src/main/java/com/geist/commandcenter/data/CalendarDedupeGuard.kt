package com.geist.commandcenter.data

import com.geist.commandcenter.network.UnifiedGoogleEvent
import java.util.Locale

/**
 * Enforces the hard "Zero-Clutter Calendar Rule":
 * An event from Geist Command Center may ONLY be synced/pushed to Google Calendar
 * if an equivalent event is NOT already present on ANY of the user's visible Google Calendars
 * on that date.
 */
object CalendarDedupeGuard {

    private val prefixStripper = Regex(
        """^(?:\[[^\]]+]\s*|derm(?:atology)?\s+partners\s*(?:shift)?\s*[—\-:]\s*|mb\s+counseling\s*:\s*|merit\s+badge\s*:\s*|shift\s*:\s*)""",
        RegexOption.IGNORE_CASE,
    )
    private val nonAlphaNum = Regex("""[^a-z0-9]+""")

    fun normalizeTitle(raw: String): String {
        val stripped = prefixStripper.replace(raw.trim(), "").lowercase(Locale.US)
        return nonAlphaNum.replace(stripped, " ").trim()
    }

    fun wasImportedFromGoogleCalendar(notes: String?): Boolean {
        if (notes.isNullOrBlank()) return false
        return notes.contains("Auto-imported from Google Calendar", ignoreCase = true)
    }

    /**
     * Checks whether a candidate event (title, location, dateIso, syncKey, optional clinicName/badgeName)
     * already exists among the user's Google Calendar events on `dateIso`.
     */
    fun isAlreadyOnGoogleCalendar(
        existingEvents: List<UnifiedGoogleEvent>,
        dateIso: String,
        candidateTitle: String,
        syncKey: String = "",
        candidateNotes: String = "",
        clinicName: String? = null,
        clinicAddress: String? = null,
        badgeName: String? = null,
    ): Boolean {
        // Never push an item back to Google Calendar if it was auto-imported from Google Calendar
        if (wasImportedFromGoogleCalendar(candidateNotes)) return true

        // Direct syncKey match across any date (if user moved event or kept same key)
        if (syncKey.isNotBlank() && existingEvents.any { it.geistSyncKey.equals(syncKey, ignoreCase = true) }) {
            return true
        }

        val sameDay = existingEvents.filter { it.dateIso == dateIso }
        if (sameDay.isEmpty()) return false

        val normCandidate = normalizeTitle(candidateTitle)

        for (ev in sameDay) {
            val normExisting = normalizeTitle(ev.title)

            // 1. Exact or substring normalized title match (e.g. "[Aubree] Softball Game" vs "Softball Game")
            if (normCandidate.isNotBlank() && normExisting.isNotBlank()) {
                if (normCandidate == normExisting) return true
                if (normExisting.length >= 5 && normCandidate.contains(normExisting)) return true
                if (normCandidate.length >= 5 && normExisting.contains(normCandidate)) return true
            }

            // 2. Clinic Shift semantic match on the same day (e.g. user already has "Exeter", "Work - Lancaster", or clinic address on GCal)
            if (!clinicName.isNullOrBlank()) {
                val baseTown = clinicName
                    .substringBefore("(")
                    .substringBefore("—")
                    .substringBefore("-")
                    .trim()
                    .lowercase(Locale.US)
                val combinedExisting = "${ev.title} ${ev.location}".lowercase(Locale.US)
                if (baseTown.length >= 4 && combinedExisting.contains(baseTown)) {
                    return true
                }
                val street = clinicAddress.orEmpty().substringBefore(",").trim().lowercase(Locale.US)
                if (street.length >= 6 && combinedExisting.contains(street)) {
                    return true
                }
            }

            // 3. Merit Badge Counseling semantic match on the same day
            if (!badgeName.isNullOrBlank()) {
                val cleanBadge = badgeName.trim().lowercase(Locale.US)
                val lowerExisting = ev.title.lowercase(Locale.US)
                if (cleanBadge.length >= 4 && lowerExisting.contains(cleanBadge)) {
                    return true
                }
            }

            // 4. Frontier Roundtable semantic match on the same Wednesday
            if (normCandidate.contains("roundtable") && normExisting.contains("roundtable")) {
                return true
            }
        }

        return false
    }
}
