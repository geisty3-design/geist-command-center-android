package com.geist.commandcenter.network

import android.accounts.Account
import android.accounts.AccountManager
import android.content.Context
import android.net.Uri
import android.util.Base64
import com.geist.commandcenter.data.GoogleAccountEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class GoogleTaskSummary(
    val id: String,
    val taskListId: String,
    val accountEmail: String,
    val title: String,
    val notes: String,
    val dueIso: String,
    val completed: Boolean,
)

data class GmailMessageSummary(
    val id: String,
    val threadId: String,
    val accountEmail: String,
    val subject: String,
    val from: String,
    val snippet: String,
    val dateLabel: String,
)

object GoogleWorkspaceRestClient {
    const val DEFAULT_ANDROID_CLIENT_ID =
        "1060786127983-2prq4en2t2613hntap74nt1k1du98grq.apps.googleusercontent.com"
    const val REDIRECT_URI = "com.geist.commandcenter:/oauth2redirect"
    const val SYNC_FILENAME = "geist-command-center-sync.json"
    const val ANDROID_NATIVE_REFRESH_MARKER = "ANDROID_ACCOUNT_MANAGER"

    const val ANDROID_AUTH_TOKEN_TYPE =
        "oauth2:https://www.googleapis.com/auth/calendar.readonly " +
            "https://www.googleapis.com/auth/calendar.events " +
            "https://www.googleapis.com/auth/drive.file " +
            "https://www.googleapis.com/auth/gmail.readonly"

    fun resolveClientId(raw: String?): String =
        raw?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_ANDROID_CLIENT_ID

    private val SCOPES = listOf(
        "openid",
        "email",
        "profile",
        "https://www.googleapis.com/auth/calendar.readonly",
        "https://www.googleapis.com/auth/calendar.events",
        "https://www.googleapis.com/auth/drive.file",
        "https://www.googleapis.com/auth/gmail.readonly",
    ).joinToString(" ")

    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")

