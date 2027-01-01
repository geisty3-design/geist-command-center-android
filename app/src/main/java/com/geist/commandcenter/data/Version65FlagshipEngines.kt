package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 WAVE 3 (v6.5.0 · Build 60500):
//   1. [Work -> Morning & Clock]  OutTheDoorMorningChecklistEngine
//      (60-second day-aware pre-departure checklist adapting to Berks home-rule
//       clinics vs. 25+ mi PA/DE/MD travel clinics, auto-resetting each morning)
//   2. [Work -> Floor Gear]       ScrubsAndSneakerWearTrackerEngine
//      (Podiatry-grade 450-hour clinical sneaker midsole cushion & scrubs
//       rotation tracker powered by real TimeEntryEntity net floor hours)
//   3. [Scouting -> Outdoor]      WeatherTierCampoutPackingEngine
//      (4-tier Hawk Mountain Council #528 campout & Klondike packing loadout
//       for Chad, Aubree & Chase with 2-way Alyssa Co-Captain sync)
//   4. [Driving -> Kia Garage]    DualKiaPartsAndTorqueGloveboxEngine
//      (2023 Kia Soul & 2016 Kia Soul oil/filter/wiper/bulb/33-PSI/79–94 ft-lbs
//       torque & editable VIN / PA Plate / E-ZPass spec sheet, 2-way synced)
//   5. [Family -> Mom / Donna]    DonnaErrandAndShiftBundlerEngine
//      (Matches Mom/Donna's prescriptions, groceries & drop-offs to Chad's
//       upcoming Dermatology Partners clinic corridors + 1-tap ETA SMS draft)
//   6. [Downtime -> Philly Guard] LatePhillyGameSleepGuardEngine
//      (Cross-references Eagles/Phillies/Flyers/Sixers tip/kickoff times against
//       tomorrow's weekday-tuned clinic Leave-By & 7.5h sleep target)
//   7. [Driving / Android Auto]   AndroidAutoVoiceCaptureAndAudioDeckEngine
//      (Phase 3 2023 Kia Soul 10.25" Hands-Free 4-Channel Audio Briefing Studio
//       + Steering-Wheel Mic onPlayFromSearch Drive-Home Voice Inbox)
// ============================================================================

private fun roundTenthV65(v: Double): Double = (v * 10.0).roundToInt() / 10.0

private fun getBoolV65(raw: String, field: String, default: Boolean): Boolean {
    val m = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(raw) ?: return default
    return m.groupValues[1] == "true"
}

private fun extractArraySliceV65(rawJson: String, field: String): String {
    val keyIdx = rawJson.indexOf("\"$field\"")
    if (keyIdx < 0) return ""
    val bracketStart = rawJson.indexOf('[', keyIdx + field.length + 2)
    if (bracketStart < 0) return ""
    var depth = 0
    var inStr = false
    var escNext = false
    for (i in bracketStart until rawJson.length) {
        val c = rawJson[i]
        if (inStr) {
            if (escNext) escNext = false
            else if (c == '\\') escNext = true
            else if (c == '"') inStr = false
        } else {
            when (c) {
                '"' -> inStr = true
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) return rawJson.substring(bracketStart, i + 1)
                }
            }
        }
    }
    return rawJson.substring(bracketStart)
}

// ============================================================================
// 1. 60-SECOND "OUT-THE-DOOR" CLINIC MORNING CHECKLIST ENGINE
// ============================================================================

data class OutTheDoorChecklistState(
    val lastCheckedDateIso: String = "",
    val checkedIdsPipe: String = "",
    val customItemsPipe: String = "",
) {
    fun checkedSetForDate(todayIso: String): Set<String> {
        if (lastCheckedDateIso != todayIso || checkedIdsPipe.isBlank()) return emptySet()
        return checkedIdsPipe.split("||").filter { it.isNotBlank() }.toSet()
    }

    fun customItemsList(): List<String> =
        if (customItemsPipe.isBlank()) emptyList() else customItemsPipe.split("||").filter { it.isNotBlank() }
}

data class OutTheDoorCheckItem(
    val id: String,
    val label: String,
    val subtitle: String,
    val isTravelExtra: Boolean,
    val isCustom: Boolean,
    val checked: Boolean,
)

data class OutTheDoorChecklistReport(
    val todayIso: String,
    val clinicId: String,
    val clinicName: String,
    val isScheduledWorkDay: Boolean,
    val isTravelFloatDay: Boolean,
    val leaveBy12h: String,
    val items: List<OutTheDoorCheckItem>,
    val readyCount: Int,
    val totalCount: Int,
    val isAllReady: Boolean,
)

object OutTheDoorMorningChecklistEngine {
    const val SETTINGS_KEY = "v65OutTheDoorChecklistJson"

    fun parseState(rawJson: String?): OutTheDoorChecklistState {
        if (rawJson.isNullOrBlank()) return OutTheDoorChecklistState()
        return OutTheDoorChecklistState(
            lastCheckedDateIso = Wave10JsonCodec.getString(rawJson, "lastCheckedDateIso", ""),
            checkedIdsPipe = Wave10JsonCodec.getString(rawJson, "checkedIdsPipe", ""),
            customItemsPipe = Wave10JsonCodec.getString(rawJson, "customItemsPipe", ""),
        )
    }

    fun encodeState(state: OutTheDoorChecklistState): String = buildString {
        append("{")
        append("\"lastCheckedDateIso\":\"${Wave10JsonCodec.esc(state.lastCheckedDateIso)}\",")
        append("\"checkedIdsPipe\":\"${Wave10JsonCodec.esc(state.checkedIdsPipe)}\",")
        append("\"customItemsPipe\":\"${Wave10JsonCodec.esc(state.customItemsPipe)}\"")
        append("}")
    }

    fun evaluateChecklist(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        rawJson: String?,
        bufferProfileJson: String? = null,
    ): OutTheDoorChecklistReport {
        val st = parseState(rawJson)
        val checked = st.checkedSetForDate(todayIso)
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val clinicMap = clinics.associateBy { it.id }
        val clinic = todayShift?.let { clinicMap[it.clinicId] } ?: clinicMap["exeter"]
        val cid = clinic?.id ?: "exeter"
        val cname = clinic?.name ?: "Exeter"
        val isTravel = todayShift != null && (CommuteMath.isClinicReimbursable(cid) || (clinic?.oneWayMiles ?: 0.0) >= 20.0)

        val leaveBy12h = if (todayShift != null) {
            val profile = WeekdayCorridorBufferTunerEngine.parseProfile(bufferProfileJson)
            val tuned = WeekdayCorridorBufferTunerEngine.computeTunedLeaveBy(
                dateIso = todayIso,
                startTime24 = todayShift.startTime,
                estDriveMinutes = clinic?.estDriveMinutes ?: 25,
                baseBufferMinutes = todayShift.bufferMinutes,
                profile = profile,
            )
            CommuteMath.formatTime12h(tuned.tunedLeaveBy24)
        } else {
            "Off-Clinic Flexible"
        }

        val rows = ArrayList<OutTheDoorCheckItem>()
        rows += OutTheDoorCheckItem(
            id = "ccma_badge",
            label = "CCMA Badge, Lanyard & Clinic Key/Fob",
            subtitle = "Clipped & visible before walking out of 19508",
            isTravelExtra = false,
            isCustom = false,
            checked = "ccma_badge" in checked,
        )
        rows += OutTheDoorCheckItem(
            id = "clean_scrubs_sneakers",
            label = "Clean Scrubs + Clinical Floor Sneakers",
            subtitle = "Pens + Sharpie for zero-PHI path jar initials",
            isTravelExtra = false,
            isCustom = false,
            checked = "clean_scrubs_sneakers" in checked,
        )
        rows += OutTheDoorCheckItem(
            id = "lunch_coffee",
            label = "Packed Lunch / Ice Pack + Coffee Thermos",
            subtitle = "30-min break fuel ready for $cname",
            isTravelExtra = false,
            isCustom = false,
            checked = "lunch_coffee" in checked,
        )
        rows += OutTheDoorCheckItem(
            id = "kia_keys_wallet",
            label = "2023 Kia Soul Keys & Wallet",
            subtitle = if (todayShift != null) "Leave 19508 by $leaveBy12h" else "Ready for Birdsboro 19508 run",
            isTravelExtra = false,
            isCustom = false,
            checked = "kia_keys_wallet" in checked,
        )
        rows += OutTheDoorCheckItem(
            id = "pixel_watch_charged",
            label = "Pixel Phone & Pixel Watch 4 Charged",
            subtitle = "Android Auto Kia deck & wrist time-clock synced",
            isTravelExtra = false,
            isCustom = false,
            checked = "pixel_watch_charged" in checked,
        )

        if (isTravel) {
            rows += OutTheDoorCheckItem(
                id = "ezpass_windshield",
                label = "PA Turnpike E-ZPass Mounted & Active",
                subtitle = "Float travel shift ($cname · ${String.format(Locale.US, "%.1f", (clinic?.oneWayMiles ?: 28.0) * 2.0)} mi RT)",
                isTravelExtra = true,
                isCustom = false,
                checked = "ezpass_windshield" in checked,
            )
            rows += OutTheDoorCheckItem(
                id = "float_usb_backup_scrubs",
                label = "Kia USB-C Cable + Backup Scrubs Top in Trunk",
                subtitle = "Long-corridor float insurance for $cname",
                isTravelExtra = true,
                isCustom = false,
                checked = "float_usb_backup_scrubs" in checked,
            )
        }

        st.customItemsList().forEachIndexed { idx, customLabel ->
            val customId = "custom_$idx"
            rows += OutTheDoorCheckItem(
                id = customId,
                label = customLabel,
                subtitle = "Custom morning essential",
                isTravelExtra = false,
                isCustom = true,
                checked = customId in checked,
            )
        }

        val ready = rows.count { it.checked }
        return OutTheDoorChecklistReport(
            todayIso = todayIso,
            clinicId = cid,
            clinicName = cname,
            isScheduledWorkDay = todayShift != null,
            isTravelFloatDay = isTravel,
            leaveBy12h = leaveBy12h,
            items = rows,
            readyCount = ready,
            totalCount = rows.size,
            isAllReady = rows.isNotEmpty() && ready == rows.size,
        )
    }

