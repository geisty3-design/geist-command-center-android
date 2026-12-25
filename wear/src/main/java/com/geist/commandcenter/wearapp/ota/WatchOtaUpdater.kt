package com.geist.commandcenter.wearapp.ota

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.geist.commandcenter.wearapp.BuildConfig
import com.geist.commandcenter.wearapp.WatchMainActivity
import com.geist.commandcenter.wearapp.store.WatchLocalStore
import com.geist.commandcenter.wearapp.sync.WatchLanClient
import com.geist.commandcenter.wearapp.sync.WatchPlatformBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class WatchOtaUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val installing: Boolean = false,
    val downloadProgress: Int = 0,
    val latestVersion: String = "",
    val downloadUrl: String = "",
    val sourceLabel: String = "", // "Phone Wi-Fi Relay" | "GitHub OTA"
    val isNewerAvailable: Boolean = false,
    val needsInstallPermission: Boolean = false,
    val statusText: String = "v${BuildConfig.VERSION_NAME} · Built-in Wrist OTA Ready",
)

object WatchOtaUpdater {
    const val DEFAULT_REPO_SLUG = "geisty3-design/geist-command-center-android"
    const val ACTION_INSTALL_COMMIT = "com.geist.commandcenter.watch.ACTION_OTA_INSTALL_COMMIT"
    private const val PREFS_OTA = "geist_watch_ota_prefs"
    private const val KEY_LAST_AUTO_CHECK_MS = "last_auto_check_ms"
    private const val AUTO_CHECK_INTERVAL_MS = 30 * 60_000L // 30 minutes

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(WatchOtaUiState())
    val state: StateFlow<WatchOtaUiState> = _state.asStateFlow()

    fun isRemoteVersionNewer(remote: String, current: String): Boolean {
        val cleanRemote = remote.trim().removePrefix("v").removePrefix("V")
        val cleanCurrent = current.trim().removePrefix("v").removePrefix("V")
        if (cleanRemote.isBlank()) return false
        val rParts = cleanRemote.split(".", "-").mapNotNull { it.toIntOrNull() }
        val cParts = cleanCurrent.split(".", "-").mapNotNull { it.toIntOrNull() }
        if (rParts.isEmpty()) return false
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    /**
     * Pure-Kotlin parser (zero org.json dependency so 100% JVM JUnit testable!).
     * Extracts (cleanVersion, watchApkDownloadUrl) from GitHub Releases `/releases/latest` JSON.
     */
    fun extractWatchApkUrlFromReleaseJson(
        releaseJson: String,
        repoSlug: String = DEFAULT_REPO_SLUG,
    ): Pair<String, String> {
        val tagMatch = Regex("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").find(releaseJson)
        val tagName = tagMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val versionClean = tagName.removePrefix("v").removePrefix("V").trim()

        val urlMatches = Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.apk)\"", RegexOption.IGNORE_CASE)
            .findAll(releaseJson)
            .map { it.groupValues[1] }
            .toList()

        var watchUrl = urlMatches.firstOrNull { url ->
            val fileName = url.substringAfterLast('/')
            fileName.contains("watch", ignoreCase = true) || fileName.contains("wear", ignoreCase = true)
        }.orEmpty()

