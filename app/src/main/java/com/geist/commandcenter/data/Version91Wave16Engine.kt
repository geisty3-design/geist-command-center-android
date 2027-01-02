package com.geist.commandcenter.data

import java.util.Locale

// ============================================================================
// WAVE 16 (v9.1.0 · Build 90100) — CLEAN PHOTOGRAPHIC POLISH & MOTION ENGINE
// 100% Pure Kotlin (zero org.json) so all day/night photo resolvers, rank/vehicle/PS5
// photo map codecs, PS5 2-column poster palette specs, and 2023 Kia Soul Android Auto
// dynamic time-of-day artwork specs run in JVM JUnit and share 1:1 JSON with Web PWA.
// ============================================================================

enum class HomeScenicSlot(
    val id: String,
    val caption: String,
    val drawableName: String,
    val webMediaPath: String,
) {
    MORNING_SUNRISE(
        id = "MORNING_SUNRISE",
        caption = "Pennsylvania Morning",
        drawableName = "photo_hawk_mountain",
        webMediaPath = "./media/photo_hawk_mountain.jpg",
    ),
    DAYLIGHT_CLINIC(
        id = "DAYLIGHT_CLINIC",
        caption = "Workday Schedule",
        drawableName = "photo_clinic_pavilion",
        webMediaPath = "./media/photo_clinic_pavilion.jpg",
    ),
    DAYLIGHT_TRAIL(
        id = "DAYLIGHT_TRAIL",
        caption = "Clear Daylight",
        drawableName = "photo_trail_compass",
        webMediaPath = "./media/photo_trail_compass.jpg",
    ),
    TWILIGHT_LAKE(
        id = "TWILIGHT_LAKE",
        caption = "Calm Evening",
        drawableName = "photo_campfire_lake",
        webMediaPath = "./media/photo_campfire_lake.jpg",
    ),
}

object HomePhotoBannerEngine {
    const val SETTINGS_KEY_MODE = "v91HomeBannerMode" // AUTO_DAY_NIGHT | CUSTOM_PHOTO | HIDDEN
    const val SETTINGS_KEY_CUSTOM_PHOTO = "v91HomeCustomPhotoDataUri"

    const val MODE_AUTO = "AUTO_DAY_NIGHT"
    const val MODE_CUSTOM = "CUSTOM_PHOTO"
    const val MODE_HIDDEN = "HIDDEN"

    fun normalizeMode(raw: String?): String = when (raw?.trim()?.uppercase(Locale.US)) {
        MODE_CUSTOM -> MODE_CUSTOM
        MODE_HIDDEN -> MODE_HIDDEN
        else -> MODE_AUTO
    }

    fun resolveDayNightScene(hour24: Int, isWorkDay: Boolean): HomeScenicSlot {
        val h = ((hour24 % 24) + 24) % 24
        return when (h) {
            in 5..10 -> HomeScenicSlot.MORNING_SUNRISE
            in 11..17 -> if (isWorkDay) HomeScenicSlot.DAYLIGHT_CLINIC else HomeScenicSlot.DAYLIGHT_TRAIL
            else -> HomeScenicSlot.TWILIGHT_LAKE
        }
    }
}

object KeyedPhotoMapCodec {
    const val SETTINGS_KEY_RANK_PHOTOS = "v91YouthRankPhotosJson"
    const val SETTINGS_KEY_VEHICLE_PHOTOS = "v91VehiclePhotosJson"
    const val SETTINGS_KEY_PS5_COVERS = "v91Ps5CustomCoversJson"

    fun rankPhotoKey(scoutKey: String, rankId: String): String =
        "${scoutKey.trim().lowercase(Locale.US)}:${rankId.trim().lowercase(Locale.US)}"

