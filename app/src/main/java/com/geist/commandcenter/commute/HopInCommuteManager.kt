package com.geist.commandcenter.commute

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.geist.commandcenter.MainActivity
import com.geist.commandcenter.R
import com.geist.commandcenter.autopilot.GeistAlarmReceiver
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.HeadingHomeEtaBuilder
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.WeeklyGuardrails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

data class HopInBriefingSnapshot(
    val isHeadingHome: Boolean,
    val clinic: ClinicEntity?,
    val todayShift: ShiftEntity?,
    val activeEntry: TimeEntryEntity?,
    val headline: String,
    val spokenScript: String,
    val mapsNavigationUri: String,
    val alyssaEtaSmsBody: String,
)

object HopInCommuteManager {
    const val HOP_IN_URI = "com.geist.commandcenter://hop-in"
    private const val HOP_IN_NOTIF_ID = 19509
    private var ttsInstance: TextToSpeech? = null

    fun buildSnapshot(
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        settings: Map<String, String>,
        forceHeadingHome: Boolean = false,
    ): HopInBriefingSnapshot {
        val today = LocalDate.now()
        val todayIso = today.toString()
        val now = LocalTime.now()
        val clinicMap = clinics.associateBy { it.id }
        val activeEntry = timeEntries.firstOrNull { it.isActive }
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val activeOrShiftClinic = when {
            activeEntry != null && activeEntry.clinicId != "admin" -> clinicMap[activeEntry.clinicId]
            todayShift != null -> clinicMap[todayShift.clinicId]
            else -> clinicMap["exeter"] ?: clinics.firstOrNull()
        }

        val isAfternoonReturn = forceHeadingHome || (activeEntry != null && now.hour >= 14) || (todayShift != null && now.hour >= 15)
        val guardrail = WeeklyGuardrails.ruleFor(today.dayOfWeek)
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        val navDestination = if (isAfternoonReturn) {
            "Birdsboro, PA 19508"
        } else {
            activeOrShiftClinic?.address?.ifBlank { "Dermatology Partners ${activeOrShiftClinic.name}" }
                ?: "Birdsboro, PA 19508"
        }
        val mapsUri = "google.navigation:q=${Uri.encode(navDestination)}"

        val driveMins = activeOrShiftClinic?.estDriveMinutes ?: 25
        val clinicName = activeOrShiftClinic?.name ?: "Clinic"
        val etaSms = HeadingHomeEtaBuilder.build(activeOrShiftClinic, now).smsBody

        val headline: String
        val script: String
        if (isAfternoonReturn) {
            val arrivalStr = now.plusMinutes(driveMins.toLong())
                .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a"))
            headline = "Heading Home to Birdsboro (19508) · ETA $arrivalStr"
            script = "Kia Hop-In Mode ready. Heading home from $clinicName to Birdsboro, about $driveMins minutes, arriving around $arrivalStr. Tonight's rhythm is ${guardrail.label}."
        } else if (todayShift != null && activeOrShiftClinic != null) {
            val payout = CommuteMath.formatUsd(
                CommuteMath.reimbursementDollars(todayShift.roundTripMiles, deduct, rate, todayShift.clinicId)
            )
            val reimbNote = if (CommuteMath.isClinicReimbursable(todayShift.clinicId)) {
                "Reimbursement estimate $payout."
            } else {
                "Local home-office rule, full ${todayShift.roundTripMiles} miles tracked on your Kia Soul."
            }
            headline = "$clinicName · Leave by ${CommuteMath.formatTime12h(todayShift.leaveBy)} (~${driveMins}m)"
            script = "Good morning Chad. Today's clinic is $clinicName, starting at ${CommuteMath.formatTime12h(todayShift.startTime)}. Leave Birdsboro by ${CommuteMath.formatTime12h(todayShift.leaveBy)}, drive time about $driveMins minutes via ${activeOrShiftClinic.routeNote}. $reimbNote Today's Scouting guardrail is ${guardrail.label}."
        } else {
            headline = "No Clinic Shift Logged Today · ${guardrail.shortLabel}"
            script = "Kia Hop-In Mode ready. You have no clinic shift logged for today. Today's Scouting rhythm is ${guardrail.label}."
        }

        return HopInBriefingSnapshot(
            isHeadingHome = isAfternoonReturn,
            clinic = activeOrShiftClinic,
            todayShift = todayShift,
            activeEntry = activeEntry,
            headline = headline,
            spokenScript = script,
            mapsNavigationUri = mapsUri,
            alyssaEtaSmsBody = etaSms,
        )
    }

