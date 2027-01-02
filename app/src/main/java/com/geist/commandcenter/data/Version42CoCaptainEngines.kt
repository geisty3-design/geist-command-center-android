package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER v4.2.0 — CO-CAPTAIN SYNC, AUTO-CLOCK-IN & FIELD SUITE
// 100% Pure Kotlin (zero org.json dependency so 100% of JSON codecs, Pixel <->
// Alyssa iPhone 15 Plus two-way delta merge, GPS Clinic Arrival Auto-Clock-In &
// Shift-Mileage Linker, PA Weather Buffer + Learned Real-World Leave-By math,
// Corridor-Smart "On the Way Home" Errand Radar, 18-Badge Counseling Session
// Runner, and 1-Tap Family Game Plan SMS Formatter run natively in JVM JUnit
// AND share 1:1 JSON schemas with Alyssa's iPhone 15 Plus / Web PWA!).
// ============================================================================

// ============================================================================
// 1. LIVE PIXEL <--> ALYSSA iPHONE 15 PLUS TWO-WAY CO-CAPTAIN DELTA SYNC
//    Privacy-locked: NEVER includes Anchor Journal, DreamBeans, or Vault PIN.
// ============================================================================

data class CoCaptainSharedShiftSummary(
    val id: String,
    val dateIso: String,
    val clinicId: String,
    val startTime: String,
    val endTime: String,
    val bufferMinutes: Int,
    val vehicleId: String,
    val roundTripMiles: Double,
    val leaveBy: String,
)

data class CoCaptainDeltaPacket(
    val schemaVersion: Int = 42,
    val senderDevice: String, // "chad-pixel" | "alyssa-iphone15plus"
    val exportedAtIso: String,
    val kia2023Odometer: Int,
    val kia2016Odometer: Int,
    val familyItems: List<FamilyItemEntity>,
    val corridorErrands: List<CorridorErrandItem>,
    val gpsTrips: List<GpsDriveTripRecord>,
    val sharedShifts: List<CoCaptainSharedShiftSummary>,
    val sharedSafeSettings: Map<String, String>,
)

data class CoCaptainMergeReport(
    val mergedFamilyItems: List<FamilyItemEntity>,
    val newOrUpdatedFamilyCount: Int,
    val mergedCorridorErrands: List<CorridorErrandItem>,
    val newOrUpdatedErrandCount: Int,
    val mergedGpsTrips: List<GpsDriveTripRecord>,
    val addedGpsTripsCount: Int,
    val updatedKia2023Odometer: Int,
    val updatedKia2016Odometer: Int,
    val mergedShiftsToUpsert: List<ShiftEntity>,
    val mergedSafeSettings: Map<String, String>,
    val summaryLine: String,
)

object CoCaptainTwoWaySyncEngine {

    const val SETTINGS_KEY_LAST_SYNC_STAMP = "v42LastCoCaptainSyncStamp"

    val SAFE_SHARED_SETTING_KEYS: Set<String> = setOf(
        "aubreeAdvancementDonePipe",
        "chaseAdvancementDonePipe",
        "scoutbookPlus_aubree_json",
        "scoutbookPlus_chase_json",
        "aubreeEagleBinderJson",
        "chaseEagleBinderJson",
        "householdBinderJson",
        "dannyLastContact",
        "dannyCadenceDays",
        "dannyNotes",
        "v50CarpoolAssignmentsJson",
        "v50EagleWorkbook_aubree_json",
        "v50EagleWorkbook_chase_json",
        "v50LastParkedKiaJson",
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
    )

    // Strictly blocked private keys — enforced even if a malformed payload arrives
    private val PRIVATE_BLOCKED_KEYS: Set<String> = setOf(
        "vaultPin",
        "dreambeansShelfJson",
        "googleOAuthClientId",
        "persistedDriveUri",
    )

    fun buildPacket(
        senderDevice: String,
        exportedAtIso: String,
        vehicles: List<VehicleEntity>,
        familyItems: List<FamilyItemEntity>,
        shifts: List<ShiftEntity>,
        settings: Map<String, String>,
        compactForUrlLink: Boolean = false,
    ): CoCaptainDeltaPacket {
        val kia2023Odo = vehicles.firstOrNull { it.id == "kia-2023" }?.odometer ?: 0
        val kia2016Odo = vehicles.firstOrNull { it.id == "kia-2016" }?.odometer ?: 0
        val corridorErrands = CorridorErrandRadarEngine.parseErrandsJson(
            settings[CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON]
        )
        val allTrips = BluetoothGpsTripEngine.parseTripsJson(
            settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON]
        )
        val tripsSlice = if (compactForUrlLink) {
            allTrips.take(12).map { it.copy(encodedPolyline = "") }
        } else {
            allTrips.take(120)
        }
        val itemsSlice = if (compactForUrlLink) {
            familyItems.filter { !it.completed }.take(25) + familyItems.filter { it.completed }.take(10)
        } else {
            familyItems
        }
        val today = runCatching { LocalDate.now().minusDays(3).toString() }.getOrDefault("2026-01-01")
        val shiftSummaries = shifts
            .filter { !compactForUrlLink || it.dateIso >= today }
            .take(if (compactForUrlLink) 14 else 90)
            .map { s ->
                CoCaptainSharedShiftSummary(
                    id = s.id,
                    dateIso = s.dateIso,
                    clinicId = s.clinicId,
                    startTime = s.startTime,
                    endTime = s.endTime,
                    bufferMinutes = s.bufferMinutes,
                    vehicleId = s.vehicleId,
                    roundTripMiles = s.roundTripMiles,
                    leaveBy = s.leaveBy,
                )
            }

        val safeSettings = LinkedHashMap<String, String>()
        for (k in SAFE_SHARED_SETTING_KEYS) {
            if (compactForUrlLink && k.startsWith("scoutbookPlus_")) continue
            val v = settings[k]
            if (!v.isNullOrBlank() && k !in PRIVATE_BLOCKED_KEYS) {
                safeSettings[k] = v
            }
        }