        if (watchUrl.isBlank() && tagName.isNotBlank() && repoSlug.isNotBlank()) {
            watchUrl = "https://github.com/$repoSlug/releases/download/$tagName/Watch-GeistCommandCenter-PixelWatch4.apk"
        }
        return versionClean to watchUrl
    }

    /**
     * Pure-Kotlin parser for Phone Wi-Fi Relay `/geist/watch-ota-meta` JSON.
     */
    fun parsePhoneRelayMetaJson(metaJson: String, phoneIp: String): Pair<String, String>? {
        if (phoneIp.isBlank() || metaJson.isBlank()) return null
        val staged = Regex("\"staged\"\\s*:\\s*(true|false)").find(metaJson)?.groupValues?.getOrNull(1) == "true"
        if (!staged) return null
        val ver = Regex("\"version\"\\s*:\\s*\"([^\"]+)\"").find(metaJson)?.groupValues?.getOrNull(1)
            ?.trim()?.removePrefix("v")?.removePrefix("V").orEmpty()
        if (ver.isBlank()) return null
        return ver to "http://$phoneIp:19508/geist/watch-latest.apk"
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openUnknownSourcesPermissionScreen(context: Context): Boolean {
        val specific = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(specific); true }.getOrDefault(false)) {
            return true
        }
        val generic = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(generic); true }.getOrDefault(false)
    }

    fun refreshPermissionFlag(context: Context) {
        val allowed = canInstallPackages(context)
        val cur = _state.value
        if (cur.needsInstallPermission != !allowed) {
            _state.value = cur.copy(
                needsInstallPermission = !allowed,
                statusText = if (allowed && cur.isNewerAvailable) {
                    "Ready · Tap Install v${cur.latestVersion}"
                } else {
                    cur.statusText
                },
            )
        }
    }

    fun autoCheckOnLaunchIfDue(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_OTA, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong(KEY_LAST_AUTO_CHECK_MS, 0L)
        if (now - last < AUTO_CHECK_INTERVAL_MS && _state.value.latestVersion.isNotBlank()) return
        prefs.edit().putLong(KEY_LAST_AUTO_CHECK_MS, now).apply()
        checkForUpdateAsync(appCtx, silent = true)
    }

    fun checkForUpdateAsync(context: Context, silent: Boolean = false) {
        val appCtx = context.applicationContext
        if (_state.value.checking || _state.value.downloading) return
        _state.value = _state.value.copy(
            checking = true,
            needsInstallPermission = !canInstallPackages(appCtx),
            statusText = if (silent) _state.value.statusText else "Checking GitHub & Pixel Relay…",
        )

        ioScope.launch {
            val currentVer = BuildConfig.VERSION_NAME

            // 1. Fast check against paired Pixel phone Wi-Fi LAN relay (port 19508)
            val lanRelay = checkPhoneLanRelay(appCtx)
            if (lanRelay != null && isRemoteVersionNewer(lanRelay.first, currentVer)) {
                _state.value = _state.value.copy(
                    checking = false,
                    latestVersion = lanRelay.first,
                    downloadUrl = lanRelay.second,
                    sourceLabel = "Phone Wi-Fi Relay",
                    isNewerAvailable = true,
                    needsInstallPermission = !canInstallPackages(appCtx),
                    statusText = "Update v${lanRelay.first} ready via Pixel Wi-Fi!",
                )
                return@launch
            }

            // 2. Direct standalone GitHub Releases HTTPS check from Pixel Watch 4
            val ghResult = runCatching {
                val apiUrl = "https://api.github.com/repos/$DEFAULT_REPO_SLUG/releases/latest"
                val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "GeistWatch-WearOS/$currentVer")
                }
                try {
                    if (conn.responseCode !in 200..299) {
                        throw IllegalStateException("HTTP ${conn.responseCode}")
                    }
                    val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                    extractWatchApkUrlFromReleaseJson(body, DEFAULT_REPO_SLUG)
                } finally {
                    conn.disconnect()
                }
            }

            ghResult.fold(
                onSuccess = { (remoteVer, apkUrl) ->
                    val newer = isRemoteVersionNewer(remoteVer, currentVer) && apkUrl.isNotBlank()
                    val useRelay = newer && lanRelay != null && lanRelay.first == remoteVer
                    val finalUrl = if (useRelay) lanRelay!!.second else apkUrl
                    val finalSource = if (useRelay) "Phone Wi-Fi Relay" else "GitHub OTA"
                    _state.value = _state.value.copy(
                        checking = false,
                        latestVersion = remoteVer,
                        downloadUrl = finalUrl,
                        sourceLabel = finalSource,
                        isNewerAvailable = newer,
                        needsInstallPermission = !canInstallPackages(appCtx),
                        statusText = if (newer) {
                            "Update v$remoteVer ready ($finalSource)"
                        } else {
                            "Up to date (v$currentVer)"
                        },
                    )
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        checking = false,
                        statusText = if (silent) {
                            "v$currentVer · Wrist OTA Ready"
                        } else {
                            "Offline (${err.message ?: "check Wi-Fi/BT"})"
                        },
                    )
                },
            )
        }
    }

    private fun checkPhoneLanRelay(context: Context): Pair<String, String>? {
        val ip = WatchLanClient.getSavedPhoneIp(context)
        if (ip.isBlank()) return null
        return runCatching {
            val conn = (URL("http://$ip:19508/geist/watch-ota-meta").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 900
                readTimeout = 1800
            }
            try {
                if (conn.responseCode != 200) return null
                val raw = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                parsePhoneRelayMetaJson(raw, ip)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun downloadAndInstallOnWrist(context: Context) {
        val appCtx = context.applicationContext
        val cur = _state.value
        if (cur.downloading || cur.installing) return

        if (!canInstallPackages(appCtx)) {
            val opened = openUnknownSourcesPermissionScreen(appCtx)
            _state.value = cur.copy(
                needsInstallPermission = true,
                statusText = if (opened) {
                    "Allow 'Install unknown apps', then tap Install"
                } else {
                    "Enable Unknown Apps in Watch Settings first"
                },
            )
            return
        }

        val targetUrl = cur.downloadUrl
        if (targetUrl.isBlank()) {
            checkForUpdateAsync(appCtx, silent = false)
            return
        }

        _state.value = cur.copy(
            downloading = true,
            installing = false,
            downloadProgress = 2,
            statusText = "Downloading v${cur.latestVersion} (2%)…",
        )

        ioScope.launch {
            val downloadResult = runCatching {
                val otaDir = File(appCtx.cacheDir, "watch_ota").apply { mkdirs() }
                val apkFile = File(otaDir, "Watch-GeistCommandCenter-ota.apk")
                val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 12_000
                    readTimeout = 25_000
                    setRequestProperty("User-Agent", "GeistWatch-WearOS-Updater/${BuildConfig.VERSION_NAME}")
                }
                try {
                    if (conn.responseCode !in 200..299) {
                        throw IllegalStateException("Download HTTP ${conn.responseCode}")
                    }
                    val total = conn.contentLengthLong
                    var downloaded = 0L
                    conn.inputStream.use { input ->
                        FileOutputStream(apkFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val r = input.read(buf)
                                if (r <= 0) break
                                output.write(buf, 0, r)
                                downloaded += r
                                if (total > 0) {
                                    val pct = ((downloaded * 100L) / total).toInt().coerceIn(2, 99)
                                    if (pct != _state.value.downloadProgress) {
                                        _state.value = _state.value.copy(
                                            downloadProgress = pct,
                                            statusText = "Downloading v${cur.latestVersion} ($pct%)…",
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (apkFile.length() < 50_000L) {
                        throw IllegalStateException("Downloaded APK incomplete")
                    }
                    apkFile
                } finally {
                    conn.disconnect()
                }
            }

            downloadResult.fold(
                onSuccess = { apkFile ->
                    _state.value = _state.value.copy(
                        downloading = false,
                        installing = true,
                        downloadProgress = 100,
                        statusText = "Installing v${cur.latestVersion} on Watch…",
                    )
                    commitPackageInstallerSession(appCtx, apkFile)
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        downloading = false,
                        installing = false,
                        downloadProgress = 0,
                        statusText = "Download failed: ${err.message ?: "check Watch Wi-Fi"}",
                    )
                },
            )
        }
    }

    private fun commitPackageInstallerSession(context: Context, apkFile: File) {
        runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }

            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                FileInputStream(apkFile).use { input ->
                    session.openWrite("geist_watch_ota.apk", 0, apkFile.length()).use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = input.read(buf)
                            if (r <= 0) break
                            out.write(buf, 0, r)
                        }
                        session.fsync(out)
                    }
                }

                val callbackIntent = Intent(context, WatchOtaInstallReceiver::class.java).apply {
                    action = ACTION_INSTALL_COMMIT
                    setPackage(context.packageName)
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                session.commit(pendingIntent.intentSender)
            }
        }.onFailure { err ->
            _state.value = _state.value.copy(
                installing = false,
                statusText = "Install error: ${err.message ?: "session failed"}",
            )
        }
    }

    internal fun onInstallerStatusCallback(status: Int, message: String) {
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                _state.value = _state.value.copy(
                    installing = true,
                    statusText = "Tap Confirm on Watch prompt…",
                )
            }
            PackageInstaller.STATUS_SUCCESS -> {
                _state.value = _state.value.copy(
                    installing = false,
                    isNewerAvailable = false,
                    statusText = "✓ Watch updated! Reopening…",
                )
            }
            else -> {
                val clean = message.ifBlank { "Installer code $status" }
                _state.value = _state.value.copy(
                    installing = false,
                    statusText = "Install stopped: $clean",
                )
            }
        }
    }
}

class WatchOtaInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appCtx = context.applicationContext
        val action = intent?.action.orEmpty()
        if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            runCatching {
                WatchLocalStore.ensureLoaded(appCtx)
                WatchPlatformBridge.refreshWatchSurfaces(appCtx, WatchLocalStore.snapshot.value)
            }
            return
        }
        if (action != WatchOtaUpdater.ACTION_INSTALL_COMMIT) return

        val status = intent?.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            ?: PackageInstaller.STATUS_FAILURE
        val statusMsg = intent?.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent?.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent?.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            WatchOtaUpdater.onInstallerStatusCallback(status, statusMsg)
            if (confirmIntent != null) {
                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(confirmIntent) }
            }
            return
        }

        WatchOtaUpdater.onInstallerStatusCallback(status, statusMsg)
        if (status == PackageInstaller.STATUS_SUCCESS) {
            runCatching {
                WatchLocalStore.ensureLoaded(appCtx)
                WatchPlatformBridge.refreshWatchSurfaces(appCtx, WatchLocalStore.snapshot.value)
            }
            val relaunch = Intent(context, WatchMainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            runCatching { context.startActivity(relaunch) }
        }
    }
}
