package com.geist.commandcenter.data

import java.time.LocalDate
import java.util.Locale

// ============================================================================
// WAVE 17 (v9.2.0 · Build 90200) — PIXEL JOURNAL PHOTO MEMORIES, SIGNED 3-PART
// BLUE-CARD SNAP, SHIFT/LIST/PS5 PHOTO ATTACHMENTS & 12-SEC ANDROID AUTO BRIEF
// 100% Pure Kotlin (zero org.json) so JVM JUnit tests run cleanly and JSON maps
// sync 1:1 with the Web PWA & Alyssa's iPhone 15 Plus.
// ============================================================================

object Wave17PhotoKeys {
    const val SETTINGS_KEY_JOURNAL_PHOTOS = "v92JournalPhotosJson"       // Multi-photo (1..3) keyed by "$dateIso:$mode"
    const val SETTINGS_KEY_BLUE_CARD_PHOTOS = "v92BlueCardPhotosJson"    // Single photo keyed by "counselor:$id" or "youth:$scout:$badge"
    const val SETTINGS_KEY_SHIFT_PHOTOS = "v92ShiftPhotosJson"           // Single photo keyed by timeEntry.id
    const val SETTINGS_KEY_SHARED_LIST_PHOTOS = "v92SharedListPhotosJson"// Single photo keyed by familyItem.id
    const val SETTINGS_KEY_PS5_PHOTO_MODE = "v92Ps5PhotoModeGalleryJson" // Multi-photo (1..3) keyed by game.id

    fun journalEntryKey(dateIso: String, mode: String): String =
        "${dateIso.trim()}:${mode.trim().lowercase(Locale.US)}"

    fun counselorBlueCardKey(scoutProgressId: String): String =
        "counselor:${scoutProgressId.trim()}"

    fun youthBlueCardKey(scoutKey: String, badgeId: String): String =
        "youth:${scoutKey.trim().lowercase(Locale.US)}:${badgeId.trim().lowercase(Locale.US)}"
}

/**
 * Pure-Kotlin JSON codec for `Map<String, List<String>>` where each key stores up to
 * [MAX_PHOTOS_PER_ENTRY] (default 3) compressed JPEG data-URIs.
 * Format: `{"2027-01-02:evening":["data:image/jpeg;base64,...","data:image/jpeg;base64,..."]}`
 */
object MultiPhotoGalleryCodec {
    const val MAX_PHOTOS_PER_ENTRY = 3

    private fun escJson(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")

    private fun unescJson(s: String): String =
        s.replace("\\\"", "\"").replace("\\n", "\n").replace("\\\\", "\\")

    fun parseGalleryMap(rawJson: String?): Map<String, List<String>> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, List<String>>()
        val entryRegex = Regex("\"((?:\\\\.|[^\"\\\\])+)\"\\s*:\\s*\\[(.*?)\\]")
        val itemRegex = Regex("\"((?:\\\\.|[^\"\\\\])*)\"")
        entryRegex.findAll(rawJson).forEach { entryMatch ->
            val key = unescJson(entryMatch.groupValues[1]).trim()
            val arrayBody = entryMatch.groupValues[2]
            if (key.isNotBlank()) {
                val items = itemRegex.findAll(arrayBody)
                    .map { unescJson(it.groupValues[1]).trim() }
                    .filter { it.isNotBlank() }
                    .take(MAX_PHOTOS_PER_ENTRY)
                    .toList()
                if (items.isNotEmpty()) {
                    out[key] = items
                }
            }
        }
        return out
    }

    fun encodeGalleryMap(map: Map<String, List<String>>): String {
        val clean = map.entries
            .map { (k, list) -> k.trim() to list.map { it.trim() }.filter { it.isNotBlank() }.take(MAX_PHOTOS_PER_ENTRY) }
            .filter { it.first.isNotBlank() && it.second.isNotEmpty() }
        if (clean.isEmpty()) return "{}"
        return clean.joinToString(separator = ",", prefix = "{", postfix = "}") { (k, list) ->
            val arr = list.joinToString(separator = ",", prefix = "[", postfix = "]") { "\"${escJson(it)}\"" }
            "\"${escJson(k)}\":$arr"
        }
    }

    fun photosForKey(rawJson: String?, key: String): List<String> =
        parseGalleryMap(rawJson)[key.trim()].orEmpty()