        return CoCaptainDeltaPacket(
            schemaVersion = 42,
            senderDevice = senderDevice,
            exportedAtIso = exportedAtIso,
            kia2023Odometer = kia2023Odo,
            kia2016Odometer = kia2016Odo,
            familyItems = itemsSlice,
            corridorErrands = corridorErrands,
            gpsTrips = tripsSlice,
            sharedShifts = shiftSummaries,
            sharedSafeSettings = safeSettings,
        )
    }

    fun encodePacketJson(packet: CoCaptainDeltaPacket): String {
        val famJson = packet.familyItems.joinToString(",", "[", "]") { f ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(f.id)}\"," +
                "\"lane\":\"${Wave10JsonCodec.esc(f.lane)}\"," +
                "\"title\":\"${Wave10JsonCodec.esc(f.title)}\"," +
                "\"subtag\":\"${Wave10JsonCodec.esc(f.subtag)}\"," +
                "\"dueDateIso\":\"${Wave10JsonCodec.esc(f.dueDateIso)}\"," +
                "\"completed\":${f.completed}," +
                "\"notes\":\"${Wave10JsonCodec.esc(f.notes)}\"," +
                "\"createdAt\":${f.createdAt}" +
                "}"
        }
        val errandsJson = CorridorErrandRadarEngine.encodeErrandsJson(packet.corridorErrands)
        val tripsJson = BluetoothGpsTripEngine.encodeTripsJson(packet.gpsTrips)
        val shiftsJson = packet.sharedShifts.joinToString(",", "[", "]") { s ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(s.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(s.dateIso)}\"," +
                "\"clinicId\":\"${Wave10JsonCodec.esc(s.clinicId)}\"," +
                "\"startTime\":\"${Wave10JsonCodec.esc(s.startTime)}\"," +
                "\"endTime\":\"${Wave10JsonCodec.esc(s.endTime)}\"," +
                "\"bufferMinutes\":${s.bufferMinutes}," +
                "\"vehicleId\":\"${Wave10JsonCodec.esc(s.vehicleId)}\"," +
                "\"roundTripMiles\":${String.format(Locale.US, "%.1f", s.roundTripMiles)}," +
                "\"leaveBy\":\"${Wave10JsonCodec.esc(s.leaveBy)}\"" +
                "}"
        }
        val settingsArrJson = packet.sharedSafeSettings.entries
            .filter { it.key in SAFE_SHARED_SETTING_KEYS && it.key !in PRIVATE_BLOCKED_KEYS }
            .joinToString(",", "[", "]") { (k, v) ->
                "{\"k\":\"${Wave10JsonCodec.esc(k)}\",\"v\":\"${Wave10JsonCodec.esc(v)}\"}"
            }

        return "{" +
            "\"syncType\":\"geist_cocaptain_v42\"," +
            "\"schemaVersion\":${packet.schemaVersion}," +
            "\"senderDevice\":\"${Wave10JsonCodec.esc(packet.senderDevice)}\"," +
            "\"exportedAtIso\":\"${Wave10JsonCodec.esc(packet.exportedAtIso)}\"," +
            "\"kia2023Odometer\":${packet.kia2023Odometer}," +
            "\"kia2016Odometer\":${packet.kia2016Odometer}," +
            "\"familyItems\":$famJson," +
            "\"corridorErrands\":$errandsJson," +
            "\"gpsTrips\":$tripsJson," +
            "\"sharedShifts\":$shiftsJson," +
            "\"safeSettingsArr\":$settingsArrJson" +
            "}"
    }

    private fun extractArrayField(rawJson: String, fieldName: String): String {
        val needle = "\"$fieldName\""
        val startKey = rawJson.indexOf(needle)
        if (startKey < 0) return "[]"
        var i = startKey + needle.length
        while (i < rawJson.length && rawJson[i] != '[') {
            if (rawJson[i] == '}' && i > startKey + needle.length + 3) return "[]"
            i++
        }
        if (i >= rawJson.length || rawJson[i] != '[') return "[]"
        val openIdx = i
        var depth = 0
        var inStr = false
        var esc = false
        while (i < rawJson.length) {
            val c = rawJson[i]
            if (inStr) {
                if (esc) esc = false
                else if (c == '\\') esc = true
                else if (c == '"') inStr = false
            } else {
                when (c) {
                    '"' -> inStr = true
                    '[' -> depth++
                    ']' -> {
                        depth--
                        if (depth == 0) return rawJson.substring(openIdx, i + 1)
                    }
                }
            }
            i++
        }
        return "[]"
    }

    fun decodeFromShareInput(rawInput: String): CoCaptainDeltaPacket? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null

        val jsonCandidate = when {
            trimmed.startsWith("{") -> trimmed
            trimmed.contains("cocaptain_sync=") -> {
                val token = trimmed.substringAfter("cocaptain_sync=").substringBefore("&").trim()
                runCatching {
                    String(Base64.getUrlDecoder().decode(token), Charsets.UTF_8)
                }.getOrNull() ?: return null
            }
            else -> {
                runCatching {
                    String(Base64.getUrlDecoder().decode(trimmed), Charsets.UTF_8)
                }.getOrNull() ?: return null
            }
        }

        if (!jsonCandidate.contains("\"geist_cocaptain_v42\"") && !jsonCandidate.contains("\"familyItems\"")) {
            return null
        }

        val famArr = extractArrayField(jsonCandidate, "familyItems")
        val familyItems = Wave10JsonCodec.splitTopLevelObjects(famArr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val title = Wave10JsonCodec.getString(obj, "title")
            if (id.isBlank() || title.isBlank()) null
            else FamilyItemEntity(
                id = id,
                lane = Wave10JsonCodec.getString(obj, "lane", "alyssa"),
                title = title,
                subtag = Wave10JsonCodec.getString(obj, "subtag", "Shared Plan"),
                dueDateIso = Wave10JsonCodec.getString(obj, "dueDateIso", Wave10JsonCodec.getString(obj, "due_date", "")),
                completed = Wave10JsonCodec.getBool(obj, "completed", false),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
                createdAt = Wave10JsonCodec.getDouble(obj, "createdAt", System.currentTimeMillis().toDouble()).toLong(),
            )
        }

        val errandsArr = extractArrayField(jsonCandidate, "corridorErrands")
        val errands = CorridorErrandRadarEngine.parseErrandsJson(errandsArr)

        val tripsArr = extractArrayField(jsonCandidate, "gpsTrips")
        val trips = BluetoothGpsTripEngine.parseTripsJson(tripsArr)

        val shiftsArr = extractArrayField(jsonCandidate, "sharedShifts")
        val sharedShifts = Wave10JsonCodec.splitTopLevelObjects(shiftsArr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val dateIso = Wave10JsonCodec.getString(obj, "dateIso", Wave10JsonCodec.getString(obj, "date", ""))
            val clinicId = Wave10JsonCodec.getString(obj, "clinicId", Wave10JsonCodec.getString(obj, "clinic_id", ""))
            if (id.isBlank() || dateIso.isBlank() || clinicId.isBlank()) null
            else CoCaptainSharedShiftSummary(
                id = id,
                dateIso = dateIso,
                clinicId = clinicId,
                startTime = Wave10JsonCodec.getString(obj, "startTime", "08:00"),
                endTime = Wave10JsonCodec.getString(obj, "endTime", "16:30"),
                bufferMinutes = Wave10JsonCodec.getInt(obj, "bufferMinutes", 15),
                vehicleId = Wave10JsonCodec.getString(obj, "vehicleId", "kia-2023"),
                roundTripMiles = Wave10JsonCodec.getDouble(obj, "roundTripMiles", 0.0),
                leaveBy = Wave10JsonCodec.getString(obj, "leaveBy", "07:15"),
            )
        }

        val safeSettings = LinkedHashMap<String, String>()
        val settingsArr = extractArrayField(jsonCandidate, "safeSettingsArr")
        for (obj in Wave10JsonCodec.splitTopLevelObjects(settingsArr)) {
            val k = Wave10JsonCodec.getString(obj, "k")
            val v = Wave10JsonCodec.getString(obj, "v")
            if (k in SAFE_SHARED_SETTING_KEYS && k !in PRIVATE_BLOCKED_KEYS && v.isNotBlank()) {
                safeSettings[k] = v
            }
        }

        return CoCaptainDeltaPacket(
            schemaVersion = Wave10JsonCodec.getInt(jsonCandidate, "schemaVersion", 42),
            senderDevice = Wave10JsonCodec.getString(jsonCandidate, "senderDevice", "alyssa-iphone15plus"),
            exportedAtIso = Wave10JsonCodec.getString(jsonCandidate, "exportedAtIso", ""),
            kia2023Odometer = Wave10JsonCodec.getInt(jsonCandidate, "kia2023Odometer", 0),
            kia2016Odometer = Wave10JsonCodec.getInt(jsonCandidate, "kia2016Odometer", 0),
            familyItems = familyItems,
            corridorErrands = errands,
            gpsTrips = trips,
            sharedShifts = sharedShifts,
            sharedSafeSettings = safeSettings,
        )
    }

    fun buildAlyssaSyncDeepLinkUrl(packet: CoCaptainDeltaPacket): String {
        val json = encodePacketJson(packet)
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray(Charsets.UTF_8))
        return "https://geisty3-design.github.io/geist-command-center/?profile=alyssa&cocaptain_sync=$b64"
    }

    fun mergePacket(
        incoming: CoCaptainDeltaPacket,
        localVehicles: List<VehicleEntity>,
        localFamilyItems: List<FamilyItemEntity>,
        localShifts: List<ShiftEntity>,
        localSettings: Map<String, String>,
    ): CoCaptainMergeReport {
        // 1. Family Items merge by ID (completed wins so checkoffs from either phone stick!)
        val famMap = LinkedHashMap<String, FamilyItemEntity>()
        localFamilyItems.forEach { famMap[it.id] = it }
        var changedFamily = 0
        for (inc in incoming.familyItems) {
            val existing = famMap[inc.id]
            if (existing == null) {
                famMap[inc.id] = inc
                changedFamily++
            } else {
                val mergedDone = existing.completed || inc.completed
                val mergedNotes = if (inc.notes.length > existing.notes.length) inc.notes else existing.notes
                if (mergedDone != existing.completed || mergedNotes != existing.notes) {
                    famMap[inc.id] = existing.copy(completed = mergedDone, notes = mergedNotes)
                    changedFamily++
                }
            }
        }

        // 2. Corridor Errands merge by ID
        val localErrands = CorridorErrandRadarEngine.parseErrandsJson(
            localSettings[CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON]
        )
        val errMap = LinkedHashMap<String, CorridorErrandItem>()
        localErrands.forEach { errMap[it.id] = it }
        var changedErrands = 0
        for (inc in incoming.corridorErrands) {
            val existing = errMap[inc.id]
            if (existing == null) {
                errMap[inc.id] = inc
                changedErrands++
            } else if ((existing.completed || inc.completed) != existing.completed) {
                errMap[inc.id] = existing.copy(completed = true)
                changedErrands++
            }
        }

        // 3. GPS Trips union by ID (preserve local encodedPolyline if incoming was URL-compact)
        val localTrips = BluetoothGpsTripEngine.parseTripsJson(
            localSettings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON]
        )
        val tripMap = LinkedHashMap<String, GpsDriveTripRecord>()
        localTrips.forEach { tripMap[it.id] = it }
        var addedTrips = 0
        for (inc in incoming.gpsTrips) {
            val existing = tripMap[inc.id]
            if (existing == null) {
                tripMap[inc.id] = inc
                addedTrips++
            } else if (existing.encodedPolyline.isBlank() && inc.encodedPolyline.isNotBlank()) {
                tripMap[inc.id] = existing.copy(encodedPolyline = inc.encodedPolyline)
            }
        }
        val sortedTrips = tripMap.values.sortedByDescending { it.endEpochMs }

        // 4. Dual-Kia Odometers (always take higher reading — odometers never roll backward)
        val cur2023 = localVehicles.firstOrNull { it.id == "kia-2023" }?.odometer ?: 0
        val cur2016 = localVehicles.firstOrNull { it.id == "kia-2016" }?.odometer ?: 0
        val merged2023 = maxOf(cur2023, incoming.kia2023Odometer)
        val merged2016 = maxOf(cur2016, incoming.kia2016Odometer)

        // 5. Shifts (only add shifts not yet present locally so private local shift notes are never wiped)
        val localShiftIds = localShifts.map { it.id }.toSet()
        val shiftsToInsert = incoming.sharedShifts
            .filter { it.id !in localShiftIds }
            .map { s ->
                ShiftEntity(
                    id = s.id,
                    dateIso = s.dateIso,
                    clinicId = s.clinicId,
                    startTime = s.startTime,
                    endTime = s.endTime,
                    bufferMinutes = s.bufferMinutes,
                    vehicleId = s.vehicleId,
                    roundTripMiles = s.roundTripMiles,
                    leaveBy = s.leaveBy,
                    mileageApplied = false,
                    notes = "",
                )
            }

        // 6. Safe settings union (pipe-delimited advancement IDs unioned; others filled/updated safely)
        val outSettings = LinkedHashMap<String, String>()
        for ((k, incVal) in incoming.sharedSafeSettings) {
            if (k !in SAFE_SHARED_SETTING_KEYS || k in PRIVATE_BLOCKED_KEYS || incVal.isBlank()) continue
            val locVal = localSettings[k].orEmpty()
            if (k.endsWith("DonePipe")) {
                val unionPipe = (locVal.split("||") + incVal.split("||"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString("||")
                outSettings[k] = unionPipe
            } else if (locVal.isBlank() || incVal.length >= locVal.length) {
                outSettings[k] = incVal
            }
        }

        val senderLabel = if (incoming.senderDevice.contains("alyssa", ignoreCase = true) ||
            incoming.senderDevice.contains("iphone", ignoreCase = true)
        ) {
            "Alyssa's iPhone 15 Plus"
        } else {
            "Chad's Pixel"
        }

        val summary = "Synced with $senderLabel · $changedFamily family update(s), " +
            "$changedErrands errand(s), $addedTrips GPS trip(s), 2016 Soul ${merged2016} mi"

        return CoCaptainMergeReport(
            mergedFamilyItems = famMap.values.toList(),
            newOrUpdatedFamilyCount = changedFamily,
            mergedCorridorErrands = errMap.values.toList(),
            newOrUpdatedErrandCount = changedErrands,
            mergedGpsTrips = sortedTrips,
            addedGpsTripsCount = addedTrips,
            updatedKia2023Odometer = merged2023,
            updatedKia2016Odometer = merged2016,
            mergedShiftsToUpsert = shiftsToInsert,
            mergedSafeSettings = outSettings,
            summaryLine = summary,
        )
    }
}