    fun speakBriefing(context: Context, script: String) {
        val appCtx = context.applicationContext
        runCatching {
            ttsInstance?.stop()
            ttsInstance?.shutdown()
            var localTts: TextToSpeech? = null
            localTts = TextToSpeech(appCtx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    localTts?.language = Locale.US
                    localTts?.setSpeechRate(1.02f)
                    localTts?.speak(script, TextToSpeech.QUEUE_FLUSH, null, "geist_hop_in_briefing")
                }
            }
            ttsInstance = localTts
        }
    }

    fun stopSpeaking() {
        runCatching {
            ttsInstance?.stop()
        }
    }

    fun launchTurnByTurnMaps(context: Context, mapsNavigationUri: String) {
        runCatching {
            val mapsIntent = Intent(Intent.ACTION_VIEW, Uri.parse(mapsNavigationUri)).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (mapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapsIntent)
            } else {
                val fallback = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/maps/dir/?api=1&origin=${Uri.encode("Birdsboro, PA 19508")}&destination=${Uri.encode(mapsNavigationUri.removePrefix("google.navigation:q="))}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(fallback)
            }
        }
    }

    fun launchAlyssaEtaSms(context: Context, phone: String, body: String) {
        runCatching {
            val smsUri = if (phone.isNotBlank()) Uri.parse("smsto:${Uri.encode(phone)}") else Uri.parse("smsto:")
            val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Arms the Pixel NFC antenna to write `com.geist.commandcenter://hop-in` onto a blank dashboard NFC sticker.
     */
    fun armNfcStickerWriter(
        activity: Activity,
        onResult: (Boolean, String) -> Unit,
    ): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: run {
            onResult(false, "NFC is not available on this device.")
            return false
        }
        if (!adapter.isEnabled) {
            onResult(false, "Turn on NFC in Pixel Settings first, then tap Write Sticker again.")
            return false
        }

        val record = NdefRecord.createUri(HOP_IN_URI)
        val message = NdefMessage(arrayOf(record))

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V

        adapter.enableReaderMode(
            activity,
            { tag ->
                val result: Pair<Boolean, String> = runCatching {
                    val ndef = Ndef.get(tag)
                    if (ndef != null) {
                        ndef.connect()
                        if (!ndef.isWritable) {
                            ndef.close()
                            false to "This NFC sticker is read-only."
                        } else if (ndef.maxSize < message.toByteArray().size) {
                            ndef.close()
                            false to "NFC sticker capacity is too small."
                        } else {
                            ndef.writeNdefMessage(message)
                            ndef.close()
                            true to "Kia Dashboard NFC Sticker programmed! Tap your Pixel to it anytime to launch Hop-In Commute Mode."
                        }
                    } else {
                        val formatable = NdefFormatable.get(tag)
                        if (formatable != null) {
                            formatable.connect()
                            formatable.format(message)
                            formatable.close()
                            true to "Formatted & programmed Kia Dashboard NFC Sticker!"
                        } else {
                            false to "Tag does not support NDEF."
                        }
                    }
                }.getOrElse { e ->
                    false to "NFC write interrupted (${e.localizedMessage ?: "hold phone steady for 1 second"})."
                }

                activity.runOnUiThread {
                    runCatching { adapter.disableReaderMode(activity) }
                    onResult(result.first, result.second)
                }
            },
            flags,
            null,
        )
        return true
    }

    fun cancelNfcStickerWriter(activity: Activity) {
        runCatching {
            NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
        }
    }

    fun postHopInHeadsUpNotification(
        context: Context,
        deviceName: String,
        snapshot: HopInBriefingSnapshot,
    ) {
        GeistNotificationScheduler.ensureChannels(context)
        if (!GeistNotificationScheduler.hasNotificationPermission(context)) return

        val openHopInIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(HOP_IN_URI)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            9501,
            openHopInIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse(snapshot.mapsNavigationUri)).apply {
            setPackage("com.google.android.apps.maps")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val navPi = PendingIntent.getActivity(
            context,
            9502,
            navIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, GeistNotificationScheduler.CHANNEL_COMMUTE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("🚗 $deviceName Connected · Hop-In Ready")
            .setContentText(snapshot.headline)
            .setStyle(NotificationCompat.BigTextStyle().bigText(snapshot.spokenScript))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, if (snapshot.isHeadingHome) "Route Home" else "Start Route", navPi)
            .addAction(0, "Hop-In Card", openPi)

        if (snapshot.activeEntry == null && snapshot.clinic != null && !snapshot.isHeadingHome) {
            val clockInIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                action = GeistNotificationScheduler.ACTION_CLOCK_IN
                putExtra("clinicId", snapshot.clinic.id)
            }
            val clockPi = PendingIntent.getBroadcast(
                context,
                9503,
                clockInIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Clock In", clockPi)
        } else if (snapshot.activeEntry != null && snapshot.activeEntry.isActive) {
            val clockOutIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                action = GeistNotificationScheduler.ACTION_CLOCK_OUT
                putExtra("entryId", snapshot.activeEntry.id)
            }
            val clockOutPi = PendingIntent.getBroadcast(
                context,
                9504,
                clockOutIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Clock Out & Link Miles", clockOutPi)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(HOP_IN_NOTIF_ID, builder.build())
        }
    }
}