    fun generatePkceVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun computePkceChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun buildAuthorizationUri(
        clientId: String,
        codeChallenge: String,
        stateNonce: String,
        loginHintEmail: String? = null,
    ): Uri {
        val resolvedId = resolveClientId(clientId)
        val builder = Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
            .appendQueryParameter("client_id", resolvedId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("prompt", "select_account consent")
            .appendQueryParameter("state", stateNonce)
        if (!loginHintEmail.isNullOrBlank()) {
            builder.appendQueryParameter("login_hint", loginHintEmail.trim())
        }
        return builder.build()
    }

    fun inspectTokenRemainingSeconds(accessToken: String): Long? = runCatching {
        val encoded = URLEncoder.encode(accessToken, "UTF-8")
        val conn = (URL("https://www.googleapis.com/oauth2/v3/tokeninfo?access_token=$encoded")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        if (conn.responseCode !in 200..299) return@runCatching null
        val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        JSONObject(body).optString("expires_in", "").toLongOrNull() ?: 3000L
    }.getOrNull()

    fun exchangeAuthCodeForAccount(
        clientId: String,
        code: String,
        codeVerifier: String,
        defaultRole: String = "Personal",
    ): Result<GoogleAccountEntity> = runCatching {
        val resolvedId = resolveClientId(clientId)
        val form = mapOf(
            "client_id" to resolvedId,
            "code" to code,
            "code_verifier" to codeVerifier,
            "grant_type" to "authorization_code",
            "redirect_uri" to REDIRECT_URI,
        )
        val tokenJson = JSONObject(httpFormPost("https://oauth2.googleapis.com/token", form))
        val accessToken = tokenJson.getString("access_token")
        val refreshToken = tokenJson.optString("refresh_token", "")
        val expiresIn = tokenJson.optLong("expires_in", 3600L)
        val expiresAt = System.currentTimeMillis() + expiresIn * 1000L

        val userInfo = JSONObject(
            httpApiRequest("GET", "https://www.googleapis.com/oauth2/v3/userinfo", accessToken)
        )
        val email = userInfo.getString("email")
        val name = userInfo.optString("name", email)

        GoogleAccountEntity(
            email = email,
            displayName = name,
            roleLabel = defaultRole,
            source = "oauth",
            accessToken = accessToken,
            refreshToken = refreshToken,
            tokenExpiresAt = expiresAt,
            syncCalendar = true,
            syncDrive = true,
            syncTasks = true,
            syncGmail = true,
            addedAt = System.currentTimeMillis(),
        )
    }

    fun ensureFreshAccessToken(
        clientId: String,
        account: GoogleAccountEntity,
        context: Context? = null,
    ): GoogleAccountEntity? {
        if (account.accessToken.isBlank()) return null
        if (System.currentTimeMillis() < account.tokenExpiresAt - 60_000L) return account

        if (account.refreshToken == ANDROID_NATIVE_REFRESH_MARKER && context != null) {
            return runCatching {
                val am = AccountManager.get(context)
                am.invalidateAuthToken("com.google", account.accessToken)
                val acct = Account(account.email, "com.google")
                val freshToken = am.blockingGetAuthToken(acct, ANDROID_AUTH_TOKEN_TYPE, false)
                if (freshToken.isNullOrBlank()) {
                    null
                } else {
                    val ttlSec = inspectTokenRemainingSeconds(freshToken) ?: 3000L
                    account.copy(
                        accessToken = freshToken,
                        tokenExpiresAt = System.currentTimeMillis() + ttlSec * 1000L,
                    )
                }
            }.getOrNull()
        }

        val resolvedId = resolveClientId(clientId)
        if (account.refreshToken.isBlank() || resolvedId.isBlank()) return null

        return runCatching {
            val form = mapOf(
                "client_id" to resolvedId,
                "refresh_token" to account.refreshToken,
                "grant_type" to "refresh_token",
            )
            val json = JSONObject(httpFormPost("https://oauth2.googleapis.com/token", form))
            val newToken = json.getString("access_token")
            val expiresIn = json.optLong("expires_in", 3600L)
            account.copy(
                accessToken = newToken,
                tokenExpiresAt = System.currentTimeMillis() + expiresIn * 1000L,
            )
        }.getOrNull()
    }

    // 1. Google Calendar v3 (fetches calendars & filters out-of-purview items not mentioning Hawk Mountain, Frontier, or added by user)
    fun fetchCalendarEvents(
        account: GoogleAccountEntity,
        accessToken: String,
        onlyOwnedCalendars: Boolean = false,
        knownUserEmails: Set<String> = emptySet(),
    ): List<UnifiedGoogleEvent> =
        runCatching {
            val timeMin = URLEncoder.encode(Instant.now().minusSeconds(3600L * 24 * 90).toString(), "UTF-8")
            val timeMax = URLEncoder.encode(Instant.now().plusSeconds(3600L * 24 * 365).toString(), "UTF-8")

            data class CalTarget(val id: String, val label: String, val isOwned: Boolean)
            val calTargets = mutableListOf(CalTarget("primary", account.roleLabel, true))
            if (!onlyOwnedCalendars) {
                runCatching {
                    val calListJson = JSONObject(
                        httpApiRequest("GET", "https://www.googleapis.com/calendar/v3/users/me/calendarList?maxResults=250", accessToken)
                    )
                    val cals = calListJson.optJSONArray("items") ?: JSONArray()
                    val discovered = mutableListOf<CalTarget>()
                    for (i in 0 until cals.length()) {
                        val c = cals.optJSONObject(i) ?: continue
                        val cid = c.optString("id")
                        if (!c.optBoolean("deleted", false) && !c.optBoolean("hidden", false) && c.optBoolean("selected", true) && cid.isNotBlank()) {
                            val cName = c.optString("summaryOverride").ifBlank { c.optString("summary", account.roleLabel) }
                            val isOwned = c.optBoolean("primary", false) || c.optString("accessRole") == "owner"
                            discovered.add(CalTarget(cid, cName, isOwned))
                        }
                    }
                    if (discovered.isNotEmpty()) {
                        calTargets.clear()
                        calTargets.addAll(discovered)
                    }
                }
            }

            val zone = ZoneId.systemDefault()
            val list = mutableListOf<UnifiedGoogleEvent>()

            for ((calId, calLabel, isOwnedCal) in calTargets.take(50)) {
                runCatching {
                    val encCal = URLEncoder.encode(calId, "UTF-8")
                    val url = "https://www.googleapis.com/calendar/v3/calendars/$encCal/events?singleEvents=true&orderBy=startTime&maxResults=250&timeMin=$timeMin&timeMax=$timeMax"
                    val json = JSONObject(httpApiRequest("GET", url, accessToken))
                    val items = json.optJSONArray("items") ?: JSONArray()

                    for (i in 0 until items.length()) {
                        val ev = items.optJSONObject(i) ?: continue
                        if (ev.optString("status") == "cancelled") continue
                        val id = ev.optString("id")
                        val summary = ev.optString("summary", "").trim().ifBlank { calLabel.ifBlank { "(Calendar Event)" } }
                        val loc = ev.optString("location", "")
                        val desc = ev.optString("description", "")
                        val iCalUid = ev.optString("iCalUID", "")
                        val creatorObj = ev.optJSONObject("creator")
                        val organizerObj = ev.optJSONObject("organizer")
                        val creatorEmail = creatorObj?.optString("email").orEmpty()
                        val organizerEmail = organizerObj?.optString("email").orEmpty()
                        val isSelf = (creatorObj?.optBoolean("self", false) == true) ||
                            (organizerObj?.optBoolean("self", false) == true)
                        val syncKey = GoogleDeviceBridge.extractGeistSyncKey(desc)

                        val ownerAcct = if (calId.equals("primary", ignoreCase = true)) account.email else calId
                        val addedByUser = com.geist.commandcenter.data.CalendarPurviewFilter.computeIsAddedByUserForGoogleEvent(
                            accountEmail = account.email,
                            ownerAccount = ownerAcct,
                            isOwnedCalendar = isOwnedCal,
                            organizerEmail = organizerEmail,
                            creatorEmail = creatorEmail,
                            isOrganizerSelf = isSelf,
                            description = desc,
                            geistSyncKey = syncKey,
                            knownUserEmails = knownUserEmails,
                            uidOrSyncId = iCalUid,
                        )
                        if (!com.geist.commandcenter.data.CalendarPurviewFilter.isGoogleCalendarEventInPurview(
                                title = summary,
                                location = loc,
                                description = desc,
                                isAddedByUser = addedByUser,
                                geistSyncKey = syncKey,
                            )
                        ) {
                            continue
                        }

                        val startObj = ev.optJSONObject("start")
                        val endObj = ev.optJSONObject("end")
                        val dtStr = startObj?.optString("dateTime").orEmpty()
                        val dStr = startObj?.optString("date").orEmpty()
                        val endDtStr = endObj?.optString("dateTime").orEmpty()

                        if (dtStr.isNotBlank()) {
                            val inst = Instant.parse(dtStr)
                            val zdt = inst.atZone(zone)
                            val endMillis = runCatching { Instant.parse(endDtStr).toEpochMilli() }.getOrDefault(inst.toEpochMilli() + 3600_000L)
                            val endLbl = Instant.ofEpochMilli(endMillis).atZone(zone).toLocalTime().format(timeFmt)
                            list.add(
                                UnifiedGoogleEvent(
                                    id = "oauth-$calId-$id",
                                    accountEmail = account.email,
                                    calendarName = calLabel,
                                    title = summary,
                                    startMillis = inst.toEpochMilli(),
                                    endMillis = endMillis,
                                    dateIso = zdt.toLocalDate().toString(),
                                    timeLabel = zdt.toLocalTime().format(timeFmt),
                                    endTimeLabel = endLbl,
                                    allDay = false,
                                    location = loc,
                                    source = "oauth",
                                    geistSyncKey = syncKey,
                                    addedByUser = addedByUser,
                                )
                            )
                        } else if (dStr.isNotBlank()) {
                            val ld = LocalDate.parse(dStr)
                            val millis = ld.atStartOfDay(zone).toInstant().toEpochMilli()
                            list.add(
                                UnifiedGoogleEvent(
                                    id = "oauth-$calId-$id",
                                    accountEmail = account.email,
                                    calendarName = calLabel,
                                    title = summary,
                                    startMillis = millis,
                                    endMillis = millis + 86_400_000L,
                                    dateIso = dStr,
                                    timeLabel = "All day",
                                    endTimeLabel = "",
                                    allDay = true,
                                    location = loc,
                                    source = "oauth",
                                    geistSyncKey = syncKey,
                                    addedByUser = addedByUser,
                                )
                            )
                        }
                    }
                }
            }
            list
        }.getOrDefault(emptyList())

    /**
     * Returns true if a new event was inserted, or false if skipped because an equivalent event is already on Google Calendar.
     */
    fun pushCalendarEvent(
        accessToken: String,
        title: String,
        description: String,
        location: String,
        dateIso: String,
        startTime24: String,
        endTime24: String,
        syncKey: String = "",
        candidateNotes: String = "",
        clinicName: String? = null,
        clinicAddress: String? = null,
        badgeName: String? = null,
    ): Result<Boolean> = runCatching {
        if (com.geist.commandcenter.data.CalendarDedupeGuard.wasImportedFromGoogleCalendar(candidateNotes) ||
            com.geist.commandcenter.data.CalendarDedupeGuard.wasImportedFromGoogleCalendar(description)
        ) {
            return@runCatching false
        }

        val zone = ZoneId.systemDefault()
        val ld = LocalDate.parse(dateIso)
        val dayStartIso = URLEncoder.encode(ld.atStartOfDay(zone).toOffsetDateTime().toString(), "UTF-8")
        val dayEndIso = URLEncoder.encode(ld.plusDays(1).atStartOfDay(zone).toOffsetDateTime().toString(), "UTF-8")

        // Check primary calendar on that date before creating any new event
        val existingOnDay = mutableListOf<UnifiedGoogleEvent>()
        runCatching {
            val checkUrl = "https://www.googleapis.com/calendar/v3/calendars/primary/events?singleEvents=true&maxResults=100&timeMin=$dayStartIso&timeMax=$dayEndIso"
            val json = JSONObject(httpApiRequest("GET", checkUrl, accessToken))
            val items = json.optJSONArray("items") ?: JSONArray()
            for (i in 0 until items.length()) {
                val ev = items.optJSONObject(i) ?: continue
                if (ev.optString("status") == "cancelled") continue
                val desc = ev.optString("description", "")
                existingOnDay.add(
                    UnifiedGoogleEvent(
                        id = ev.optString("id"),
                        accountEmail = "",
                        calendarName = "Primary",
                        title = ev.optString("summary", ""),
                        startMillis = 0L,
                        endMillis = 0L,
                        dateIso = dateIso,
                        timeLabel = "",
                        location = ev.optString("location", ""),
                        source = "oauth",
                        geistSyncKey = GoogleDeviceBridge.extractGeistSyncKey(desc),
                    )
                )
            }
        }

        if (com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                existingEvents = existingOnDay,
                dateIso = dateIso,
                candidateTitle = title,
                syncKey = syncKey,
                candidateNotes = candidateNotes,
                clinicName = clinicName,
                clinicAddress = clinicAddress,
                badgeName = badgeName,
            )
        ) {
            return@runCatching false
        }

        val sTime = runCatching { LocalTime.parse(startTime24) }.getOrDefault(LocalTime.of(8, 0))
        val eTime = runCatching { LocalTime.parse(endTime24) }.getOrDefault(sTime.plusHours(1))
        val startIso = ld.atTime(sTime).atZone(zone).toOffsetDateTime().toString()
        val endIso = ld.atTime(eTime).atZone(zone).toOffsetDateTime().toString()

        val taggedDesc = if (syncKey.isNotBlank() && !description.contains("[GEIST_ID:")) {
            "${description.trim()}\n\n[GEIST_ID:$syncKey]".trim()
        } else {
            description
        }

        val body = JSONObject().apply {
            put("summary", title)
            put("description", taggedDesc)
            put("location", location)
            put("start", JSONObject().put("dateTime", startIso))
            put("end", JSONObject().put("dateTime", endIso))
        }
        httpApiRequest(
            "POST",
            "https://www.googleapis.com/calendar/v3/calendars/primary/events",
            accessToken,
            body.toString(),
        )
        true
    }

    fun purgeAllGeistAddedEventsFromOAuthCalendar(accessToken: String): Int {
        var deleted = 0
        runCatching {
            val listJson = JSONObject(
                httpApiRequest(
                    "GET",
                    "https://www.googleapis.com/calendar/v3/users/me/calendarList?maxResults=50",
                    accessToken,
                )
            )
            val cals = listJson.optJSONArray("items") ?: JSONArray()
            val calIds = mutableListOf("primary")
            for (i in 0 until cals.length()) {
                val c = cals.optJSONObject(i) ?: continue
                val role = c.optString("accessRole", "")
                val id = c.optString("id", "")
                if (id.isNotBlank() && (role == "owner" || role == "writer") && id !in calIds) {
                    calIds.add(id)
                }
            }
            for (calId in calIds) {
                val encCal = java.net.URLEncoder.encode(calId, "UTF-8")
                val evJson = runCatching {
                    JSONObject(
                        httpApiRequest(
                            "GET",
                            "https://www.googleapis.com/calendar/v3/calendars/$encCal/events?q=%5BGEIST_ID%3A&maxResults=250",
                            accessToken,
                        )
                    )
                }.getOrNull() ?: continue
                val items = evJson.optJSONArray("items") ?: continue
                for (j in 0 until items.length()) {
                    val ev = items.optJSONObject(j) ?: continue
                    val evId = ev.optString("id", "")
                    val desc = ev.optString("description", "")
                    if (evId.isNotBlank() && (desc.contains("[GEIST_ID:") || desc.contains("Synced from Geist Command Center"))) {
                        val encEv = java.net.URLEncoder.encode(evId, "UTF-8")
                        runCatching {
                            httpApiRequest(
                                "DELETE",
                                "https://www.googleapis.com/calendar/v3/calendars/$encCal/events/$encEv",
                                accessToken,
                            )
                            deleted++
                        }
                    }
                }
            }
        }
        return deleted
    }

    // 2. Google Tasks v1
    fun fetchOpenTasks(account: GoogleAccountEntity, accessToken: String): List<GoogleTaskSummary> =
        runCatching {
            val url = "https://tasks.googleapis.com/tasks/v1/lists/@default/tasks?showCompleted=false&maxResults=25"
            val json = JSONObject(httpApiRequest("GET", url, accessToken))
            val items = json.optJSONArray("items") ?: JSONArray()
            val list = mutableListOf<GoogleTaskSummary>()
            for (i in 0 until items.length()) {
                val t = items.optJSONObject(i) ?: continue
                val title = t.optString("title").trim()
                if (title.isEmpty()) continue
                list.add(
                    GoogleTaskSummary(
                        id = t.optString("id"),
                        taskListId = "@default",
                        accountEmail = account.email,
                        title = title,
                        notes = t.optString("notes", ""),
                        dueIso = t.optString("due", "").take(10),
                        completed = t.optString("status") == "completed",
                    )
                )
            }
            list
        }.getOrDefault(emptyList())

    fun createGoogleTask(accessToken: String, title: String, notes: String, dueDateIso: String): Result<Unit> =
        runCatching {
            val body = JSONObject().apply {
                put("title", title)
                if (notes.isNotBlank()) put("notes", notes)
                if (dueDateIso.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                    put("due", "${dueDateIso}T12:00:00.000Z")
                }
            }
            httpApiRequest(
                "POST",
                "https://tasks.googleapis.com/tasks/v1/lists/@default/tasks",
                accessToken,
                body.toString(),
            )
        }

    fun completeGoogleTask(accessToken: String, taskId: String): Result<Unit> = runCatching {
        val body = JSONObject().put("status", "completed")
        httpApiRequest(
            "PATCH",
            "https://tasks.googleapis.com/tasks/v1/lists/@default/tasks/$taskId",
            accessToken,
            body.toString(),
        )
    }

    // 3. Gmail v1 (Unread & Starred Triage across Accounts)
    fun fetchRecentGmailThreads(account: GoogleAccountEntity, accessToken: String): List<GmailMessageSummary> =
        runCatching {
            val q = URLEncoder.encode("is:unread OR is:starred", "UTF-8")
            val listUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=6&q=$q"
            val listJson = JSONObject(httpApiRequest("GET", listUrl, accessToken))
            val messages = listJson.optJSONArray("messages") ?: JSONArray()
            val results = mutableListOf<GmailMessageSummary>()

            for (i in 0 until messages.length()) {
                val mRef = messages.optJSONObject(i) ?: continue
                val msgId = mRef.optString("id")
                val detailUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages/$msgId?format=metadata&metadataHeaders=Subject&metadataHeaders=From&metadataHeaders=Date"
                val detail = JSONObject(httpApiRequest("GET", detailUrl, accessToken))
                val headers = detail.optJSONObject("payload")?.optJSONArray("headers") ?: JSONArray()
                var subject = "(No subject)"
                var from = ""
                var dateLbl = ""
                for (h in 0 until headers.length()) {
                    val hdr = headers.optJSONObject(h) ?: continue
                    when (hdr.optString("name")) {
                        "Subject" -> subject = hdr.optString("value", subject)
                        "From" -> from = hdr.optString("value").substringBefore("<").trim().trim('"')
                        "Date" -> dateLbl = hdr.optString("value").take(16)
                    }
                }
                results.add(
                    GmailMessageSummary(
                        id = msgId,
                        threadId = detail.optString("threadId", msgId),
                        accountEmail = account.email,
                        subject = subject,
                        from = from,
                        snippet = detail.optString("snippet", ""),
                        dateLabel = dateLbl,
                    )
                )
            }
            results
        }.getOrDefault(emptyList())

    // 4. Google Drive v3 Cloud Backup & Pull (Personal Full Vault + Shared Family Board)
    const val FAMILY_SYNC_FILENAME = "geist-family-shared.json"

    fun uploadSyncBackupToDrive(accessToken: String, jsonPayload: String): Result<String> =
        uploadNamedJsonToDrive(accessToken, SYNC_FILENAME, jsonPayload)

    fun downloadSyncBackupFromDrive(accessToken: String): Result<String> =
        downloadNamedJsonFromDrive(accessToken, SYNC_FILENAME)

    fun uploadNamedJsonToDrive(
        accessToken: String,
        filename: String,
        jsonPayload: String,
    ): Result<String> = runCatching {
        val existingId = findDriveFileIdByName(accessToken, filename)
        if (existingId != null) {
            httpApiRequest(
                method = "PATCH",
                urlStr = "https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media",
                accessToken = accessToken,
                body = jsonPayload,
                contentType = "application/json; charset=UTF-8",
            )
            existingId
        } else {
            val boundary = "geist_sync_${System.currentTimeMillis()}"
            val metadata = JSONObject()
                .put("name", filename)
                .put("mimeType", "application/json")
                .toString()
            val multipart = buildString {
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadata).append("\r\n")
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(jsonPayload).append("\r\n")
                append("--$boundary--")
            }
            val res = JSONObject(
                httpApiRequest(
                    method = "POST",
                    urlStr = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart",
                    accessToken = accessToken,
                    body = multipart,
                    contentType = "multipart/related; boundary=$boundary",
                )
            )
            res.optString("id")
        }
    }