    fun toggleItem(state: OutTheDoorChecklistState, todayIso: String, itemId: String): OutTheDoorChecklistState {
        val activeSet = state.checkedSetForDate(todayIso).toMutableSet()
        if (!activeSet.add(itemId)) activeSet.remove(itemId)
        return state.copy(
            lastCheckedDateIso = todayIso,
            checkedIdsPipe = activeSet.sorted().joinToString("||"),
        )
    }

    fun addCustomItem(state: OutTheDoorChecklistState, label: String): OutTheDoorChecklistState {
        val clean = label.trim().replace("||", " ")
        if (clean.isBlank()) return state
        val next = (state.customItemsList() + clean).distinct()
        return state.copy(customItemsPipe = next.joinToString("||"))
    }

    fun removeCustomItem(state: OutTheDoorChecklistState, label: String): OutTheDoorChecklistState {
        val next = state.customItemsList().filterNot { it.equals(label.trim(), ignoreCase = true) }
        return state.copy(customItemsPipe = next.joinToString("||"))
    }

    fun resetToday(state: OutTheDoorChecklistState, todayIso: String): OutTheDoorChecklistState =
        state.copy(lastCheckedDateIso = todayIso, checkedIdsPipe = "")
}

// ============================================================================
// 2. SCRUBS & CLINICAL SNEAKER 450-HOUR CUSHION WEAR TRACKER ENGINE
// ============================================================================

data class ClinicalGearWearItem(
    val id: String,
    val label: String,
    val category: String, // "SNEAKERS" | "SCRUBS"
    val brandOrColor: String,
    val inServiceSinceIso: String,
    val baselineHours: Double = 0.0,
    val targetMaxHours: Double = 450.0,
    val isPrimaryActive: Boolean = true,
    val notes: String = "",
)

data class EvaluatedClinicalGearWear(
    val item: ClinicalGearWearItem,
    val loggedPunchHoursSinceStart: Double,
    val totalFloorHours: Double,
    val remainingHours: Double,
    val wearPercent: Int,
    val statusTier: String, // FRESH | PRIME_CUSHION | REPLACE_SOON | CUSHION_SPENT
    val statusBadge: String,
)

object ScrubsAndSneakerWearTrackerEngine {
    const val SETTINGS_KEY = "v65SneakerAndScrubsWearJson"
    const val SNEAKER_MAX_CUSHION_HOURS = 450.0
    const val SCRUBS_REFRESH_HOURS = 600.0

    fun defaultItems(): List<ClinicalGearWearItem> = listOf(
        ClinicalGearWearItem(
            id = "gear-sneaker-primary",
            label = "Primary Clinic Floor Sneakers",
            category = "SNEAKERS",
            brandOrColor = "Hoka Bondi / Brooks Ghost (Clinic Pair #1)",
            inServiceSinceIso = "2026-10-01",
            baselineHours = 120.0,
            targetMaxHours = SNEAKER_MAX_CUSHION_HOURS,
            isPrimaryActive = true,
            notes = "Podiatry 450h midsole shock-absorption limit for 8–10h Derm floor shifts",
        ),
        ClinicalGearWearItem(
            id = "gear-sneaker-float",
            label = "Backup / Travel Float Sneakers",
            category = "SNEAKERS",
            brandOrColor = "On Cloud / New Balance (2023 Kia Trunk Pair)",
            inServiceSinceIso = "2026-11-15",
            baselineHours = 40.0,
            targetMaxHours = SNEAKER_MAX_CUSHION_HOURS,
            isPrimaryActive = false,
            notes = "Alternating pair lets EVA/PEBA foam rebound 24h between shifts",
        ),
        ClinicalGearWearItem(
            id = "gear-scrubs-core",
            label = "Core Navy & Charcoal Derm Scrub Rotation (5 Sets)",
            category = "SCRUBS",
            brandOrColor = "Navy / Charcoal / Forest CCMA Sets",
            inServiceSinceIso = "2026-09-01",
            baselineHours = 160.0,
            targetMaxHours = SCRUBS_REFRESH_HOURS,
            isPrimaryActive = true,
            notes = "Refresh faded/stretched tops & cargo pockets around 600 floor hours",
        ),
    )

    fun parseItems(rawJson: String?): List<ClinicalGearWearItem> {
        if (rawJson.isNullOrBlank()) return defaultItems()
        val arr = extractArraySliceV65(rawJson, "items").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultItems()
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val label = Wave10JsonCodec.getString(o, "label", "").ifBlank { return@mapNotNull null }
            val cat = Wave10JsonCodec.getString(o, "category", "SNEAKERS")
            val defMax = if (cat == "SCRUBS") SCRUBS_REFRESH_HOURS else SNEAKER_MAX_CUSHION_HOURS
            ClinicalGearWearItem(
                id = id,
                label = label,
                category = cat,
                brandOrColor = Wave10JsonCodec.getString(o, "brandOrColor", ""),
                inServiceSinceIso = Wave10JsonCodec.getString(o, "inServiceSinceIso", "2026-10-01"),
                baselineHours = Wave10JsonCodec.getDouble(o, "baselineHours", 0.0).coerceAtLeast(0.0),
                targetMaxHours = Wave10JsonCodec.getDouble(o, "targetMaxHours", defMax).coerceAtLeast(50.0),
                isPrimaryActive = getBoolV65(o, "isPrimaryActive", true),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }.ifEmpty { defaultItems() }
    }