/**
 * BroadcastReceiver that automatically detects when your Pixel connects to OR disconnects from
 * your 2023 Kia Soul (or Alyssa's 2016 Kia Soul) Bluetooth:
 * - On ACL_CONNECTED: starts hands-free Foreground GPS Route & Mileage Intake + surfaces Hop-In briefing.
 * - On ACL_DISCONNECTED (car ignition turned off): finalizes the GPS route, snaps start/end against
 *   Birdsboro 19508 & all 51 Dermatology Partners offices, and adds GPS miles to that Kia's odometer!
 */
class KiaBluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != BluetoothDevice.ACTION_ACL_CONNECTED &&
            action != BluetoothDevice.ACTION_ACL_DISCONNECTED
        ) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

        val deviceName = runCatching { device?.name.orEmpty() }.getOrDefault("")
        if (deviceName.isBlank()) return

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                val dao = GeistDatabase.getInstance(context).dao()
                val settings = dao.observeSettings().first().associate { it.key to it.value }
                val matchedVehicleId = com.geist.commandcenter.data.BluetoothGpsTripEngine
                    .resolveVehicleForBluetoothName(deviceName, settings)
                    ?: return@runCatching

                if (action == BluetoothDevice.ACTION_ACL_CONNECTED) {
                    // 1. Start Hands-Free GPS Route & Mileage Intake
                    if (settings[com.geist.commandcenter.data.BluetoothGpsTripEngine.SETTINGS_KEY_AUTO_BT_GPS_ENABLED] != "false") {
                        KiaGpsTripTrackerService.startTrip(
                            context = context,
                            vehicleId = matchedVehicleId,
                            triggerSource = "BLUETOOTH_AUTO",
                            btName = deviceName,
                        )
                    }

                    // 2. Surface Hop-In Commute Briefing
                    if (settings["kiaBluetoothTriggerEnabled"] != "false") {
                        val clinics = dao.observeClinics().first()
                        val shifts = dao.observeShifts().first()
                        val timeEntries = dao.observeTimeEntries().first()
                        val snapshot = HopInCommuteManager.buildSnapshot(clinics, shifts, timeEntries, settings)
                        HopInCommuteManager.postHopInHeadsUpNotification(context, deviceName, snapshot)

                        if (settings["kiaBluetoothAutoSpeak"] == "true") {
                            HopInCommuteManager.speakBriefing(context, snapshot.spokenScript)
                        }
                    }
                } else if (action == BluetoothDevice.ACTION_ACL_DISCONNECTED) {
                    // Car turned off -> auto-stop GPS route & apply mileage to Kia odometer!
                    if (settings[com.geist.commandcenter.data.BluetoothGpsTripEngine.SETTINGS_KEY_AUTO_STOP_ON_BT_DISCONNECT] != "false") {
                        KiaGpsTripTrackerService.stopTrip(context)
                    }
                }
            }
            pending.finish()
        }
    }
}
