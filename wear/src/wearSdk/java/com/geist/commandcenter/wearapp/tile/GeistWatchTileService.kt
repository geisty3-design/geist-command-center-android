package com.geist.commandcenter.wearapp.tile

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Box
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.LayoutElementBuilders.FontStyle
import androidx.wear.protolayout.LayoutElementBuilders.Layout
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.LayoutElementBuilders.Row
import androidx.wear.protolayout.LayoutElementBuilders.Spacer
import androidx.wear.protolayout.LayoutElementBuilders.Text
import androidx.wear.protolayout.ModifiersBuilders.Background
import androidx.wear.protolayout.ModifiersBuilders.Clickable
import androidx.wear.protolayout.ModifiersBuilders.Corner
import androidx.wear.protolayout.ModifiersBuilders.Modifiers
import androidx.wear.protolayout.ModifiersBuilders.Padding
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.TimelineBuilders.TimelineEntry
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.geist.commandcenter.wearapp.WatchMainActivity
import com.geist.commandcenter.wearapp.model.WatchFormatters
import com.geist.commandcenter.wearapp.store.WatchLocalStore
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.Locale

class GeistWatchTileService : TileService() {
    private val resourcesVersion = "geist_tile_v800"

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<Tile> {
        WatchLocalStore.ensureLoaded(applicationContext)
        val snap = WatchLocalStore.snapshot.value
        val nowMs = System.currentTimeMillis()

        val root = buildTileLayout(
            isClockedIn = snap.isClockedIn,
            isOnBreak = snap.isOnBreak,
            activeClinic = snap.activeClinicName,
            activeWorked = WatchFormatters.formatShortHm(snap.activeNetSeconds(nowMs)),
            weekHours = String.format(Locale.US, "%.1fh wk", snap.weekTotalHours(nowMs)),
            guardrailShort = snap.guardrailShort,
            guardrailAllowed = snap.guardrailAllowed,
            nextShiftClinic = snap.nextShiftClinicName,
            nextShiftLeaveBy = snap.nextShiftLeaveBy12h,
        )

        val tile = Tile.Builder()
            .setResourcesVersion(resourcesVersion)
            .setFreshnessIntervalMillis(60_000L)
            .setTileTimeline(
                Timeline.Builder()
                    .addTimelineEntry(
                        TimelineEntry.Builder()
                            .setLayout(Layout.Builder().setRoot(root).build())
                            .build()
                    )
                    .build()
            )
            .build()

        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest,
    ): ListenableFuture<ResourceBuilders.Resources> {
        return Futures.immediateFuture(
            ResourceBuilders.Resources.Builder()
                .setVersion(resourcesVersion)
                .build()
        )
    }