// ============================================================================
// 2. APPLE SHORTCUTS KIA BLUETOOTH DEEP-LINK BUILDER FOR ALYSSA'S iPHONE 15 PLUS
// ============================================================================

object AlyssaIphoneShortcutsBridge {
    const val BASE_PWA_URL = "https://geisty3-design.github.io/geist-command-center/"
    const val AUTO_START_KIA_2016_URL =
        "https://geisty3-design.github.io/geist-command-center/?profile=alyssa&vehicle=kia-2016&autogps=start"
    const val AUTO_STOP_KIA_2016_URL =
        "https://geisty3-design.github.io/geist-command-center/?profile=alyssa&vehicle=kia-2016&autogps=stop"

    fun buildSetupGuideText(): String = buildString {
        appendLine("Alyssa's iPhone 15 Plus — 2016 Kia Soul Auto-GPS Shortcut Setup (2 Mins):")
        appendLine("1. Open the Apple 'Shortcuts' app -> tap 'Automation' at the bottom -> tap '+'.")
        appendLine("2. Choose 'Bluetooth' -> select '2016 Kia Soul' -> 'Is Connected' -> 'Run Immediately'.")
        appendLine("3. Add Action 'Open URLs' and paste:")
        appendLine("   $AUTO_START_KIA_2016_URL")
        appendLine("4. Repeat once for 'Is Disconnected' -> 'Run Immediately' -> 'Open URLs':")
        appendLine("   $AUTO_STOP_KIA_2016_URL")
    }
}