    private fun escJson(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")

    private fun unescJson(s: String): String =
        s.replace("\\\"", "\"").replace("\\n", "\n").replace("\\\\", "\\")

    fun parseMap(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        Regex("\"((?:\\\\.|[^\"\\\\])+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
            .findAll(rawJson)
            .forEach { m ->
                val k = unescJson(m.groupValues[1]).trim()
                val v = unescJson(m.groupValues[2]).trim()
                if (k.isNotBlank() && v.isNotBlank()) {
                    out[k] = v
                }
            }
        return out
    }

    fun encodeMap(map: Map<String, String>): String {
        val clean = map.entries.filter { it.key.isNotBlank() && it.value.isNotBlank() }
        if (clean.isEmpty()) return "{}"
        return clean.joinToString(separator = ",", prefix = "{", postfix = "}") { (k, v) ->
            "\"${escJson(k)}\":\"${escJson(v)}\""
        }
    }

    fun setPhoto(rawJson: String?, key: String, dataUri: String): String {
        val mutable = LinkedHashMap(parseMap(rawJson))
        val cleanKey = key.trim()
        val cleanUri = dataUri.trim()
        if (cleanKey.isBlank()) return encodeMap(mutable)
        if (cleanUri.isBlank()) {
            mutable.remove(cleanKey)
        } else {
            mutable[cleanKey] = cleanUri
        }
        return encodeMap(mutable)
    }

    fun removePhoto(rawJson: String?, key: String): String = setPhoto(rawJson, key, "")
}

data class Ps5PosterPaletteSpec(
    val topHex: Long,
    val bottomHex: Long,
    val accentHex: Long,
    val shortBadge: String,
    val monogram: String,
)

object Ps5PosterCoverEngine {
    const val SETTINGS_KEY_VIEW_MODE = "v91Ps5ViewMode" // GRID | LIST

    fun isGridMode(raw: String?): Boolean =
        !raw.equals("LIST", ignoreCase = true)

    fun resolvePosterPalette(game: PlayStationGameEntry): Ps5PosterPaletteSpec {
        val lower = "${game.id} ${game.title}".lowercase(Locale.US)
        return when {
            lower.contains("college football") || lower.contains("cfb") ->
                Ps5PosterPaletteSpec(0xFF0A2240, 0xFF1E3A8A, 0xFF93C5FD, "EA SPORTS · CFB 27", "CFB")
            lower.contains("madden") ->
                Ps5PosterPaletteSpec(0xFF06392F, 0xFF0F766E, 0xFF5EEAD4, "NFL · MADDEN 27", "M27")
            lower.contains("mlb") || lower.contains("the show") ->
                Ps5PosterPaletteSpec(0xFF7F1D1D, 0xFFB91C1C, 0xFFFECACA, "MLB THE SHOW 26", "MLB")
            lower.contains("miles morales") ->
                Ps5PosterPaletteSpec(0xFF18181B, 0xFF991B1B, 0xFFF87171, "MARVEL · PS5", "MM")
            lower.contains("spider-man 2") ->
                Ps5PosterPaletteSpec(0xFF7F1D1D, 0xFF1E1B4B, 0xFFFCA5A5, "MARVEL · PS5", "SM2")
            lower.contains("spider-man") ->
                Ps5PosterPaletteSpec(0xFF991B1B, 0xFF1D4ED8, 0xFFBFDBFE, "MARVEL · PS5", "SM1")
            lower.contains("hogwarts") ->
                Ps5PosterPaletteSpec(0xFF1E1B4B, 0xFF4C1D95, 0xFFDDD6FE, "WIZARDING WORLD", "HL")
            lower.contains("survivor") ->
                Ps5PosterPaletteSpec(0xFF1E293B, 0xFF0369A1, 0xFFBAE6FD, "STAR WARS JEDI", "JS")
            lower.contains("fallen order") || lower.contains("jedi") ->
                Ps5PosterPaletteSpec(0xFF0F172A, 0xFF1D4ED8, 0xFF93C5FD, "STAR WARS JEDI", "JFO")
            lower.contains("jurassic") ->
                Ps5PosterPaletteSpec(0xFF134E4A, 0xFF0F766E, 0xFF99F6E4, "PARK SIMULATOR", "JWE")
            lower.contains("watch dogs") ->
                Ps5PosterPaletteSpec(0xFF111827, 0xFF374151, 0xFF67E8F9, "DEDSEC · OPEN WORLD", "WD")
            lower.contains("nba") || lower.contains("2k") ->
                Ps5PosterPaletteSpec(0xFF1E3A8A, 0xFF991B1B, 0xFFDBEAFE, "BASKETBALL", "2K")
            lower.contains("nhl") ->
                Ps5PosterPaletteSpec(0xFF1E293B, 0xFFC2410C, 0xFFFED7AA, "EA SPORTS HOCKEY", "NHL")
            else -> {
                val initials = game.title
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.take(1).uppercase(Locale.US) }
                    .ifBlank { "PS5" }
                Ps5PosterPaletteSpec(0xFF0F172A, 0xFF1E40AF, 0xFFBFDBFE, "PLAYSTATION 5", initials)
            }
        }
    }
}

enum class CarArtworkGlyph {
    SUNRISE,
    CLINIC_PIN,
    CRESCENT_MOON,
}

data class CarArtworkSpec(
    val modeId: String,
    val bgTopHex: String,
    val bgBottomHex: String,
    val accentHex: String,
    val glyph: CarArtworkGlyph,
)

object AndroidAutoDynamicArtworkEngine {
    fun resolveCarArtworkSpec(hour24: Int, isClockedIn: Boolean): CarArtworkSpec {
        val h = ((hour24 % 24) + 24) % 24
        return when {
            isClockedIn -> CarArtworkSpec(
                modeId = "ACTIVE_SHIFT_PIN",
                bgTopHex = "#0842A0",
                bgBottomHex = "#0B57D0",
                accentHex = "#D3E3FD",
                glyph = CarArtworkGlyph.CLINIC_PIN,
            )
            h in 5..10 -> CarArtworkSpec(
                modeId = "MORNING_SUNRISE",
                bgTopHex = "#1E3A8A",
                bgBottomHex = "#0284C7",
                accentHex = "#FDE68A",
                glyph = CarArtworkGlyph.SUNRISE,
            )
            h in 11..17 -> CarArtworkSpec(
                modeId = "DAYTIME_PIN",
                bgTopHex = "#0F172A",
                bgBottomHex = "#1D4ED8",
                accentHex = "#93C5FD",
                glyph = CarArtworkGlyph.CLINIC_PIN,
            )
            else -> CarArtworkSpec(
                modeId = "EVENING_TWILIGHT",
                bgTopHex = "#0B1120",
                bgBottomHex = "#1E1B4B",
                accentHex = "#C7D2FE",
                glyph = CarArtworkGlyph.CRESCENT_MOON,
            )
        }
    }
}
