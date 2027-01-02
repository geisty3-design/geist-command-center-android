package com.geist.commandcenter.network

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.geist.commandcenter.data.ClinicPlaybookEntity
import com.geist.commandcenter.data.CommissionerLogEntity
import com.geist.commandcenter.data.CouncilEventEntity
import com.geist.commandcenter.data.CredentialEntity
import com.geist.commandcenter.data.DowntimeGameEntity
import com.geist.commandcenter.data.FamilyItemEntity
import com.geist.commandcenter.data.GeistDao
import com.geist.commandcenter.data.JournalEntryEntity
import com.geist.commandcenter.data.MbSessionEntity
import com.geist.commandcenter.data.PhillyTeamEntity
import com.geist.commandcenter.data.ScoutProgressEntity
import com.geist.commandcenter.data.ServiceLogEntity
import com.geist.commandcenter.data.SettingEntity
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.VehicleEntity
import com.geist.commandcenter.ui.GeistUiState
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.TimeZone

import android.content.Intent

data class PixelGoogleCalendar(
    val id: Long,
    val accountEmail: String,
    val displayName: String,
    val colorInt: Int,
    val isPrimary: Boolean,
    val canWrite: Boolean,
    val ownerAccount: String = "",
) {
    val isOwnedByAccount: Boolean
        get() = isPrimary ||
            ownerAccount.isBlank() ||
            ownerAccount.equals(accountEmail, ignoreCase = true)
}

data class UnifiedGoogleEvent(
    val id: String,
    val accountEmail: String,
    val calendarName: String,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val dateIso: String,
    val timeLabel: String,
    val endTimeLabel: String = "",
    val allDay: Boolean = false,
    val location: String,
    val source: String, // pixel | oauth
    val colorInt: Int = 0,
    val geistSyncKey: String = "",
    val addedByUser: Boolean = true,
)

object GoogleDeviceBridge {
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
    private val geistTagRegex = Regex("""\[GEIST_ID:([^\]]+)]""")

    fun extractGeistSyncKey(description: String?): String =
        if (description.isNullOrBlank()) "" else geistTagRegex.find(description)?.groupValues?.getOrNull(1).orEmpty()

    private fun isSystemNoiseCalendar(ownerOrName: String): Boolean {
        val lower = ownerOrName.lowercase()
        return lower.contains("#contacts@group.v.calendar.google.com") ||
            lower.contains("#holiday@group.v.calendar.google.com")
    }

    fun hasCalendarReadPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun hasCalendarWritePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun readPixelGoogleCalendars(
        context: Context,
        linkedAccountEmails: Set<String> = emptySet(),
        onlyOwnedCalendars: Boolean = false,
    ): List<PixelGoogleCalendar> {
        if (!hasCalendarReadPermission(context)) return emptyList()

        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.VISIBLE,
            CalendarContract.Calendars.OWNER_ACCOUNT,
        )

        val result = mutableListOf<PixelGoogleCalendar>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                "${CalendarContract.Calendars.ACCOUNT_NAME} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val accountName = cursor.getString(1).orEmpty()
                    val displayName = cursor.getString(3).orEmpty().ifBlank { accountName }
                    val color = cursor.getInt(4)
                    val isPrimary = cursor.getInt(5) == 1 || accountName.equals(displayName, ignoreCase = true)
                    val access = cursor.getInt(6)
                    val visible = cursor.getInt(7) == 1
                    val ownerAccount = cursor.getString(8).orEmpty()
                    val canWrite = access >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR

                    if (!visible) continue
                    if (onlyOwnedCalendars) {
                        if (linkedAccountEmails.isNotEmpty() && linkedAccountEmails.none { it.equals(accountName, ignoreCase = true) }) continue
                    }