    fun encodeItems(items: List<ClinicalGearWearItem>): String = buildString {
        append("{\"items\":[")
        items.forEachIndexed { idx, it ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(it.id)}\",")
            append("\"label\":\"${Wave10JsonCodec.esc(it.label)}\",")
            append("\"category\":\"${Wave10JsonCodec.esc(it.category)}\",")
            append("\"brandOrColor\":\"${Wave10JsonCodec.esc(it.brandOrColor)}\",")
            append("\"inServiceSinceIso\":\"${Wave10JsonCodec.esc(it.inServiceSinceIso)}\",")
            append("\"baselineHours\":${roundTenthV65(it.baselineHours)},")
            append("\"targetMaxHours\":${roundTenthV65(it.targetMaxHours)},")
            append("\"isPrimaryActive\":${it.isPrimaryActive},")
            append("\"notes\":\"${Wave10JsonCodec.esc(it.notes)}\"")
            append("}")
        }
        append("]}")
    }

    fun evaluateGearWear(
        items: List<ClinicalGearWearItem>,
        timeEntries: List<TimeEntryEntity>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<EvaluatedClinicalGearWear> {
        val activeSneakersCount = items.count { it.category == "SNEAKERS" && it.isPrimaryActive }.coerceAtLeast(1)
        return items.map { gear ->
            val rawPunchSec = if (!gear.isPrimaryActive) {
                0L
            } else {
                timeEntries
                    .filter { it.dateIso >= gear.inServiceSinceIso }
                    .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
            }
            val shareDivisor = if (gear.category == "SNEAKERS" && gear.isPrimaryActive) activeSneakersCount.toDouble() else 1.0
            val punchHours = roundTenthV65(TimeClockMath.decimalHours(rawPunchSec) / shareDivisor)
            val totalHours = roundTenthV65(gear.baselineHours + punchHours)
            val rem = roundTenthV65((gear.targetMaxHours - totalHours).coerceAtLeast(0.0))
            val pct = ((totalHours / gear.targetMaxHours) * 100.0).roundToInt().coerceIn(0, 150)

            val (tier, badge) = when {
                totalHours >= gear.targetMaxHours -> "CUSHION_SPENT" to "🔴 Cushion Spent (${totalHours}h / ${gear.targetMaxHours.toInt()}h)"
                pct >= 84 -> "REPLACE_SOON" to "🟡 Order Next Pair (${rem}h left)"
                totalHours < 80.0 -> "FRESH" to "🟢 Fresh Midsole (${totalHours}h)"
                else -> "PRIME_CUSHION" to "🟢 Prime Support (${rem}h left)"
            }
            EvaluatedClinicalGearWear(
                item = gear,
                loggedPunchHoursSinceStart = punchHours,
                totalFloorHours = totalHours,
                remainingHours = rem,
                wearPercent = pct,
                statusTier = tier,
                statusBadge = badge,
            )
        }
    }

    fun rotateFreshPairReset(
        items: List<ClinicalGearWearItem>,
        gearId: String,
        todayIso: String,
    ): List<ClinicalGearWearItem> = items.map {
        if (it.id == gearId) it.copy(inServiceSinceIso = todayIso, baselineHours = 0.0, isPrimaryActive = true) else it
    }
}

// ============================================================================
// 3. WEATHER-TIERED CAMPOUT & KLONDIKE PACKING LIST GENERATOR ENGINE
//    (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

enum class CampoutWeatherTier(
    val id: String,
    val title: String,
    val tempBandLabel: String,
    val coreGear: List<String>,
) {
    KLONDIKE_SUBFREEZING(
        id = "KLONDIKE_SUBFREEZING",
        title = "❄️ Klondike / Sub-32°F Winter",
        tempBandLabel = "10°F–32°F · Zero Cotton · Hawk Mountain Winter",
        coreGear = listOf(
            "0°F–15°F rated sleeping bag + R-4+ insulated sleeping pad",
            "Synthetic or merino base layers top & bottom (ZERO cotton)",
            "Insulated waterproof winter boots + 3x wool socks in dry bag",
            "Fleece mid-layer + wind/snow outer shell + insulated gloves & beanie",
            "Headlamp w/ lithium cold-weather batteries + spare pack",
            "Insulated mug, mess kit, 2x wide-mouth bottles (stored upside down) & Ten Essentials",
        ),
    ),
    SHOULDER_RAIN_CHILL(
        id = "SHOULDER_RAIN_CHILL",
        title = "🌧️ Spring / Fall Wet & 35–55°F",
        tempBandLabel = "35°F–55°F · PA Ridge Rain & Mud Readiness",
        coreGear = listOf(
            "20°F–30°F sleeping bag in waterproof dry sack + ground pad",
            "Breathable waterproof rain jacket + rain pants + pack cover",
            "Fleece pullover + synthetic pants + 3x dry wool socks in Ziplocs",
            "Waterproof broken-in hiking boots + dry camp shoes",
            "Class A / Troop Class B + Kittatinny Lodge #5 / Troop neckerchief",
            "BSA Ten Essentials, headlamp, personal first-aid kit & 2L water",
        ),
    ),
    HMSR_SUMMER_CAMP(
        id = "HMSR_SUMMER_CAMP",
        title = "☀️ HMSR Summer Camp / 75°F+",
        tempBandLabel = "70°F–90°F · Hawk Mountain Scout Reservation Week",
        coreGear = listOf(
            "BSA Annual Health & Medical Record (Parts A, B & C copy in binder)",
            "Full Class A Field Uniform + 5x Moisture-wicking Class B shirts",
            "Light sleeping bag / sheet liner + cot pad + battery tent fan / bug net",
            "Swimsuit, quick-dry towel & closed-toe water shoes ( Waterfront check)",
            "Sunscreen SPF 30+, permethrin/picaridin tick spray & 2x 1L Nalgenes",
            "Merit Badge Blue Cards / workbooks, pens, rain poncho & daypack",
        ),
    ),
    DAY_HIKE_TRAIL(
        id = "DAY_HIKE_TRAIL",
        title = "🥾 Pinnacle / Hawk Mtn Day Hike",
        tempBandLabel = "Half-Day / 5–12 Mile Ridge Trail Pack",
        coreGear = listOf(
            "20L Daypack w/ BSA Ten Essentials (pocketknife, fire, first aid, light)",
            "2 Liters water + trail mix / jerky / electrolyte packets",
            "Broken-in trail boots/shoes + merino socks + blister moleskin",
            "Packable rain/wind shell + sun hat + sunglasses",
            "Printed trail map & compass + whistle + fully charged phone",
            "Trail trash Ziploc (Leave No Trace) + Scout Handbook for sign-offs",
        ),
    );

    companion object {
        fun fromId(id: String): CampoutWeatherTier =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SHOULDER_RAIN_CHILL
    }
}

data class CampoutPackingState(
    val activeTierId: String = CampoutWeatherTier.SHOULDER_RAIN_CHILL.id,
    val selectedScoutKey: String = "aubree", // "aubree" | "chase" | "chad"
    val campoutTitle: String = "Hawk Mountain Weekend Campout",
    val checkedKeysPipe: String = "", // e.g. "SHOULDER_RAIN_CHILL:aubree:0||..."
    val customGearPipe: String = "",
) {
    fun checkedSet(): Set<String> =
        if (checkedKeysPipe.isBlank()) emptySet() else checkedKeysPipe.split("||").filter { it.isNotBlank() }.toSet()

    fun customGearList(): List<String> =
        if (customGearPipe.isBlank()) emptyList() else customGearPipe.split("||").filter { it.isNotBlank() }
}

object WeatherTierCampoutPackingEngine {
    const val SETTINGS_KEY = "v65WeatherTierCampoutPackingJson"
    val PACKERS: List<Pair<String, String>> = listOf(
        "aubree" to "Aubree",
        "chase" to "Chase",
        "chad" to "Chad (Adult/ASM)",
    )

    fun parseState(rawJson: String?): CampoutPackingState {
        if (rawJson.isNullOrBlank()) return CampoutPackingState()
        return CampoutPackingState(
            activeTierId = CampoutWeatherTier.fromId(
                Wave10JsonCodec.getString(rawJson, "activeTierId", CampoutWeatherTier.SHOULDER_RAIN_CHILL.id)
            ).id,
            selectedScoutKey = Wave10JsonCodec.getString(rawJson, "selectedScoutKey", "aubree"),
            campoutTitle = Wave10JsonCodec.getString(rawJson, "campoutTitle", "Hawk Mountain Weekend Campout"),
            checkedKeysPipe = Wave10JsonCodec.getString(rawJson, "checkedKeysPipe", ""),
            customGearPipe = Wave10JsonCodec.getString(rawJson, "customGearPipe", ""),
        )
    }

