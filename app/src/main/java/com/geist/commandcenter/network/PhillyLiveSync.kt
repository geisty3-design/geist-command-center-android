package com.geist.commandcenter.network

import com.geist.commandcenter.data.PhillyTeamEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object PhillyLiveSync {
    private data class TeamEndpoint(
        val id: String,
        val sport: String,
        val league: String,
    )

    private val endpoints = listOf(
        TeamEndpoint("phillies", "baseball", "mlb"),
        TeamEndpoint("eagles", "football", "nfl"),
        TeamEndpoint("sixers", "basketball", "nba"),
        TeamEndpoint("flyers", "hockey", "nhl"),
    )

    private val gameTimeFmt = DateTimeFormatter.ofPattern("EEE MMM d, h:mm a")

    fun fetchUpdatedTeams(existing: List<PhillyTeamEntity>): Result<List<PhillyTeamEntity>> = runCatching {
        val byId = existing.associateBy { it.id }
        val updated = mutableListOf<PhillyTeamEntity>()
        var successCount = 0

        for (ep in endpoints) {
            val current = byId[ep.id] ?: continue
            val refreshed = runCatching { fetchSingleTeam(ep, current) }.getOrNull()
            if (refreshed != null) {
                updated.add(refreshed)
                successCount++
            } else {
                updated.add(current)
            }
        }
        if (successCount == 0) {
            throw IllegalStateException("Offline or scoreboard unreachable — showing cached scores.")
        }
        updated
    }

    private fun fetchSingleTeam(ep: TeamEndpoint, current: PhillyTeamEntity): PhillyTeamEntity {
        val scheduleUrl = "https://site.api.espn.com/apis/site/v2/sports/${ep.sport}/${ep.league}/teams/phi/schedule"
        val teamUrl = "https://site.api.espn.com/apis/site/v2/sports/${ep.sport}/${ep.league}/teams/phi"

        val schedJson = JSONObject(httpGet(scheduleUrl))
        val teamObj = schedJson.optJSONObject("team")

        var record = teamObj?.optString("recordSummary").orEmpty()
        val standing = teamObj?.optString("standingSummary").orEmpty()

        if (record.isBlank()) {
            runCatching {
                val tJson = JSONObject(httpGet(teamUrl)).optJSONObject("team")
                val items = tJson?.optJSONObject("record")?.optJSONArray("items")
                if (items != null && items.length() > 0) {
                    record = items.optJSONObject(0)?.optString("summary").orEmpty()
                }
            }
        }

        val fullRecord = when {
            record.isNotBlank() && standing.isNotBlank() -> "$record ($standing)"
            record.isNotBlank() -> record
            else -> current.record
        }

        val events = schedJson.optJSONArray("events") ?: JSONArray()
        var liveLine: String? = null
        var lastPostLine: String? = null
        var nextPreLine: String? = null

        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val comp = ev.optJSONArray("competitions")?.optJSONObject(0) ?: continue
            val statusType = comp.optJSONObject("status")?.optJSONObject("type")
            val state = statusType?.optString("state").orEmpty()
            val shortDetail = statusType?.optString("shortDetail").orEmpty()
            val competitors = comp.optJSONArray("competitors") ?: continue

            val parsed = parseCompetitors(competitors) ?: continue

            when (state) {
                "in" -> {
                    liveLine = "LIVE: PHI ${parsed.phiScore} - ${parsed.oppAbbr} ${parsed.oppScore} ($shortDetail)"
                }
                "post" -> {
                    val wl = when (parsed.phiWon) {
                        true -> "W"
                        false -> "L"
                        null -> ""
                    }
                    val prefix = if (wl.isNotEmpty()) "$wl " else ""
                    lastPostLine = "Last: $prefix${parsed.phiScore}-${parsed.oppScore} ${parsed.vsAt} ${parsed.oppAbbr}".trim()
                }
                "pre" -> {
                    if (nextPreLine == null) {
                        val dateStr = formatIsoLocal(ev.optString("date"))
                        nextPreLine = "${dateStr.ifBlank { shortDetail }} ${parsed.vsAt} ${parsed.oppAbbr}".trim()
                    }
                }
            }
        }

        return current.copy(
            record = fullRecord,
            lastScore = liveLine ?: lastPostLine ?: current.lastScore,
            nextGame = nextPreLine ?: current.nextGame,
        )
    }

    private data class ParsedMatchup(
        val phiScore: String,
        val oppAbbr: String,
        val oppScore: String,
        val vsAt: String,
        val phiWon: Boolean?,
    )

    private fun parseCompetitors(competitors: JSONArray): ParsedMatchup? {
        var phiObj: JSONObject? = null
        var oppObj: JSONObject? = null
        for (j in 0 until competitors.length()) {
            val c = competitors.optJSONObject(j) ?: continue
            val t = c.optJSONObject("team")
            val abbr = t?.optString("abbreviation").orEmpty()
            val loc = t?.optString("location").orEmpty()
            if (abbr.equals("PHI", ignoreCase = true) || loc.contains("Philadelphia", ignoreCase = true)) {
                phiObj = c
            } else {
                oppObj = c
            }
        }
        val phi = phiObj ?: return null
        val opp = oppObj ?: return null
        val vsAt = if (phi.optString("homeAway") == "home") "vs" else "@"
        val oppAbbr = opp.optJSONObject("team")?.optString("abbreviation").orEmpty().ifBlank { "OPP" }
        val phiWon = if (phi.has("winner")) phi.optBoolean("winner") else null
        return ParsedMatchup(
            phiScore = extractScore(phi),
            oppAbbr = oppAbbr,
            oppScore = extractScore(opp),
            vsAt = vsAt,
            phiWon = phiWon,
        )
    }

    private fun extractScore(comp: JSONObject): String {
        val raw = comp.opt("score") ?: return "0"
        return when (raw) {
            is JSONObject -> raw.optString("displayValue", raw.optInt("value", 0).toString())
            else -> raw.toString()
        }
    }

    private fun formatIsoLocal(iso: String): String = runCatching {
        Instant.parse(iso).atZone(ZoneId.systemDefault()).format(gameTimeFmt)
    }.getOrDefault("")

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7000
            readTimeout = 7000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "GeistCommandCenter/1.1")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode}")
            }
            return BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