// ============================================================================
// 3. GPS CLINIC ARRIVAL "AUTO-CLOCK-IN / CLOCK-OUT" + SHIFT-MILEAGE LINKER
// ============================================================================

data class ClinicParkClockPrompt(
    val clinicId: String,
    val clinicName: String,
    val distanceMiles: Double,
    val tripId: String,
    val gpsMiles: Double,
    val hourlyRateUsd: Double,
    val promptType: String, // "CLOCK_IN_ON_ARRIVAL" | "CLOCK_OUT_ON_DEPARTURE"
    val headline: String,
    val detail: String,
)

data class UnifiedShiftAndGpsSummary(
    val dateIso: String,
    val clinicId: String,
    val clinicName: String,
    val workedHours: Double,
    val straightAndOtPayUsd: Double,
    val linkedGpsTripsCount: Int,
    val totalGpsMiles: Double,
    val reimbursableMiles: Double,
    val mileageReimbursementUsd: Double,
    val combinedDayValueUsd: Double,
)

object ClinicArrivalClockLinkerEngine {

    const val CLINIC_PARK_CLOCK_RADIUS_MILES = 0.45

    /**
     * When Kia Bluetooth disconnects (car turned off), checks if the parked GPS coordinate
     * is within 0.45 mi of any of the 51 Dermatology Partners offices while not yet clocked in.
     */
    fun evaluateParkArrivalPrompt(
        endLat: Double,
        endLon: Double,
        trip: GpsDriveTripRecord,
        clinics: List<ClinicEntity>,
        hasActiveTimeEntry: Boolean,
        hourlyRateUsd: Double = CommuteMath.DEFAULT_HOURLY_RATE_USD,
    ): ClinicParkClockPrompt? {
        if (hasActiveTimeEntry) return null
        if (endLat == 0.0 && endLon == 0.0) return null

        val nearest = ClinicGeoRadar.findNearestClinic(endLat, endLon, clinics) ?: return null
        if (nearest.distanceMiles > CLINIC_PARK_CLOCK_RADIUS_MILES) return null

        val distFmt = String.format(Locale.US, "%.2f", nearest.distanceMiles)
        val rateFmt = CommuteMath.formatUsd(hourlyRateUsd)
        return ClinicParkClockPrompt(
            clinicId = nearest.clinicId,
            clinicName = nearest.clinicName,
            distanceMiles = nearest.distanceMiles,
            tripId = trip.id,
            gpsMiles = trip.gpsMiles,
            hourlyRateUsd = hourlyRateUsd,
            promptType = "CLOCK_IN_ON_ARRIVAL",
            headline = "Arrived at Derm Partners ${nearest.clinicName} · Clock In ($rateFmt/hr)?",
            detail = "Kia parked $distFmt mi away · ${trip.gpsMiles} mi GPS route saved & ready to link to today's shift.",
        )
    }

    /**
     * When Kia Bluetooth reconnects while an active TimeEntry is still open,
     * prompts 1-tap Clock Out & links today's GPS trips!
     */
    fun evaluateDepartureClockOutPrompt(
        activeEntry: TimeEntryEntity?,
        clinics: List<ClinicEntity>,
    ): ClinicParkClockPrompt? {
        if (activeEntry == null || !activeEntry.isActive) return null
        val clinicName = clinics.firstOrNull { it.id == activeEntry.clinicId }?.name ?: activeEntry.clinicId
        return ClinicParkClockPrompt(
            clinicId = activeEntry.clinicId,
            clinicName = clinicName,
            distanceMiles = 0.0,
            tripId = "",
            gpsMiles = 0.0,
            hourlyRateUsd = CommuteMath.DEFAULT_HOURLY_RATE_USD,
            promptType = "CLOCK_OUT_ON_DEPARTURE",
            headline = "Kia Connected · Clock Out of $clinicName?",
            detail = "Shift active since ${CommuteMath.formatTime12h(activeEntry.clockInTime)}. Tap Clock Out to finalize hours & link today's GPS return drive.",
        )
    }

    /**
     * Builds unified Shift Hours ($21.96/hr) + Bluetooth/GPS Route Mileage ($0.76/mi after -6.9 mi/day)
     * records grouped by calendar day so hours and real GPS miles live in one verified ledger.
     */
    fun buildUnifiedShiftMileageSummaries(
        timeEntries: List<TimeEntryEntity>,
        gpsTrips: List<GpsDriveTripRecord>,
        clinics: List<ClinicEntity>,
        hourlyRateUsd: Double = CommuteMath.DEFAULT_HOURLY_RATE_USD,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<UnifiedShiftAndGpsSummary> {
        val clinicMap = clinics.associateBy { it.id }
        val workTripsByDate = gpsTrips
            .filter { it.tripCategory == "WORK_CLINIC" }
            .groupBy { it.dateIso }
        val entriesByDate = timeEntries.groupBy { it.dateIso }
        val allDates = (entriesByDate.keys + workTripsByDate.keys).distinct().sortedDescending()

        return allDates.map { dateIso ->
            val dayEntries = entriesByDate[dateIso].orEmpty()
            val dayTrips = workTripsByDate[dateIso].orEmpty()
            val workedSecs = dayEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
            val workedHours = Math.round((workedSecs / 3600.0) * 100.0) / 100.0
            val grossPay = Math.round(workedHours * hourlyRateUsd * 100.0) / 100.0

            val primaryClinicId = dayEntries.firstOrNull()?.clinicId
                ?: dayTrips.firstOrNull { it.matchedClinicId.isNotBlank() }?.matchedClinicId
                ?: ""
            val clinicName = when {
                primaryClinicId == "admin" -> "Admin / Training"
                primaryClinicId.isNotBlank() -> clinicMap[primaryClinicId]?.name ?: primaryClinicId
                else -> "Travel Clinic Drive"
            }

            val totalGpsMi = Math.round(dayTrips.sumOf { it.gpsMiles } * 10.0) / 10.0
            val reimbMi = Math.round(dayTrips.sumOf { it.reimbursableMiles } * 10.0) / 10.0
            val reimbUsd = Math.round(dayTrips.sumOf { it.reimbursementUsd } * 100.0) / 100.0
            val combined = Math.round((grossPay + reimbUsd) * 100.0) / 100.0

            UnifiedShiftAndGpsSummary(
                dateIso = dateIso,
                clinicId = primaryClinicId,
                clinicName = clinicName,
                workedHours = workedHours,
                straightAndOtPayUsd = grossPay,
                linkedGpsTripsCount = dayTrips.size,
                totalGpsMiles = totalGpsMi,
                reimbursableMiles = reimbMi,
                mileageReimbursementUsd = reimbUsd,
                combinedDayValueUsd = combined,
            )
        }
    }
}

// ============================================================================
// 4. PA ROAD WEATHER BUFFER + LEARNED REAL-WORLD "LEAVE BIRDSBORO BY" ENGINE
// ============================================================================

enum class PaRoadConditionMode(val id: String, val label: String, val extraMinutes: Int) {
    CLEAR("CLEAR", "Clear PA Roads (+0m)", 0),
    RAIN("RAIN", "Rain / Wet 422 & 222 (+10m)", 10),
    CONSTRUCTION("CONSTRUCTION", "PennDOT Work / Pit-Stop (+12m)", 12),
    SNOW_ICE("SNOW_ICE", "PA Snow & Ice (+20m)", 20);

