package com.geist.commandcenter.car

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.lifecycleScope
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.commute.HopInCommuteManager
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.VehicleEntity
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.wear.PhoneWatchSyncManager
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * Native Android Auto Car App Service for the 2023 Kia Soul Infotainment Screen.
 * Renders a driving-safe Command Center dashboard with 1-tap Clinic/Home Navigation,
 * Spoken Audio Briefing over car speakers, Time Clock punch, and 7-day schedule view.
 */
class GeistCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = GeistKiaCarSession()
}

class GeistKiaCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = GeistKiaDashboardCarScreen(carContext)
}

private data class CarDashboardData(
    val loaded: Boolean = false,
    val clinics: List<ClinicEntity> = emptyList(),
    val shifts: List<ShiftEntity> = emptyList(),
    val timeEntries: List<TimeEntryEntity> = emptyList(),
    val vehicles: List<VehicleEntity> = emptyList(),
    val settings: Map<String, String> = emptyMap(),
)

class GeistKiaDashboardCarScreen(carContext: CarContext) : Screen(carContext) {

    private var data = CarDashboardData()

    init {
        reloadFromDb()
    }

    private fun reloadFromDb() {
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = GeistDatabase.getInstance(carContext).dao()
            val snap = CarDashboardData(
                loaded = true,
                clinics = dao.observeClinics().first(),
                shifts = dao.observeShifts().first(),
                timeEntries = dao.observeTimeEntries().first(),
                vehicles = dao.observeVehicles().first(),
                settings = dao.observeSettings().first().associate { it.key to it.value },
            )
            withContext(Dispatchers.Main) {
                data = snap
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        if (!data.loaded) {
            val loadingPane = Pane.Builder().setLoading(true).build()
            return PaneTemplate.Builder(loadingPane)
                .setTitle("Geist Command Center")
                .setHeaderAction(Action.APP_ICON)
                .build()
        }

        val today = LocalDate.now()
        val guardrail = WeeklyGuardrails.ruleFor(today.dayOfWeek)
        val hopSnap = HopInCommuteManager.buildSnapshot(
            clinics = data.clinics,
            shifts = data.shifts,
            timeEntries = data.timeEntries,
            settings = data.settings,
        )

        val nowMs = System.currentTimeMillis()
        val monday = TimeClockMath.mondayOfWeek(today)
        val sunday = monday.plusDays(6)
        val weekSec = data.timeEntries
            .filter { e ->
                val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
                !d.isBefore(monday) && !d.isAfter(sunday)
            }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }
        val weekHrs = TimeClockMath.decimalHours(weekSec)

        val activeEntry = hopSnap.activeEntry
        val clinicMap = data.clinics.associateBy { it.id }
        val activeKia = data.vehicles.firstOrNull { it.id == (data.settings["activeVehicleId"] ?: "kia-2023") }
            ?: data.vehicles.firstOrNull()
        val oilRemaining = activeKia?.let {
            (it.oilIntervalMiles - (it.odometer - it.lastOilOdometer)).coerceAtLeast(0)
        } ?: 0

        val row1Title = if (hopSnap.isHeadingHome) {
            "Heading Home · Birdsboro (19508)"
        } else if (hopSnap.todayShift != null && hopSnap.clinic != null) {
            "Today: ${hopSnap.clinic.name}"
        } else {
            "No Clinic Shift Today"
        }

        val row1Text = if (hopSnap.todayShift != null && hopSnap.clinic != null && !hopSnap.isHeadingHome) {
            val deduct = data.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
            val rate = data.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
            val usd = CommuteMath.formatUsd(
                CommuteMath.reimbursementDollars(hopSnap.todayShift.roundTripMiles, deduct, rate, hopSnap.todayShift.clinicId)
            )
            "Leave 19508 by ${CommuteMath.formatTime12h(hopSnap.todayShift.leaveBy)} · ~${hopSnap.clinic.estDriveMinutes}m · Reimb $usd"
        } else {
            hopSnap.headline
        }

        val row2Title = if (activeEntry != null) {
            val loc = if (activeEntry.clinicId == "admin") "Admin" else clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
            val dur = TimeClockMath.formatHoursMinutes(TimeClockMath.netWorkedSeconds(activeEntry, nowMs))
            if (activeEntry.isOnBreak) "⏸ On Break · $loc ($dur)" else "● Clocked In · $loc ($dur)"
        } else {
            String.format(Locale.US, "Off Clock · %.1f / 40.0 hrs this week", weekHrs)
        }

        val kiaLine = if (activeKia != null) {
            "${activeKia.name}: ${String.format(Locale.US, "%,d", activeKia.odometer)} mi (Oil ${String.format(Locale.US, "%,d", oilRemaining)} mi left)"
        } else {
            "2023 Kia Soul Ready"
        }

        val navQuery = if (hopSnap.isHeadingHome) {
            "Birdsboro, PA 19508"
        } else {
            hopSnap.clinic?.address?.ifBlank { "Dermatology Partners ${hopSnap.clinic.name}" }
                ?: "Birdsboro, PA 19508"
        }

        val navAction = Action.Builder()
            .setTitle(if (hopSnap.isHeadingHome) "Route Home (19508)" else "Route to ${hopSnap.clinic?.name?.take(14) ?: "Clinic"}")
            .setOnClickListener {
                runCatching {
                    val carNavIntent = Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:0,0?q=${Uri.encode(navQuery)}"))
                    carContext.startCarApp(carNavIntent)
                }.onFailure {
                    CarToast.makeText(carContext, "Opening route to $navQuery", CarToast.LENGTH_SHORT).show()
                    HopInCommuteManager.launchTurnByTurnMaps(carContext, hopSnap.mapsNavigationUri)
                }
            }
            .build()

        val isOffDayMode = hopSnap.todayShift == null && activeEntry == null
        val secondaryAction = if (isOffDayMode) {
            Action.Builder()
                .setTitle("Camps & Fields")
                .setOnClickListener {
                    screenManager.push(GeistOffDayDestinationsCarScreen(carContext, data.settings))
                }
                .build()
        } else {
            val punchTitle = if (activeEntry != null) {
                "Clock Out"
            } else {
                "Clock In · ${(hopSnap.clinic?.name ?: "Exeter").take(12)}"
            }
            Action.Builder()
                .setTitle(punchTitle)
                .setOnClickListener {
                    performCarPunch(activeEntry, hopSnap.clinic?.id ?: "exeter")
                }
                .build()
        }

        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(row1Title)
                    .addText(row1Text)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle(row2Title)
                    .addText("Rhythm: ${guardrail.label}")
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle(kiaLine)
                    .addText(
                        if (isOffDayMode) "Off-Day Kia Mode · Tap 'Camps & Fields' for 1-tap routing"
                        else "Tap 'Speak' above for audio briefing · '7-Day' for rotation"
                    )
                    .build()
            )
            .addAction(navAction)
            .addAction(secondaryAction)
            .build()

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Speak")
                    .setOnClickListener {
                        HopInCommuteManager.speakBriefing(carContext, hopSnap.spokenScript)
                        CarToast.makeText(carContext, "Reading briefing over Kia speakers...", CarToast.LENGTH_SHORT).show()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("7-Day")
                    .setOnClickListener {
                        screenManager.push(GeistUpcomingWeekCarScreen(carContext, data.shifts, data.clinics, data.settings))
                    }
                    .build()
            )
            .build()