    fun addPhoto(rawJson: String?, key: String, dataUri: String, maxPhotos: Int = MAX_PHOTOS_PER_ENTRY): String {
        val cleanKey = key.trim()
        val cleanUri = dataUri.trim()
        val mutable = LinkedHashMap(parseGalleryMap(rawJson))
        if (cleanKey.isBlank() || cleanUri.isBlank()) return encodeGalleryMap(mutable)
        val current = mutable[cleanKey].orEmpty()
        val updated = (current + cleanUri).distinct().takeLast(maxPhotos.coerceAtLeast(1))
        mutable[cleanKey] = updated
        return encodeGalleryMap(mutable)
    }

    fun removePhotoAt(rawJson: String?, key: String, index: Int): String {
        val cleanKey = key.trim()
        val mutable = LinkedHashMap(parseGalleryMap(rawJson))
        val current = mutable[cleanKey].orEmpty()
        if (index !in current.indices) return encodeGalleryMap(mutable)
        val updated = current.filterIndexed { i, _ -> i != index }
        if (updated.isEmpty()) mutable.remove(cleanKey) else mutable[cleanKey] = updated
        return encodeGalleryMap(mutable)
    }

    fun setPhotos(rawJson: String?, key: String, photos: List<String>): String {
        val cleanKey = key.trim()
        val mutable = LinkedHashMap(parseGalleryMap(rawJson))
        if (cleanKey.isBlank()) return encodeGalleryMap(mutable)
        val cleanList = photos.map { it.trim() }.filter { it.isNotBlank() }.take(MAX_PHOTOS_PER_ENTRY)
        if (cleanList.isEmpty()) mutable.remove(cleanKey) else mutable[cleanKey] = cleanList
        return encodeGalleryMap(mutable)
    }
}

/**
 * Wave 17 Android Auto: Crisp, natural ~12-second (<= 32 words) spoken morning readout
 * for the 2023 Kia Soul 10.25" display — zero robotic telemetry filler.
 */
object CrispMorningCarBriefingEngine {
    fun buildTwelveSecondReadout(
        todayIso: String,
        hour24: Int,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        councilEvents: List<CouncilEventEntity>,
        settings: Map<String, String> = emptyMap(),
    ): String {
        val greeting = when (((hour24 % 24) + 24) % 24) {
            in 4..11 -> "Good morning."
            in 12..16 -> "Good afternoon."
            else -> "Good evening."
        }
        val clinicMap = clinics.associateBy { it.id }
        val activeEntry = timeEntries.firstOrNull { it.isActive }
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }

        val workSentence = when {
            activeEntry != null -> {
                val loc = if (activeEntry.clinicId == "admin") "Admin"
                else clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                if (activeEntry.isOnBreak) "You're on break at $loc." else "You're clocked in at $loc."
            }
            todayShift != null -> {
                val clinic = clinicMap[todayShift.clinicId]
                val loc = clinic?.name ?: todayShift.clinicId
                val start12 = CommuteMath.formatTime12h(todayShift.startTime)
                val leave12 = todayShift.leaveBy.takeIf { it.isNotBlank() }?.let { CommuteMath.formatTime12h(it) }
                if (leave12 != null) {
                    "Today is $loc at $start12, leave by $leave12."
                } else {
                    "Today is $loc starting at $start12."
                }
            }
            else -> "No clinic scheduled today."
        }

        val todayScouting = councilEvents.firstOrNull { ev ->
            ev.dateIso == todayIso &&
                (CalendarPurviewFilter.isUserAddedCouncilEvent(ev) ||
                    CalendarPurviewFilter.mentionsHawkMountainOrFrontier(
                        title = ev.title,
                        location = ev.location,
                        description = ev.notes,
                        district = ev.district,
                        roleTag = ev.roleTag,
                    ))
        }
        val eventSentence = if (todayScouting != null) {
            "Tonight: ${todayScouting.title.take(36)}."
        } else {
            ""
        }

        val bedtimeSentence = runCatching {
            val prefs = NextDayOfficeBedtimePlannerEngine.parsePrefs(
                settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY],
                todayIso.ifBlank { LocalDate.now().toString() },
            )
            val plan = NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
                todayIso = todayIso.ifBlank { LocalDate.now().toString() },
                clinics = clinics,
                shifts = shifts,
                prefs = prefs,
            )
            "Best bedtime tonight: ${plan.bedtime12h}."
        }.getOrDefault("")

        return listOf(greeting, workSentence, eventSentence, bedtimeSentence)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
    }
}