    private fun launchDeckClickable(id: String, deck: String, autoAction: String = ""): Clickable {
        val activityBuilder = ActionBuilders.AndroidActivity.Builder()
            .setPackageName(packageName)
            .setClassName(WatchMainActivity::class.java.name)
            .addKeyToExtraMapping(
                "startDeck",
                ActionBuilders.AndroidStringExtra.Builder().setValue(deck).build(),
            )
        if (autoAction.isNotBlank()) {
            activityBuilder.addKeyToExtraMapping(
                "quickTileAction",
                ActionBuilders.AndroidStringExtra.Builder().setValue(autoAction).build(),
            )
        }
        return Clickable.Builder()
            .setId(id)
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(activityBuilder.build())
                    .build()
            )
            .build()
    }

    private fun buildTileLayout(
        isClockedIn: Boolean,
        isOnBreak: Boolean,
        activeClinic: String,
        activeWorked: String,
        weekHours: String,
        guardrailShort: String,
        guardrailAllowed: Boolean,
        nextShiftClinic: String,
        nextShiftLeaveBy: String,
    ): LayoutElement {
        val gold = 0xFFE3B65B.toInt()
        val darkInk = 0xFF0A1A13.toInt()
        val forestCard = 0xFF153224.toInt()
        val slateCard = 0xFF1C2621.toInt()
        val emerald = 0xFF34D399.toInt()
        val white = 0xFFF4F7F5.toInt()
        val muted = 0xFFA6B8AE.toInt()

        val statusTitle = when {
            isClockedIn && isOnBreak -> "⏸ BREAK · ${activeClinic.uppercase(Locale.US)}"
            isClockedIn -> "● IN · ${activeClinic.uppercase(Locale.US)}"
            nextShiftClinic.isNotBlank() && nextShiftLeaveBy.isNotBlank() ->
                "Leave $nextShiftLeaveBy"
            else -> "GEIST COMMAND"
        }

        val primaryHero = when {
            isClockedIn -> "$activeWorked · $weekHours"
            nextShiftClinic.isNotBlank() -> "$nextShiftClinic · $weekHours"
            else -> "Ready · $weekHours"
        }

        val primaryBtnLabel = when {
            isClockedIn -> "Clock / Break"
            else -> "Clock In"
        }
        val primaryBtnAction = if (isClockedIn) "" else "quick_clock_in"

        return Box.Builder()
            .setModifiers(
                Modifiers.Builder()
                    .setBackground(Background.Builder().setColor(argb(0xFF000000.toInt())).build())
                    .setPadding(
                        Padding.Builder()
                            .setStart(dp(16f))
                            .setEnd(dp(16f))
                            .setTop(dp(18f))
                            .setBottom(dp(18f))
                            .build()
                    )
                    .build()
            )
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(
                Column.Builder()
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    // Top Guardrail + v8.0 4-Card Carousel Launcher Capsule
                    .addContent(
                        Box.Builder()
                            .setModifiers(
                                Modifiers.Builder()
                                    .setClickable(launchDeckClickable("open_carousel_top", "carousel"))
                                    .setBackground(
                                        Background.Builder()
                                            .setColor(argb(if (guardrailAllowed) forestCard else slateCard))
                                            .setCorner(Corner.Builder().setRadius(dp(99f)).build())
                                            .build()
                                    )
                                    .setPadding(
                                        Padding.Builder()
                                            .setStart(dp(10f))
                                            .setEnd(dp(10f))
                                            .setTop(dp(3f))
                                            .setBottom(dp(3f))
                                            .build()
                                    )
                                    .build()
                            )
                            .addContent(
                                Text.Builder()
                                    .setText("GEIST · $guardrailShort")
                                    .setFontStyle(
                                        FontStyle.Builder()
                                            .setSize(sp(11f))
                                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                                            .setColor(argb(if (guardrailAllowed) emerald else gold))
                                            .build()
                                    )
                                    .build()
                            )
                            .build()
                    )
                    .addContent(Spacer.Builder().setHeight(dp(8f)).build())
                    // Main Status Card
                    .addContent(
                        Box.Builder()
                            .setModifiers(
                                Modifiers.Builder()
                                    .setClickable(launchDeckClickable("open_clock_card", "clock"))
                                    .setBackground(
                                        Background.Builder()
                                            .setColor(argb(forestCard))
                                            .setCorner(Corner.Builder().setRadius(dp(20f)).build())
                                            .build()
                                    )
                                    .setPadding(
                                        Padding.Builder()
                                            .setStart(dp(14f))
                                            .setEnd(dp(14f))
                                            .setTop(dp(9f))
                                            .setBottom(dp(9f))
                                            .build()
                                    )
                                    .build()
                            )
                            .addContent(
                                Column.Builder()
                                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                                    .addContent(
                                        Text.Builder()
                                            .setText(statusTitle)
                                            .setMaxLines(1)
                                            .setFontStyle(
                                                FontStyle.Builder()
                                                    .setSize(sp(13f))
                                                    .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                                                    .setColor(argb(if (isClockedIn) emerald else white))
                                                    .build()
                                            )
                                            .build()
                                    )
                                    .addContent(Spacer.Builder().setHeight(dp(2f)).build())
                                    .addContent(
                                        Text.Builder()
                                            .setText(primaryHero)
                                            .setMaxLines(1)
                                            .setFontStyle(
                                                FontStyle.Builder()
                                                    .setSize(sp(11f))
                                                    .setColor(argb(muted))
                                                    .build()
                                            )
                                            .build()
                                    )
                                    .build()
                            )
                            .build()
                    )
                    .addContent(Spacer.Builder().setHeight(dp(8f)).build())
                        // Bottom 3 Quick Action Pills (Clock, Sideline, PS5 Couch Score)
                    .addContent(
                        Row.Builder()
                            .setWidth(wrap())
                            .addContent(
                                Box.Builder()
                                    .setModifiers(
                                        Modifiers.Builder()
                                            .setClickable(
                                                launchDeckClickable("tile_clock_btn", "clock", primaryBtnAction)
                                            )
                                            .setBackground(
                                                Background.Builder()
                                                    .setColor(argb(gold))
                                                    .setCorner(Corner.Builder().setRadius(dp(99f)).build())
                                                    .build()
                                            )
                                            .setPadding(
                                                Padding.Builder()
                                                    .setStart(dp(10f))
                                                    .setEnd(dp(10f))
                                                    .setTop(dp(6f))
                                                    .setBottom(dp(6f))
                                                    .build()
                                            )
                                            .build()
                                    )
                                    .addContent(
                                        Text.Builder()
                                            .setText(primaryBtnLabel)
                                            .setFontStyle(
                                                FontStyle.Builder()
                                                    .setSize(sp(11f))
                                                    .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                                                    .setColor(argb(darkInk))
                                                    .build()
                                            )
                                            .build()
                                    )
                                    .build()
                            )
                            .addContent(Spacer.Builder().setWidth(dp(5f)).build())
                            .addContent(
                                Box.Builder()
                                    .setModifiers(
                                        Modifiers.Builder()
                                            .setClickable(launchDeckClickable("tile_sideline_btn", "sideline"))
                                            .setBackground(
                                                Background.Builder()
                                                    .setColor(argb(slateCard))
                                                    .setCorner(Corner.Builder().setRadius(dp(99f)).build())
                                                    .build()
                                            )
                                            .setPadding(
                                                Padding.Builder()
                                                    .setStart(dp(9f))
                                                    .setEnd(dp(9f))
                                                    .setTop(dp(6f))
                                                    .setBottom(dp(6f))
                                                    .build()
                                            )
                                            .build()
                                    )
                                    .addContent(
                                        Text.Builder()
                                            .setText("Field")
                                            .setFontStyle(
                                                FontStyle.Builder()
                                                    .setSize(sp(11f))
                                                    .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                                                    .setColor(argb(white))
                                                    .build()
                                            )
                                            .build()
                                    )
                                    .build()
                            )
                            .addContent(Spacer.Builder().setWidth(dp(5f)).build())
                            .addContent(
                                Box.Builder()
                                    .setModifiers(
                                        Modifiers.Builder()
                                            .setClickable(launchDeckClickable("tile_ps5_btn", "ps5"))
                                            .setBackground(
                                                Background.Builder()
                                                    .setColor(argb(0xFF1E3A8A.toInt()))
                                                    .setCorner(Corner.Builder().setRadius(dp(99f)).build())
                                                    .build()
                                            )
                                            .setPadding(
                                                Padding.Builder()
                                                    .setStart(dp(9f))
                                                    .setEnd(dp(9f))
                                                    .setTop(dp(6f))
                                                    .setBottom(dp(6f))
                                                    .build()
                                            )
                                            .build()
                                    )
                                    .addContent(
                                        Text.Builder()
                                            .setText("PS5")
                                            .setFontStyle(
                                                FontStyle.Builder()
                                                    .setSize(sp(11f))
                                                    .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                                                    .setColor(argb(white))
                                                    .build()
                                            )
                                            .build()
                                    )
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()
    }
}