    companion object {
        fun fromId(raw: String?): PaRoadConditionMode =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: CLEAR
    }
}

data class LearnedClinicCommuteProfile(
    val clinicId: String,
    val clinicName: String,
    val baselineMinutes: Int,
    val learnedAvgMinutes: Int?,
    val sampleTripCount: Int,
    val weatherMode: PaRoadConditionMode,
    val shiftPrepBufferMinutes: Int,
    val totalEffectiveLeadMinutes: Int,
    val recommendedLeaveByHhMm: String,
    val deltaVsBaselineMinutes: Int,
)

object LearnedCommuteAndWeatherEngine {

    const val SETTINGS_KEY_ROAD_WEATHER_MODE = "v42RoadWeatherMode"

    fun computeSmartCommute(
        clinic: ClinicEntity,
        shiftStartHhMm: String,
        shiftPrepBufferMinutes: Int,
        weatherMode: PaRoadConditionMode,
        gpsTrips: List<GpsDriveTripRecord>,
    ): LearnedClinicCommuteProfile {
        val matchingDurations = gpsTrips
            .filter {
                it.matchedClinicId == clinic.id &&
                    it.durationMinutes in 5..240 &&
                    it.gpsMiles >= (clinic.oneWayMiles * 0.55)
            }
            .map { it.durationMinutes }

        val learnedAvg = if (matchingDurations.isNotEmpty()) {
            matchingDurations.average().roundToInt().coerceAtLeast(5)
        } else {
            null
        }

        val coreDrive = learnedAvg ?: clinic.estDriveMinutes
        val effectiveDriveWithWeather = coreDrive + weatherMode.extraMinutes
        val totalLead = effectiveDriveWithWeather + shiftPrepBufferMinutes.coerceAtLeast(0)
        val leaveBy = CommuteMath.computeLeaveBy24(
            startTime24 = shiftStartHhMm,
            driveMinutes = effectiveDriveWithWeather,
            bufferMinutes = shiftPrepBufferMinutes.coerceAtLeast(0),
        )

        return LearnedClinicCommuteProfile(
            clinicId = clinic.id,
            clinicName = clinic.name,
            baselineMinutes = clinic.estDriveMinutes,
            learnedAvgMinutes = learnedAvg,
            sampleTripCount = matchingDurations.size,
            weatherMode = weatherMode,
            shiftPrepBufferMinutes = shiftPrepBufferMinutes,
            totalEffectiveLeadMinutes = totalLead,
            recommendedLeaveByHhMm = leaveBy,
            deltaVsBaselineMinutes = (learnedAvg ?: clinic.estDriveMinutes) - clinic.estDriveMinutes,
        )
    }

    fun buildWazeNavigationUrl(clinic: ClinicEntity): String {
        val coord = ClinicGeoRadar.coordForClinic(clinic.id)
        return if (clinic.id.isNotBlank() && (clinic.id == "douglassville" || coord != ClinicGeoRadar.BIRDSBORO_HOME)) {
            "https://waze.com/ul?ll=${coord.lat},${coord.lon}&navigate=yes"
        } else {
            val q = clinic.address.ifBlank { "Dermatology Partners ${clinic.name}" }
            "https://waze.com/ul?q=${java.net.URLEncoder.encode(q, "UTF-8")}&navigate=yes"
        }
    }

    fun buildGoogleMapsTurnByTurnUri(clinic: ClinicEntity): String {
        val dest = clinic.address.ifBlank { "Dermatology Partners ${clinic.name}" }
        return "google.navigation:q=${java.net.URLEncoder.encode(dest, "UTF-8")}"
    }
}

// ============================================================================
// 5. CORRIDOR-SMART "ON THE WAY HOME" ERRAND RADAR (MOM / DONNA & FAMILY)
// ============================================================================

enum class PaHighwayCorridor(val id: String, val shortLabel: String, val routeSummary: String) {
    LOCAL_BIRDSBORO("LOCAL_BIRDSBORO", "Local Birdsboro (19508)", "PA-724 / PA-82 / Birdsboro town stops"),
    US422_WEST("US422_WEST", "US-422 West / Reading", "Exeter · Wyomissing · West Lawn · Annville"),
    US422_EAST("US422_EAST", "US-422 East / Pottstown", "Douglassville · Pottstown · Oaks · KOP · Exton"),
    US222_NORTH_PA100("US222_NORTH_PA100", "US-222 North / Lehigh", "Kutztown · Macungie · Whitehall · Schnecksville"),
    US222_SOUTH_TURNPIKE("US222_SOUTH_TURNPIKE", "US-222 South / Turnpike", "Lancaster · York · Hanover · Chambersburg · MD"),
    PA100_BUCKS_PHILLY("PA100_BUCKS_PHILLY", "PA-100 / Bucks & Philly", "Lansdale · Hatboro · Doylestown · Newtown · Philly"),
    DE_US202_SOUTH("DE_US202_SOUTH", "PA-10 / US-202 / Delaware", "West Chester · Hockessin · Newark · Wilmington · Dover"),
    I180_SUSQUEHANNA("I180_SUSQUEHANNA", "I-80 / US-15 Lewisburg", "Lewisburg / Susquehanna Valley");

    companion object {
        fun fromId(raw: String?): PaHighwayCorridor =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: LOCAL_BIRDSBORO
    }
}

data class CorridorErrandItem(
    val id: String,
    val forWho: String, // "Mom (Donna)" | "Alyssa" | "Kids" | "Home"
    val title: String,
    val storeOrStop: String,
    val corridorId: String,
    val completed: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
)

object CorridorErrandRadarEngine {

    const val SETTINGS_KEY_ERRANDS_JSON = "v42CorridorErrandsJson"

    fun corridorForClinic(clinicId: String?): PaHighwayCorridor {
        return when (clinicId?.lowercase(Locale.US)?.trim()) {
            "exeter", "wyomissing", "west-lawn", "annville" -> PaHighwayCorridor.US422_WEST
            "douglassville", "pottstown", "oaks", "king-of-prussia", "plymouth-meeting", "exton", "bryn-mawr" ->
                PaHighwayCorridor.US422_EAST
            "kutztown", "macungie", "whitehall", "schnecksville", "laurys-station", "east-stroudsburg" ->
                PaHighwayCorridor.US222_NORTH_PA100
            "lancaster", "york-pine-grove", "york-powder-mill", "hanover", "chambersburg",
            "sparks-md", "westminster-md", "owings-mills-md", "catonsville-md" ->
                PaHighwayCorridor.US222_SOUTH_TURNPIKE
            "west-chester", "hockessin-de", "north-wilmington-de", "newark-de",
            "middletown-de", "dover-governors-de", "dover-wolf-creek-de", "lewes-de" ->
                PaHighwayCorridor.DE_US202_SOUTH
            "lewisburg" -> PaHighwayCorridor.I180_SUSQUEHANNA
            "", null -> PaHighwayCorridor.LOCAL_BIRDSBORO
            else -> PaHighwayCorridor.PA100_BUCKS_PHILLY
        }
    }

