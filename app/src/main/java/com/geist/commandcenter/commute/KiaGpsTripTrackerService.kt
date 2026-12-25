package com.geist.commandcenter.commute

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.geist.commandcenter.MainActivity
import com.geist.commandcenter.R
import com.geist.commandcenter.data.ActiveGpsDriveSnapshot
import com.geist.commandcenter.data.BluetoothGpsTripEngine
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.GpsBreadcrumb
import com.geist.commandcenter.data.SettingEntity
import com.geist.commandcenter.wear.PhoneWatchSyncManager
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

/**
 * Foreground GPS Route & Mileage Tracker Service triggered automatically when your Pixel
 * connects to your 2023 Kia Soul (or Alyssa's 2016 Kia Soul) Bluetooth — and stopped
 * automatically when you turn off the car (ACTION_ACL_DISCONNECTED) or tap "Stop & Save"!
 */
class KiaGpsTripTrackerService : Service(), LocationListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var locationManager: LocationManager? = null

    private var activeTripId: String = ""
    private var activeVehicleId: String = "kia-2023"
    private var triggerSource: String = "BLUETOOTH_AUTO"
    private var bluetoothDeviceName: String = ""
    private var startedAtMs: Long = 0L

    private val rawBreadcrumbs = ArrayList<GpsBreadcrumb>()
    private var lastAccepted: GpsBreadcrumb? = null
    private var runningMiles: Double = 0.0
    private var lastWatchPushMiles: Double = -1.0
    private var startPlaceLabel: String = "Detecting GPS…"
    private var cachedClinics: List<ClinicEntity> = emptyList()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        serviceScope.launch {
            runCatching {
                cachedClinics = GeistDatabase.getInstance(applicationContext).dao().observeClinics().first()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_TRIP
        if (action == ACTION_STOP_TRIP) {
            finalizeAndStopSelf()
            return START_NOT_STICKY
        }

        // If already recording a drive, keep the current session running seamlessly
        if (_activeTripFlow.value != null && activeTripId.isNotBlank()) {
            return START_STICKY
        }

        if (!hasLocationPermission(this)) {
            postPermissionPromptNotification(this)
            stopSelf()
            return START_NOT_STICKY
        }

        activeTripId = UUID.randomUUID().toString()
        activeVehicleId = intent?.getStringExtra(EXTRA_VEHICLE_ID)?.ifBlank { "kia-2023" } ?: "kia-2023"
        triggerSource = intent?.getStringExtra(EXTRA_TRIGGER_SOURCE)?.ifBlank { "MANUAL_GPS" } ?: "MANUAL_GPS"
        bluetoothDeviceName = intent?.getStringExtra(EXTRA_BT_NAME).orEmpty()
        startedAtMs = System.currentTimeMillis()
        rawBreadcrumbs.clear()
        lastAccepted = null
        runningMiles = 0.0
        lastWatchPushMiles = -1.0
        startPlaceLabel = "Acquiring GPS…"

        val initialSnap = ActiveGpsDriveSnapshot(
            tripId = activeTripId,
            vehicleId = activeVehicleId,
            triggerSource = triggerSource,
            bluetoothDeviceName = bluetoothDeviceName,
            startedAtEpochMs = startedAtMs,
            totalMiles = 0.0,
            currentSpeedMph = 0.0,
            breadcrumbCount = 0,
            startLat = 0.0,
            startLon = 0.0,
            lastLat = 0.0,
            lastLon = 0.0,
            startPlaceLabel = startPlaceLabel,
            currentNearestLabel = "Waiting for satellite fix…",
            recentPoints = emptyList(),
        )
        _activeTripFlow.value = initialSnap

        val notif = buildOngoingNotification(initialSnap)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID_ACTIVE_DRIVE, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(NOTIF_ID_ACTIVE_DRIVE, notif)
            }
        }.onFailure {
            _activeTripFlow.value = null
            stopSelf()
            return START_NOT_STICKY
        }

        startLocationUpdates()
        return START_STICKY
    }

    @Suppress("MissingPermission")
    private fun startLocationUpdates() {
        val lm = locationManager ?: return
        if (!hasLocationPermission(this)) return

        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    3_000L, // every 3 seconds
                    12f,    // or 12 meters (~39 ft)
                    this,
                    Looper.getMainLooper(),
                )
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    8_000L,
                    25f,
                    this,
                    Looper.getMainLooper(),
                )
            }
            val seed = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (seed != null && (System.currentTimeMillis() - seed.time) <= 120_000L) {
                onLocationChanged(seed)
            }
        }
    }

    override fun onLocationChanged(location: Location) {
        val speedMph = if (location.hasSpeed()) (location.speed * 2.2369363) else 0.0
        val acc = if (location.hasAccuracy()) location.accuracy else 15f
        val crumb = GpsBreadcrumb(
            lat = location.latitude,
            lon = location.longitude,
            epochMs = if (location.time > 0L) location.time else System.currentTimeMillis(),
            accuracyMeters = acc,
            speedMph = speedMph,
        )

        if (lastAccepted == null) {
            if (crumb.accuracyMeters <= BluetoothGpsTripEngine.MAX_ACCEPTABLE_ACCURACY_METERS) {
                lastAccepted = crumb
                rawBreadcrumbs.add(crumb)
                startPlaceLabel = BluetoothGpsTripEngine.snapCoordinateToPlace(
                    crumb.lat,
                    crumb.lon,
                    cachedClinics,
                ).label
            } else {
                return
            }
        } else {
            val segMi = BluetoothGpsTripEngine.evaluateBreadcrumbSegmentMiles(lastAccepted, crumb)
            if (segMi != null && segMi > 0.0) {
                runningMiles += segMi
                lastAccepted = crumb
                rawBreadcrumbs.add(crumb)
            }
        }

        val cur = lastAccepted ?: crumb
        val first = rawBreadcrumbs.firstOrNull() ?: cur
        val nearestNow = BluetoothGpsTripEngine.snapCoordinateToPlace(cur.lat, cur.lon, cachedClinics).label
        val polyPreview = BluetoothGpsTripEngine.decodePolyline(
            BluetoothGpsTripEngine.encodePolyline(rawBreadcrumbs.map { it.lat to it.lon }, maxPoints = 60)
        )

        val updatedSnap = ActiveGpsDriveSnapshot(
            tripId = activeTripId,
            vehicleId = activeVehicleId,
            triggerSource = triggerSource,
            bluetoothDeviceName = bluetoothDeviceName,
            startedAtEpochMs = startedAtMs,
            totalMiles = Math.round(runningMiles * 100.0) / 100.0,
            currentSpeedMph = Math.round(speedMph * 10.0) / 10.0,
            breadcrumbCount = rawBreadcrumbs.size,
            startLat = first.lat,
            startLon = first.lon,
            lastLat = cur.lat,
            lastLon = cur.lon,
            startPlaceLabel = startPlaceLabel,
            currentNearestLabel = nearestNow,
            recentPoints = polyPreview,
        )
        _activeTripFlow.value = updatedSnap

        // v5.0.0: Stream live driving GPS miles & speed to Pixel Watch 4 every 0.25 mi
        if (lastWatchPushMiles < 0.0 || (updatedSnap.totalMiles - lastWatchPushMiles) >= 0.25) {
            lastWatchPushMiles = updatedSnap.totalMiles
            PhoneWatchSyncManager.pushLatestFromDbAsync(applicationContext)
        }

        runCatching {
            if (hasNotificationPermission(this)) {
                NotificationManagerCompat.from(this).notify(NOTIF_ID_ACTIVE_DRIVE, buildOngoingNotification(updatedSnap))
            }
        }
    }

    private fun finalizeAndStopSelf() {
        runCatching { locationManager?.removeUpdates(this) }
        val crumbsCopy = rawBreadcrumbs.toList()
        val tripIdCopy = activeTripId
        val vehCopy = activeVehicleId
        val srcCopy = triggerSource
        val btCopy = bluetoothDeviceName

        _activeTripFlow.value = null
        activeTripId = ""

        serviceScope.launch {
            runCatching {
                val appCtx = applicationContext
                val dao = GeistDatabase.getInstance(appCtx).dao()
                val clinics = dao.observeClinics().first()
                val settings = dao.observeSettings().first().associate { it.key to it.value }
                val existingTrips = BluetoothGpsTripEngine.parseTripsJson(
                    settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON]
                )

                val finalized = BluetoothGpsTripEngine.finalizeTrip(
                    tripId = tripIdCopy.ifBlank { UUID.randomUUID().toString() },
                    vehicleId = vehCopy,
                    triggerSource = srcCopy,
                    bluetoothDeviceName = btCopy,
                    breadcrumbs = crumbsCopy,
                    clinics = clinics,
                    existingTrips = existingTrips,
                    settings = settings,
                )

                // v5.0.0: Save Parked Kia GPS Pin & Compass Coordinate whenever we have a valid end fix
                val lastCrumb = crumbsCopy.lastOrNull()
                val parkLat = finalized?.endLat?.takeIf { it != 0.0 } ?: lastCrumb?.lat ?: 0.0
                val parkLon = finalized?.endLon?.takeIf { it != 0.0 } ?: lastCrumb?.lon ?: 0.0
                if (parkLat != 0.0 || parkLon != 0.0) {
                    val place = finalized?.endPlaceLabel?.ifBlank { null }
                        ?: BluetoothGpsTripEngine.snapCoordinateToPlace(parkLat, parkLon, clinics).label
                    val nowMs = System.currentTimeMillis()
                    val time12h = java.time.LocalTime.now()
                        .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US))
                    val pin = com.geist.commandcenter.data.ParkedKiaPin(
                        vehicleId = vehCopy,
                        vehicleLabel = if (vehCopy == "kia-2016") "Alyssa's 2016 Kia Soul" else "2023 Kia Soul",
                        lat = parkLat,
                        lon = parkLon,
                        placeLabel = place,
                        parkedAtEpochMs = nowMs,
                        parkedTime12h = time12h,
                        lastTripMiles = finalized?.gpsMiles ?: 0.0,
                    )
                    dao.upsertSetting(
                        SettingEntity(
                            com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.SETTINGS_KEY_LAST_PARKED_KIA_JSON,
                            com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.encodeParkedPinJson(pin),
                        )
                    )
                }

                // Save any genuine drive >= 0.10 mi (filters out 10-second accessory power-ons in driveway)
                if (finalized != null && finalized.gpsMiles >= 0.10) {
                    val updatedList = listOf(finalized) + existingTrips
                    dao.upsertSetting(
                        SettingEntity(
                            BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON,
                            BluetoothGpsTripEngine.encodeTripsJson(updatedList),
                        )
                    )
                    if (finalized.odometerAppliedMiles > 0) {
                        dao.getVehicleById(finalized.vehicleId)?.let { veh ->
                            dao.updateVehicle(veh.copy(odometer = veh.odometer + finalized.odometerAppliedMiles))
                        }
                    }
                    postSavedTripSummaryNotification(appCtx, finalized)
                    if (settings["v42GpsAutoClockPromptEnabled"] != "false") {
                        val activePunch = dao.getActiveTimeEntry()
                        val arrivalPrompt = com.geist.commandcenter.data.ClinicArrivalClockLinkerEngine.evaluateParkArrivalPrompt(
                            endLat = finalized.endLat,
                            endLon = finalized.endLon,
                            trip = finalized,
                            clinics = clinics,
                            hasActiveTimeEntry = activePunch != null && activePunch.isActive,
                        )
                        if (arrivalPrompt != null) {
                            postClinicArrivalClockInNotification(appCtx, arrivalPrompt)
                        }
                    }
                }
                GeistCommandWidgetProvider.refreshAllWidgets(appCtx)
                PhoneWatchSyncManager.pushLatestFromDbAsync(appCtx)
            }
            runCatching {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        runCatching { locationManager?.removeUpdates(this) }
        _activeTripFlow.value = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildOngoingNotification(snap: ActiveGpsDriveSnapshot): Notification {
        val elapsedMin = (((System.currentTimeMillis() - snap.startedAtEpochMs).coerceAtLeast(0L)) / 60_000L).toInt()
        val carTitle = if (snap.vehicleId == "kia-2016") "Alyssa's 2016 Soul" else "2023 Kia Soul"
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = android.net.Uri.parse("com.geist.commandcenter://tab/clinic")
        }
        val openPi = PendingIntent.getActivity(
            this,
            9610,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, KiaGpsTripTrackerService::class.java).apply {
            action = ACTION_STOP_TRIP
        }
        val stopPi = PendingIntent.getService(
            this,
            9611,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("🚗 $carTitle GPS Drive · ${String.format(Locale.US, "%.2f", snap.totalMiles)} mi")
            .setContentText("${snap.startPlaceLabel} → ${snap.currentNearestLabel} (${elapsedMin}m)")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openPi)
            .addAction(0, "Stop & Save Trip", stopPi)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "geist_kia_gps_trip_channel"
        const val NOTIF_ID_ACTIVE_DRIVE = 19541
        const val NOTIF_ID_SAVED_SUMMARY = 19542

        const val ACTION_START_TRIP = "com.geist.commandcenter.ACTION_START_KIA_GPS_TRIP"
        const val ACTION_STOP_TRIP = "com.geist.commandcenter.ACTION_STOP_KIA_GPS_TRIP"

        const val EXTRA_VEHICLE_ID = "vehicleId"
        const val EXTRA_TRIGGER_SOURCE = "triggerSource"
        const val EXTRA_BT_NAME = "btName"

        private val _activeTripFlow = MutableStateFlow<ActiveGpsDriveSnapshot?>(null)
        val activeTripFlow: StateFlow<ActiveGpsDriveSnapshot?> = _activeTripFlow.asStateFlow()

        fun hasLocationPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        fun hasBackgroundLocationPermission(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                hasLocationPermission(context)
            }

        private fun hasNotificationPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Kia Bluetooth & GPS Auto-Mileage",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Live hands-free GPS mileage and route intake while driving your Kia Soul"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }

        fun startTrip(
            context: Context,
            vehicleId: String = "kia-2023",
            triggerSource: String = "MANUAL_GPS",
            btName: String = "",
        ) {
            val appCtx = context.applicationContext
            if (!hasLocationPermission(appCtx)) {
                postPermissionPromptNotification(appCtx)
                return
            }
            val i = Intent(appCtx, KiaGpsTripTrackerService::class.java).apply {
                action = ACTION_START_TRIP
                putExtra(EXTRA_VEHICLE_ID, vehicleId)
                putExtra(EXTRA_TRIGGER_SOURCE, triggerSource)
                putExtra(EXTRA_BT_NAME, btName)
            }
            runCatching {
                ContextCompat.startForegroundService(appCtx, i)
            }
        }

        fun stopTrip(context: Context) {
            val appCtx = context.applicationContext
            if (_activeTripFlow.value == null) return
            val i = Intent(appCtx, KiaGpsTripTrackerService::class.java).apply {
                action = ACTION_STOP_TRIP
            }
            runCatching { appCtx.startService(i) }
        }

        private fun postPermissionPromptNotification(context: Context) {
            if (!hasNotificationPermission(context)) return
            ensureChannel(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                data = android.net.Uri.parse("com.geist.commandcenter://tab/clinic")
            }
            val pi = PendingIntent.getActivity(
                context,
                9612,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle("Kia Connected · Enable GPS Auto-Mileage")
                .setContentText("Tap once in Clinics & Kia to grant Location so drives record hands-free.")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID_SAVED_SUMMARY, notif) }
        }

        private fun postSavedTripSummaryNotification(
            context: Context,
            trip: com.geist.commandcenter.data.GpsDriveTripRecord,
        ) {
            if (!hasNotificationPermission(context)) return
            ensureChannel(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                data = android.net.Uri.parse("com.geist.commandcenter://tab/clinic")
            }
            val pi = PendingIntent.getActivity(
                context,
                9613,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val payoutTag = when {
                trip.reimbursementUsd > 0.0 -> " · Reimb ${CommuteMath.formatUsd(trip.reimbursementUsd)}"
                trip.scoutingDeductibleUsd > 0.0 -> " · IRS Scout ${CommuteMath.formatUsd(trip.scoutingDeductibleUsd)}"
                else -> " · Odometer +${trip.odometerAppliedMiles} mi"
            }
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle("✓ Kia GPS Drive Saved · ${trip.gpsMiles} mi$payoutTag")
                .setContentText("${trip.startPlaceLabel} → ${trip.endPlaceLabel} (${trip.durationMinutes}m)")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID_SAVED_SUMMARY, notif) }
        }

        private fun postClinicArrivalClockInNotification(
            context: Context,
            prompt: com.geist.commandcenter.data.ClinicParkClockPrompt,
        ) {
            if (!hasNotificationPermission(context)) return
            com.geist.commandcenter.autopilot.GeistNotificationScheduler.ensureChannels(context)

            val clockInIntent = Intent(context, com.geist.commandcenter.autopilot.GeistAlarmReceiver::class.java).apply {
                action = com.geist.commandcenter.autopilot.GeistNotificationScheduler.ACTION_CLOCK_IN
                putExtra("clinicId", prompt.clinicId)
                putExtra("punchNote", "Auto-linked GPS arrival (${prompt.gpsMiles} mi)")
            }
            val clockInPi = PendingIntent.getBroadcast(
                context,
                9614,
                clockInIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val openClockIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                data = android.net.Uri.parse("com.geist.commandcenter://tab/clock")
            }
            val openPi = PendingIntent.getActivity(
                context,
                9615,
                openClockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notif = NotificationCompat.Builder(
                context,
                com.geist.commandcenter.autopilot.GeistNotificationScheduler.CHANNEL_COMMUTE,
            )
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle("🏥 ${prompt.headline}")
                .setContentText(prompt.detail)
                .setStyle(NotificationCompat.BigTextStyle().bigText(prompt.detail))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(0, "Clock In Now", clockInPi)
                .addAction(0, "Open Time Clock", openPi)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(19543, notif) }
        }
    }
}