    fun encodeState(state: CampoutPackingState): String = buildString {
        append("{")
        append("\"activeTierId\":\"${Wave10JsonCodec.esc(state.activeTierId)}\",")
        append("\"selectedScoutKey\":\"${Wave10JsonCodec.esc(state.selectedScoutKey)}\",")
        append("\"campoutTitle\":\"${Wave10JsonCodec.esc(state.campoutTitle)}\",")
        append("\"checkedKeysPipe\":\"${Wave10JsonCodec.esc(state.checkedKeysPipe)}\",")
        append("\"customGearPipe\":\"${Wave10JsonCodec.esc(state.customGearPipe)}\"")
        append("}")
    }

    fun itemsForTier(state: CampoutPackingState): List<Pair<String, String>> {
        val tier = CampoutWeatherTier.fromId(state.activeTierId)
        val base = tier.coreGear.mapIndexed { idx, label -> "${tier.id}:${state.selectedScoutKey}:$idx" to label }
        val custom = state.customGearList().mapIndexed { idx, label -> "${tier.id}:${state.selectedScoutKey}:c$idx" to label }
        return base + custom
    }

    fun toggleGearKey(state: CampoutPackingState, key: String): CampoutPackingState {
        val set = state.checkedSet().toMutableSet()
        if (!set.add(key)) set.remove(key)
        return state.copy(checkedKeysPipe = set.sorted().joinToString("||"))
    }

    fun addCustomGear(state: CampoutPackingState, label: String): CampoutPackingState {
        val clean = label.trim().replace("||", " ")
        if (clean.isBlank()) return state
        return state.copy(customGearPipe = (state.customGearList() + clean).distinct().joinToString("||"))
    }

    fun resetActiveTierForAllPackers(state: CampoutPackingState): CampoutPackingState {
        val prefix = "${state.activeTierId}:"
        val remaining = state.checkedSet().filterNot { it.startsWith(prefix) }
        return state.copy(checkedKeysPipe = remaining.sorted().joinToString("||"))
    }
}

// ============================================================================
// 4. DUAL-KIA VIN, BULB, FILTER, WIPER & LUG-TORQUE GLOVEBOX SPEC SHEET ENGINE
//    (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

data class KiaPartsGloveboxSpec(
    val vehicleId: String, // "kia-2023" | "kia-2016"
    val vehicleTitle: String,
    val engineLabel: String,
    val oilViscosityAndCapacity: String,
    val oilFilterPart: String,
    val engineAirFilterPart: String,
    val cabinAirFilterPart: String,
    val wiperBladeSizes: String,
    val bulbCodes: String,
    val coldTirePsi: String,
    val wheelLugTorque: String,
    val vin: String = "",
    val paPlate: String = "",
    val ezPassTag: String = "",
    val customPartNotes: String = "",
)

object DualKiaPartsAndTorqueGloveboxEngine {
    const val SETTINGS_KEY = "v65DualKiaPartsGloveboxJson"

    fun defaultSpecs(): List<KiaPartsGloveboxSpec> = listOf(
        KiaPartsGloveboxSpec(
            vehicleId = "kia-2023",
            vehicleTitle = "2023 Kia Soul (Chad Clinic & Commute)",
            engineLabel = "2.0L Nu Atkinson MPI 4-Cyl (IVT)",
            oilViscosityAndCapacity = "SAE 0W-20 Full Synthetic · 4.2 qt (w/ filter)",
            oilFilterPart = "OEM 26300-35505 (Wix 51334 / Mobil1 M1-104A)",
            engineAirFilterPart = "OEM 28113-F2000",
            cabinAirFilterPart = "OEM 97133-F2000 (behind glovebox, 2-clip drop)",
            wiperBladeSizes = "24\" Driver · 20\" Passenger · 10\" Rear Liftgate",
            bulbCodes = "Headlamp: 9005 (HB3) / LED · Brake/Tail: 2357 · Front Turn: PY21W",
            coldTirePsi = "33 PSI Front / 33 PSI Rear (Compact Spare 60 PSI)",
            wheelLugTorque = "79–94 ft-lbs (11–13 kgf·m · 21mm deep socket)",
            vin = "",
            paPlate = "",
            ezPassTag = "PA Turnpike E-ZPass Primary",
            customPartNotes = "Drain plug crush washer 21513-23001 (14mm) · Torque drain bolt 25–33 ft-lbs",
        ),
        KiaPartsGloveboxSpec(
            vehicleId = "kia-2016",
            vehicleTitle = "2016 Kia Soul (Alyssa Co-Captain & 19508)",
            engineLabel = "1.6L Gamma GDI / 2.0L Nu GDI 4-Cyl",
            oilViscosityAndCapacity = "SAE 5W-20 Full Synthetic · 3.8–4.2 qt (w/ filter)",
            oilFilterPart = "OEM 26300-35505 (Wix 51334 / Fram XG9688)",
            engineAirFilterPart = "OEM 28113-B2000",
            cabinAirFilterPart = "OEM 97133-B2000",
            wiperBladeSizes = "24\" Driver · 20\" Passenger · 11\" Rear Liftgate",
            bulbCodes = "Headlamp: H4 (9003) / H13 · Brake/Tail: 2357 · Turn: 1157NA",
            coldTirePsi = "33 PSI Front / 33 PSI Rear (Compact Spare 60 PSI)",
            wheelLugTorque = "79–94 ft-lbs (11–13 kgf·m · 21mm deep socket)",
            vin = "",
            paPlate = "",
            ezPassTag = "PA Turnpike E-ZPass Secondary",
            customPartNotes = "Both 2023 & 2016 Souls share OEM 26300-35505 oil filters — buy 2-packs!",
        ),
    )

    fun parseSpecs(rawJson: String?): List<KiaPartsGloveboxSpec> {
        val defaults = defaultSpecs().associateBy { it.vehicleId }
        if (rawJson.isNullOrBlank()) return defaultSpecs()
        val arr = extractArraySliceV65(rawJson, "vehicles").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultSpecs()
        val parsed = objs.mapNotNull { o ->
            val vid = Wave10JsonCodec.getString(o, "vehicleId", "").ifBlank { return@mapNotNull null }
            val def = defaults[vid] ?: defaults.values.first()
            def.copy(
                vehicleId = vid,
                vehicleTitle = Wave10JsonCodec.getString(o, "vehicleTitle", def.vehicleTitle),
                oilViscosityAndCapacity = Wave10JsonCodec.getString(o, "oilViscosityAndCapacity", def.oilViscosityAndCapacity),
                oilFilterPart = Wave10JsonCodec.getString(o, "oilFilterPart", def.oilFilterPart),
                engineAirFilterPart = Wave10JsonCodec.getString(o, "engineAirFilterPart", def.engineAirFilterPart),
                cabinAirFilterPart = Wave10JsonCodec.getString(o, "cabinAirFilterPart", def.cabinAirFilterPart),
                wiperBladeSizes = Wave10JsonCodec.getString(o, "wiperBladeSizes", def.wiperBladeSizes),
                bulbCodes = Wave10JsonCodec.getString(o, "bulbCodes", def.bulbCodes),
                coldTirePsi = Wave10JsonCodec.getString(o, "coldTirePsi", def.coldTirePsi),
                wheelLugTorque = Wave10JsonCodec.getString(o, "wheelLugTorque", def.wheelLugTorque),
                vin = Wave10JsonCodec.getString(o, "vin", def.vin),
                paPlate = Wave10JsonCodec.getString(o, "paPlate", def.paPlate),
                ezPassTag = Wave10JsonCodec.getString(o, "ezPassTag", def.ezPassTag),
                customPartNotes = Wave10JsonCodec.getString(o, "customPartNotes", def.customPartNotes),
            )
        }.associateBy { it.vehicleId }
        return listOf("kia-2023", "kia-2016").map { id -> parsed[id] ?: defaults.getValue(id) }
    }