                    val cal = PixelGoogleCalendar(
                        id = id,
                        accountEmail = accountName,
                        displayName = displayName,
                        colorInt = color,
                        isPrimary = isPrimary,
                        canWrite = canWrite,
                        ownerAccount = ownerAccount,
                    )
                    if (onlyOwnedCalendars && !cal.isOwnedByAccount) continue
                    result.add(cal)
                }
            }
        }
        return result
    }

    fun readUpcomingPixelEvents(
        context: Context,
        enabledAccounts: Set<String> = emptySet(),
        onlyOwnedCalendars: Boolean = false,
        allowedCalendarIds: Set<Long> = emptySet(),
        daysBack: Long = 90,
        daysAhead: Long = 365,
    ): List<UnifiedGoogleEvent> {
        if (!hasCalendarReadPermission(context)) return emptyList()

        val now = System.currentTimeMillis()
        val startRange = now - daysBack * 24L * 60L * 60L * 1000L
        val endRange = now + daysAhead * 24L * 60L * 60L * 1000L

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startRange)
        ContentUris.appendId(builder, endRange)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Calendars.OWNER_ACCOUNT,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.VISIBLE,
            CalendarContract.Instances.STATUS,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Instances.ORGANIZER,
        )

        val zone = ZoneId.systemDefault()
        val utcZone = ZoneId.of("UTC")
        val events = mutableListOf<UnifiedGoogleEvent>()

        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(0)
                    val rawTitle = cursor.getString(1).orEmpty().trim()
                    val begin = cursor.getLong(2)
                    val finish = cursor.getLong(3)
                    val allDay = cursor.getInt(4) == 1
                    val location = cursor.getString(5).orEmpty()
                    val accountEmail = cursor.getString(6).orEmpty()
                    val calName = cursor.getString(8).orEmpty()
                    val desc = cursor.getString(9).orEmpty()
                    val dispColor = cursor.getInt(10)
                    val calId = cursor.getLong(11)
                    val ownerAccount = cursor.getString(12).orEmpty()
                    val isPrimary = cursor.getInt(13) == 1 || accountEmail.equals(calName, ignoreCase = true)
                    val isVisible = cursor.getInt(14) == 1
                    val status = cursor.getInt(15)
                    val accessLevel = cursor.getInt(16)
                    val organizer = cursor.getString(17).orEmpty()

                    if (!isVisible) continue
                    if (status == CalendarContract.Instances.STATUS_CANCELED) continue

                    if (allowedCalendarIds.isNotEmpty()) {
                        if (calId !in allowedCalendarIds) continue
                    } else if (onlyOwnedCalendars) {
                        if (enabledAccounts.isNotEmpty() && enabledAccounts.none { it.equals(accountEmail, ignoreCase = true) }) continue
                        val owned = isPrimary || ownerAccount.isBlank() || ownerAccount.equals(accountEmail, ignoreCase = true)
                        if (!owned) continue
                    }

                    val title = rawTitle.ifBlank { calName.ifBlank { "(Calendar Event)" } }
                    val syncKey = extractGeistSyncKey(desc)
                    val isOwnedCalendar = accessLevel >= CalendarContract.Calendars.CAL_ACCESS_OWNER ||
                        (accessLevel == 0 && (isPrimary || ownerAccount.isBlank() || ownerAccount.equals(accountEmail, ignoreCase = true)))
                    val addedByUser = com.geist.commandcenter.data.CalendarPurviewFilter.computeIsAddedByUserForGoogleEvent(
                        accountEmail = accountEmail,
                        ownerAccount = ownerAccount,
                        isOwnedCalendar = isOwnedCalendar,
                        organizerEmail = organizer,
                        description = desc,
                        geistSyncKey = syncKey,
                        knownUserEmails = enabledAccounts,
                    )
                    if (!com.geist.commandcenter.data.CalendarPurviewFilter.isGoogleCalendarEventInPurview(
                            title = title,
                            location = location,
                            description = desc,
                            isAddedByUser = addedByUser,
                            geistSyncKey = syncKey,
                        )
                    ) {
                        continue
                    }

                    // Android CalendarContract stores all-day event timestamps at 00:00 UTC
                    val startZdt = Instant.ofEpochMilli(begin).atZone(if (allDay) utcZone else zone)
                    val endZdt = Instant.ofEpochMilli(finish).atZone(if (allDay) utcZone else zone)
                    val dateIso = startZdt.toLocalDate().toString()
                    val timeLabel = if (allDay) "All day" else startZdt.toLocalTime().format(timeFmt)
                    val endTimeLabel = if (allDay || finish <= begin) "" else endZdt.toLocalTime().format(timeFmt)

                    events.add(
                        UnifiedGoogleEvent(
                            id = "pixel-$eventId-$begin",
                            accountEmail = accountEmail,
                            calendarName = calName.ifBlank { accountEmail },
                            title = title,
                            startMillis = begin,
                            endMillis = finish,
                            dateIso = dateIso,
                            timeLabel = timeLabel,
                            endTimeLabel = endTimeLabel,
                            allDay = allDay,
                            location = location,
                            source = "pixel",
                            colorInt = dispColor,
                            geistSyncKey = syncKey,
                            addedByUser = addedByUser,
                        )
                    )
                }
            }
        }
        return events.take(2500)
    }

    fun readEventsForSingleDate(context: Context, dateIso: String): List<UnifiedGoogleEvent> {
        if (!hasCalendarReadPermission(context)) return emptyList()
        val ld = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return emptyList()
        val zone = ZoneId.systemDefault()
        val utcZone = ZoneId.of("UTC")
        // Query a 36-hour window around dateIso to capture both local timed and UTC all-day instances
        val startRange = ld.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endRange = ld.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startRange)
        ContentUris.appendId(builder, endRange)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Calendars.VISIBLE,
            CalendarContract.Instances.STATUS,
        )

        val list = mutableListOf<UnifiedGoogleEvent>()
        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(0)
                    val title = cursor.getString(1).orEmpty().trim()
                    val begin = cursor.getLong(2)
                    val finish = cursor.getLong(3)
                    val allDay = cursor.getInt(4) == 1
                    val loc = cursor.getString(5).orEmpty()
                    val account = cursor.getString(6).orEmpty()
                    val calName = cursor.getString(7).orEmpty()
                    val desc = cursor.getString(8).orEmpty()
                    val visible = cursor.getInt(9) == 1
                    val status = cursor.getInt(10)

                    if (!visible || status == CalendarContract.Instances.STATUS_CANCELED) continue
                    val startZdt = Instant.ofEpochMilli(begin).atZone(if (allDay) utcZone else zone)
                    val evDate = startZdt.toLocalDate().toString()
                    if (evDate != dateIso) continue

                    list.add(
                        UnifiedGoogleEvent(
                            id = "pixel-$eventId-$begin",
                            accountEmail = account,
                            calendarName = calName,
                            title = title,
                            startMillis = begin,
                            endMillis = finish,
                            dateIso = evDate,
                            timeLabel = if (allDay) "All day" else startZdt.toLocalTime().format(timeFmt),
                            allDay = allDay,
                            location = loc,
                            source = "pixel",
                            geistSyncKey = extractGeistSyncKey(desc),
                        )
                    )
                }
            }
        }
        return list
    }

    /**
     * Removes ALL events ever added to the user's Pixel Google Calendars by Geist Command Center
     * (identified by `[GEIST_ID:...]` or `Synced from Geist Command Center` in description),
     * leaving 100% of the user's own native Google Calendar events untouched.
     */
    fun purgeAllGeistAddedEventsFromPixelCalendar(context: Context): Int {
        if (!hasCalendarReadPermission(context) || !hasCalendarWritePermission(context)) return 0
        var deleted = 0
        runCatching {
            val idsToDelete = mutableListOf<Long>()
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events._ID),
                "(${CalendarContract.Events.DESCRIPTION} LIKE ? OR ${CalendarContract.Events.DESCRIPTION} LIKE ?) AND ${CalendarContract.Events.DELETED} = 0",
                arrayOf("%[GEIST_ID:%", "%Synced from Geist Command Center%"),
                null,
            )?.use { cur ->
                while (cur.moveToNext()) {
                    idsToDelete.add(cur.getLong(0))
                }
            }
            idsToDelete.forEach { eventId ->
                val delUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
                if (context.contentResolver.delete(delUri, null, null) > 0) {
                    deleted++
                }
            }
        }
        return deleted
    }

    /**
     * Cleans up any redundant [GEIST_ID:...] duplicate events where either:
     * (a) multiple [GEIST_ID:...] events share the same syncKey or normalized (date, title), OR
     * (b) a [GEIST_ID:...] event duplicates an already-existing native non-Geist event on that same date.
     */
    fun pruneDuplicateGeistEventsInPixelCalendar(context: Context): Int {
        if (!hasCalendarReadPermission(context) || !hasCalendarWritePermission(context)) return 0
        var deleted = 0
        val zone = ZoneId.systemDefault()
        runCatching {
            val allRecent = readUpcomingPixelEvents(context, daysBack = 30, daysAhead = 365)
            val nativeByDate = allRecent.filter { it.geistSyncKey.isBlank() }.groupBy { it.dateIso }

            val seenSyncKeys = mutableSetOf<String>()
            val seenDateTitle = mutableSetOf<String>()

            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(
                    CalendarContract.Events._ID,
                    CalendarContract.Events.TITLE,
                    CalendarContract.Events.DESCRIPTION,
                    CalendarContract.Events.DTSTART,
                ),
                "${CalendarContract.Events.DESCRIPTION} LIKE ? AND ${CalendarContract.Events.DELETED} = 0",
                arrayOf("%[GEIST_ID:%"),
                "${CalendarContract.Events._ID} ASC",
            )?.use { cur ->
                while (cur.moveToNext()) {
                    val eventId = cur.getLong(0)
                    val title = cur.getString(1).orEmpty()
                    val desc = cur.getString(2).orEmpty()
                    val dtStart = cur.getLong(3)
                    val key = extractGeistSyncKey(desc)
                    val dateIso = Instant.ofEpochMilli(dtStart).atZone(zone).toLocalDate().toString()
                    val normTitle = com.geist.commandcenter.data.CalendarDedupeGuard.normalizeTitle(title)
                    val dateTitleKey = "$dateIso|$normTitle"

                    val nativeMatches = com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                        existingEvents = nativeByDate[dateIso].orEmpty(),
                        dateIso = dateIso,
                        candidateTitle = title,
                    )
                    val isDuplicateGeist = (key.isNotBlank() && !seenSyncKeys.add(key)) ||
                        (normTitle.isNotBlank() && !seenDateTitle.add(dateTitleKey))

                    if (nativeMatches || isDuplicateGeist) {
                        val delUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
                        if (context.contentResolver.delete(delUri, null, null) > 0) {
                            deleted++
                        }
                    }
                }
            }
        }
        return deleted
    }

    /**
     * Inserts a new event ONLY if an equivalent event is NOT already on ANY visible Google Calendar on `dateIso`.
     * Returns `-1L` when skipped because the event is already on the user's Google Calendar.
     */
    fun upsertEventInPixelCalendar(
        context: Context,
        calendarId: Long,
        title: String,
        description: String,
        location: String,
        dateIso: String,
        startTime24: String,
        endTime24: String,
        reminderMinutesBefore: Int = 25,
        syncKey: String = "",
        candidateNotes: String = "",
        clinicName: String? = null,
        clinicAddress: String? = null,
        badgeName: String? = null,
    ): Result<Long> = runCatching {
        require(hasCalendarWritePermission(context)) { "Grant Calendar permission first." }

        // Hard Zero-Clutter Rule: never re-push items imported from Google Calendar, and never add if already on ANY calendar
        if (com.geist.commandcenter.data.CalendarDedupeGuard.wasImportedFromGoogleCalendar(candidateNotes) ||
            com.geist.commandcenter.data.CalendarDedupeGuard.wasImportedFromGoogleCalendar(description)
        ) {
            return@runCatching -1L
        }

        if (hasCalendarReadPermission(context)) {
            if (syncKey.isNotBlank()) {
                var existingTaggedId: Long? = null
                runCatching {
                    context.contentResolver.query(
                        CalendarContract.Events.CONTENT_URI,
                        arrayOf(CalendarContract.Events._ID),
                        "${CalendarContract.Events.DESCRIPTION} LIKE ? AND ${CalendarContract.Events.DELETED} = 0",
                        arrayOf("%[GEIST_ID:$syncKey]%"),
                        null
                    )?.use { cur ->
                        if (cur.moveToFirst()) existingTaggedId = cur.getLong(0)
                    }
                }
                if (existingTaggedId != null) {
                    // Already synced to Google Calendar — skip so we never clutter the user's calendar
                    return@runCatching -1L
                }
            }

            val sameDayEvents = readEventsForSingleDate(context, dateIso)
            val alreadyPresent = com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                existingEvents = sameDayEvents,
                dateIso = dateIso,
                candidateTitle = title,
                syncKey = syncKey,
                candidateNotes = candidateNotes,
                clinicName = clinicName,
                clinicAddress = clinicAddress,
                badgeName = badgeName,
            )
            if (alreadyPresent) {
                return@runCatching -1L
            }
        }

        val zone = ZoneId.systemDefault()
        val date = LocalDate.parse(dateIso)
        val sTime = runCatching { LocalTime.parse(startTime24) }.getOrDefault(LocalTime.of(8, 0))
        val eTime = runCatching { LocalTime.parse(endTime24) }.getOrDefault(sTime.plusHours(1))

        val startMillis = date.atTime(sTime).atZone(zone).toInstant().toEpochMilli()
        val endMillis = date.atTime(eTime).atZone(zone).toInstant().toEpochMilli().coerceAtLeast(startMillis + 30 * 60_000L)

        val taggedDesc = if (syncKey.isNotBlank() && !description.contains("[GEIST_ID:")) {
            "${description.trim()}\n\n[GEIST_ID:$syncKey]".trim()
        } else {
            description
        }

        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DESCRIPTION, taggedDesc)
            put(CalendarContract.Events.EVENT_LOCATION, location)
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }

        val uri: Uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            ?: throw IllegalStateException("Calendar provider declined insert.")
        val eventId = ContentUris.parseId(uri)

        if (reminderMinutesBefore > 0) {
            val remValues = ContentValues().apply {
                put(CalendarContract.Reminders.MINUTES, reminderMinutesBefore)
                put(CalendarContract.Reminders.EVENT_ID, eventId)
                put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
            }
            runCatching {
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, remValues)
            }
        }
        eventId
    }

    fun insertEventIntoPixelCalendar(
        context: Context,
        calendarId: Long,
        title: String,
        description: String,
        location: String,
        dateIso: String,
        startTime24: String,
        endTime24: String,
        reminderMinutesBefore: Int = 25,
    ): Result<Long> = upsertEventInPixelCalendar(
        context = context,
        calendarId = calendarId,
        title = title,
        description = description,
        location = location,
        dateIso = dateIso,
        startTime24 = startTime24,
        endTime24 = endTime24,
        reminderMinutesBefore = reminderMinutesBefore,
    )

    fun deleteEventByGeistSyncKey(context: Context, syncKey: String): Int {
        if (syncKey.isBlank() || !hasCalendarWritePermission(context)) return 0
        return runCatching {
            context.contentResolver.delete(
                CalendarContract.Events.CONTENT_URI,
                "${CalendarContract.Events.DESCRIPTION} LIKE ?",
                arrayOf("%[GEIST_ID:$syncKey]%")
            )
        }.getOrDefault(0)
    }

    fun openPreFilledCalendarInsertIntent(
        context: Context,
        title: String,
        description: String,
        location: String,
        dateIso: String,
        startTime24: String,
        endTime24: String,
    ) {
        runCatching {
            val zone = ZoneId.systemDefault()
            val date = LocalDate.parse(dateIso)
            val sTime = runCatching { LocalTime.parse(startTime24) }.getOrDefault(LocalTime.of(9, 0))
            val eTime = runCatching { LocalTime.parse(endTime24) }.getOrDefault(sTime.plusHours(1))
            val startMillis = date.atTime(sTime).atZone(zone).toInstant().toEpochMilli()
            val endMillis = date.atTime(eTime).atZone(zone).toInstant().toEpochMilli().coerceAtLeast(startMillis + 30 * 60_000L)

            val intent = Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                .putExtra(CalendarContract.Events.TITLE, title)
                .putExtra(CalendarContract.Events.DESCRIPTION, description)
                .putExtra(CalendarContract.Events.EVENT_LOCATION, location)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    // Cross-Device Universal JSON Sync (100% compatible between Pixel Native App & Web PWA!)
    fun exportUniversalSyncJson(state: GeistUiState): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAt", Instant.now().toString())

        val settingsObj = JSONObject()
        state.settings.forEach { (k, v) ->
            if (!k.startsWith("oauth_")) settingsObj.put(k, v)
        }
        root.put("settings", settingsObj)

        root.put("mbSessions", JSONArray().apply {
            state.mbSessions.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("date", s.dateIso)
                    put("start_time", s.startTime)
                    put("end_time", s.endTime)
                    put("scout_name", s.scoutName)
                    put("badge_id", s.badgeId)
                    put("format", s.format)
                    put("location_or_link", s.locationOrLink)
                    put("notes", s.notes)
                })
            }
        })

        root.put("scoutProgress", JSONArray().apply {
            state.scoutProgress.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("badge_id", p.badgeId)
                    put("scout_name", p.scoutName)
                    put("troop", p.troop)
                    put("status", p.status)
                    put("prereqs_done", JSONArray(p.doneList()))
                    put("notes", p.notes)
                    put("updated_at_ms", p.updatedAt)
                })
            }
        })

        root.put("councilEvents", JSONArray().apply {
            state.councilEvents.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("date", e.dateIso)
                    put("time", e.time)
                    put("location", e.location)
                    put("district", e.district)
                    put("role_tag", e.roleTag)
                    put("notes", e.notes)
                })
            }
        })

        root.put("shifts", JSONArray().apply {
            state.shifts.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("date", s.dateIso)
                    put("clinic_id", s.clinicId)
                    put("start_time", s.startTime)
                    put("end_time", s.endTime)
                    put("buffer_minutes", s.bufferMinutes)
                    put("vehicle_id", s.vehicleId)
                    put("round_trip_miles", s.roundTripMiles)
                    put("leave_by", s.leaveBy)
                    put("mileage_applied", s.mileageApplied)
                    put("notes", s.notes)
                })
            }
        })

        root.put("familyItems", JSONArray().apply {
            state.familyItems.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("lane", f.lane)
                    put("title", f.title)
                    put("subtag", f.subtag)
                    put("due_date", f.dueDateIso)
                    put("completed", f.completed)
                    put("notes", f.notes)
                })
            }
        })

        root.put("journalEntries", JSONArray().apply {
            state.journalEntries.forEach { j ->
                put(JSONObject().apply {
                    put("id", j.id)
                    put("entry_date", j.entryDateIso)
                    put("mode", j.mode)
                    put("prompt_1", j.prompt1)
                    put("prompt_2", j.prompt2)
                    put("prompt_3", j.prompt3)
                    put("prompt_4", j.prompt4)
                    put("prompt_5", j.prompt5)
                })
            }
        })

        root.put("downtimeGames", JSONArray().apply {
            state.downtimeGames.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("title", g.title)
                    put("mode_label", g.modeLabel)
                    put("team_name", g.teamName)
                    put("season_label", g.seasonLabel)
                    put("record", g.record)
                    put("notes", g.notes)
                })
            }
        })

        root.put("phillyTeams", JSONArray().apply {
            state.phillyTeams.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("league", t.league)
                    put("record", t.record)
                    put("last_score", t.lastScore)
                    put("next_game", t.nextGame)
                    put("notes", t.notes)
                })
            }
        })

        root.put("timeEntries", JSONArray().apply {
            state.timeEntries.forEach { te ->
                put(JSONObject().apply {
                    put("id", te.id)
                    put("date", te.dateIso)
                    put("clinic_id", te.clinicId)
                    put("clock_in_time", te.clockInTime)
                    put("clock_out_time", te.clockOutTime)
                    put("clock_in_epoch_ms", te.clockInEpochMs)
                    put("clock_out_epoch_ms", te.clockOutEpochMs)
                    put("break_minutes", te.breakMinutes)
                    put("break_start_epoch_ms", te.breakStartEpochMs)
                    put("notes", te.notes)
                })
            }
        })

        root.put("clinicPlaybooks", JSONArray().apply {
            state.clinicPlaybooks.forEach { pb ->
                put(JSONObject().apply {
                    put("clinic_id", pb.clinicId)
                    put("door_codes", pb.doorCodes)
                    put("parking_note", pb.parkingNote)
                    put("provider_prefs", pb.providerPrefs)
                    put("wifi_info", pb.wifiInfo)
                    put("lunch_spot", pb.lunchSpot)
                    put("notes", pb.notes)
                    put("updated_at_ms", pb.updatedAt)
                })
            }
        })

        root.put("credentials", JSONArray().apply {
            state.credentials.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("category", c.category)
                    put("credential_number", c.credentialNumber)
                    put("expiration_date", c.expirationDateIso)
                    put("ceu_earned", c.ceuEarned)
                    put("ceu_target", c.ceuTarget)
                    put("reference_url", c.referenceUrl)
                    put("notes", c.notes)
                })
            }
        })

        root.put("commissionerLogs", JSONArray().apply {
            state.commissionerLogs.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("unit_name", l.unitName)
                    put("contact_date", l.contactDateIso)
                    put("touchpoint_type", l.touchpointType)
                    put("health_status", l.healthStatus)
                    put("notes", l.notes)
                })
            }
        })

        root.put("vehicles", JSONArray().apply {
            state.vehicles.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("name", v.name)
                    put("owner", v.owner)
                    put("year", v.year)
                    put("odometer", v.odometer)
                    put("last_oil_odometer", v.lastOilOdometer)
                    put("oil_interval_miles", v.oilIntervalMiles)
                    put("last_tire_odometer", v.lastTireOdometer)
                    put("tire_interval_miles", v.tireIntervalMiles)
                    put("inspection_due", v.inspectionDue)
                    put("notes", v.notes)
                })
            }
        })

        root.put("serviceLogs", JSONArray().apply {
            state.serviceLogs.forEach { sl ->
                put(JSONObject().apply {
                    put("id", sl.id)
                    put("vehicle_id", sl.vehicleId)
                    put("date", sl.dateIso)
                    put("service_type", sl.serviceType)
                    put("odometer", sl.odometer)
                    put("notes", sl.notes)
                })
            }
        })

        return root.toString(2)
    }

    /**
     * Family-Safe Shared Board JSON (geist-family-shared.json):
     * Strictly excludes Private Vault data (journalEntries, timeEntries, hourlyPayRate,
     * clinicPlaybooks/doorCodes, credentials, commissionerLogs, vaultPin, OAuth tokens)
     * while syncing Family Hub lanes, 2023 & 2016 Kia Soul garage, Aubree/Chase Scout advancement,
     * Household Fridge Binder, and sanitized shift town/hours ("Where's Dad working today?").
     */
    fun exportFamilySharedSyncJson(state: GeistUiState): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("syncScope", "family_shared")
        root.put("exportedAt", Instant.now().toString())

        val sharedSettingKeys = setOf(
            "aubreeAdvancementDonePipe",
            "chaseAdvancementDonePipe",
            "householdBinderJson",
            "v62HouseholdEmergencyShutoffJson",
            "v63FamilyFridgePinboardJson",
            "v64KidsMbcDirectoryJson",
            "v64SchoolClosureStripJson",
            "v65WeatherTierCampoutPackingJson",
            "v65DualKiaPartsGloveboxJson",
            "v65DonnaErrandBundlerJson",
            "v66KittatinnyLodge5TrackerJson",
            "v66EagleBorMockDeckJson",
            "v66FamilyGiftVaultJson",
            "dannyLastContact",
            "dannyCadenceDays",
            "dannyNotes",
        )
        val settingsObj = JSONObject()
        sharedSettingKeys.forEach { key ->
            state.settings[key]?.let { settingsObj.put(key, it) }
        }
        root.put("settings", settingsObj)

        root.put("familyItems", JSONArray().apply {
            state.familyItems.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("lane", f.lane)
                    put("title", f.title)
                    put("subtag", f.subtag)
                    put("due_date", f.dueDateIso)
                    put("completed", f.completed)
                    put("notes", f.notes)
                })
            }
        })

        root.put("vehicles", JSONArray().apply {
            state.vehicles.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("name", v.name)
                    put("owner", v.owner)
                    put("year", v.year)
                    put("odometer", v.odometer)
                    put("last_oil_odometer", v.lastOilOdometer)
                    put("oil_interval_miles", v.oilIntervalMiles)
                    put("last_tire_odometer", v.lastTireOdometer)
                    put("tire_interval_miles", v.tireIntervalMiles)
                    put("inspection_due", v.inspectionDue)
                    put("notes", v.notes)
                })
            }
        })

        root.put("serviceLogs", JSONArray().apply {
            state.serviceLogs.forEach { sl ->
                put(JSONObject().apply {
                    put("id", sl.id)
                    put("vehicle_id", sl.vehicleId)
                    put("date", sl.dateIso)
                    put("service_type", sl.serviceType)
                    put("odometer", sl.odometer)
                    put("notes", sl.notes)
                })
            }
        })

        // Sanitized clinic town schedule (date + clinicId + start/end + leaveBy only, no private notes)
        root.put("shifts", JSONArray().apply {
            state.shifts.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("date", s.dateIso)
                    put("clinic_id", s.clinicId)
                    put("start_time", s.startTime)
                    put("end_time", s.endTime)
                    put("buffer_minutes", s.bufferMinutes)
                    put("vehicle_id", s.vehicleId)
                    put("round_trip_miles", s.roundTripMiles)
                    put("leave_by", s.leaveBy)
                    put("mileage_applied", s.mileageApplied)
                    put("notes", "")
                })
            }
        })

        return root.toString(2)
    }

    suspend fun importUniversalSyncJson(dao: GeistDao, jsonStr: String): Int {
        val root = JSONObject(jsonStr)
        var importedItems = 0
        val nowMs = System.currentTimeMillis()
        val isFamilyOnly = root.optString("syncScope") == "family_shared"

        val blockedSettingKeys = setOf(
            "oauth_pkce_verifier",
            "oauth_pkce_state",
            "persistedDriveUri",
            "activeFamilyProfile",
        )
        val familyAllowedSettingKeys = setOf(
            "aubreeAdvancementDonePipe",
            "chaseAdvancementDonePipe",
            "householdBinderJson",
            "v62HouseholdEmergencyShutoffJson",
            "v63FamilyFridgePinboardJson",
            "v64KidsMbcDirectoryJson",
            "v64SchoolClosureStripJson",
            "v65WeatherTierCampoutPackingJson",
            "v65DualKiaPartsGloveboxJson",
            "v65DonnaErrandBundlerJson",
            "v66KittatinnyLodge5TrackerJson",
            "v66EagleBorMockDeckJson",
            "v66FamilyGiftVaultJson",
            "v70CoCaptainLiveArrivalJson",
            "v70SharedWeekendGameplanJson",
            "v74FamilyCarpoolMatrixJson",
            "v74SharedPantryParJson",
            "v74KidsPamphletProgressJson",
            "v74KidsRoutineStreaksJson",
            "v74KiaWiperCabinBulbJson",
            "v74Home19508SeasonalLogJson",
            "v74KittatinnyPatchVaultJson",
            "v80RoleDashboardFocusJson",
            "v80EagleTimelinePosterNotesJson",
            "v84FamilyRecipeBoxJson",
            "v84AisleGrocerySorterJson",
            "v84KidsCoolerPackingGridJson",
            "v84FamilyTakeoutOrdersJson",
            "v84GrubmasterCostSplitterJson",
            "v84CohPotluckSignupJson",
            "v91HomeBannerMode",
            "v91HomeCustomPhotoDataUri",
            "v91YouthRankPhotosJson",
            "v91VehiclePhotosJson",
            "v92BlueCardPhotosJson",
            "v92SharedListPhotosJson",
            "v92Ps5PhotoModeGalleryJson",
            "dannyLastContact",
            "dannyCadenceDays",
            "dannyNotes",
        )

        root.optJSONObject("settings")?.let { sObj ->
            val keys = sObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k.startsWith("oauth_") || k in blockedSettingKeys) continue
                if (isFamilyOnly && k !in familyAllowedSettingKeys) continue
                val v = sObj.optString(k, "")
                dao.upsertSetting(SettingEntity(k, v))
                importedItems++
            }
        }

        root.optJSONArray("vehicles")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val existing = dao.getVehicleById(id)
                dao.upsertVehicle(
                    VehicleEntity(
                        id = id,
                        name = o.optString("name", existing?.name ?: "Kia Soul"),
                        owner = o.optString("owner", existing?.owner ?: "Family"),
                        year = o.optInt("year", existing?.year ?: 2023),
                        odometer = o.optInt("odometer", existing?.odometer ?: 0),
                        lastOilOdometer = o.optInt("last_oil_odometer", existing?.lastOilOdometer ?: 0),
                        oilIntervalMiles = o.optInt("oil_interval_miles", existing?.oilIntervalMiles ?: 5000),
                        lastTireOdometer = o.optInt("last_tire_odometer", existing?.lastTireOdometer ?: 0),
                        tireIntervalMiles = o.optInt("tire_interval_miles", existing?.tireIntervalMiles ?: 6000),
                        inspectionDue = o.optString("inspection_due", existing?.inspectionDue ?: ""),
                        notes = o.optString("notes", existing?.notes ?: ""),
                    )
                )
                importedItems++
            }
        }

        root.optJSONArray("serviceLogs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                dao.insertServiceLog(
                    ServiceLogEntity(
                        id = id,
                        vehicleId = o.optString("vehicle_id", "kia-2023"),
                        dateIso = o.optString("date"),
                        serviceType = o.optString("service_type", "Oil & Filter Change"),
                        odometer = o.optInt("odometer", 0),
                        notes = o.optString("notes"),
                    )
                )
                importedItems++
            }
        }

        root.optJSONArray("mbSessions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                dao.upsertMbSession(
                    MbSessionEntity(
                        id = o.optString("id"),
                        dateIso = o.optString("date"),
                        startTime = o.optString("start_time"),
                        endTime = o.optString("end_time"),
                        scoutName = o.optString("scout_name"),
                        badgeId = o.optString("badge_id"),
                        format = o.optString("format", "Virtual"),
                        locationOrLink = o.optString("location_or_link"),
                        notes = o.optString("notes"),
                    )
                )
                importedItems++
            }
        }

        root.optJSONArray("scoutProgress")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val prereqsArr = o.optJSONArray("prereqs_done") ?: JSONArray()
                val prereqs = (0 until prereqsArr.length()).map { prereqsArr.optString(it) }
                dao.upsertScoutProgress(
                    ScoutProgressEntity(
                        id = o.optString("id"),
                        badgeId = o.optString("badge_id"),
                        scoutName = o.optString("scout_name"),
                        troop = o.optString("troop"),
                        status = o.optString("status", "Counseling"),
                        prereqsDonePipe = prereqs.joinToString("||"),
                        notes = o.optString("notes"),
                        updatedAt = o.optLong("updated_at_ms", nowMs),
                    )
                )
                importedItems++
            }
        }

        root.optJSONArray("councilEvents")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val candidate = CouncilEventEntity(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    dateIso = o.optString("date"),
                    time = o.optString("time"),
                    location = o.optString("location"),
                    district = o.optString("district", "Frontier"),
                    roleTag = o.optString("role_tag"),
                    notes = o.optString("notes"),
                )
                if (!com.geist.commandcenter.data.CalendarPurviewFilter.isCouncilEventInPurview(candidate)) continue
                dao.upsertCouncilEvent(candidate)
                importedItems++
            }
        }

        root.optJSONArray("shifts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                dao.upsertShift(
                    ShiftEntity(
                        id = o.optString("id"),
                        dateIso = o.optString("date"),
                        clinicId = o.optString("clinic_id"),
                        startTime = o.optString("start_time"),
                        endTime = o.optString("end_time"),
                        bufferMinutes = o.optInt("buffer_minutes", 15),
                        vehicleId = o.optString("vehicle_id", "kia-2023"),
                        roundTripMiles = o.optDouble("round_trip_miles", 0.0),
                        leaveBy = o.optString("leave_by"),
                        mileageApplied = o.optBoolean("mileage_applied", false),
                        notes = o.optString("notes"),
                    )
                )
                importedItems++
            }
        }

        root.optJSONArray("familyItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                dao.upsertFamilyItem(
                    FamilyItemEntity(
                        id = o.optString("id"),
                        lane = o.optString("lane", "alyssa"),
                        title = o.optString("title"),
                        subtag = o.optString("subtag"),
                        dueDateIso = o.optString("due_date"),
                        completed = o.optBoolean("completed", false),
                        notes = o.optString("notes"),
                        createdAt = nowMs,
                    )
                )
                importedItems++
            }
        }

        if (!isFamilyOnly) {
            root.optJSONArray("journalEntries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val dateIso = o.optString("entry_date")
                    val mode = o.optString("mode", "morning")
                    val existing = dao.getJournalEntry(dateIso, mode)
                    dao.upsertJournalEntry(
                        JournalEntryEntity(
                            id = existing?.id ?: o.optString("id"),
                            entryDateIso = dateIso,
                            mode = mode,
                            prompt1 = o.optString("prompt_1", o.optString("p1")),
                            prompt2 = o.optString("prompt_2", o.optString("p2")),
                            prompt3 = o.optString("prompt_3", o.optString("p3")),
                            prompt4 = o.optString("prompt_4", o.optString("p4")),
                            prompt5 = o.optString("prompt_5", o.optString("p5")),
                            updatedAt = nowMs,
                        )
                    )
                    importedItems++
                }
            }

            root.optJSONArray("downtimeGames")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    dao.upsertDowntimeGame(
                        DowntimeGameEntity(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            modeLabel = o.optString("mode_label"),
                            teamName = o.optString("team_name"),
                            seasonLabel = o.optString("season_label"),
                            record = o.optString("record"),
                            notes = o.optString("notes"),
                        )
                    )
                    importedItems++
                }
            }

            root.optJSONArray("phillyTeams")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    dao.upsertPhillyTeam(
                        PhillyTeamEntity(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            league = o.optString("league"),
                            record = o.optString("record"),
                            lastScore = o.optString("last_score"),
                            nextGame = o.optString("next_game"),
                            notes = o.optString("notes"),
                        )
                    )
                    importedItems++
                }
            }

            root.optJSONArray("timeEntries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val dateIso = o.optString("date")
                    if (id.isBlank() || dateIso.isBlank()) continue
                    dao.upsertTimeEntry(
                        TimeEntryEntity(
                            id = id,
                            dateIso = dateIso,
                            clinicId = o.optString("clinic_id", "exeter"),
                            clockInTime = o.optString("clock_in_time"),
                            clockOutTime = o.optString("clock_out_time"),
                            clockInEpochMs = o.optLong("clock_in_epoch_ms", 0L),
                            clockOutEpochMs = o.optLong("clock_out_epoch_ms", 0L),
                            breakMinutes = o.optInt("break_minutes", 0),
                            breakStartEpochMs = o.optLong("break_start_epoch_ms", 0L),
                            notes = o.optString("notes"),
                        )
                    )
                    importedItems++
                }
            }

            root.optJSONArray("clinicPlaybooks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cid = o.optString("clinic_id")
                    if (cid.isBlank()) continue
                    dao.upsertClinicPlaybook(
                        ClinicPlaybookEntity(
                            clinicId = cid,
                            doorCodes = o.optString("door_codes"),
                            parkingNote = o.optString("parking_note"),
                            providerPrefs = o.optString("provider_prefs"),
                            wifiInfo = o.optString("wifi_info"),
                            lunchSpot = o.optString("lunch_spot"),
                            notes = o.optString("notes"),
                            updatedAt = o.optLong("updated_at_ms", nowMs),
                        )
                    )
                    importedItems++
                }
            }

            root.optJSONArray("credentials")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val title = o.optString("title")
                    if (id.isBlank() || title.isBlank()) continue
                    dao.upsertCredential(
                        CredentialEntity(
                            id = id,
                            title = title,
                            category = o.optString("category", "Clinical"),
                            credentialNumber = o.optString("credential_number"),
                            expirationDateIso = o.optString("expiration_date"),
                            ceuEarned = o.optDouble("ceu_earned", 0.0),
                            ceuTarget = o.optDouble("ceu_target", 0.0),
                            referenceUrl = o.optString("reference_url"),
                            notes = o.optString("notes"),
                        )
                    )
                    importedItems++
                }
            }

            root.optJSONArray("commissionerLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val unitName = o.optString("unit_name")
                    if (id.isBlank() || unitName.isBlank()) continue
                    dao.upsertCommissionerLog(
                        CommissionerLogEntity(
                            id = id,
                            unitName = unitName,
                            contactDateIso = o.optString("contact_date"),
                            touchpointType = o.optString("touchpoint_type", "Unit Visit"),
                            healthStatus = o.optString("health_status", "Strong"),
                            notes = o.optString("notes"),
                        )
                    )
                    importedItems++
                }
            }
        }

        return importedItems
    }
}