    fun inferCorridorFromText(text: String): PaHighwayCorridor {
        val lower = text.lowercase(Locale.US)
        return when {
            listOf("wyomissing", "exeter", "west lawn", "shillington", "reading").any { lower.contains(it) } ->
                PaHighwayCorridor.US422_WEST
            listOf("pottstown", "douglassville", "oaks", "kop", "king of prussia", "exton", "422 east").any { lower.contains(it) } ->
                PaHighwayCorridor.US422_EAST
            listOf("kutztown", "macungie", "allentown", "whitehall", "schnecksville", "trexlertown").any { lower.contains(it) } ->
                PaHighwayCorridor.US222_NORTH_PA100
            listOf("lancaster", "ephrata", "york", "hanover", "222 south").any { lower.contains(it) } ->
                PaHighwayCorridor.US222_SOUTH_TURNPIKE
            listOf("west chester", "delaware", "wilmington", "newark").any { lower.contains(it) } ->
                PaHighwayCorridor.DE_US202_SOUTH
            listOf("lewisburg", "selinsgrove").any { lower.contains(it) } ->
                PaHighwayCorridor.I180_SUSQUEHANNA
            else -> PaHighwayCorridor.LOCAL_BIRDSBORO
        }
    }

    fun matchOnRouteErrandsForClinic(
        activeClinicId: String?,
        corridorErrands: List<CorridorErrandItem>,
        familyItems: List<FamilyItemEntity> = emptyList(),
    ): List<CorridorErrandItem> {
        val activeCorridor = corridorForClinic(activeClinicId)
        val directMatches = corridorErrands.filter { !it.completed }.filter { err ->
            val c = PaHighwayCorridor.fromId(err.corridorId)
            c == activeCorridor || c == PaHighwayCorridor.LOCAL_BIRDSBORO
        }

        // Also surface open Mom (Donna) / Alyssa errand tasks from Family Hub whose text matches today's corridor!
        val existingTitles = corridorErrands.map { it.title.lowercase(Locale.US).trim() }.toSet()
        val inferredFromFamily = familyItems
            .filter { !it.completed && (it.lane == "donna" || it.lane == "alyssa") }
            .filter { it.title.lowercase(Locale.US).trim() !in existingTitles }
            .mapNotNull { fam ->
                val inferred = inferCorridorFromText("${fam.title} ${fam.notes} ${fam.subtag}")
                val isErrandLike = fam.lane == "donna" ||
                    listOf("pickup", "pick up", "pharmacy", "grocery", "errand", "store", "drop off", "rx")
                        .any { "${fam.title} ${fam.subtag}".lowercase(Locale.US).contains(it) }
                if (isErrandLike && (inferred == activeCorridor || inferred == PaHighwayCorridor.LOCAL_BIRDSBORO)) {
                    CorridorErrandItem(
                        id = "fam-${fam.id}",
                        forWho = if (fam.lane == "donna") "Mom (Donna)" else "Alyssa",
                        title = fam.title,
                        storeOrStop = fam.subtag.ifBlank { inferred.shortLabel },
                        corridorId = inferred.id,
                        completed = false,
                        createdAtMs = fam.createdAt,
                    )
                } else null
            }

        return directMatches + inferredFromFamily
    }

    fun parseErrandsJson(rawJson: String?): List<CorridorErrandItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val title = Wave10JsonCodec.getString(obj, "title")
            if (id.isBlank() || title.isBlank()) null
            else CorridorErrandItem(
                id = id,
                forWho = Wave10JsonCodec.getString(obj, "forWho", "Mom (Donna)"),
                title = title,
                storeOrStop = Wave10JsonCodec.getString(obj, "storeOrStop", ""),
                corridorId = Wave10JsonCodec.getString(obj, "corridorId", PaHighwayCorridor.LOCAL_BIRDSBORO.id),
                completed = Wave10JsonCodec.getBool(obj, "completed", false),
                createdAtMs = Wave10JsonCodec.getDouble(obj, "createdAtMs", 0.0).toLong(),
            )
        }
    }

    fun encodeErrandsJson(items: List<CorridorErrandItem>): String =
        items.joinToString(",", "[", "]") { item ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(item.id)}\"," +
                "\"forWho\":\"${Wave10JsonCodec.esc(item.forWho)}\"," +
                "\"title\":\"${Wave10JsonCodec.esc(item.title)}\"," +
                "\"storeOrStop\":\"${Wave10JsonCodec.esc(item.storeOrStop)}\"," +
                "\"corridorId\":\"${Wave10JsonCodec.esc(item.corridorId)}\"," +
                "\"completed\":${item.completed}," +
                "\"createdAtMs\":${item.createdAtMs}" +
                "}"
        }
}

// ============================================================================
// 6. LIVE MERIT BADGE COUNSELING SESSION RUNNER (FOR ALL 18 COUNSELED BADGES)
// ============================================================================

data class MbCounselingSessionRunRecord(
    val id: String,
    val dateIso: String,
    val badgeId: String,
    val badgeName: String,
    val format: String, // "In-Person" | "Virtual"
    val scoutsRosterPipe: String, // "Liam K. (Troop 537)||Noah R. (Troop 537)"
    val checkedCheckpointsPipe: String,
    val outcomeStatus: String, // "PARTIAL" | "BLUE_CARD_COMPLETE"
    val counselorNotes: String,
) {
    fun scoutsList(): List<String> =
        scoutsRosterPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }

    fun checkedList(): Set<String> =
        checkedCheckpointsPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()
}

object MeritBadgeSessionRunnerEngine {

    const val SETTINGS_KEY_RUNNER_SESSIONS_JSON = "v42MbRunnerSessionsJson"