    fun encodeSpecs(specs: List<KiaPartsGloveboxSpec>): String = buildString {
        append("{\"vehicles\":[")
        specs.forEachIndexed { idx, s ->
            if (idx > 0) append(",")
            append("{")
            append("\"vehicleId\":\"${Wave10JsonCodec.esc(s.vehicleId)}\",")
            append("\"vehicleTitle\":\"${Wave10JsonCodec.esc(s.vehicleTitle)}\",")
            append("\"oilViscosityAndCapacity\":\"${Wave10JsonCodec.esc(s.oilViscosityAndCapacity)}\",")
            append("\"oilFilterPart\":\"${Wave10JsonCodec.esc(s.oilFilterPart)}\",")
            append("\"engineAirFilterPart\":\"${Wave10JsonCodec.esc(s.engineAirFilterPart)}\",")
            append("\"cabinAirFilterPart\":\"${Wave10JsonCodec.esc(s.cabinAirFilterPart)}\",")
            append("\"wiperBladeSizes\":\"${Wave10JsonCodec.esc(s.wiperBladeSizes)}\",")
            append("\"bulbCodes\":\"${Wave10JsonCodec.esc(s.bulbCodes)}\",")
            append("\"coldTirePsi\":\"${Wave10JsonCodec.esc(s.coldTirePsi)}\",")
            append("\"wheelLugTorque\":\"${Wave10JsonCodec.esc(s.wheelLugTorque)}\",")
            append("\"vin\":\"${Wave10JsonCodec.esc(s.vin)}\",")
            append("\"paPlate\":\"${Wave10JsonCodec.esc(s.paPlate)}\",")
            append("\"ezPassTag\":\"${Wave10JsonCodec.esc(s.ezPassTag)}\",")
            append("\"customPartNotes\":\"${Wave10JsonCodec.esc(s.customPartNotes)}\"")
            append("}")
        }
        append("]}")
    }

    fun buildPartsCounterClipboardSummary(spec: KiaPartsGloveboxSpec): String = buildString {
        appendLine("${spec.vehicleTitle} — Parts & Torque Spec Sheet")
        if (spec.vin.isNotBlank()) appendLine("VIN: ${spec.vin}")
        if (spec.paPlate.isNotBlank()) appendLine("PA Plate: ${spec.paPlate} · E-ZPass: ${spec.ezPassTag}")
        appendLine("Oil: ${spec.oilViscosityAndCapacity}")
        appendLine("Oil Filter: ${spec.oilFilterPart}")
        appendLine("Engine Air Filter: ${spec.engineAirFilterPart} | Cabin Filter: ${spec.cabinAirFilterPart}")
        appendLine("Wipers: ${spec.wiperBladeSizes}")
        appendLine("Bulbs: ${spec.bulbCodes}")
        appendLine("Cold Tire PSI: ${spec.coldTirePsi} | Lug Torque: ${spec.wheelLugTorque}")
        if (spec.customPartNotes.isNotBlank()) append("Notes: ${spec.customPartNotes}")
    }
}

// ============================================================================
// 5. MOM (DONNA) ERRAND & CLINIC-CORRIDOR SHIFT BUNDLER ENGINE
//    (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

data class DonnaCorridorErrand(
    val id: String,
    val title: String,
    val stopLocation: String,
    val corridorKey: String, // US422_WEST_BERKS | US422_EAST_MONTCO | PA100_CHESTER | US222_LANCASTER | BIRDSBORO_19508
    val completed: Boolean = false,
    val notes: String = "",
)

data class BundledDonnaErrandMatch(
    val errand: DonnaCorridorErrand,
    val corridorLabel: String,
    val recommendedShiftDateIso: String,
    val recommendedClinicName: String,
    val estimatedPassBy12h: String,
    val isZeroDetourMatch: Boolean,
)

object DonnaErrandAndShiftBundlerEngine {
    const val SETTINGS_KEY = "v65DonnaErrandBundlerJson"

    val CORRIDOR_OPTIONS: List<Pair<String, String>> = listOf(
        "US422_WEST_BERKS" to "US-422 W · Exeter / Reading / Wyomissing / West Lawn",
        "US422_EAST_MONTCO" to "US-422 E · Douglassville / Pottstown / Oaks / KoP",
        "PA100_CHESTER" to "PA-100 / US-202 · Exton / West Chester",
        "US222_LANCASTER" to "I-176 / US-222 S · Morgantown / Lancaster",
        "BIRDSBORO_19508" to "Birdsboro 19508 Local Home Loop",
    )

    fun defaultErrands(): List<DonnaCorridorErrand> = listOf(
        DonnaCorridorErrand(
            id = "donna-rx-exeter",
            title = "Pick up Mom's pharmacy refill & drop off",
            stopLocation = "Exeter / US-422 W Pharmacy",
            corridorKey = "US422_WEST_BERKS",
            completed = false,
            notes = "Zero detour on way home from Exeter or Wyomissing clinic",
        ),
        DonnaCorridorErrand(
            id = "donna-grocery-422e",
            title = "Redner's / Giant pantry staples for Mom (Donna)",
            stopLocation = "Douglassville / Pottstown US-422 E",
            corridorKey = "US422_EAST_MONTCO",
            completed = false,
            notes = "Grab right after 4:30 PM clock-out heading back to 19508",
        ),
    )

    fun corridorForClinicId(clinicId: String): String {
        val c = clinicId.lowercase(Locale.US)
        return when {
            c in setOf("exeter", "wyomissing", "west-lawn", "reading", "shillington", "muhlenberg", "hamburg") ->
                "US422_WEST_BERKS"
            c in setOf("douglassville", "pottstown", "limerick", "collegeville", "oaks", "phoenixville", "king-of-prussia", "audubon", "paoli") ->
                "US422_EAST_MONTCO"
            c in setOf("exton", "west-chester", "downingtown", "malvern", "chadds-ford", "kennett-square", "media") ->
                "PA100_CHESTER"
            c in setOf("lancaster", "ephrata", "lititz", "lebanon", "york", "hershey") ->
                "US222_LANCASTER"
            else -> "BIRDSBORO_19508"
        }
    }

    fun parseErrands(rawJson: String?): List<DonnaCorridorErrand> {
        if (rawJson.isNullOrBlank()) return defaultErrands()
        val arr = extractArraySliceV65(rawJson, "errands").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultErrands()
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val title = Wave10JsonCodec.getString(o, "title", "").ifBlank { return@mapNotNull null }
            DonnaCorridorErrand(
                id = id,
                title = title,
                stopLocation = Wave10JsonCodec.getString(o, "stopLocation", ""),
                corridorKey = Wave10JsonCodec.getString(o, "corridorKey", "BIRDSBORO_19508"),
                completed = getBoolV65(o, "completed", false),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }
    }

    fun encodeErrands(errands: List<DonnaCorridorErrand>): String = buildString {
        append("{\"errands\":[")
        errands.forEachIndexed { idx, e ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(e.id)}\",")
            append("\"title\":\"${Wave10JsonCodec.esc(e.title)}\",")
            append("\"stopLocation\":\"${Wave10JsonCodec.esc(e.stopLocation)}\",")
            append("\"corridorKey\":\"${Wave10JsonCodec.esc(e.corridorKey)}\",")
            append("\"completed\":${e.completed},")
            append("\"notes\":\"${Wave10JsonCodec.esc(e.notes)}\"")
            append("}")
        }
        append("]}")
    }

    fun bundleWithUpcomingShifts(
        todayIso: String,
        errands: List<DonnaCorridorErrand>,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
    ): List<BundledDonnaErrandMatch> {
        val clinicMap = clinics.associateBy { it.id }
        val upcomingShifts = shifts
            .filter { it.dateIso >= todayIso }
            .sortedBy { it.dateIso }
            .take(14)

        return errands.map { errand ->
            val label = CORRIDOR_OPTIONS.firstOrNull { it.first == errand.corridorKey }?.second ?: errand.corridorKey
            val matchedShift = upcomingShifts.firstOrNull { sh ->
                errand.corridorKey == "BIRDSBORO_19508" || corridorForClinicId(sh.clinicId) == errand.corridorKey
            }
            if (matchedShift != null) {
                val c = clinicMap[matchedShift.clinicId]
                val endLt = runCatching { LocalTime.parse(matchedShift.endTime) }.getOrDefault(LocalTime.of(16, 30))
                val passLt = endLt.plusMinutes(((c?.estDriveMinutes ?: 24) / 2).coerceAtLeast(10).toLong())
                val pass24 = passLt.format(DateTimeFormatter.ofPattern("HH:mm"))
                BundledDonnaErrandMatch(
                    errand = errand,
                    corridorLabel = label,
                    recommendedShiftDateIso = matchedShift.dateIso,
                    recommendedClinicName = c?.name ?: matchedShift.clinicId,
                    estimatedPassBy12h = CommuteMath.formatTime12h(pass24),
                    isZeroDetourMatch = true,
                )
            } else {
                BundledDonnaErrandMatch(
                    errand = errand,
                    corridorLabel = label,
                    recommendedShiftDateIso = todayIso,
                    recommendedClinicName = "Next Off-Day 19508 Run",
                    estimatedPassBy12h = "5:00 PM",
                    isZeroDetourMatch = false,
                )
            }
        }
    }

    fun buildDonnaDropOffSmsDraft(match: BundledDonnaErrandMatch): String =
        "Hi Mom! I'm working at Dermatology Partners ${match.recommendedClinicName} on ${match.recommendedShiftDateIso}, so I'll pass right by ${match.errand.stopLocation.ifBlank { "your corridor" }} around ${match.estimatedPassBy12h} on my way home to Birdsboro to handle '${match.errand.title}'. Need anything else while I'm stopping?"
}

