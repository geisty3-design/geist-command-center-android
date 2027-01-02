package com.geist.commandcenter.car

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.media.MediaBrowserServiceCompat
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.commute.HopInCommuteManager
import com.geist.commandcenter.data.AndroidAutoHeadUnitMirrorEngine
import com.geist.commandcenter.data.AndroidAutoMediaDeckEngine
import com.geist.commandcenter.data.CarMediaDeckItem
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine
import com.geist.commandcenter.data.SettingEntity
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.wear.PhoneWatchSyncManager
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Official Android Auto `MediaBrowserServiceCompat` Command Deck for the 2023 Kia Soul 10.25" Screen.
 *
 * Uses `<uses name="media" />` (`android.media.browse.MediaBrowserService`), which Google Play Services'
 * `CarProjectionValidator` officially permits for non-Play-Store GitHub APKs when `Unknown sources` is on,
 * rendering:
 *  - Immediate entry in Pixel `Android Auto -> Customize launcher` and the Kia Soul app drawer
 *  - 4 touchable top-bar tabs on the 2023 Kia Soul 10.25" screen (`Today & Clock`, `7-Day & Clinics`,
 *    `Scouting #528`, `Kia & Family`)
 *  - Coolwalk split-screen dashboard tile right next to Google Maps with 1-tap `Clock In/Out` & `Route` buttons
 */