    private val BADGE_CHECKPOINTS: Map<String, List<String>> = mapOf(
        "first-aid" to listOf(
            "Req 1: Verify current First Aid skills through First Class rank",
            "Req 2–5: Triage, Personal First-Aid Kit inspection & AED/CPR demonstration",
            "Req 7–11: Bleeding, shock, fractures, burns & environmental emergencies",
            "Req 14: Transport & emergency action plan review",
        ),
        "emergency-preparedness" to listOf(
            "Req 1: Verify First Aid Merit Badge earned prerequisite",
            "Req 2b–c: Family Emergency Plan & Emergency Kit walkthrough",
            "Req 6–7: Council/District emergency service & mobilization discussion",
            "Req 8–9: Troop emergency service project & personal emergency pack check",
        ),
        "lifesaving" to listOf(
            "Req 1a–b: Safe Swim Defense & BSA Swimmer Test verification",
            "Req 3–6: Reach, Throw, Row, Go rescues & line/buoyant aid drills",
            "Req 9–13: Swimming approaches, escapes & tired/active victim carries",
            "Req 15–16: Submerged victim recovery, spinal management & CPR review",
        ),
        "personal-fitness" to listOf(
            "Req 1a–b: Annual BSA physical & dental care discussion",
            "Req 2–5: Components of fitness, nutrition & wellness habits",
            "Req 6–7: Baseline fitness tests & 12-week written exercise plan",
            "Req 8: 12-week fitness log audit (2-week benchmarks verified) & career chat",
        ),
        "communication" to listOf(
            "Req 1–2: One-day communication log & creative self-introduction",
            "Req 3: Five-minute speech delivery & counselor feedback",
            "Req 4–5: Interview a community leader & attend a public municipal/school meeting",
            "Req 6–8: Teaching EDGE lesson plan, publication/web edit & Campfire/Court of Honor MC",
        ),
        "family-life" to listOf(
            "Req 1–2: Why families are important to society & family duties",
            "Req 3: 90-day personal home chore chart review",
            "Req 4–5: Solo home project & collaborative family service/home project",
            "Req 6: Family meeting agenda, finances/crisis discussion & parent reflection",
        ),
        "healthcare-professions" to listOf(
            "Req 1–2: Scope of 9+ healthcare roles (MD/DO, PA, NP, RN, CCMA, PT, EMT, Pharm)",
            "Req 3–4: Licensure, certification, HIPAA privacy & medical ethics",
            "Req 5: Facility visit / healthcare professional interview debrief",
            "Req 6: Preventive care, vital signs workflow & medical career pathways",
        ),
        "disabilities-awareness" to listOf(
            "Req 1–2: People-first respectful terminology, visible & invisible disabilities",
            "Req 3: Agency/organization visit or advocacy speaker discussion",
            "Req 4: Accessibility audit of Scout meeting place, school, or public venue",
            "Req 5–7: Disability advocacy service, accommodations & career pathways",
        ),
        "athletics" to listOf(
            "Req 1–2: BSA health check, concussion/heat safety & proper warm-up/cool-down",
            "Req 3: 4-month training program & athletic improvement chart verification",
            "Req 4–5: Rules/etiquette of chosen sport & 4 athletic event group scores",
            "Req 6: Organize or assist with a youth/patrol athletic event",
        ),
        "artificial-intelligence" to listOf(
            "Req 1–2: AI fundamentals, machine learning vs. generative AI & everyday examples",
            "Req 3–4: Responsible AI ethics, hallucination/bias checks & Youth Protection digital safety",
            "Req 5–6: Hands-on prompt engineering / model experiment & workflow evaluation",
            "Req 7: Future careers in AI, automation impact & human judgment guardrails",
        ),
        "astronomy" to listOf(
            "Req 1–3: Safe solar/night observation hazards, light pollution & binoculars/telescopes",
            "Req 4: Identify 10 constellations (4 zodiac) & 8 bright stars + Big Dipper sketch",
            "Req 5–7: Planets, 4-night Moon phase sketches & stellar lifecycle",
            "Req 8–9: Star party / planetarium observation session & astronomy careers",
        ),
        "space-exploration" to listOf(
            "Req 1–2: Purpose of space exploration & collector card of space pioneer",
            "Req 3: Build, launch & recover a model rocket twice (NAR safety code)",
            "Req 4–6: Newton's laws/orbital mechanics, historic missions & crewed spacecraft",
            "Req 7–8: Design an off-Earth base/rover & space industry career paths",
        ),
        "competitive-gaming" to listOf(
            "Req 1–2: Healthy gaming balance, ergonomics, screen limits & online digital safety",
            "Req 3–4: Sportsmanship, game ratings (ESRB), teamwork & shoutcasting/strategy review",
            "Req 5: Plan & compete/officiate in an approved bracketed tournament",
            "Req 6: Esports production, game design, broadcasting & tech career discussion",
        ),
        "geocaching" to listOf(
            "Req 1–3: GPS receiver accuracy, datum/coordinates, Leave No Trace & caching safety",
            "Req 4–6: Cache ratings, Travel Bugs & geocaching terminology",
            "Req 7–8: Find 3+ public geocaches, log online & CITO (Cache In Trash Out) service",
            "Req 9: Plan & run a troop/Pack Geogame or Youth geocaching course",
        ),
        "journalism" to listOf(
            "Req 1–2: First Amendment press freedom, fact vs. opinion, bias & libel/ethics",
            "Req 3: Newsroom visit / journalist interview & cross-media story comparison",
            "Req 4: Cover a live Scout/community event — write hard-news article & feature",
            "Req 5: Editing, layout/broadcast script & journalism career opportunities",
        ),
        "music" to listOf(
            "Req 1–2: Five classification groups of instruments & musical elements",
            "Req 3: Concert attendance OR American music history timeline discussion",
            "Req 4: Live performance / teach a Scout song / compose a piece OR build an instrument",
            "Req 5: Intellectual property, music licensing & lifelong music participation",
        ),
        "american-labor" to listOf(
            "Req 1–2: Child labor laws, workplace safety (OSHA) & key U.S. labor milestones",
            "Req 3–4: Union/business organization visit or labor representative interview",
            "Req 5–6: Collective bargaining, mediation, arbitration & worker rights",
            "Req 7–9: Globalization, Fair Labor Standards Act (overtime/wages) & skilled trades",
        ),
        "truck-transportation" to listOf(
            "Req 1–2: Major truck lines serving PA, freight modes & highway safety rules",
            "Req 3–4: DOT pre-trip truck safety inspection & driver hours-of-service log",
            "Req 5–6: Diesel/clean-powertrain systems & truck terminal/dispatch center visit",
            "Req 7–10: Bill of lading, supply chain logistics, cargo insurance & trucking careers",
        ),
    )

    fun checkpointsForBadge(badge: MeritBadgeEntity): List<String> {
        val curated = BADGE_CHECKPOINTS[badge.id]
        if (!curated.isNullOrEmpty()) return curated
        val prereqs = badge.prerequisitesList()
        return if (prereqs.isNotEmpty()) {
            prereqs + listOf("Final Requirement Review & Counselor Discussion")
        } else {
            listOf(
                "Safety & Core Concepts Discussion",
                "Prerequisite & Log Verification",
                "Practical Demonstration",
                "Career / Application Review & Blue Card Sign-Off",
            )
        }
    }

    fun buildAdvancementChairExportSummary(record: MbCounselingSessionRunRecord): String = buildString {
        val statusLabel = if (record.outcomeStatus == "BLUE_CARD_COMPLETE") {
            "COMPLETED — READY FOR FINAL BLUE CARD / SCOUTBOOK PLUS APPROVAL"
        } else {
            "PARTIAL — REQUIREMENTS SIGNED OFF TO DATE"
        }
        appendLine("SCOUTING AMERICA · MERIT BADGE COUNSELOR REPORT")
        appendLine("Badge: ${record.badgeName} (${record.format})")
        appendLine("Session Date: ${record.dateIso}")
        appendLine("Status: $statusLabel")
        appendLine("Scouts Attended (${record.scoutsList().size}): ${record.scoutsList().joinToString(", ").ifBlank { "1-on-1 Session" }}")
        appendLine("Checkpoints Verified (${record.checkedList().size}):")
        record.checkedList().forEach { cp -> appendLine("  [x] $cp") }
        if (record.counselorNotes.isNotBlank()) {
            appendLine("Counselor Notes: ${record.counselorNotes}")
        }
        append("Counselor: Chad Geist · Hawk Mountain Council / Frontier District")
    }

    fun parseSessionsJson(rawJson: String?): List<MbCounselingSessionRunRecord> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val badgeId = Wave10JsonCodec.getString(obj, "badgeId")
            if (id.isBlank() || badgeId.isBlank()) null
            else MbCounselingSessionRunRecord(
                id = id,
                dateIso = Wave10JsonCodec.getString(obj, "dateIso"),
                badgeId = badgeId,
                badgeName = Wave10JsonCodec.getString(obj, "badgeName", badgeId),
                format = Wave10JsonCodec.getString(obj, "format", "In-Person"),
                scoutsRosterPipe = Wave10JsonCodec.getString(obj, "scoutsRosterPipe", ""),
                checkedCheckpointsPipe = Wave10JsonCodec.getString(obj, "checkedCheckpointsPipe", ""),
                outcomeStatus = Wave10JsonCodec.getString(obj, "outcomeStatus", "PARTIAL"),
                counselorNotes = Wave10JsonCodec.getString(obj, "counselorNotes", ""),
            )
        }
    }

    fun encodeSessionsJson(records: List<MbCounselingSessionRunRecord>): String =
        records.joinToString(",", "[", "]") { r ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(r.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(r.dateIso)}\"," +
                "\"badgeId\":\"${Wave10JsonCodec.esc(r.badgeId)}\"," +
                "\"badgeName\":\"${Wave10JsonCodec.esc(r.badgeName)}\"," +
                "\"format\":\"${Wave10JsonCodec.esc(r.format)}\"," +
                "\"scoutsRosterPipe\":\"${Wave10JsonCodec.esc(r.scoutsRosterPipe)}\"," +
                "\"checkedCheckpointsPipe\":\"${Wave10JsonCodec.esc(r.checkedCheckpointsPipe)}\"," +
                "\"outcomeStatus\":\"${Wave10JsonCodec.esc(r.outcomeStatus)}\"," +
                "\"counselorNotes\":\"${Wave10JsonCodec.esc(r.counselorNotes)}\"" +
                "}"
        }
}