    fun downloadNamedJsonFromDrive(accessToken: String, filename: String): Result<String> = runCatching {
        val fileId = findDriveFileIdByName(accessToken, filename)
            ?: throw IllegalStateException("No $filename found yet in this Google Drive account.")
        httpApiRequest(
            method = "GET",
            urlStr = "https://www.googleapis.com/drive/v3/files/$fileId?alt=media",
            accessToken = accessToken,
        )
    }

    private fun findDriveFileIdByName(accessToken: String, filename: String): String? {
        val q = URLEncoder.encode("name='$filename' and trashed=false", "UTF-8")
        val url = "https://www.googleapis.com/drive/v3/files?q=$q&spaces=drive&fields=files(id,name,modifiedTime)&pageSize=1"
        val json = JSONObject(httpApiRequest("GET", url, accessToken))
        val files = json.optJSONArray("files") ?: return null
        return if (files.length() > 0) files.optJSONObject(0)?.optString("id") else null
    }

    private fun httpFormPost(urlStr: String, params: Map<String, String>): String {
        val encoded = params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }
        try {
            OutputStreamWriter(conn.outputStream).use { it.write(encoded) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("OAuth error (${conn.responseCode}): $text")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun httpApiRequest(
        method: String,
        urlStr: String,
        accessToken: String,
        body: String? = null,
        contentType: String = "application/json; charset=UTF-8",
    ): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            if (method == "PATCH") {
                requestMethod = "POST"
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else {
                requestMethod = method
            }
            connectTimeout = 9000
            readTimeout = 9000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
            }
        }
        try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Google API HTTP $code: ${resp.take(160)}")
            }
            return resp
        } finally {
            conn.disconnect()
        }
    }
}