class GeistCarMediaBrowserService : MediaBrowserServiceCompat() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSessionCompat? = null
    private var badgeBitmap: Bitmap? = null

    override fun onCreate() {
        super.onCreate()
        runCatching {
            badgeBitmap = buildDynamicMaterialCarArtwork(LocalTime.now().hour, false)
            val session = MediaSessionCompat(this, "GeistAutoKiaSoulSession").apply {
                isActive = true
                setCallback(CarDeckCallback())
            }
            mediaSession = session
            sessionToken = session.sessionToken
            publishIdleMetadata(
                title = "Geist Command Center · 2023 Kia Soul",
                subtitle = "Tap Browse (☰) for Today & Clock, 7-Day Clinics, Scouting #528 & Kia Garage",
            )
            updateCarPlaybackState(PlaybackStateCompat.STATE_PAUSED)
            refreshNowPlayingFromDbAsync()
            startLiveCarShiftTicker()
            maybeSpeakFirstMorningIgnitionCountdownAsync()
        }
    }

    private fun startLiveCarShiftTicker() {
        serviceScope.launch {
            while (true) {
                delay(30_000L)
                refreshNowPlayingFromDbAsync()
            }
        }
    }

    /**
     * Wave 9: Automatically speaks the weather-adjusted morning Leave-By countdown once per day
     * on first 2023 Kia Soul car ignition when scheduled to work a clinic shift.
     */
    private fun maybeSpeakFirstMorningIgnitionCountdownAsync() {
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val nowLt = LocalTime.now()
                if (nowLt.hour !in 4..10) return@runCatching
                val dao = GeistDatabase.getInstance(applicationContext).dao()
                val todayIso = LocalDate.now().toString()
                val settings = dao.observeSettings().first().associate { it.key to it.value }
                val cfg = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.parseWeatherConfig(
                    settings[com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.WEATHER_SETTINGS_KEY]
                )
                if (!cfg.autoSpeakFirstIgnition) return@runCatching
                if (settings[com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.LAST_MORNING_SPOKEN_DATE_KEY] == todayIso) {
                    return@runCatching
                }
                val shifts = dao.observeShifts().first()
                if (shifts.none { it.dateIso == todayIso }) return@runCatching
                val clinics = dao.observeClinics().first()
                val row = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.buildMorningWeatherLeaveByRow(
                    todayIso = todayIso,
                    nowTime24 = nowLt.format(DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.US)),
                    clinics = clinics,
                    shifts = shifts,
                    settings = settings,
                )
                dao.upsertSetting(
                    SettingEntity(
                        key = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.LAST_MORNING_SPOKEN_DATE_KEY,
                        value = todayIso,
                    )
                )
                withContext(Dispatchers.Main) {
                    speakAndAutoSettle(
                        title = row.title,
                        subtitle = row.subtitle,
                        script = row.spokenScript,
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching {
            HopInCommuteManager.stopSpeaking()
            mediaSession?.isActive = false
            mediaSession?.release()
            mediaSession = null
            serviceScope.cancel()
        }
        super.onDestroy()
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?,
    ): BrowserRoot {
        val extras = Bundle().apply {
            putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
            // 1 = List items so full Leave-By, Reimbursement & Clock subtitles read cleanly on the 10.25" display
            putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 1)
            putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 1)
        }
        return BrowserRoot(AndroidAutoMediaDeckEngine.ROOT_ID, extras)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>,
    ) {
        if (parentId == AndroidAutoMediaDeckEngine.ROOT_ID) {
            val tabs = AndroidAutoMediaDeckEngine.rootTabs()
                .map { it.toMediaItem() }
                .toMutableList()
            result.sendResult(tabs)
            return
        }

        result.detach()
        serviceScope.launch(Dispatchers.IO) {
            val built = runCatching {
                val dao = GeistDatabase.getInstance(applicationContext).dao()
                val items = AndroidAutoMediaDeckEngine.buildTabItems(
                    tabId = parentId,
                    todayIso = LocalDate.now().toString(),
                    clinics = dao.observeClinics().first(),
                    shifts = dao.observeShifts().first(),
                    timeEntries = dao.observeTimeEntries().first(),
                    vehicles = dao.observeVehicles().first(),
                    councilEvents = dao.observeCouncilEvents().first(),
                    settings = dao.observeSettings().first().associate { it.key to it.value },
                    phillyTeams = dao.observePhillyTeams().first(),
                )
                items.map { it.toMediaItem() }.toMutableList()
            }.getOrElse { mutableListOf() }

            withContext(Dispatchers.Main) {
                runCatching { result.sendResult(built) }
            }
        }
    }

    private fun CarMediaDeckItem.toMediaItem(): MediaBrowserCompat.MediaItem {
        val desc = MediaDescriptionCompat.Builder()
            .setMediaId(mediaId)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setIconBitmap(badgeBitmap)
            .build()
        val flag = if (isBrowsable) {
            MediaBrowserCompat.MediaItem.FLAG_BROWSABLE
        } else {
            MediaBrowserCompat.MediaItem.FLAG_PLAYABLE
        }
        return MediaBrowserCompat.MediaItem(desc, flag)
    }

    private fun refreshNowPlayingFromDbAsync() {
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val dao = GeistDatabase.getInstance(applicationContext).dao()
                val timeEntries = dao.observeTimeEntries().first()
                val freshBmp = buildDynamicMaterialCarArtwork(
                    hour24 = LocalTime.now().hour,
                    isClockedIn = timeEntries.any { it.isActive },
                )
                val liveBar = com.geist.commandcenter.data.AndroidAutoMirrorV1Engine.buildLiveCarNowPlayingBar(
                    todayIso = LocalDate.now().toString(),
                    clinics = dao.observeClinics().first(),
                    shifts = dao.observeShifts().first(),
                    timeEntries = timeEntries,
                    vehicles = dao.observeVehicles().first(),
                    councilEvents = dao.observeCouncilEvents().first(),
                    settings = dao.observeSettings().first().associate { it.key to it.value },
                )
                withContext(Dispatchers.Main) {
                    badgeBitmap = freshBmp
                    publishIdleMetadata(
                        title = liveBar.title,
                        subtitle = liveBar.subtitle,
                    )
                    updateCarPlaybackState(PlaybackStateCompat.STATE_PAUSED)
                }
            }
        }
    }

    private fun publishIdleMetadata(title: String, subtitle: String) {
        val meta = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, AndroidAutoMediaDeckEngine.CMD_SPEAK_TODAY)
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "Geist Command Center · 2023 Kia Soul")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, 30_000L)
            .apply {
                badgeBitmap?.let {
                    putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it)
                    putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, it)
                }
            }
            .build()
        mediaSession?.setMetadata(meta)
    }

    private fun updateCarPlaybackState(state: Int) {
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_STOP or
            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
            PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH

        val clockAction = PlaybackStateCompat.CustomAction.Builder(
            AndroidAutoMediaDeckEngine.CUSTOM_ACTION_TOGGLE_CLOCK,
            "Clock In/Out",
            android.R.drawable.ic_lock_idle_alarm,
        ).build()

        val routeAction = PlaybackStateCompat.CustomAction.Builder(
            AndroidAutoMediaDeckEngine.CUSTOM_ACTION_ROUTE_PRIMARY,
            "Route Maps",
            android.R.drawable.ic_dialog_map,
        ).build()

        val homeAction = PlaybackStateCompat.CustomAction.Builder(
            com.geist.commandcenter.data.AndroidAutoMirrorV1Engine.CUSTOM_ACTION_HEADING_HOME,
            "Home 19508",
            android.R.drawable.ic_menu_mylocation,
        ).build()

        val pb = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(state, 0L, if (state == PlaybackStateCompat.STATE_PLAYING) 1.0f else 0.0f)
            .addCustomAction(clockAction)
            .addCustomAction(routeAction)
            .addCustomAction(homeAction)
            .build()
        mediaSession?.setPlaybackState(pb)
    }

    private fun speakAndAutoSettle(title: String, subtitle: String, script: String) {
        publishIdleMetadata(title = title, subtitle = subtitle)
        updateCarPlaybackState(PlaybackStateCompat.STATE_PLAYING)
        HopInCommuteManager.speakBriefing(applicationContext, script)
        serviceScope.launch {
            delay(12_000L)
            updateCarPlaybackState(PlaybackStateCompat.STATE_PAUSED)
        }
    }

    private fun notifyAllTabsChanged() {
        notifyChildrenChanged(AndroidAutoMediaDeckEngine.TAB_TODAY)
        notifyChildrenChanged(com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.FOLDER_AUDIO_CHANNELS)
        notifyChildrenChanged(AndroidAutoMediaDeckEngine.TAB_CLINICS)
        notifyChildrenChanged(AndroidAutoMediaDeckEngine.TAB_SCOUTING)
        notifyChildrenChanged(com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.FOLDER_SCOUT_SITES_528)
        notifyChildrenChanged(AndroidAutoMediaDeckEngine.TAB_KIA)
        notifyChildrenChanged(com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.FOLDER_EVENING_PICKUP)
        notifyChildrenChanged(com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.FOLDER_BERKS_GROCERY_DETOURS)
    }

    private inner class CarDeckCallback : MediaSessionCompat.Callback() {
        override fun onPlay() {
            handleMediaCommand(AndroidAutoMediaDeckEngine.CMD_SPEAK_TODAY)
        }

        override fun onPause() {
            HopInCommuteManager.stopSpeaking()
            updateCarPlaybackState(PlaybackStateCompat.STATE_PAUSED)
        }

        override fun onStop() {
            HopInCommuteManager.stopSpeaking()
            updateCarPlaybackState(PlaybackStateCompat.STATE_PAUSED)
        }

        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            handleMediaCommand(mediaId ?: AndroidAutoMediaDeckEngine.CMD_SPEAK_TODAY)
        }

        override fun onPlayFromSearch(query: String?, extras: Bundle?) {
            val trimmed = query?.trim().orEmpty()
            val lower = trimmed.lowercase(java.util.Locale.US)
            if (trimmed.isBlank() || lower in setOf("today", "briefing", "geist", "morning briefing")) {
                handleMediaCommand(AndroidAutoMediaDeckEngine.CMD_SPEAK_TODAY)
            } else if (lower.contains("week recap") || lower.contains("commute recap") || lower.contains("end of week") || lower.contains("weekly mileage")) {
                handleMediaCommand(com.geist.commandcenter.data.AndroidAutoMirrorV2Engine.CMD_SPEAK_WEEK_COMMUTE_RECAP)
            } else if (lower.contains("dinner") || lower.contains("missing groceries") || lower.contains("recipe")) {
                handleMediaCommand(com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.CMD_DINNER_MISSING_GROCERIES_READOUT)
            } else if (lower.contains("cooler") || lower.contains("concession")) {
                handleMediaCommand(com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.CMD_TOURNAMENT_COOLER_READOUT)
            } else if (lower.contains("takeout") || lower.contains("pizza order") || lower.contains("pickup window")) {
                handleMediaCommand(com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.CMD_TAKEOUT_PICKUP_WINDOW_READBACK)
            } else if (lower.contains("heading home") || lower.contains("birdsboro") || lower.contains("19508")) {
                handleMediaCommand(com.geist.commandcenter.data.AndroidAutoMirrorV1Engine.CMD_HEADING_HOME_19508)
            } else if (lower.contains("running late") || lower.contains("10 min late") || lower.contains("ten minutes late")) {
                handleMediaCommand(com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.CMD_RUNNING_10_LATE)
            } else {
                handleVoiceCaptureFromCarSearch(trimmed)
            }
        }

        override fun onCustomAction(action: String?, extras: Bundle?) {
            when (action) {
                AndroidAutoMediaDeckEngine.CUSTOM_ACTION_TOGGLE_CLOCK ->
                    handleMediaCommand(AndroidAutoMediaDeckEngine.CMD_TOGGLE_CLOCK)
                AndroidAutoMediaDeckEngine.CUSTOM_ACTION_ROUTE_PRIMARY ->
                    handleMediaCommand(AndroidAutoMediaDeckEngine.CMD_ROUTE_PRIMARY)
                com.geist.commandcenter.data.AndroidAutoMirrorV1Engine.CUSTOM_ACTION_HEADING_HOME ->
                    handleMediaCommand(com.geist.commandcenter.data.AndroidAutoMirrorV1Engine.CMD_HEADING_HOME_19508)
            }
        }
    }

    private fun handleVoiceCaptureFromCarSearch(spokenQuery: String) {
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val dao = GeistDatabase.getInstance(applicationContext).dao()
                val todayIso = LocalDate.now().toString()
                val nowMs = System.currentTimeMillis()
                val now12h = CommuteMath.formatTime12h(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
                val settingsMap = dao.observeSettings().first().associate { it.key to it.value }

                // v8.0.0 Android Auto Mirror 2.0: Voice-Tagged Family Errand Triage
                val triaged = com.geist.commandcenter.data.AndroidAutoMirrorV2Engine.triageSpokenFamilyErrand(
                    rawTranscript = spokenQuery,
                    todayIso = todayIso,
                    nowEpochMs = nowMs,
                )
                if (triaged != null) {
                    dao.upsertFamilyItem(triaged.familyItem)
                    GeistCommandWidgetProvider.refreshAllWidgets(applicationContext)
                    PhoneWatchSyncManager.pushLatestFromDbAsync(applicationContext)
                }

                val existing = com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.parseNotes(
                    settingsMap[com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.SETTINGS_KEY]
                )
                val updated = com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.addVoiceNote(
                    existing = existing,
                    todayIso = todayIso,
                    time12h = now12h,
                    rawTranscript = spokenQuery,
                    sourceLabel = "2023 Kia Soul Steering-Wheel Mic",
                ).let { list ->
                    if (triaged != null && list.isNotEmpty()) {
                        listOf(list.first().copy(promoted = true)) + list.drop(1)
                    } else {
                        list
                    }
                }
                dao.upsertSetting(
                    SettingEntity(
                        key = com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.SETTINGS_KEY,
                        value = com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.encodeNotes(updated),
                    )
                )
                val savedNote = updated.firstOrNull()
                withContext(Dispatchers.Main) {
                    notifyAllTabsChanged()
                    if (triaged != null) {
                        speakAndAutoSettle(
                            title = "🎙️ Routed → ${triaged.lane.uppercase(java.util.Locale.US)} Lane",
                            subtitle = "${triaged.subtag}: \"${triaged.cleanedTitle}\"",
                            script = triaged.spokenConfirmation,
                        )
                    } else {
                        speakAndAutoSettle(
                            title = "🎙️ Saved Drive-Home Voice Note",
                            subtitle = "${savedNote?.category ?: "INBOX"}: \"${savedNote?.transcript ?: spokenQuery}\"",
                            script = "Saved to your Geist Drive-Home Voice Inbox: ${savedNote?.transcript ?: spokenQuery}.",
                        )
                    }
                }
            }
        }
    }

    private fun handleMediaCommand(mediaId: String) {
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val dao = GeistDatabase.getInstance(applicationContext).dao()
                val todayIso = LocalDate.now().toString()
                val clinics = dao.observeClinics().first()
                val clinicMap = clinics.associateBy { it.id }
                val shifts = dao.observeShifts().first()
                val timeEntries = dao.observeTimeEntries().first()
                val vehicles = dao.observeVehicles().first()
                val councilEvents = dao.observeCouncilEvents().first()
                val settings = dao.observeSettings().first().associate { it.key to it.value }

                when (mediaId) {
                    AndroidAutoMediaDeckEngine.CMD_TOGGLE_CLOCK -> {
                        val active = timeEntries.firstOrNull { it.isActive }
                        val nowMs = System.currentTimeMillis()
                        val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                        val speech: String
                        val headline: String
                        if (active != null) {
                            val extraBreak = if (active.breakStartEpochMs > 0L && nowMs > active.breakStartEpochMs) {
                                (((nowMs - active.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                            } else 0
                            dao.upsertTimeEntry(
                                active.copy(
                                    clockOutTime = nowHhMm,
                                    clockOutEpochMs = nowMs,
                                    breakMinutes = active.breakMinutes + extraBreak,
                                    breakStartEpochMs = 0L,
                                )
                            )
                            GeistNotificationScheduler.syncActiveTimeClockNotification(applicationContext, null, "")
                            val loc = clinicMap[active.clinicId]?.name ?: active.clinicId
                            headline = "Clocked Out · $loc (${CommuteMath.formatTime12h(nowHhMm)})"
                            speech = "Clocked out from $loc at ${CommuteMath.formatTime12h(nowHhMm)}."
                        } else {
                            val targetId = shifts.firstOrNull { it.dateIso == todayIso }?.clinicId ?: "exeter"
                            val loc = clinicMap[targetId]?.name ?: targetId
                            val created = TimeEntryEntity(
                                id = UUID.randomUUID().toString(),
                                dateIso = todayIso,
                                clinicId = targetId,
                                clockInTime = nowHhMm,
                                clockOutTime = "",
                                clockInEpochMs = nowMs,
                                clockOutEpochMs = 0L,
                                breakMinutes = 0,
                                breakStartEpochMs = 0L,
                                notes = "Clocked in from 2023 Kia Soul Android Auto",
                            )
                            dao.upsertTimeEntry(created)
                            GeistNotificationScheduler.syncActiveTimeClockNotification(applicationContext, created, loc)
                            headline = "● Clocked In · $loc"
                            speech = "Clocked in at $loc at ${CommuteMath.formatTime12h(nowHhMm)}."
                        }
                        GeistCommandWidgetProvider.refreshAllWidgets(applicationContext)
                        PhoneWatchSyncManager.pushLatestFromDbAsync(applicationContext)
                        withContext(Dispatchers.Main) {
                            notifyAllTabsChanged()
                            speakAndAutoSettle(headline, "Synced to Pixel Phone & Pixel Watch 4", speech)
                        }
                    }

                    com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine.CMD_PARKED_ARRIVAL_HANDOFF -> {
                        val active = timeEntries.firstOrNull { it.isActive }
                        val nowMs = System.currentTimeMillis()
                        val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                        val now12h = CommuteMath.formatTime12h(nowHhMm)
                        val prevSt = com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine.parseState(
                            settings[com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine.SETTINGS_KEY]
                        )
                        val headline: String
                        val speech: String
                        if (active == null) {
                            val targetId = shifts.firstOrNull { it.dateIso == todayIso }?.clinicId ?: "exeter"
                            val loc = clinicMap[targetId]?.name ?: targetId
                            val created = TimeEntryEntity(
                                id = UUID.randomUUID().toString(),
                                dateIso = todayIso,
                                clinicId = targetId,
                                clockInTime = nowHhMm,
                                clockOutTime = "",
                                clockInEpochMs = nowMs,
                                clockOutEpochMs = 0L,
                                breakMinutes = 0,
                                breakStartEpochMs = 0L,
                                notes = "Parked & clocked in from 2023 Kia Soul Phase 4 Handoff",
                            )
                            dao.upsertTimeEntry(created)
                            val handoffSt = prevSt.copy(
                                lastDateIso = todayIso,
                                clinicId = targetId,
                                clinicName = loc,
                                parkedTime12h = now12h,
                                lastActionType = "ARRIVED_AND_CLOCKED_IN",
                            )
                            dao.upsertSetting(
                                SettingEntity(
                                    key = com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine.SETTINGS_KEY,
                                    value = com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine.encodeState(handoffSt),
                                )
                            )
                            GeistNotificationScheduler.syncActiveTimeClockNotification(applicationContext, created, loc)
                            headline = "🅿️ Parked & Clocked In · $loc ($now12h)"
                            speech = "Parked at Dermatology Partners $loc and clocked in at $now12h. Synced to your Pixel Watch 4."
                        } else {
                            val extraBreak = if (active.breakStartEpochMs > 0L && nowMs > active.breakStartEpochMs) {
                                (((nowMs - active.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                            } else 0
                            dao.upsertTimeEntry(
                                active.copy(
                                    clockOutTime = nowHhMm,
                                    clockOutEpochMs = nowMs,
                                    breakMinutes = active.breakMinutes + extraBreak,
                                    breakStartEpochMs = 0L,
                                )
                            )
                            val loc = clinicMap[active.clinicId]?.name ?: active.clinicId
                            val handoffSt = prevSt.copy(
                                lastDateIso = todayIso,
                                clinicId = active.clinicId,
                                clinicName = loc,
                                departedTime12h = now12h,
                                lastActionType = "CLOCKED_OUT_HEADING_HOME",
                            )
                            dao.upsertSetting(
                                SettingEntity(
                                    key = com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine.SETTINGS_KEY,
                                    value = com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine.encodeState(handoffSt),
                                )
                            )
                            val donnaToday = com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
                                todayIso = todayIso,
                                errands = com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine
                                    .parseErrands(settings[com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY])
                                    .filter { !it.completed },
                                shifts = shifts,
                                clinics = clinics,
                            ).filter { it.recommendedShiftDateIso == todayIso }
                            GeistNotificationScheduler.syncActiveTimeClockNotification(applicationContext, null, "")
                            headline = "🏁 Clocked Out · Heading Home from $loc ($now12h)"
                            speech = if (donnaToday.isNotEmpty()) {
                                "Clocked out from $loc at $now12h. Reminder on your corridor home: ${donnaToday.first().errand.title} at ${donnaToday.first().errand.stopLocation}."
                            } else {
                                "Clocked out from $loc at $now12h. Clear corridor heading home to Birdsboro 19508."
                            }
                        }
                        GeistCommandWidgetProvider.refreshAllWidgets(applicationContext)
                        PhoneWatchSyncManager.pushLatestFromDbAsync(applicationContext)
                        withContext(Dispatchers.Main) {
                            notifyAllTabsChanged()
                            speakAndAutoSettle(headline, "Phase 4 Kia Soul Handoff", speech)
                        }
                    }

                    AndroidAutoMediaDeckEngine.CMD_TOGGLE_BREAK -> {
                        val active = timeEntries.firstOrNull { it.isActive }
                        if (active != null) {
                            val nowMs = System.currentTimeMillis()
                            val loc = clinicMap[active.clinicId]?.name ?: active.clinicId
                            val updated: TimeEntryEntity
                            val headline: String
                            val speech: String
                            if (active.isOnBreak) {
                                val elapsedMin = (((nowMs - active.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                                updated = active.copy(
                                    breakMinutes = active.breakMinutes + elapsedMin,
                                    breakStartEpochMs = 0L,
                                )
                                headline = "● Back From Break · $loc"
                                speech = "Lunch break ended. Logged $elapsedMin minutes break at $loc."
                            } else {
                                updated = active.copy(breakStartEpochMs = nowMs)
                                headline = "⏸ 30-Min Break Started · $loc"
                                speech = "30 minute lunch break started at $loc."
                            }
                            dao.upsertTimeEntry(updated)
                            GeistNotificationScheduler.syncActiveTimeClockNotification(applicationContext, updated, loc)
                            GeistCommandWidgetProvider.refreshAllWidgets(applicationContext)
                            PhoneWatchSyncManager.pushLatestFromDbAsync(applicationContext)
                            withContext(Dispatchers.Main) {
                                notifyAllTabsChanged()
                                speakAndAutoSettle(headline, "Timecard updated", speech)
                            }
                        }
                    }

                    AndroidAutoMediaDeckEngine.CMD_STAMP_CLINIC_HOP -> {
                        val existing = MissedPunchAndSplitShiftFixerEngine.parseTransfers(
                            settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]
                        )
                        val fromId = shifts.firstOrNull { it.dateIso == todayIso }?.clinicId ?: "exeter"
                        val toId = if (fromId == "wyomissing") "exeter" else "wyomissing"
                        val hopMi = MissedPunchAndSplitShiftFixerEngine.estimateInterOfficeMiles(
                            clinicMap[fromId],
                            clinicMap[toId],
                        )
                        val next = MissedPunchAndSplitShiftFixerEngine.addTransfer(
                            existing = existing,
                            dateIso = todayIso,
                            fromClinicId = fromId,
                            toClinicId = toId,
                            transferMiles = hopMi,
                            notes = "Stamped from 2023 Kia Soul Android Auto",
                        )
                        dao.upsertSetting(
                            SettingEntity(
                                key = MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY,
                                value = MissedPunchAndSplitShiftFixerEngine.encodeTransfers(next),
                            )
                        )
                        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
                        val usd = MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(hopMi, rate)
                        withContext(Dispatchers.Main) {
                            notifyAllTabsChanged()
                            speakAndAutoSettle(
                                title = "Stamped Clinic Hop (+${CommuteMath.formatUsd(usd)})",
                                subtitle = "$hopMi mi @ 100% ${CommuteMath.formatUsd(rate)}/mi (no -6.9 mi deduction)",
                                script = "Logged inter-office clinic transfer of $hopMi miles for ${CommuteMath.formatUsd(usd)} reimbursement.",
                            )
                        }
                    }

                    com.geist.commandcenter.data.AndroidAutoMirrorV1Engine.CMD_HEADING_HOME_19508 -> {
                        val activeOrTodayId = timeEntries.firstOrNull { it.isActive }?.clinicId
                            ?: shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
                            ?: "exeter"
                        val clinic = clinicMap[activeOrTodayId]
                        val donnaMatches = com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
                            todayIso = todayIso,
                            errands = com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine.parseErrands(
                                settings[com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY]
                            ).filter { !it.completed },
                            shifts = shifts,
                            clinics = clinics,
                        ).filter { it.recommendedShiftDateIso == todayIso }
                        val stopNote = donnaMatches.firstOrNull()?.let { "${it.errand.title} at ${it.errand.stopLocation}" }.orEmpty()
                        val now24 = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.US))
                        val dispatched = com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.buildHeadingHomeDispatch(
                            todayIso = todayIso,
                            nowTime24 = now24,
                            clinic = clinic,
                            corridorStopNote = stopNote,
                        )
                        dao.upsertSetting(
                            SettingEntity(
                                key = com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY,
                                value = com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.encodeArrival(dispatched),
                            )
                        )
                        GeistCommandWidgetProvider.refreshAllWidgets(applicationContext)
                        val stopSpeech = if (stopNote.isNotBlank()) " Mom Donna corridor stop included: $stopNote." else ""
                        withContext(Dispatchers.Main) {
                            notifyAllTabsChanged()
                            HopInCommuteManager.launchTurnByTurnMaps(
                                applicationContext,
                                "google.navigation:q=${android.net.Uri.encode("Birdsboro, PA 19508")}",
                            )
                            speakAndAutoSettle(
                                title = dispatched.statusHeadline,
                                subtitle = "Alyssa Co-Captain Arrival Bar updated · Routing to 19508",
                                script = "Heading home to Birdsboro 19508 from ${dispatched.originOfficeName}. Estimated arrival ${dispatched.etaTo19508Time12h}.$stopSpeech Opening Google Maps.",
                            )
                        }
                    }

                    com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.CMD_RUNNING_10_LATE -> {
                        val activeOrTodayId = timeEntries.firstOrNull { it.isActive }?.clinicId
                            ?: shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
                            ?: "exeter"
                        val clinic = clinicMap[activeOrTodayId]
                        val now24 = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.US))
                        val dispatched = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.buildRunning10LateArrivalState(
                            todayIso = todayIso,
                            nowTime24 = now24,
                            clinic = clinic,
                        )
                        dao.upsertSetting(
                            SettingEntity(
                                key = com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY,
                                value = com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.encodeArrival(dispatched),
                            )
                        )
                        GeistCommandWidgetProvider.refreshAllWidgets(applicationContext)
                        withContext(Dispatchers.Main) {
                            notifyAllTabsChanged()
                            speakAndAutoSettle(
                                title = dispatched.statusHeadline,
                                subtitle = "Alyssa Co-Captain Arrival Bar updated (+10m buffer)",
                                script = "Flagged running 10 minutes late from ${dispatched.originOfficeName}. Updated arrival estimate to Birdsboro 19508 is ${dispatched.etaTo19508Time12h}.",
                            )
                        }
                    }

                    com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.CMD_MORNING_WEATHER_LEAVE_BY -> {
                        val curCfg = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.parseWeatherConfig(
                            settings[com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.WEATHER_SETTINGS_KEY]
                        )
                        val nextTier = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.cycleWeatherTier(curCfg.weatherTier)
                        val nextCfg = curCfg.copy(weatherTier = nextTier)
                        val encoded = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.encodeWeatherConfig(nextCfg)
                        dao.upsertSetting(
                            SettingEntity(
                                key = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.WEATHER_SETTINGS_KEY,
                                value = encoded,
                            )
                        )
                        val mergedSettings = settings + (com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.WEATHER_SETTINGS_KEY to encoded)
                        val now24 = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.US))
                        val row = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.buildMorningWeatherLeaveByRow(
                            todayIso = todayIso,
                            nowTime24 = now24,
                            clinics = clinics,
                            shifts = shifts,
                            settings = mergedSettings,
                        )
                        withContext(Dispatchers.Main) {
                            notifyAllTabsChanged()
                            speakAndAutoSettle(
                                title = row.title,
                                subtitle = row.subtitle,
                                script = row.spokenScript,
                            )
                        }
                    }

                    else -> {
                        if (mediaId.startsWith("hop:")) {
                            val parts = mediaId.split(":")
                            val fromId = parts.getOrNull(1).orEmpty().ifBlank { "exeter" }
                            val toId = parts.getOrNull(2).orEmpty().ifBlank { "wyomissing" }
                            val fromC = clinicMap[fromId]
                            val toC = clinicMap[toId]
                            val hopMi = MissedPunchAndSplitShiftFixerEngine.estimateInterOfficeMiles(fromC, toC)
                            val existing = MissedPunchAndSplitShiftFixerEngine.parseTransfers(
                                settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]
                            )
                            val next = MissedPunchAndSplitShiftFixerEngine.addTransfer(
                                existing = existing,
                                dateIso = todayIso,
                                fromClinicId = fromId,
                                toClinicId = toId,
                                transferMiles = hopMi,
                                notes = "Stamped from 2023 Kia Soul 51-Clinic Browser",
                            )
                            dao.upsertSetting(
                                SettingEntity(
                                    key = MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY,
                                    value = MissedPunchAndSplitShiftFixerEngine.encodeTransfers(next),
                                )
                            )
                            val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
                            val usd = MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(hopMi, rate)
                            val destAddr = toC?.address?.ifBlank { "Dermatology Partners ${toC.name}" } ?: "Dermatology Partners $toId"
                            withContext(Dispatchers.Main) {
                                notifyAllTabsChanged()
                                notifyChildrenChanged(com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine.FOLDER_CLINIC_HOPS)
                                HopInCommuteManager.launchTurnByTurnMaps(
                                    applicationContext,
                                    "google.navigation:q=${android.net.Uri.encode(destAddr)}",
                                )
                                speakAndAutoSettle(
                                    title = "Hop Stamped: ${fromC?.name ?: fromId} → ${toC?.name ?: toId}",
                                    subtitle = "+${CommuteMath.formatUsd(usd)} ($hopMi mi @ 100% ${CommuteMath.formatUsd(rate)}/mi) · Routing",
                                    script = "Stamped inter-office hop to ${toC?.name ?: toId}, $hopMi miles for ${CommuteMath.formatUsd(usd)}. Opening Google Maps.",
                                )
                            }
                            return@runCatching
                        }

                        // Look up matching item across all 4 tabs, Phase-2 clinic sub-folders, Audio Studio & Waves 6–8 drawers
                        val phillyTeams = dao.observePhillyTeams().first()
                        val allContainers = listOf(
                            AndroidAutoMediaDeckEngine.TAB_TODAY,
                            com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.FOLDER_AUDIO_CHANNELS,
                            AndroidAutoMediaDeckEngine.TAB_CLINICS,
                            com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine.FOLDER_7DAY,
                            com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine.FOLDER_PA_HOME,
                            com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine.FOLDER_PA_TRAVEL,
                            com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine.FOLDER_DE_MD,
                            com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine.FOLDER_CLINIC_HOPS,
                            AndroidAutoMediaDeckEngine.TAB_SCOUTING,
                            com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.FOLDER_SCOUT_SITES_528,
                            AndroidAutoMediaDeckEngine.TAB_KIA,
                            com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.FOLDER_EVENING_PICKUP,
                            com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.FOLDER_BERKS_GROCERY_DETOURS,
                        )
                        val allItems = allContainers.flatMap { container ->
                            AndroidAutoMediaDeckEngine.buildTabItems(
                                tabId = container,
                                todayIso = todayIso,
                                clinics = clinics,
                                shifts = shifts,
                                timeEntries = timeEntries,
                                vehicles = vehicles,
                                councilEvents = councilEvents,
                                settings = settings,
                                phillyTeams = phillyTeams,
                            )
                        }
                        val matched = allItems.firstOrNull { it.mediaId == mediaId }
                            ?: allItems.firstOrNull { it.mediaId == AndroidAutoMediaDeckEngine.CMD_SPEAK_TODAY }

                        withContext(Dispatchers.Main) {
                            if (matched != null) {
                                if (matched.navigationQuery.isNotBlank()) {
                                    HopInCommuteManager.launchTurnByTurnMaps(
                                        applicationContext,
                                        "google.navigation:q=${android.net.Uri.encode(matched.navigationQuery)}",
                                    )
                                }
                                speakAndAutoSettle(
                                    title = matched.title,
                                    subtitle = matched.subtitle,
                                    script = matched.spokenScript.ifBlank { "${matched.title}. ${matched.subtitle}" },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Wave 16 (v9.1.0): Generates a crisp dynamic Material album-art icon in-memory
     * for the 2023 Kia Soul 10.25" Now-Playing card (Morning Sunrise, Clinic Pin, or Evening Moon).
     */
    private fun buildDynamicMaterialCarArtwork(hour24: Int, isClockedIn: Boolean): Bitmap {
        val spec = com.geist.commandcenter.data.AndroidAutoDynamicArtworkEngine.resolveCarArtworkSpec(
            hour24 = hour24,
            isClockedIn = isClockedIn,
        )
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f,
                0f,
                size.toFloat(),
                size.toFloat(),
                Color.parseColor(spec.bgTopHex),
                Color.parseColor(spec.bgBottomHex),
                android.graphics.Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            android.graphics.RectF(0f, 0f, size.toFloat(), size.toFloat()),
            44f,
            44f,
            bgPaint,
        )

        val accentColor = Color.parseColor(spec.accentHex)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 11f
            strokeCap = Paint.Cap.ROUND
        }

        val cx = size / 2f
        val cy = size / 2f

        when (spec.glyph) {
            com.geist.commandcenter.data.CarArtworkGlyph.SUNRISE -> {
                // Horizon line + rising morning sun semicircle + 3 rays
                canvas.drawLine(56f, 166f, 200f, 166f, strokePaint)
                canvas.drawArc(
                    android.graphics.RectF(cx - 46f, 166f - 46f, cx + 46f, 166f + 46f),
                    180f,
                    180f,
                    true,
                    fillPaint,
                )
                canvas.drawLine(cx, 84f, cx, 102f, strokePaint)
                canvas.drawLine(cx - 52f, 102f, cx - 38f, 116f, strokePaint)
                canvas.drawLine(cx + 52f, 102f, cx + 38f, 116f, strokePaint)
            }
            com.geist.commandcenter.data.CarArtworkGlyph.CLINIC_PIN -> {
                // Crisp Material location/clinic pin ring + inner dot + pointer stem
                canvas.drawCircle(cx, cy - 14f, 48f, strokePaint)
                canvas.drawCircle(cx, cy - 14f, 16f, fillPaint)
                canvas.drawLine(cx - 28f, cy + 24f, cx, cy + 68f, strokePaint)
                canvas.drawLine(cx + 28f, cy + 24f, cx, cy + 68f, strokePaint)
            }
            com.geist.commandcenter.data.CarArtworkGlyph.CRESCENT_MOON -> {
                // Calm evening crescent moon + 2 twilight stars
                canvas.drawCircle(cx - 6f, cy + 4f, 52f, fillPaint)
                val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor(spec.bgBottomHex)
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(cx + 18f, cy - 14f, 44f, cutoutPaint)
                canvas.drawCircle(186f, 76f, 6f, fillPaint)
                canvas.drawCircle(162f, 58f, 4f, fillPaint)
            }
        }
        return bmp
    }
}