        return PaneTemplate.Builder(pane)
            .setTitle("Geist · 2023 Kia Soul")
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(actionStrip)
            .build()
    }

    private fun performCarPunch(activeEntry: TimeEntryEntity?, targetClinicId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = GeistDatabase.getInstance(carContext).dao()
            val clinics = dao.observeClinics().first().associateBy { it.id }
            val nowMs = System.currentTimeMillis()
            val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

            val toastMsg = if (activeEntry != null && activeEntry.isActive) {
                val extraBreak = if (activeEntry.breakStartEpochMs > 0L && nowMs > activeEntry.breakStartEpochMs) {
                    (((nowMs - activeEntry.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                } else {
                    0
                }
                dao.upsertTimeEntry(
                    activeEntry.copy(
                        clockOutTime = nowHhMm,
                        clockOutEpochMs = nowMs,
                        breakMinutes = activeEntry.breakMinutes + extraBreak,
                        breakStartEpochMs = 0L,
                    )
                )
                GeistNotificationScheduler.syncActiveTimeClockNotification(carContext, null, "")
                "Clocked Out at ${CommuteMath.formatTime12h(nowHhMm)}"
            } else {
                val created = TimeEntryEntity(
                    id = UUID.randomUUID().toString(),
                    dateIso = LocalDate.now().toString(),
                    clinicId = targetClinicId,
                    clockInTime = nowHhMm,
                    clockOutTime = "",
                    clockInEpochMs = nowMs,
                    clockOutEpochMs = 0L,
                    breakMinutes = 0,
                    breakStartEpochMs = 0L,
                    notes = "Clocked in from Kia Soul Android Auto",
                )
                dao.upsertTimeEntry(created)
                val locName = clinics[targetClinicId]?.name ?: targetClinicId
                GeistNotificationScheduler.syncActiveTimeClockNotification(carContext, created, locName)
                "Clocked In · $locName"
            }

            GeistCommandWidgetProvider.refreshAllWidgets(carContext)
            PhoneWatchSyncManager.pushLatestFromDbAsync(carContext)

            withContext(Dispatchers.Main) {
                CarToast.makeText(carContext, toastMsg, CarToast.LENGTH_SHORT).show()
                reloadFromDb()
            }
        }
    }
}

class GeistOffDayDestinationsCarScreen(
    carContext: CarContext,
    private val settings: Map<String, String>,
) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val stops = com.geist.commandcenter.data.OffDayKiaDestinationsEngine.mergedDestinations(
            customStopsRaw = settings[com.geist.commandcenter.data.OffDayKiaDestinationsEngine.SETTINGS_KEY_CUSTOM_STOPS],
            awayFieldsRaw = settings[com.geist.commandcenter.data.AwayGameFieldDirectoryEngine.SETTINGS_KEY],
        ).take(6) // Android Auto driving-safe 6-item list cap

        val itemList = ItemList.Builder()
        stops.forEach { stop ->
            val dest = stop.address.ifBlank { stop.name }
            itemList.addItem(
                Row.Builder()
                    .setTitle(stop.name)
                    .addText("${stop.category} · ~${stop.roundTripMilesFrom19508} mi RT${if (stop.notes.isNotBlank()) " · ${stop.notes.take(36)}" else ""}")
                    .setOnClickListener {
                        runCatching {
                            val nav = Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:0,0?q=${Uri.encode(dest)}"))
                            carContext.startCarApp(nav)
                        }.onFailure {
                            CarToast.makeText(carContext, "Routing to ${stop.name}", CarToast.LENGTH_SHORT).show()
                        }
                    }
                    .build()
            )
        }

        return ListTemplate.Builder()
            .setTitle("Off-Day Camps & Fields")
            .setHeaderAction(Action.BACK)
            .setSingleList(itemList.build())
            .build()
    }
}

