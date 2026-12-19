package com.geist.commandcenter.wearapp.sync

import android.content.Context
import com.geist.commandcenter.wearapp.model.WatchActionCommand
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL

object WatchLanClient {
    private const val PREFS = "geist_watch_lan_prefs"
    private const val KEY_PHONE_IP = "paired_phone_ip"
    private const val PORT = 19508

    fun getSavedPhoneIp(context: Context): String =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PHONE_IP, "").orEmpty()

    private fun savePhoneIp(context: Context, ip: String) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PHONE_IP, ip)
            .apply()
    }

    private fun detectWatchSubnetPrefix(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return ""
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback) continue
                for (addr in nif.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return ip.substringBeforeLast(".") + "."
                        }
                    }
                }
            }
            ""
        }.getOrDefault("")
    }

    private fun fetchSnapshotFromIp(ip: String): String? {
        if (ip.isBlank()) return null
        return runCatching {
            val conn = (URL("http://$ip:$PORT/geist/snapshot").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 900
                readTimeout = 2000
            }
            try {
                if (conn.responseCode == 200 && conn.getHeaderField("X-Geist-Bridge") == "1") {
                    BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun postCommandToIp(ip: String, commandJson: String): String? {
        if (ip.isBlank()) return null
        return runCatching {
            val bytes = commandJson.toByteArray(Charsets.UTF_8)
            val conn = (URL("http://$ip:$PORT/geist/command").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 1000
                readTimeout = 2500
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setFixedLengthStreamingMode(bytes.size)
            }
            try {
                conn.outputStream.use { it.write(bytes) }
                if (conn.responseCode == 200 && conn.getHeaderField("X-Geist-Bridge") == "1") {
                    BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private suspend fun discoverPhoneIpOnSubnet(context: Context): String? = coroutineScope {
        val prefix = detectWatchSubnetPrefix()
        if (prefix.isBlank()) return@coroutineScope null
        val gate = Semaphore(32)
        val jobs = (1..254).map { host ->
            async {
                gate.withPermit {
                    val candidate = "$prefix$host"
                    val open = runCatching {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(candidate, PORT), 180)
                            true
                        }
                    }.getOrDefault(false)
                    if (open && fetchSnapshotFromIp(candidate) != null) candidate else null
                }
            }
        }
        val found = jobs.awaitAll().firstOrNull { it != null }
        if (found != null) {
            savePhoneIp(context, found)
        }
        found
    }

    suspend fun pullSnapshotAuto(context: Context): String? {
        val saved = getSavedPhoneIp(context)
        if (saved.isNotBlank()) {
            fetchSnapshotFromIp(saved)?.let { return it }
        }
        val discovered = discoverPhoneIpOnSubnet(context) ?: return null
        return fetchSnapshotFromIp(discovered)
    }

    suspend fun sendCommandAuto(context: Context, command: WatchActionCommand): String? {
        val json = command.toJson()
        val saved = getSavedPhoneIp(context)
        if (saved.isNotBlank()) {
            postCommandToIp(saved, json)?.let { return it }
        }
        val discovered = discoverPhoneIpOnSubnet(context) ?: return null
        return postCommandToIp(discovered, json)
    }
}