// ============================================================================
// 6. LATE-NIGHT PHILLY GAME VS. TOMORROW'S LEAVE-BY SLEEP GUARD ENGINE
// ============================================================================

data class PhillySleepGuardPrefs(
    val targetSleepHours: Double = 7.5,
    val morningPrepMinutes: Int = 45,
    val manualGameTitleOverride: String = "",
    val manualStartHhMm24: String = "", // optional e.g. "20:15" or "22:00"
)

data class PhillyGameSleepVerdict(
    val teamName: String,
    val league: String,
    val gameDescriptor: String,
    val gameStart12h: String,
    val estGameEnd12h: String,
    val tomorrowDateIso: String,
    val tomorrowClinicName: String,
    val hasTomorrowShift: Boolean,
    val tomorrowLeaveBy12h: String,
    val tomorrowWakeUp12h: String,
    val idealLightsOut12h: String,
    val verdictCode: String, // WATCH_LIVE_CLEAR | HALFTIME_CUTOFF | DVR_HIGHLIGHTS_ONLY | OFF_DAY_NO_CURFEW
    val verdictBadge: String,
    val coachingLine: String,
)

object LatePhillyGameSleepGuardEngine {
    const val SETTINGS_KEY = "v65PhillySleepGuardPrefsJson"
    private val timeRegex12h = Regex("""(\d{1,2}):(\d{2})\s*([AaPp][Mm])""")
    private val hhMmFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun parsePrefs(rawJson: String?): PhillySleepGuardPrefs {
        if (rawJson.isNullOrBlank()) return PhillySleepGuardPrefs()
        return PhillySleepGuardPrefs(
            targetSleepHours = Wave10JsonCodec.getDouble(rawJson, "targetSleepHours", 7.5).coerceIn(5.5, 9.5),
            morningPrepMinutes = Wave10JsonCodec.getInt(rawJson, "morningPrepMinutes", 45).coerceIn(15, 120),
            manualGameTitleOverride = Wave10JsonCodec.getString(rawJson, "manualGameTitleOverride", ""),
            manualStartHhMm24 = Wave10JsonCodec.getString(rawJson, "manualStartHhMm24", ""),
        )
    }

    fun encodePrefs(prefs: PhillySleepGuardPrefs): String = buildString {
        append("{")
        append("\"targetSleepHours\":${roundTenthV65(prefs.targetSleepHours)},")
        append("\"morningPrepMinutes\":${prefs.morningPrepMinutes},")
        append("\"manualGameTitleOverride\":\"${Wave10JsonCodec.esc(prefs.manualGameTitleOverride)}\",")
        append("\"manualStartHhMm24\":\"${Wave10JsonCodec.esc(prefs.manualStartHhMm24)}\"")
        append("}")
    }

    fun parseKickoffMinutesFromMidnight(text: String, fallbackHour24: Int = 19, fallbackMin: Int = 0): Int {
        val trimmed = text.trim()
        if (trimmed.matches(Regex("""\d{2}:\d{2}"""))) {
            val parts = trimmed.split(":")
            return (parts[0].toIntOrNull() ?: fallbackHour24) * 60 + (parts[1].toIntOrNull() ?: fallbackMin)
        }
        val m = timeRegex12h.find(trimmed)
        if (m != null) {
            var hr = m.groupValues[1].toIntOrNull() ?: 7
            val mn = m.groupValues[2].toIntOrNull() ?: 0
            val ampm = m.groupValues[3].uppercase(Locale.US)
            if (ampm == "PM" && hr != 12) hr += 12
            if (ampm == "AM" && hr == 12) hr = 0
            return hr * 60 + mn
        }
        return fallbackHour24 * 60 + fallbackMin
    }

    private fun minutesTo12h(totalMinRaw: Int): String {
        val mod = ((totalMinRaw % 1440) + 1440) % 1440
        val lt = LocalTime.of(mod / 60, mod % 60)
        return CommuteMath.formatTime12h(lt.format(hhMmFmt))
    }