class GeistUpcomingWeekCarScreen(
    carContext: CarContext,
    private val shifts: List<ShiftEntity>,
    private val clinics: List<ClinicEntity>,
    private val settings: Map<String, String> = emptyMap(),
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val today = LocalDate.now()
        val clinicMap = clinics.associateBy { it.id }
        val itemList = ItemList.Builder()

        for (offset in 0L..6L) {
            val d = today.plusDays(offset)
            val iso = d.toString()
            val dayName = d.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
            val shift = shifts.firstOrNull { it.dateIso == iso }
            val guardrail = WeeklyGuardrails.ruleFor(d.dayOfWeek)

            if (shift != null) {
                val clinic = clinicMap[shift.clinicId]
                val cName = clinic?.name ?: shift.clinicId
                val dest = clinic?.address?.ifBlank { "Dermatology Partners $cName" } ?: "Dermatology Partners $cName"
                itemList.addItem(
                    Row.Builder()
                        .setTitle("$dayName · $cName")
                        .addText("Leave 19508 by ${CommuteMath.formatTime12h(shift.leaveBy)} · ${CommuteMath.formatTime12h(shift.startTime)}–${CommuteMath.formatTime12h(shift.endTime)}")
                        .setOnClickListener {
                            runCatching {
                                val nav = Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:0,0?q=${Uri.encode(dest)}"))
                                carContext.startCarApp(nav)
                            }
                        }
                        .build()
                )
            } else {
                itemList.addItem(
                    Row.Builder()
                        .setTitle("$dayName · Off-Day Kia Mode")
                        .addText("${guardrail.label} · Tap for Camps & Fields")
                        .setOnClickListener {
                            screenManager.push(GeistOffDayDestinationsCarScreen(carContext, settings))
                        }
                        .build()
                )
            }
        }

        return ListTemplate.Builder()
            .setTitle("7-Day Clinic & Rhythm")
            .setHeaderAction(Action.BACK)
            .setSingleList(itemList.build())
            .build()
    }
}