// ============================================================================
// 7. 1-TAP "TEXT TODAY'S GAME PLAN" FORMATTER (ALYSSA / KIDS / MOM / DANNY)
// ============================================================================

enum class GamePlanRecipient(val id: String, val label: String) {
    ALYSSA("ALYSSA", "Alyssa (Co-Captain)"),
    KIDS("KIDS", "Aubree & Chase"),
    DONNA("DONNA", "Mom (Donna)"),
    DANNY("DANNY", "Danny (SC)");
}

object DailyGamePlanSmsEngine {

    fun buildDigestText(
        recipient: GamePlanRecipient,
        dateIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        familyItems: List<FamilyItemEntity>,
        mbSessions: List<MbSessionEntity>,
        phillyTeams: List<PhillyTeamEntity>,
        settings: Map<String, String>,
    ): String {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrElse { LocalDate.now() }
        val dayNice = date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
        val guardrail = WeeklyGuardrails.ruleFor(date.dayOfWeek)
        val clinicMap = clinics.associateBy { it.id }
        val dayShift = shifts.firstOrNull { it.dateIso == dateIso }
        val shiftClinic = dayShift?.let { clinicMap[it.clinicId] }
        val weatherMode = PaRoadConditionMode.fromId(settings[LearnedCommuteAndWeatherEngine.SETTINGS_KEY_ROAD_WEATHER_MODE])
        val gpsTrips = BluetoothGpsTripEngine.parseTripsJson(settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON])
        val corridorErrands = CorridorErrandRadarEngine.parseErrandsJson(settings[CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON])

        return when (recipient) {
            GamePlanRecipient.ALYSSA -> buildString {
                appendLine("Game Plan for $dayNice (${guardrail.shortLabel}):")
                if (dayShift != null && shiftClinic != null) {
                    val smart = LearnedCommuteAndWeatherEngine.computeSmartCommute(
                        clinic = shiftClinic,
                        shiftStartHhMm = dayShift.startTime,
                        shiftPrepBufferMinutes = dayShift.bufferMinutes,
                        weatherMode = weatherMode,
                        gpsTrips = gpsTrips,
                    )
                    val endHomeTime = runCatching {
                        LocalTime.parse(dayShift.endTime)
                            .plusMinutes((smart.learnedAvgMinutes ?: shiftClinic.estDriveMinutes).toLong())
                            .format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
                    }.getOrDefault(CommuteMath.formatTime12h(dayShift.endTime))

                    appendLine(
                        "• Clinic: Derm Partners ${shiftClinic.name} (${CommuteMath.formatTime12h(dayShift.startTime)}–${CommuteMath.formatTime12h(dayShift.endTime)}) · Leaving Birdsboro by ${CommuteMath.formatTime12h(smart.recommendedLeaveByHhMm)}, home ~${endHomeTime}."
                    )
                    val onRoute = CorridorErrandRadarEngine.matchOnRouteErrandsForClinic(
                        activeClinicId = shiftClinic.id,
                        corridorErrands = corridorErrands,
                        familyItems = familyItems,
                    )
                    if (onRoute.isNotEmpty()) {
                        appendLine("• On my route home: ${onRoute.take(3).joinToString(", ") { "${it.title} (${it.forWho})" }}.")
                    }
                } else {
                    appendLine("• Clinic: Off today (home base in Birdsboro).")
                }

                val eveningItems = familyItems.filter {
                    !it.completed && (it.dueDateIso == dateIso || (it.dueDateIso.isBlank() && it.lane in setOf("alyssa", "aubree", "chase", "football")))
                }.take(4)
                if (eveningItems.isNotEmpty()) {
                    appendLine("• Family & Kids: ${eveningItems.joinToString(" | ") { "${it.title} (${it.lane.replaceFirstChar { c -> c.uppercase() }})" }}")
                }
                val sessions = mbSessions.filter { it.dateIso == dateIso }
                if (sessions.isNotEmpty()) {
                    appendLine("• Scouting MB Counseling: ${sessions.joinToString(", ") { "${it.scoutName} @ ${CommuteMath.formatTime12h(it.startTime)}" }}")
                }
            }.trim()

            GamePlanRecipient.KIDS -> buildString {
                appendLine("Hey Aubree & Chase — $dayNice Game Plan:")
                if (dayShift != null && shiftClinic != null) {
                    appendLine("• Dad's Clinic: ${shiftClinic.name} (${CommuteMath.formatTime12h(dayShift.startTime)}–${CommuteMath.formatTime12h(dayShift.endTime)})")
                }
                appendLine("• Evening Rhythm: ${guardrail.label}")
                val kidTasks = familyItems
                    .filter { !it.completed && (it.lane == "aubree" || it.lane == "chase" || it.lane == "football") }
                    .take(5)
                if (kidTasks.isNotEmpty()) {
                    kidTasks.forEach { k ->
                        val who = k.lane.replaceFirstChar { it.uppercase() }
                        appendLine("• $who: ${k.title}${if (k.dueDateIso.isNotBlank()) " (${k.dueDateIso})" else ""}")
                    }
                } else {
                    appendLine("• All checklists clear — great job staying on top of Scouting & sports!")
                }
            }.trim()

            GamePlanRecipient.DONNA -> buildString {
                val donnaOpen = familyItems.filter { !it.completed && it.lane == "donna" }
                val donnaCorridor = corridorErrands.filter { !it.completed && it.forWho.contains("Donna", ignoreCase = true) }
                appendLine("Hi Mom — checking in for $dayNice!")
                if (dayShift != null && shiftClinic != null) {
                    val corr = CorridorErrandRadarEngine.corridorForClinic(shiftClinic.id)
                    appendLine("I'm working at ${shiftClinic.name} (${corr.shortLabel}) today.")
                }
                val combined = (donnaCorridor.map { it.title } + donnaOpen.map { it.title }).distinct()
                if (combined.isNotEmpty()) {
                    appendLine("On my list for you: ${combined.take(4).joinToString(", ")}. Let me know if you need anything else picked up!")
                } else {
                    appendLine("My errand list for you is all caught up — text me if you need anything from the store or pharmacy this week!")
                }
            }.trim()

            GamePlanRecipient.DANNY -> buildString {
                val eaglesOrPhils = phillyTeams.firstOrNull { it.lastScore.isNotBlank() || it.record.isNotBlank() }
                append("Hey Danny! Hope everything's going great down in SC. ")
                if (eaglesOrPhils != null && eaglesOrPhils.record.isNotBlank()) {
                    append("${eaglesOrPhils.name} sitting at ${eaglesOrPhils.record}. ")
                }
                append("Let's catch up soon when you have a few minutes!")
            }.trim()
        }
    }
}