    fun evaluateTonightGames(
        todayIso: String,
        phillyTeams: List<PhillyTeamEntity>,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        prefs: PhillySleepGuardPrefs,
        bufferProfileJson: String? = null,
    ): List<PhillyGameSleepVerdict> {
        val todayLd = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val tomorrowIso = todayLd.plusDays(1).toString()
        val tomorrowShift = shifts.firstOrNull { it.dateIso == tomorrowIso }
        val clinicMap = clinics.associateBy { it.id }
        val tomorrowClinic = tomorrowShift?.let { clinicMap[it.clinicId] }

        val leaveByMin: Int
        val wakeUpMin: Int
        val lightsOutEveningMin: Int // expressed on today's timeline (e.g., 21:30 = 1290, 00:15 tomorrow = 1455)

        if (tomorrowShift != null) {
            val profile = WeekdayCorridorBufferTunerEngine.parseProfile(bufferProfileJson)
            val tuned = WeekdayCorridorBufferTunerEngine.computeTunedLeaveBy(
                dateIso = tomorrowIso,
                startTime24 = tomorrowShift.startTime,
                estDriveMinutes = tomorrowClinic?.estDriveMinutes ?: 25,
                baseBufferMinutes = tomorrowShift.bufferMinutes,
                profile = profile,
            )
            val lbParts = tuned.tunedLeaveBy24.split(":")
            leaveByMin = (lbParts.getOrNull(0)?.toIntOrNull() ?: 7) * 60 + (lbParts.getOrNull(1)?.toIntOrNull() ?: 0)
            wakeUpMin = (leaveByMin - prefs.morningPrepMinutes).coerceAtLeast(240)
            val sleepMinutes = (prefs.targetSleepHours * 60.0).roundToInt()
            // Tomorrow's wake-up is at 1440 + wakeUpMin on today's clock
            lightsOutEveningMin = (1440 + wakeUpMin) - sleepMinutes
        } else {
            leaveByMin = 9 * 60
            wakeUpMin = 7 * 60 + 30
            lightsOutEveningMin = 23 * 60 + 30
        }

        val effectiveTeams = if (phillyTeams.isNotEmpty()) {
            phillyTeams
        } else {
            listOf(
                PhillyTeamEntity("eagles", "Philadelphia Eagles", "NFL", "12-4", "W 27-17", "8:15 PM Primetime", ""),
                PhillyTeamEntity("sixers", "Philadelphia 76ers", "NBA", "22-12", "W 114-106", "7:00 PM Tipoff", ""),
                PhillyTeamEntity("flyers", "Philadelphia Flyers", "NHL", "20-14-4", "W 4-2", "7:30 PM Puck Drop", ""),
                PhillyTeamEntity("phillies", "Philadelphia Phillies", "MLB", "95-67", "W 6-2", "6:40 PM First Pitch", ""),
            )
        }

        return effectiveTeams.mapIndexed { idx, team ->
            val useManual = idx == 0 && prefs.manualStartHhMm24.isNotBlank()
            val rawDesc = if (useManual && prefs.manualGameTitleOverride.isNotBlank()) {
                "${prefs.manualGameTitleOverride} (${prefs.manualStartHhMm24})"
            } else {
                team.nextGame.ifBlank { "7:00 PM Matchup" }
            }
            val startMin = if (useManual) {
                parseKickoffMinutesFromMidnight(prefs.manualStartHhMm24, 20, 15)
            } else {
                parseKickoffMinutesFromMidnight(team.nextGame, 19, 0)
            }
            val gameDurMin = when (team.league.uppercase(Locale.US)) {
                "NFL", "MLB" -> 190
                else -> 155
            }
            val endMin = startMin + gameDurMin

            val (code, badge, coaching) = if (tomorrowShift == null) {
                Triple(
                    "OFF_DAY_NO_CURFEW",
                    "🟢 Off-Clinic Tomorrow — Full Game Live",
                    "No clinic shift scheduled on $tomorrowIso. Watch all 4 quarters / 9 innings guilt-free!",
                )
            } else if (endMin <= lightsOutEveningMin + 15) {
                Triple(
                    "WATCH_LIVE_CLEAR",
                    "🟢 Full Game Clear · Lights Out ${minutesTo12h(lightsOutEveningMin)}",
                    "Wraps ~${minutesTo12h(endMin)} — plenty of time for ${prefs.targetSleepHours}h sleep before ${tomorrowClinic?.name ?: tomorrowShift.clinicId} (Leave ${minutesTo12h(leaveByMin)}).",
                )
            } else if (startMin <= lightsOutEveningMin - 45) {
                Triple(
                    "HALFTIME_CUTOFF",
                    "🟡 Halftime Curfew · Lights Out ${minutesTo12h(lightsOutEveningMin)}",
                    "Catch 1st half live, then lights out at ${minutesTo12h(lightsOutEveningMin)} to protect ${minutesTo12h(wakeUpMin)} wake-up for ${tomorrowClinic?.name ?: tomorrowShift.clinicId}.",
                )
            } else {
                Triple(
                    "DVR_HIGHLIGHTS_ONLY",
                    "🔴 Late Tip vs Early ${tomorrowClinic?.name ?: "Clinic"} · DVR",
                    "Starts ${minutesTo12h(startMin)} vs ${minutesTo12h(lightsOutEveningMin)} bedtime (${tomorrowClinic?.name ?: tomorrowShift.clinicId} Leave-By ${minutesTo12h(leaveByMin)}). Watch highlights w/ morning coffee!",
                )
            }

            PhillyGameSleepVerdict(
                teamName = team.name,
                league = team.league,
                gameDescriptor = rawDesc,
                gameStart12h = minutesTo12h(startMin),
                estGameEnd12h = minutesTo12h(endMin),
                tomorrowDateIso = tomorrowIso,
                tomorrowClinicName = tomorrowClinic?.name ?: (tomorrowShift?.clinicId ?: "Off-Clinic Day"),
                hasTomorrowShift = tomorrowShift != null,
                tomorrowLeaveBy12h = minutesTo12h(leaveByMin),
                tomorrowWakeUp12h = minutesTo12h(wakeUpMin),
                idealLightsOut12h = minutesTo12h(lightsOutEveningMin),
                verdictCode = code,
                verdictBadge = badge,
                coachingLine = coaching,
            )
        }
    }
}

// ============================================================================
// 7. ANDROID AUTO MIRROR (PHASE 3) — HANDS-FREE 4-CHANNEL CAR AUDIO BRIEFING
//    STUDIO & STEERING-WHEEL MIC DRIVE-HOME VOICE INBOX ENGINE
// ============================================================================

data class CarVoiceInboxNote(
    val id: String,
    val createdDateIso: String,
    val createdTime12h: String,
    val category: String, // DONNA_ERRAND | FAMILY_19508 | SCOUTING_528 | WORK_CLINIC
    val transcript: String,
    val sourceLabel: String = "2023 Kia Soul Mic",
    val promoted: Boolean = false,
)

data class CarAudioBriefingChannel(
    val mediaId: String,
    val channelTitle: String,
    val subtitle: String,
    val spokenScript: String,
)

object AndroidAutoVoiceCaptureAndAudioDeckEngine {
    const val SETTINGS_KEY = "v65AndroidAutoVoiceInboxJson"
    const val FOLDER_AUDIO_CHANNELS = "folder:audio_channels"

    const val CHANNEL_MORNING_COMMUTE = "channel:morning_commute"
    const val CHANNEL_DRIVE_HOME_DONNA = "channel:drive_home_donna"
    const val CHANNEL_FRONTIER_SCOUTING = "channel:frontier_scouting"
    const val CHANNEL_KIA_VOICE_INBOX = "channel:kia_voice_inbox"

    fun classifyVoiceTranscript(transcript: String): String {
        val lower = transcript.lowercase(Locale.US)
        return when {
            listOf("mom", "donna", "prescription", "rx", "pharmacy", "redner").any { lower.contains(it) } ->
                "DONNA_ERRAND"
            listOf("scout", "frontier", "hawk mountain", "kittatinny", "troop", "pack", "merit", "eagle", "campout", "klondike").any { lower.contains(it) } ->
                "SCOUTING_528"
            listOf("clinic", "scrubs", "sneaker", "mileage", "shift", "biopsy", "suture", "clock").any { lower.contains(it) } ->
                "WORK_CLINIC"
            else -> "FAMILY_19508"
        }
    }

    fun familyLaneForCategory(category: String): String = when (category) {
        "DONNA_ERRAND" -> "donna"
        else -> "alyssa"
    }

    fun parseNotes(rawJson: String?): List<CarVoiceInboxNote> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val arr = extractArraySliceV65(rawJson, "notes").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val txt = Wave10JsonCodec.getString(o, "transcript", "").ifBlank { return@mapNotNull null }
            CarVoiceInboxNote(
                id = id,
                createdDateIso = Wave10JsonCodec.getString(o, "createdDateIso", ""),
                createdTime12h = Wave10JsonCodec.getString(o, "createdTime12h", ""),
                category = Wave10JsonCodec.getString(o, "category", "FAMILY_19508"),
                transcript = txt,
                sourceLabel = Wave10JsonCodec.getString(o, "sourceLabel", "2023 Kia Soul Mic"),
                promoted = getBoolV65(o, "promoted", false),
            )
        }
    }

    fun encodeNotes(notes: List<CarVoiceInboxNote>): String = buildString {
        append("{\"notes\":[")
        notes.take(60).forEachIndexed { idx, n ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(n.id)}\",")
            append("\"createdDateIso\":\"${Wave10JsonCodec.esc(n.createdDateIso)}\",")
            append("\"createdTime12h\":\"${Wave10JsonCodec.esc(n.createdTime12h)}\",")
            append("\"category\":\"${Wave10JsonCodec.esc(n.category)}\",")
            append("\"transcript\":\"${Wave10JsonCodec.esc(n.transcript)}\",")
            append("\"sourceLabel\":\"${Wave10JsonCodec.esc(n.sourceLabel)}\",")
            append("\"promoted\":${n.promoted}")
            append("}")
        }
        append("]}")
    }

    fun cleanVoiceSearchQuery(rawQuery: String): String =
        rawQuery.trim()
            .replace(Regex("""^(capture|note|remind me to|remember to|add note|save note)\s+""", RegexOption.IGNORE_CASE), "")
            .trim()

    fun addVoiceNote(
        existing: List<CarVoiceInboxNote>,
        todayIso: String,
        time12h: String,
        rawTranscript: String,
        sourceLabel: String = "2023 Kia Soul Mic",
    ): List<CarVoiceInboxNote> {
        val cleaned = cleanVoiceSearchQuery(rawTranscript)
        if (cleaned.isBlank()) return existing
        val note = CarVoiceInboxNote(
            id = "vnote-${UUID.randomUUID().toString().take(8)}",
            createdDateIso = todayIso,
            createdTime12h = time12h,
            category = classifyVoiceTranscript(cleaned),
            transcript = cleaned,
            sourceLabel = sourceLabel,
            promoted = false,
        )
        return listOf(note) + existing
    }

    fun buildFourAudioChannels(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        vehicles: List<VehicleEntity>,
        councilEvents: List<CouncilEventEntity>,
        phillyTeams: List<PhillyTeamEntity>,
        settings: Map<String, String>,
    ): List<CarAudioBriefingChannel> {
        val checklist = OutTheDoorMorningChecklistEngine.evaluateChecklist(
            todayIso = todayIso,
            clinics = clinics,
            shifts = shifts,
            rawJson = settings[OutTheDoorMorningChecklistEngine.SETTINGS_KEY],
            bufferProfileJson = settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY],
        )
        val gearEval = ScrubsAndSneakerWearTrackerEngine.evaluateGearWear(
            items = ScrubsAndSneakerWearTrackerEngine.parseItems(settings[ScrubsAndSneakerWearTrackerEngine.SETTINGS_KEY]),
            timeEntries = timeEntries,
        )
        val primarySneaker = gearEval.firstOrNull { it.item.category == "SNEAKERS" && it.item.isPrimaryActive }
            ?: gearEval.firstOrNull()

        val donnaMatches = DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
            todayIso = todayIso,
            errands = DonnaErrandAndShiftBundlerEngine.parseErrands(settings[DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY])
                .filter { !it.completed },
            shifts = shifts,
            clinics = clinics,
        )
        val todayDonna = donnaMatches.filter { it.recommendedShiftDateIso == todayIso }
        val fridge = FamilyFridgeCoCaptainPinboardEngine.parseState(
            settings[FamilyFridgeCoCaptainPinboardEngine.SETTINGS_KEY]
        )
        val sleepVerdicts = LatePhillyGameSleepGuardEngine.evaluateTonightGames(
            todayIso = todayIso,
            phillyTeams = phillyTeams,
            shifts = shifts,
            clinics = clinics,
            prefs = LatePhillyGameSleepGuardEngine.parsePrefs(settings[LatePhillyGameSleepGuardEngine.SETTINGS_KEY]),
            bufferProfileJson = settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY],
        )
        val topGame = sleepVerdicts.firstOrNull()

        val purviewScouting = councilEvents
            .filter { it.dateIso >= todayIso && CalendarPurviewFilter.isCouncilEventInPurview(it) }
            .sortedBy { it.dateIso }
        val campState = WeatherTierCampoutPackingEngine.parseState(
            settings[WeatherTierCampoutPackingEngine.SETTINGS_KEY]
        )
        val campTier = CampoutWeatherTier.fromId(campState.activeTierId)
        val campItems = WeatherTierCampoutPackingEngine.itemsForTier(campState)
        val campDone = campItems.count { it.first in campState.checkedSet() }

        val voiceNotes = parseNotes(settings[SETTINGS_KEY])
        val openVoice = voiceNotes.filter { !it.promoted }
        val kia2023 = vehicles.firstOrNull { it.id == "kia-2023" } ?: vehicles.firstOrNull()
        val oilRem = kia2023?.let { (it.oilIntervalMiles - (it.odometer - it.lastOilOdometer)).coerceAtLeast(0) } ?: 3500

        // Channel 1: Morning Commute & Out-the-Door
        val ch1Script = buildString {
            if (checklist.isScheduledWorkDay) {
                append("Good morning Chad. Today's clinic is Dermatology Partners ${checklist.clinicName}, leave Birdsboro 19508 by ${checklist.leaveBy12h}. ")
            } else {
                append("Good morning Chad. Today is an off-clinic Kia day from Birdsboro 19508. ")
            }
            append("Out-the-door checklist is ${checklist.readyCount} of ${checklist.totalCount} items checked. ")
            primarySneaker?.let {
                append("${it.item.label} are at ${it.totalFloorHours} of ${it.item.targetMaxHours.toInt()} floor hours, ${it.remainingHours} hours cushion remaining.")
            }
        }

        // Channel 2: Drive-Home Decompress, Mom (Donna) Errands & Tonight Sleep Guard
        val ch2Script = buildString {
            if (todayDonna.isNotEmpty()) {
                val firstErr = todayDonna.first()
                append("On your drive home today: ${todayDonna.size} zero-detour Mom Donna stop on corridor, ${firstErr.errand.title} at ${firstErr.errand.stopLocation} around ${firstErr.estimatedPassBy12h}. ")
            } else if (donnaMatches.isNotEmpty()) {
                val nxt = donnaMatches.first()
                append("No Mom Donna stop required tonight; next zero-detour bundle is ${nxt.recommendedShiftDateIso} after ${nxt.recommendedClinicName}. ")
            } else {
                append("Mom Donna's errand list is completely caught up. ")
            }
            append("Tonight at 19508: Dinner is ${fridge.dinnerPlanNote}, pickup owner ${fridge.kidsPickupOwner}. ")
            topGame?.let {
                append("Philly Sleep Guard for ${it.teamName}: ${it.coachingLine}")
            }
        }

        // Channel 3: Strict Frontier #528 Scouting & Campout Loadout
        val ch3Script = buildString {
            if (purviewScouting.isEmpty()) {
                append("Frontier District and Hawk Mountain Council 528 schedule is clear, with outside districts hidden. ")
            } else {
                val ev = purviewScouting.first()
                append("Next Frontier District or Hawk Mountain 528 event is ${ev.title} on ${ev.dateIso} at ${ev.location.ifBlank { "Hawk Mountain Council" }}. ")
            }
            append("Campout loadout tier is ${campTier.tempBandLabel}, with $campDone of ${campItems.size} items packed for ${campState.selectedScoutKey}.")
        }

        // Channel 4: Dual-Kia Specs & Drive-Home Voice Inbox Readback
        val ch4Script = buildString {
            append("2023 Kia Soul has $oilRem miles until next 0W-20 oil and 26300-35505 filter change. Cold tire pressure target is 33 PSI and lug torque 79 to 94 foot pounds. ")
            if (openVoice.isEmpty()) {
                append("Your drive-home voice inbox is clear. Press the Kia steering wheel mic button anytime and say play plus your errand to save a hands-free note.")
            } else {
                append("You have ${openVoice.size} captured drive-home voice notes: ")
                openVoice.take(3).forEachIndexed { i, n ->
                    append("Note ${i + 1}, ${n.transcript}. ")
                }
            }
        }

        return listOf(
            CarAudioBriefingChannel(
                mediaId = CHANNEL_MORNING_COMMUTE,
                channelTitle = "☀️ Ch 1 · Morning Commute & Out-the-Door",
                subtitle = "${checklist.clinicName} (Leave ${checklist.leaveBy12h}) · ${checklist.readyCount}/${checklist.totalCount} Ready · Sneakers ${primarySneaker?.totalFloorHours ?: 0.0}h",
                spokenScript = ch1Script,
            ),
            CarAudioBriefingChannel(
                mediaId = CHANNEL_DRIVE_HOME_DONNA,
                channelTitle = "🏡 Ch 2 · Drive-Home, Mom Errands & Sleep Guard",
                subtitle = "${donnaMatches.size} Donna errands · Dinner: ${fridge.dinnerPlanNote} · Lights Out ${topGame?.idealLightsOut12h ?: "10:30 PM"}",
                spokenScript = ch2Script,
            ),
            CarAudioBriefingChannel(
                mediaId = CHANNEL_FRONTIER_SCOUTING,
                channelTitle = "⚜️ Ch 3 · Frontier #528 & Campout Loadout",
                subtitle = "${purviewScouting.size} purview events · ${campTier.title} ($campDone/${campItems.size} packed)",
                spokenScript = ch3Script,
            ),
            CarAudioBriefingChannel(
                mediaId = CHANNEL_KIA_VOICE_INBOX,
                channelTitle = "🎙️ Ch 4 · Kia Specs & Voice Inbox (${openVoice.size} Notes)",
                subtitle = if (openVoice.isEmpty()) "0W-20 · 33 PSI · 79–94 ft-lbs · Tap Kia steering-wheel mic to capture" else "Latest: \"${openVoice.first().transcript}\"",
                spokenScript = ch4Script,
            ),
        )
    }
}
