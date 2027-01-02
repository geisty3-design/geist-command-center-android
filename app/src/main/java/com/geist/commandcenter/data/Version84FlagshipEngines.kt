package com.geist.commandcenter.data

import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 · WAVES 11–14 (v8.1.0 → v8.4.0 · Build 80400)
// 100% Pure Kotlin (zero org.json dependency for JVM JUnit compatibility)
//   - Wave 11 (v8.1.0): Family Recipe Box & 50+ Mi Crockpot Matcher, Far-Clinic
//     Thermos/Ice-Pack Reminder, Patrol Dutch-Oven 4–24 Scout Recipe Scaler,
//     Monthly Fuel vs. Mileage Reimbursement Net Profit Chart, PS5 30-Minute
//     Weeknight Session Game Picker, Android Auto Dinner & Missing-Groceries Readout.
//   - Wave 12 (v8.2.0): 1-Tap Recipe-to-Grocery Berks Store-Aisle Sorter (Giant /
//     Redner's / Weis / Walmart), Zero-PHI Patch-Testing & Allergy Room Prep,
//     Campout Grubmaster Budget & $4–$5/Meal Splitter, Dual-Kia Trunk Grocery /
//     Cooler Loadout, MLB The Show 26 Batting/Rotation/Bullpen Stamina Planner,
//     Android Auto Nearest Berks Grocery Stop Detour-Minutes Estimator.
//   - Wave 13 (v8.3.0): Aubree & Chase School-Lunch / Band / Doubleheader Cooler
//     Grid, 10-Hour Clinic Shift Hydration & Standing Recovery Tracker, Trail
//     Food Calorie/Oz & Bear-Bag Hang Checklist, Sunday Kids' Backseat Cleanout
//     & Sports-Bag Reset, CFB 27 Custom Conference Realignment & Protected
//     Rivalry Sandbox, Android Auto Saturday Cooler & Concession Readout.
//   - Wave 14 (v8.4.0): Birdsboro / Exeter / Pottstown Family Takeout Order Saver
//     & Pizza-Night Poll, Clinic Potluck & Provider Appreciation Tracker, Blue &
//     Gold / Court of Honor Potluck Dish Sign-Up, Fast Curbside Pickup Timer &
//     Hot-Food Trunk Anchor, Spider-Man 2 Suit Tech / Gadget / Photo-Mode Prompts,
//     Android Auto 1-Tap Takeout Order Summary Audio Readback at Pickup Window.
// ============================================================================

private fun roundCentsV84(v: Double): Double = (v * 100.0).roundToInt() / 100.0
private fun roundTenthV84(v: Double): Double = (v * 10.0).roundToInt() / 10.0

private fun extractArraySliceV84(rawJson: String, field: String): String {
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

private fun parseBoolMapV84(rawJson: String?): Map<String, Boolean> {
    if (rawJson.isNullOrBlank()) return emptyMap()
    val out = LinkedHashMap<String, Boolean>()
    Regex("\"((?:\\\\.|[^\"\\\\])+)\"\\s*:\\s*(true|false)")
        .findAll(rawJson)
        .forEach { m ->
            out[m.groupValues[1]] = m.groupValues[2] == "true"
        }
    return out
}

private fun encodeBoolMapV84(map: Map<String, Boolean>): String =
    map.entries.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
        "\"${Wave10JsonCodec.esc(k)}\":$v"
    }

// ============================================================================
// WAVE 11.1 · FAMILY RECIPE BOX & 50+ MI CROCKPOT NIGHT MATCHER (2-Way Synced)
// ============================================================================

data class FamilyRecipeItem(
    val id: String,
    val title: String,
    val tag: String, // Long-Commute Crockpot | 20-Min Weeknight | Weekend / Grill
    val prepMinutes: Int,
    val ingredientsCsv: String,
    val tonightSelected: Boolean,
)

object FamilyRecipeBoxAndCrockpotEngine {
    const val SETTINGS_KEY = "v84FamilyRecipeBoxJson"

    fun defaultRecipes(): List<FamilyRecipeItem> = listOf(
        FamilyRecipeItem(
            id = "rec-crockpot-pot-roast",
            title = "Slow-Cooker PA Dutch Pot Roast & Baby Potatoes",
            tag = "Long-Commute Crockpot",
            prepMinutes = 12,
            ingredientsCsv = "Chuck roast, Baby potatoes, Carrots, Beef broth, Onion soup mix",
            tonightSelected = true,
        ),
        FamilyRecipeItem(
            id = "rec-crockpot-salsa-chicken",
            title = "Crockpot Shredded Taco Chicken Bowls",
            tag = "Long-Commute Crockpot",
            prepMinutes = 10,
            ingredientsCsv = "Chicken breasts, Salsa jar, Black beans, Shredded cheddar, Tortillas",
            tonightSelected = false,
        ),
        FamilyRecipeItem(
            id = "rec-20min-sheet-fajitas",
            title = "20-Minute Sheet-Pan Steak & Pepper Fajitas",
            tag = "20-Min Weeknight",
            prepMinutes = 20,
            ingredientsCsv = "Flank steak, Bell peppers, Fajita tortillas, Sour cream, Lime",
            tonightSelected = false,
        ),
        FamilyRecipeItem(
            id = "rec-20min-garlic-parm-pasta",
            title = "Skillet Garlic-Parmesan Chicken & Broccoli Pasta",
            tag = "20-Min Weeknight",
            prepMinutes = 18,
            ingredientsCsv = "Rotini pasta, Chicken tenders, Fresh broccoli, Parmesan, Garlic",
            tonightSelected = false,
        ),
    )

    fun parseRecipes(rawJson: String?): List<FamilyRecipeItem> {
        if (rawJson.isNullOrBlank()) return defaultRecipes()
        val arr = extractArraySliceV84(rawJson, "recipes").ifBlank { rawJson }
        return Wave10JsonCodec.splitTopLevelObjects(arr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val title = Wave10JsonCodec.getString(obj, "title")
            if (id.isBlank() || title.isBlank()) null
            else FamilyRecipeItem(
                id = id,
                title = title,
                tag = Wave10JsonCodec.getString(obj, "tag", "Long-Commute Crockpot"),
                prepMinutes = Wave10JsonCodec.getInt(obj, "prepMinutes", 15),
                ingredientsCsv = Wave10JsonCodec.getString(obj, "ingredientsCsv", ""),
                tonightSelected = Wave10JsonCodec.getBool(obj, "tonightSelected", false),
            )
        }.ifEmpty { defaultRecipes() }
    }

    fun encodeRecipes(recipes: List<FamilyRecipeItem>): String {
        val arr = recipes.joinToString(",", "[", "]") { r ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(r.id)}\"," +
                "\"title\":\"${Wave10JsonCodec.esc(r.title)}\"," +
                "\"tag\":\"${Wave10JsonCodec.esc(r.tag)}\"," +
                "\"prepMinutes\":${r.prepMinutes}," +
                "\"ingredientsCsv\":\"${Wave10JsonCodec.esc(r.ingredientsCsv)}\"," +
                "\"tonightSelected\":${r.tonightSelected}" +
                "}"
        }
        return "{\"recipes\":$arr}"
    }

    fun recommendModeForToday(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
    ): Pair<Boolean, String> {
        val shift = shifts.firstOrNull { it.dateIso == todayIso }
            ?: return false to "Off-Clinic Day — Full Recipe Box & Grill favorites open."
        val clinic = clinics.firstOrNull { it.id == shift.clinicId }
        val oneWay = clinic?.oneWayMiles ?: (shift.roundTripMiles / 2.0)
        val isFar = oneWay >= 50.0 || shift.roundTripMiles >= 100.0
        val name = clinic?.name ?: shift.clinicId
        return if (isFar) {
            true to "Far Clinic ($name · ${roundTenthV84(oneWay)} mi one-way) — Long-Commute Crockpot night recommended!"
        } else {
            false to "Local/Mid Clinic ($name · ${roundTenthV84(oneWay)} mi one-way) — 20-Min Weeknight meal works great."
        }
    }
}

// ============================================================================
// WAVE 12.1 · BERKS STORE-AISLE GROCERY SORTER (Giant / Redner's / Weis / Walmart)
// ============================================================================

data class AisleGroceryItem(
    val id: String,
    val name: String,
    val aisle: String, // Produce | Meat | Dairy | Frozen | Dry Goods
    val storeChain: String, // Giant | Redner's | Weis | Walmart
    val checked: Boolean,
)

data class BerksAisleSorterState(
    val activeStore: String,
    val items: List<AisleGroceryItem>,
)

object BerksAisleGrocerySorterEngine {
    const val SETTINGS_KEY = "v84AisleGrocerySorterJson"
    val AISLES = listOf("Produce", "Meat", "Dairy", "Frozen", "Dry Goods")
    val STORES = listOf("Giant", "Redner's", "Weis", "Walmart")

    fun classifyIngredientToAisle(rawName: String): String {
        val low = rawName.lowercase(Locale.US)
        if (listOf("roast", "chicken", "steak", "beef", "bacon", "sausage", "turkey", "pork", "ground").any { low.contains(it) }) {
            return "Meat"
        }
        if (listOf("potato", "carrot", "pepper", "broccoli", "lime", "onion", "garlic", "lettuce", "apple").any { low.contains(it) }) {
            return "Produce"
        }
        if (listOf("cheddar", "cheese", "sour cream", "milk", "butter", "parmesan", "yogurt", "egg").any { low.contains(it) }) {
            return "Dairy"
        }
        if (listOf("frozen", "ice cream", "fries", "waffle", "pizza").any { low.contains(it) }) {
            return "Frozen"
        }
        return "Dry Goods"
    }

    fun defaultItems(): List<AisleGroceryItem> = listOf(
        AisleGroceryItem("ag-1", "Baby potatoes & carrots", "Produce", "Redner's", false),
        AisleGroceryItem("ag-2", "Chuck roast (3 lb)", "Meat", "Redner's", false),
        AisleGroceryItem("ag-3", "Shredded sharp cheddar & milk", "Dairy", "Redner's", false),
        AisleGroceryItem("ag-4", "Beef broth & onion soup mix", "Dry Goods", "Redner's", false),
    )

    fun parse(rawJson: String?): BerksAisleSorterState {
        if (rawJson.isNullOrBlank()) return BerksAisleSorterState("Redner's", defaultItems())
        val store = Wave10JsonCodec.getString(rawJson, "activeStore", "Redner's").ifBlank { "Redner's" }
        val arr = extractArraySliceV84(rawJson, "items")
        val items = Wave10JsonCodec.splitTopLevelObjects(arr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val name = Wave10JsonCodec.getString(obj, "name")
            if (id.isBlank() || name.isBlank()) null
            else AisleGroceryItem(
                id = id,
                name = name,
                aisle = Wave10JsonCodec.getString(obj, "aisle", classifyIngredientToAisle(name)),
                storeChain = Wave10JsonCodec.getString(obj, "storeChain", store),
                checked = Wave10JsonCodec.getBool(obj, "checked", false),
            )
        }.ifEmpty { defaultItems() }
        return BerksAisleSorterState(activeStore = store, items = items)
    }

    fun encode(state: BerksAisleSorterState): String {
        val arr = state.items.joinToString(",", "[", "]") { i ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(i.id)}\"," +
                "\"name\":\"${Wave10JsonCodec.esc(i.name)}\"," +
                "\"aisle\":\"${Wave10JsonCodec.esc(i.aisle)}\"," +
                "\"storeChain\":\"${Wave10JsonCodec.esc(i.storeChain)}\"," +
                "\"checked\":${i.checked}" +
                "}"
        }
        return "{\"activeStore\":\"${Wave10JsonCodec.esc(state.activeStore)}\",\"items\":$arr}"
    }

    fun pushRecipeIngredients(
        current: BerksAisleSorterState,
        recipe: FamilyRecipeItem,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): BerksAisleSorterState {
        val existingLower = current.items.map { it.name.lowercase(Locale.US) }.toSet()
        val added = recipe.ingredientsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && it.lowercase(Locale.US) !in existingLower }
            .mapIndexed { idx, ing ->
                AisleGroceryItem(
                    id = "aisle-$nowEpochMs-$idx",
                    name = ing,
                    aisle = classifyIngredientToAisle(ing),
                    storeChain = current.activeStore,
                    checked = false,
                )
            }
        return current.copy(items = added + current.items)
    }
}

// ============================================================================
// WAVE 13.1 · AUBREE & CHASE SCHOOL-LUNCH, BAND & DOUBLEHEADER COOLER GRID
// ============================================================================

data class KidsCoolerSlot(
    val id: String,
    val dayOrEvent: String,
    val aubreePack: String,
    val chasePack: String,
    val packedReady: Boolean,
)

object KidsLunchAndCoolerPackingGridEngine {
    const val SETTINGS_KEY = "v84KidsCoolerPackingGridJson"

    fun defaultSlots(): List<KidsCoolerSlot> = listOf(
        KidsCoolerSlot(
            id = "cg-mon-fri",
            dayOrEvent = "School Lunch (Weekday)",
            aubreePack = "Turkey wrap, strawberries, pretzel thins & 24oz water",
            chasePack = "Ham & cheddar sub, apple slices, string cheese & sports bottle",
            packedReady = false,
        ),
        KidsCoolerSlot(
            id = "cg-band-softball",
            dayOrEvent = "Aubree Band Comp / Softball DH",
            aubreePack = "Electrolyte packets, PB&J halves, grapes, cooling towel & ice blocks",
            chasePack = "Sideline snacks & extra water jug",
            packedReady = false,
        ),
        KidsCoolerSlot(
            id = "cg-baseball-bicyfl",
            dayOrEvent = "Chase Baseball DH / BICYFL Gridiron",
            aubreePack = "Bleacher snacks & hoodie",
            chasePack = "2 Gatorade Zero, orange wedges, turkey sliders & recovery protein bar",
            packedReady = false,
        ),
    )

    fun parseSlots(rawJson: String?): List<KidsCoolerSlot> {
        if (rawJson.isNullOrBlank()) return defaultSlots()
        val arr = extractArraySliceV84(rawJson, "slots").ifBlank { rawJson }
        return Wave10JsonCodec.splitTopLevelObjects(arr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val ev = Wave10JsonCodec.getString(obj, "dayOrEvent")
            if (id.isBlank() || ev.isBlank()) null
            else KidsCoolerSlot(
                id = id,
                dayOrEvent = ev,
                aubreePack = Wave10JsonCodec.getString(obj, "aubreePack", ""),
                chasePack = Wave10JsonCodec.getString(obj, "chasePack", ""),
                packedReady = Wave10JsonCodec.getBool(obj, "packedReady", false),
            )
        }.ifEmpty { defaultSlots() }
    }

    fun encodeSlots(slots: List<KidsCoolerSlot>): String {
        val arr = slots.joinToString(",", "[", "]") { s ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(s.id)}\"," +
                "\"dayOrEvent\":\"${Wave10JsonCodec.esc(s.dayOrEvent)}\"," +
                "\"aubreePack\":\"${Wave10JsonCodec.esc(s.aubreePack)}\"," +
                "\"chasePack\":\"${Wave10JsonCodec.esc(s.chasePack)}\"," +
                "\"packedReady\":${s.packedReady}" +
                "}"
        }
        return "{\"slots\":$arr}"
    }
}

// ============================================================================
// WAVE 14.1 · BIRDSBORO / EXETER / POTTSTOWN TAKEOUT SAVER & PIZZA-NIGHT POLL
// ============================================================================

data class TakeoutMemberOrder(
    val id: String,
    val spotName: String,
    val memberName: String,
    val exactOrder: String,
    val allergyOrNote: String,
)

data class FamilyTakeoutState(
    val pizzaPollWinner: String,
    val orders: List<TakeoutMemberOrder>,
)

object FamilyTakeoutOrdersAndPizzaPollEngine {
    const val SETTINGS_KEY = "v84FamilyTakeoutOrdersJson"
    val POLL_SPOTS = listOf(
        "Birdsboro Local Pizza & Hoagies",
        "Exeter / 422 Wood-Fired Pizza",
        "Pottstown Cheesesteaks & Wings",
    )

    fun defaultOrders(): List<TakeoutMemberOrder> = listOf(
        TakeoutMemberOrder("to-chad", "Birdsboro / Exeter Pizza & Subs", "Chad", "Large half-pepperoni & sausage, Italian toasted hoagie (hot peppers on side)", "Light mayo, extra oregano"),
        TakeoutMemberOrder("to-alyssa", "Birdsboro / Exeter Pizza & Subs", "Alyssa", "White garlic spinach & tomato slice + turkey provolone sub", "No raw onions"),
        TakeoutMemberOrder("to-aubree", "Birdsboro / Exeter Pizza & Subs", "Aubree", "Cheese pizza slices + garlic knots & marinara", "Extra garlic knots after band/softball"),
        TakeoutMemberOrder("to-chase", "Birdsboro / Exeter Pizza & Subs", "Chase", "Pepperoni pizza + crispy chicken tenders & fries", "BBQ + honey mustard cups"),
        TakeoutMemberOrder("to-donna", "Birdsboro / Exeter Pizza & Subs", "Mom Donna", "Small plain pizza (well-done crust) or chicken noodle soup", "Low salt when possible"),
    )

    fun parse(rawJson: String?): FamilyTakeoutState {
        if (rawJson.isNullOrBlank()) {
            return FamilyTakeoutState(POLL_SPOTS.first(), defaultOrders())
        }
        val winner = Wave10JsonCodec.getString(rawJson, "pizzaPollWinner", POLL_SPOTS.first()).ifBlank { POLL_SPOTS.first() }
        val arr = extractArraySliceV84(rawJson, "orders")
        val orders = Wave10JsonCodec.splitTopLevelObjects(arr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val member = Wave10JsonCodec.getString(obj, "memberName")
            if (id.isBlank() || member.isBlank()) null
            else TakeoutMemberOrder(
                id = id,
                spotName = Wave10JsonCodec.getString(obj, "spotName", winner),
                memberName = member,
                exactOrder = Wave10JsonCodec.getString(obj, "exactOrder", ""),
                allergyOrNote = Wave10JsonCodec.getString(obj, "allergyOrNote", ""),
            )
        }.ifEmpty { defaultOrders() }
        return FamilyTakeoutState(pizzaPollWinner = winner, orders = orders)
    }

    fun encode(state: FamilyTakeoutState): String {
        val arr = state.orders.joinToString(",", "[", "]") { o ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(o.id)}\"," +
                "\"spotName\":\"${Wave10JsonCodec.esc(o.spotName)}\"," +
                "\"memberName\":\"${Wave10JsonCodec.esc(o.memberName)}\"," +
                "\"exactOrder\":\"${Wave10JsonCodec.esc(o.exactOrder)}\"," +
                "\"allergyOrNote\":\"${Wave10JsonCodec.esc(o.allergyOrNote)}\"" +
                "}"
        }
        return "{\"pizzaPollWinner\":\"${Wave10JsonCodec.esc(state.pizzaPollWinner)}\",\"orders\":$arr}"
    }
}

// ============================================================================
// WAVES 11.2, 12.2, 13.2, 14.2 · WORK ENGINES (ZERO-PHI)
// ============================================================================

object FarClinicThermosMealPrepEngine {
    const val SETTINGS_KEY = "v84FarClinicMealPrepJson"

    fun checklistForDistance(oneWayMiles: Double): List<String> =
        if (oneWayMiles >= 50.0) {
            listOf(
                "Freeze 2 slim ice-packs tonight (50+ mi travel cooler)",
                "Pre-stage 32oz insulated coffee/water thermos for early Leave-By",
                "Pack high-protein clinic lunch + drive-home car snack (skip Turnpike fast food)",
                "Stage scrubs, badge & charger by door before bedtime",
            )
        } else {
            listOf(
                "Freeze 1 lunchbox ice-pack tonight",
                "Fill 24oz water bottle & morning travel mug",
                "Pack clinic lunch & afternoon snack",
            )
        }

    fun parseChecks(rawJson: String?): Map<String, Boolean> = parseBoolMapV84(rawJson)
    fun encodeChecks(checks: Map<String, Boolean>): String = encodeBoolMapV84(checks)
}

object PatchTestingRoomPrepEngine {
    const val SETTINGS_KEY = "v84PatchTestingPrepJson"
    val STEPS = listOf(
        "Verify T.R.U.E. Test / North American 80-Panel allergen chambers at room temp (Zero-PHI)",
        "Stage surgical skin marker, aluminum chamber tape & hypoallergenic Scanpor/paper tape",
        "Confirm upper-back prep supplies (plain water/gauze wipe — avoid topical steroid/alcohol residue)",
        "Stage 48-hour patch-removal & 96-hour final reading dry-back education handout",
        "Stage reading grid template & macro ring light for erythema/vesicle scoring",
    )

    fun parseChecks(rawJson: String?): Map<String, Boolean> = parseBoolMapV84(rawJson)
    fun encodeChecks(checks: Map<String, Boolean>): String = encodeBoolMapV84(checks)
}

data class ShiftHydrationRecoveryState(
    val dateIso: String,
    val waterOz: Int = 0,
    val targetOz: Int = 80,
    val compressionSocks: Boolean = false,
    val middayStretchDone: Boolean = false,
)

object ShiftHydrationAndStandingRecoveryEngine {
    const val SETTINGS_KEY = "v84ShiftHydrationRecoveryJson"

    fun parseForToday(rawJson: String?, todayIso: String): ShiftHydrationRecoveryState {
        if (rawJson.isNullOrBlank()) return ShiftHydrationRecoveryState(dateIso = todayIso)
        val date = Wave10JsonCodec.getString(rawJson, "dateIso", "")
        val target = Wave10JsonCodec.getInt(rawJson, "targetOz", 80).coerceAtLeast(32)
        if (date != todayIso) return ShiftHydrationRecoveryState(dateIso = todayIso, targetOz = target)
        return ShiftHydrationRecoveryState(
            dateIso = todayIso,
            waterOz = Wave10JsonCodec.getInt(rawJson, "waterOz", 0).coerceAtLeast(0),
            targetOz = target,
            compressionSocks = Wave10JsonCodec.getBool(rawJson, "compressionSocks", false),
            middayStretchDone = Wave10JsonCodec.getBool(rawJson, "middayStretchDone", false),
        )
    }

    fun encode(st: ShiftHydrationRecoveryState): String =
        "{" +
            "\"dateIso\":\"${Wave10JsonCodec.esc(st.dateIso)}\"," +
            "\"waterOz\":${st.waterOz}," +
            "\"targetOz\":${st.targetOz}," +
            "\"compressionSocks\":${st.compressionSocks}," +
            "\"middayStretchDone\":${st.middayStretchDone}" +
            "}"
}

data class ClinicPotluckEvent(
    val id: String,
    val dateIso: String,
    val clinicName: String,
    val dishBrought: String,
    val gearNote: String,
)

object ClinicPotluckAndAppreciationEngine {
    const val SETTINGS_KEY = "v84ClinicPotluckTrackerJson"

    fun defaultEvents(todayIso: String = LocalDate.now().toString()): List<ClinicPotluckEvent> = listOf(
        ClinicPotluckEvent(
            id = "cp-1",
            dateIso = todayIso,
            clinicName = "Exeter (Reading)",
            dishBrought = "Crockpot Buffalo Chicken Dip & Tortilla Scoops",
            gearNote = "Bring mini slow-cooker liner & extension cord",
        )
    )

    fun parseEvents(rawJson: String?): List<ClinicPotluckEvent> {
        if (rawJson.isNullOrBlank()) return defaultEvents()
        val arr = extractArraySliceV84(rawJson, "events").ifBlank { rawJson }
        return Wave10JsonCodec.splitTopLevelObjects(arr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val dish = Wave10JsonCodec.getString(obj, "dishBrought")
            if (id.isBlank() || dish.isBlank()) null
            else ClinicPotluckEvent(
                id = id,
                dateIso = Wave10JsonCodec.getString(obj, "dateIso", ""),
                clinicName = Wave10JsonCodec.getString(obj, "clinicName", "Exeter (Reading)"),
                dishBrought = dish,
                gearNote = Wave10JsonCodec.getString(obj, "gearNote", "Label lid & serving spoon"),
            )
        }.ifEmpty { defaultEvents() }
    }

    fun encodeEvents(events: List<ClinicPotluckEvent>): String {
        val arr = events.joinToString(",", "[", "]") { e ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(e.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(e.dateIso)}\"," +
                "\"clinicName\":\"${Wave10JsonCodec.esc(e.clinicName)}\"," +
                "\"dishBrought\":\"${Wave10JsonCodec.esc(e.dishBrought)}\"," +
                "\"gearNote\":\"${Wave10JsonCodec.esc(e.gearNote)}\"" +
                "}"
        }
        return "{\"events\":$arr}"
    }
}

// ============================================================================
// WAVES 11.3, 12.3, 13.3, 14.3 · SCOUTING ENGINES (#528 · FRONTIER · LODGE #5)
// ============================================================================

data class DutchOvenIngredientLine(
    val item: String,
    val scaledQty: Double,
    val unit: String,
)

data class ScaledDutchOvenPlan(
    val recipeId: String,
    val recipeName: String,
    val scoutCount: Int,
    val bakeTempF: Int,
    val ovens12InchNeeded: Int,
    val topBriquettesPerOven: Int,
    val bottomBriquettesPerOven: Int,
    val scaledIngredients: List<DutchOvenIngredientLine>,
)

object PatrolDutchOvenRecipeScalerEngine {
    const val SETTINGS_KEY = "v84PatrolDutchOvenScalerJson"

    data class Spec(
        val id: String,
        val name: String,
        val baseServings: Int,
        val bakeTempF: Int,
        val ingredients: List<Triple<String, Double, String>>,
    )

    val RECIPES = listOf(
        Spec(
            id = "do-mountain-man",
            name = "Dutch-Oven Mountain Man Breakfast",
            baseServings = 8,
            bakeTempF = 350,
            ingredients = listOf(
                Triple("Breakfast sausage", 1.0, "lb"),
                Triple("Frozen shredded hash browns", 30.0, "oz"),
                Triple("Large eggs", 12.0, "eggs"),
                Triple("Shredded cheddar cheese", 2.0, "cups"),
            ),
        ),
        Spec(
            id = "do-campfire-chili",
            name = "Hawk Mountain Campfire Beef & Bean Chili",
            baseServings = 8,
            bakeTempF = 325,
            ingredients = listOf(
                Triple("Lean ground beef", 2.0, "lbs"),
                Triple("Kidney & black beans", 3.0, "cans (15oz)"),
                Triple("Crushed tomatoes", 28.0, "oz"),
                Triple("Chili seasoning packets", 2.0, "pkts"),
            ),
        ),
        Spec(
            id = "do-peach-cobbler",
            name = "Scoutmaster Dutch-Oven Dump Peach Cobbler",
            baseServings = 8,
            bakeTempF = 375,
            ingredients = listOf(
                Triple("Sliced peaches in juice", 2.0, "cans (29oz)"),
                Triple("Yellow cake mix", 1.0, "box"),
                Triple("Unsalted butter", 1.0, "stick"),
                Triple("Cinnamon sugar", 2.0, "tbsp"),
            ),
        ),
    )

    fun parseConfig(rawJson: String?): Pair<Int, String> {
        if (rawJson.isNullOrBlank()) return 12 to RECIPES.first().id
        val scouts = Wave10JsonCodec.getInt(rawJson, "scoutCount", 12).coerceIn(4, 24)
        val recId = Wave10JsonCodec.getString(rawJson, "recipeId", RECIPES.first().id)
        return scouts to recId
    }

    fun encodeConfig(scoutCount: Int, recipeId: String): String =
        "{\"scoutCount\":${scoutCount.coerceIn(4, 24)},\"recipeId\":\"${Wave10JsonCodec.esc(recipeId)}\"}"

    fun scaleRecipe(scoutCount: Int, recipeId: String): ScaledDutchOvenPlan {
        val clamped = scoutCount.coerceIn(4, 24)
        val spec = RECIPES.firstOrNull { it.id == recipeId } ?: RECIPES.first()
        val factor = clamped.toDouble() / spec.baseServings.toDouble()
        val ovens = max(1, ceil(clamped / 10.0).toInt())
        val top = (17.0 + (spec.bakeTempF - 350) / 15.0).roundToInt()
        val bottom = (8.0 + (spec.bakeTempF - 350) / 25.0).roundToInt()
        return ScaledDutchOvenPlan(
            recipeId = spec.id,
            recipeName = spec.name,
            scoutCount = clamped,
            bakeTempF = spec.bakeTempF,
            ovens12InchNeeded = ovens,
            topBriquettesPerOven = top,
            bottomBriquettesPerOven = bottom,
            scaledIngredients = spec.ingredients.map { (name, baseQty, unit) ->
                DutchOvenIngredientLine(name, roundTenthV84(baseQty * factor), unit)
            },
        )
    }
}

data class GrubmasterSplitEvaluation(
    val scouts: Int,
    val meals: Int,
    val totalBudgetUsd: Double,
    val perScoutUsd: Double,
    val perMealUsd: Double,
    val withinFiveDollarTarget: Boolean,
    val verdictLine: String,
)

object CampoutGrubmasterCostSplitterEngine {
    const val SETTINGS_KEY = "v84GrubmasterCostSplitterJson"

    fun parseAndEvaluate(rawJson: String?): GrubmasterSplitEvaluation {
        val scouts = if (rawJson.isNullOrBlank()) 10 else Wave10JsonCodec.getInt(rawJson, "scouts", 10).coerceAtLeast(2)
        val meals = if (rawJson.isNullOrBlank()) 4 else Wave10JsonCodec.getInt(rawJson, "meals", 4).coerceAtLeast(1)
        val total = if (rawJson.isNullOrBlank()) 180.0 else Wave10JsonCodec.getDouble(rawJson, "estTotalUsd", 180.0).coerceAtLeast(0.0)
        return evaluate(scouts, meals, total)
    }

    fun evaluate(scouts: Int, meals: Int, totalBudgetUsd: Double): GrubmasterSplitEvaluation {
        val cleanScouts = max(2, scouts)
        val cleanMeals = max(1, meals)
        val perScout = roundCentsV84(totalBudgetUsd / cleanScouts)
        val perMeal = roundCentsV84(totalBudgetUsd / (cleanScouts * cleanMeals))
        val ok = perMeal <= 5.0
        val verdict = if (ok) {
            "On Grubmaster Target ($${String.format(Locale.US, "%.2f", perMeal)}/meal <= $5.00 goal) — Collect $${String.format(Locale.US, "%.2f", perScout)} per Scout."
        } else {
            val trimAmt = roundCentsV84(totalBudgetUsd - cleanScouts * cleanMeals * 5.0)
            "Above $5.00/meal target ($${String.format(Locale.US, "%.2f", perMeal)}/meal) — Trim ~$${String.format(Locale.US, "%.2f", trimAmt)} with bulk oatmeal/pasta swap."
        }
        return GrubmasterSplitEvaluation(
            scouts = cleanScouts,
            meals = cleanMeals,
            totalBudgetUsd = roundCentsV84(totalBudgetUsd),
            perScoutUsd = perScout,
            perMealUsd = perMeal,
            withinFiveDollarTarget = ok,
            verdictLine = verdict,
        )
    }

    fun encode(scouts: Int, meals: Int, estTotalUsd: Double): String =
        "{\"scouts\":${max(2, scouts)},\"meals\":${max(1, meals)},\"estTotalUsd\":${roundCentsV84(estTotalUsd)}}"
}

data class TrailFoodBearBagState(
    val totalCalories: Int = 2600,
    val totalWeightOz: Double = 22.0,
    val checks: Map<String, Boolean> = emptyMap(),
) {
    val caloriesPerOunce: Double get() = roundTenthV84(totalCalories / max(1.0, totalWeightOz))
    val isUltralightReady: Boolean get() = caloriesPerOunce >= 100.0
}

object TrailFoodCalorieWeightAndBearBagEngine {
    const val SETTINGS_KEY = "v84TrailFoodBearBagJson"
    val BEAR_BAG_CHECKS = listOf(
        "50 ft 550-paracord / slick Dynaglide throw line & rock sack",
        "Odor-proof OPSak liner + waterproof dry bag (all food, trash, toothpaste & lip balm inside!)",
        "Carabiner + PCT toggle stick (12 ft off ground, 6 ft below limb, 6 ft from trunk)",
        "Camp stove & smellables stored 200 ft downwind from patrol tents (Bearmuda Triangle)",
    )

    fun parse(rawJson: String?): TrailFoodBearBagState {
        if (rawJson.isNullOrBlank()) return TrailFoodBearBagState()
        return TrailFoodBearBagState(
            totalCalories = Wave10JsonCodec.getInt(rawJson, "totalCalories", 2600).coerceAtLeast(100),
            totalWeightOz = Wave10JsonCodec.getDouble(rawJson, "totalWeightOz", 22.0).coerceAtLeast(1.0),
            checks = parseBoolMapV84(rawJson),
        )
    }

    fun encode(st: TrailFoodBearBagState): String =
        "{\"totalCalories\":${st.totalCalories},\"totalWeightOz\":${st.totalWeightOz},\"checks\":${encodeBoolMapV84(st.checks)}}"
}

data class CohPotluckSignupState(
    val eventName: String = "Troop Court of Honor (Hawk Mountain #528)",
    val familyDish: String = "Baked Ziti Tray & Garlic Bread",
    val servingGearChecked: Boolean = false,
    val allergyCardChecked: Boolean = false,
)

object BlueGoldAndCohPotluckSignupEngine {
    const val SETTINGS_KEY = "v84CohPotluckSignupJson"

    fun parse(rawJson: String?): CohPotluckSignupState {
        if (rawJson.isNullOrBlank()) return CohPotluckSignupState()
        return CohPotluckSignupState(
            eventName = Wave10JsonCodec.getString(rawJson, "eventName", "Troop Court of Honor (Hawk Mountain #528)"),
            familyDish = Wave10JsonCodec.getString(rawJson, "familyDish", "Baked Ziti Tray & Garlic Bread"),
            servingGearChecked = Wave10JsonCodec.getBool(rawJson, "servingGearChecked", false),
            allergyCardChecked = Wave10JsonCodec.getBool(rawJson, "allergyCardChecked", false),
        )
    }

    fun encode(st: CohPotluckSignupState): String =
        "{" +
            "\"eventName\":\"${Wave10JsonCodec.esc(st.eventName)}\"," +
            "\"familyDish\":\"${Wave10JsonCodec.esc(st.familyDish)}\"," +
            "\"servingGearChecked\":${st.servingGearChecked}," +
            "\"allergyCardChecked\":${st.allergyCardChecked}" +
            "}"
}

// ============================================================================
// WAVES 11.4, 12.4, 13.4, 14.4 · DRIVING ENGINES (DUAL-KIA FLEET)
// ============================================================================

data class MonthlyFuelVsReimbRow(
    val yearMonth: String,
    val carMiles: Double,
    val reimbEarnedUsd: Double,
    val estimatedFuelUsd: Double,
    val netTaxFreeProfitUsd: Double,
)

object MonthlyFuelVsReimbursementChartEngine {
    const val SETTINGS_KEY = "v84FuelVsReimbProfitJson"

    fun parseConfig(rawJson: String?): Pair<Double, Double> {
        if (rawJson.isNullOrBlank()) return 31.5 to 3.29
        val mpg = Wave10JsonCodec.getDouble(rawJson, "kiaMpg", 31.5).coerceAtLeast(15.0)
        val gas = Wave10JsonCodec.getDouble(rawJson, "avgGasPriceUsd", 3.29).coerceAtLeast(1.50)
        return mpg to gas
    }

    fun encodeConfig(kiaMpg: Double, avgGasPriceUsd: Double): String =
        "{\"kiaMpg\":${roundTenthV84(kiaMpg)},\"avgGasPriceUsd\":${roundCentsV84(avgGasPriceUsd)}}"

    fun computeMonthlyBars(
        shifts: List<ShiftEntity>,
        settings: Map<String, String>,
    ): List<MonthlyFuelVsReimbRow> {
        val (mpg, gasPrice) = parseConfig(settings[SETTINGS_KEY])
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

        val grouped = LinkedHashMap<String, Triple<Double, Double, Double>>()
        for (s in shifts) {
            if (s.dateIso.length < 7) continue
            val ym = s.dateIso.substring(0, 7)
            val prev = grouped[ym] ?: Triple(0.0, 0.0, 0.0)
            val elig = if (!CommuteMath.isClinicReimbursable(s.clinicId)) 0.0 else max(0.0, s.roundTripMiles - deduct)
            val reimb = elig * rate
            val fuel = (s.roundTripMiles / mpg) * gasPrice
            grouped[ym] = Triple(prev.first + s.roundTripMiles, prev.second + reimb, prev.third + fuel)
        }

        if (grouped.isEmpty()) {
            val curYm = LocalDate.now().toString().substring(0, 7)
            return listOf(MonthlyFuelVsReimbRow(curYm, 0.0, 0.0, 0.0, 0.0))
        }

        return grouped.entries
            .sortedByDescending { it.key }
            .take(6)
            .map { (ym, t) ->
                MonthlyFuelVsReimbRow(
                    yearMonth = ym,
                    carMiles = roundTenthV84(t.first),
                    reimbEarnedUsd = roundCentsV84(t.second),
                    estimatedFuelUsd = roundCentsV84(t.third),
                    netTaxFreeProfitUsd = roundCentsV84(t.second - t.third),
                )
            }
    }
}

object DualKiaTrunkGroceryLoadoutEngine {
    const val SETTINGS_KEY = "v84DualKiaTrunkGroceryJson"
    val ITEMS = listOf(
        "3 Reusable heavy-duty grocery totes + 2 zipped insulated cold/freezer bags",
        "Collapsible trunk organizer crate (keeps milk jugs & jars upright on US-422)",
        "Cargo net / headrest bag hooks for bread, eggs & fragile produce",
        "Hard-sided sideline/grocery cooler + paper towels in sub-trunk tray",
    )

    fun parse(rawJson: String?): Pair<String, Map<String, Boolean>> {
        if (rawJson.isNullOrBlank()) return "kia-2016" to emptyMap()
        val veh = Wave10JsonCodec.getString(rawJson, "vehicleKey", "kia-2016").ifBlank { "kia-2016" }
        return veh to parseBoolMapV84(rawJson)
    }

    fun encode(vehicleKey: String, checks: Map<String, Boolean>): String =
        "{\"vehicleKey\":\"${Wave10JsonCodec.esc(vehicleKey)}\",\"checks\":${encodeBoolMapV84(checks)}}"
}

object SundayBackseatCleanoutAndGearResetEngine {
    const val SETTINGS_KEY = "v84SundayBackseatResetJson"
    val STEPS = listOf(
        "Pull out Aubree softball/band bags & Chase baseball/BICYFL cleats to air out in garage",
        "Collect stray water bottles, lunch containers & hoodie layers from backseat",
        "Shake out rear WeatherTech / floor mats & wipe mud off door sills",
        "Drop fresh dryer sheet / activated-charcoal odor pouch into sports duffel zone",
    )

    fun parse(rawJson: String?): Pair<String, Map<String, Boolean>> {
        if (rawJson.isNullOrBlank()) return "" to emptyMap()
        val last = Wave10JsonCodec.getString(rawJson, "lastSundayIso", "")
        return last to parseBoolMapV84(rawJson)
    }

    fun encode(lastSundayIso: String, checks: Map<String, Boolean>): String =
        "{\"lastSundayIso\":\"${Wave10JsonCodec.esc(lastSundayIso)}\",\"checks\":${encodeBoolMapV84(checks)}}"
}

data class CurbsidePickupState(
    val baySpot: String = "Curbside Spot #3",
    val anchorNote: String = "Flat cargo mat w/ folded towel wedge under front edge so pizza boxes stay level",
    val arrivedEpochMs: Long = 0L,
)

object FastCurbsidePickupTimerAndAnchorEngine {
    const val SETTINGS_KEY = "v84CurbsidePickupTimerJson"

    fun parse(rawJson: String?): CurbsidePickupState {
        if (rawJson.isNullOrBlank()) return CurbsidePickupState()
        return CurbsidePickupState(
            baySpot = Wave10JsonCodec.getString(rawJson, "baySpot", "Curbside Spot #3"),
            anchorNote = Wave10JsonCodec.getString(
                rawJson,
                "anchorNote",
                "Flat cargo mat w/ folded towel wedge under front edge so pizza boxes stay level",
            ),
            arrivedEpochMs = Wave10JsonCodec.getDouble(rawJson, "arrivedEpochMs", 0.0).toLong(),
        )
    }

    fun encode(st: CurbsidePickupState): String =
        "{" +
            "\"baySpot\":\"${Wave10JsonCodec.esc(st.baySpot)}\"," +
            "\"anchorNote\":\"${Wave10JsonCodec.esc(st.anchorNote)}\"," +
            "\"arrivedEpochMs\":${st.arrivedEpochMs}" +
            "}"
}

// ============================================================================
// WAVES 11.5, 12.5, 13.5, 14.5 · DEDICATED PLAYSTATION HUB ENGINES
// ============================================================================

data class Ps5QuickSessionOption(
    val gameTitle: String,
    val minMinutes: Int,
    val biteSizedObjective: String,
)

object Ps5ThirtyMinuteWeeknightPickerEngine {
    const val SETTINGS_KEY = "v84Ps5ThirtyMinPickerJson"

    val ALL_OPTIONS = listOf(
        Ps5QuickSessionOption("MLB The Show 26", 15, "1 Phillies Quick-Counts 9-inning game (~22m) or 2 RTTS series games"),
        Ps5QuickSessionOption("Marvel's Spider-Man 2", 15, "Clear 2 NYC district crime/Marko's Memory nodes & upgrade 1 Suit Tech slot"),
        Ps5QuickSessionOption("College Football 27", 20, "Advance 1 Penn State Dynasty recruiting week + Offense-Only 6-min quarter game"),
        Ps5QuickSessionOption("Madden 27", 20, "Weekly Eagles training drills + Play-the-Moments divisional matchup"),
        Ps5QuickSessionOption("Jurassic World Evolution 3", 20, "Complete 1 fossil expedition, incubate clutch & storm-proof paddock fences"),
        Ps5QuickSessionOption("Star Wars Jedi: Survivor", 20, "1 Jedi Meditation Chamber puzzle or 1 Caij bounty target on Koboh"),
        Ps5QuickSessionOption("Hogwarts Legacy", 15, "3 Merlin Trials + Room of Requirement potion/beast harvest loop"),
        Ps5QuickSessionOption("Watch Dogs 2 / Watch Dogs: Legion", 15, "2 DedSec borough tech-point pickups + 1 stealth Ghost infiltration"),
        Ps5QuickSessionOption("NBA 2K / EA Sports NHL", 15, "Fast 5-min quarter Sixers game or 4-min period Flyers divisional clash"),
    )

    fun parseMinutes(rawJson: String?): Int =
        if (rawJson.isNullOrBlank()) 30 else Wave10JsonCodec.getInt(rawJson, "minutesAvailable", 30).coerceIn(10, 120)

    fun encodeMinutes(minutes: Int): String = "{\"minutesAvailable\":${minutes.coerceIn(10, 120)}}"

    fun matchingSessions(minutesAvailable: Int): List<Ps5QuickSessionOption> =
        ALL_OPTIONS.filter { minutesAvailable >= it.minMinutes }
}

data class Mlb26BullpenArm(
    val name: String,
    val role: String,
    val staminaPct: Int,
)

data class Mlb26LineupBullpenState(
    val battingOrder: List<String>,
    val rotationNextSpot: Int,
    val rotation: List<String>,
    val bullpen: List<Mlb26BullpenArm>,
)

object Mlb26BattingRotationBullpenEngine {
    const val SETTINGS_KEY = "v84Mlb26LineupBullpenJson"

    fun defaultState(): Mlb26LineupBullpenState = Mlb26LineupBullpenState(
        battingOrder = listOf(
            "1. Kyle Schwarber (DH · L)",
            "2. Trea Turner (SS · R)",
            "3. Bryce Harper (1B · L)",
            "4. Alec Bohm (3B · R)",
            "5. Bryson Stott (2B · L)",
            "6. Nick Castellanos (RF · R)",
            "7. J.T. Realmuto (C · R)",
            "8. Brandon Marsh (LF · L)",
            "9. Johan Rojas (CF · R)",
        ),
        rotationNextSpot = 0,
        rotation = listOf(
            "SP1 Zack Wheeler (Ace)",
            "SP2 Aaron Nola",
            "SP3 Cristopher Sanchez (LHP)",
            "SP4 Ranger Suarez (LHP)",
            "SP5 Andrew Painter",
        ),
        bullpen = listOf(
            Mlb26BullpenArm("Orion Kerkering / Closer", "CP (9th)", 92),
            Mlb26BullpenArm("Matt Strahm (LHP)", "SU (8th)", 85),
            Mlb26BullpenArm("Jose Alvarado (LHP)", "SU (7th/8th)", 78),
        ),
    )

    fun parse(rawJson: String?): Mlb26LineupBullpenState {
        val def = defaultState()
        if (rawJson.isNullOrBlank()) return def
        val spot = Wave10JsonCodec.getInt(rawJson, "rotationNextSpot", 0) % def.rotation.size
        val bpArr = extractArraySliceV84(rawJson, "bullpen")
        val bp = Wave10JsonCodec.splitTopLevelObjects(bpArr).mapNotNull { obj ->
            val n = Wave10JsonCodec.getString(obj, "name")
            if (n.isBlank()) null
            else Mlb26BullpenArm(
                name = n,
                role = Wave10JsonCodec.getString(obj, "role", "RP"),
                staminaPct = Wave10JsonCodec.getInt(obj, "staminaPct", 85).coerceIn(0, 100),
            )
        }.ifEmpty { def.bullpen }
        return def.copy(rotationNextSpot = spot, bullpen = bp)
    }

    fun encode(st: Mlb26LineupBullpenState): String {
        val bpJson = st.bullpen.joinToString(",", "[", "]") { arm ->
            "{\"name\":\"${Wave10JsonCodec.esc(arm.name)}\",\"role\":\"${Wave10JsonCodec.esc(arm.role)}\",\"staminaPct\":${arm.staminaPct}}"
        }
        return "{\"rotationNextSpot\":${st.rotationNextSpot},\"bullpen\":$bpJson}"
    }
}

data class Cfb27ProtectedRivalry(
    val id: String,
    val matchup: String,
    val trophyOrTag: String,
    val lockedAnnual: Boolean,
)

data class Cfb27RealignmentState(
    val confGamesCount: Int,
    val rivalries: List<Cfb27ProtectedRivalry>,
)

object Cfb27ConferenceRealignmentEngine {
    const val SETTINGS_KEY = "v84Cfb27RealignmentJson"

    fun defaultRivalries(): List<Cfb27ProtectedRivalry> = listOf(
        Cfb27ProtectedRivalry("riv-psu-osu", "Penn State vs. Ohio State", "White Out Protected Annual", true),
        Cfb27ProtectedRivalry("riv-psu-pitt", "Penn State vs. Pitt (Keystone)", "Keystone Classic Revival", true),
        Cfb27ProtectedRivalry("riv-psu-msu", "Penn State vs. Michigan State", "Land-Grant Trophy", true),
        Cfb27ProtectedRivalry("riv-psu-umd", "Penn State vs. Maryland", "Border Recruiting Battle", false),
    )

    fun parse(rawJson: String?): Cfb27RealignmentState {
        if (rawJson.isNullOrBlank()) return Cfb27RealignmentState(9, defaultRivalries())
        val games = Wave10JsonCodec.getInt(rawJson, "confGamesCount", 9).let { if (it == 8) 8 else 9 }
        val arr = extractArraySliceV84(rawJson, "rivalries")
        val rivs = Wave10JsonCodec.splitTopLevelObjects(arr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val m = Wave10JsonCodec.getString(obj, "matchup")
            if (id.isBlank() || m.isBlank()) null
            else Cfb27ProtectedRivalry(
                id = id,
                matchup = m,
                trophyOrTag = Wave10JsonCodec.getString(obj, "trophyOrTag", "Custom Dynasty Rule"),
                lockedAnnual = Wave10JsonCodec.getBool(obj, "lockedAnnual", true),
            )
        }.ifEmpty { defaultRivalries() }
        return Cfb27RealignmentState(confGamesCount = games, rivalries = rivs)
    }

    fun encode(st: Cfb27RealignmentState): String {
        val arr = st.rivalries.joinToString(",", "[", "]") { r ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(r.id)}\"," +
                "\"matchup\":\"${Wave10JsonCodec.esc(r.matchup)}\"," +
                "\"trophyOrTag\":\"${Wave10JsonCodec.esc(r.trophyOrTag)}\"," +
                "\"lockedAnnual\":${r.lockedAnnual}" +
                "}"
        }
        return "{\"confGamesCount\":${st.confGamesCount},\"rivalries\":$arr}"
    }
}

object SpiderMan2SuitGadgetPhotoEngine {
    const val SETTINGS_KEY = "v84SpiderMan2SuitGadgetJson"
    val ITEMS = listOf(
        "Suit Tech Track: Health (Max HP & Parry Rejuvenation)",
        "Suit Tech Track: Damage (Air Marshal & Combo Boost)",
        "Suit Tech Track: Focus (Double Focus Bar & Finisher Heal)",
        "Suit Tech Track: Traversal (All-Seeing & Web-Wing Speed)",
        "Web Gadget Maxed: Web-Shooter + Upshot + Web Grabber",
        "Web Gadget Maxed: Sonic Burst + Ricochet Web",
        "Photo-Mode Shot: Sunset Web-Wings Glide Across East River / Brooklyn Bridge",
        "Photo-Mode Shot: Symbiote Surge vs. Venomized Skyline",
    )

    fun parseChecks(rawJson: String?): Map<String, Boolean> = parseBoolMapV84(rawJson)
    fun encodeChecks(checks: Map<String, Boolean>): String = encodeBoolMapV84(checks)
}

// ============================================================================
// WAVES 11–14 · 🚗 2023 KIA SOUL 10.25" ANDROID AUTO ENGINE
// ============================================================================

data class BerksGroceryDetourStop(
    val id: String,
    val storeName: String,
    val corridorNote: String,
    val detourMinutes: Int,
    val navigationAddress: String,
)

object AndroidAutoWaves11To14Engine {
    const val CMD_DINNER_MISSING_GROCERIES_READOUT = "cmd:v84_dinner_missing_groceries"
    const val FOLDER_BERKS_GROCERY_DETOURS = "folder:v84_berks_grocery_detours"
    const val CMD_TOURNAMENT_COOLER_READOUT = "cmd:v84_tournament_cooler_readout"
    const val CMD_TAKEOUT_PICKUP_WINDOW_READBACK = "cmd:v84_takeout_pickup_readback"

    fun berksGroceryDetours(): List<BerksGroceryDetourStop> = listOf(
        BerksGroceryDetourStop(
            id = "gro-redners-doug",
            storeName = "Redner's Warehouse Markets (Douglassville)",
            corridorNote = "US-422 Corridor right into Birdsboro 19508",
            detourMinutes = 2,
            navigationAddress = "Redner's Warehouse Markets, Douglassville, PA 19518",
        ),
        BerksGroceryDetourStop(
            id = "gro-giant-exeter",
            storeName = "Giant Food Stores (Exeter Commons)",
            corridorNote = "Perkiomen Ave / US-422 East",
            detourMinutes = 3,
            navigationAddress = "Giant Food Stores, 4655 Perkiomen Ave, Reading, PA 19606",
        ),
        BerksGroceryDetourStop(
            id = "gro-weis-exeter",
            storeName = "Weis Markets (Exeter / Birdsboro Corridor)",
            corridorNote = "PA-562 / Shelbourne Rd",
            detourMinutes = 4,
            navigationAddress = "Weis Markets, Reading, PA 19606",
        ),
        BerksGroceryDetourStop(
            id = "gro-walmart-exeter",
            storeName = "Walmart Supercenter (Exeter)",
            corridorNote = "Township Line Rd off US-422",
            detourMinutes = 5,
            navigationAddress = "Walmart Supercenter, 5370 Allentown Pike, Reading, PA 19606",
        ),
    )

    fun buildDinnerAndMissingGroceriesCarRow(settings: Map<String, String>): CarMediaDeckItem {
        val recipes = FamilyRecipeBoxAndCrockpotEngine.parseRecipes(settings[FamilyRecipeBoxAndCrockpotEngine.SETTINGS_KEY])
        val tonight = recipes.firstOrNull { it.tonightSelected } ?: recipes.first()
        val sorter = BerksAisleGrocerySorterEngine.parse(settings[BerksAisleGrocerySorterEngine.SETTINGS_KEY])
        val missing = sorter.items.filter { !it.checked }
        val missingSpeech = if (missing.isEmpty()) {
            "All grocery ingredients are checked off."
        } else {
            "Missing ${missing.size} items at ${sorter.activeStore}: ${missing.take(5).joinToString(", ") { "${it.name} in ${it.aisle}" }}."
        }
        return CarMediaDeckItem(
            mediaId = CMD_DINNER_MISSING_GROCERIES_READOUT,
            title = "🍲 Tonight: ${tonight.title.take(30)} (${missing.size} Needed)",
            subtitle = "${tonight.tag} · ${sorter.activeStore} list · Tap to hear missing ingredients",
            isBrowsable = false,
            spokenScript = "Tonight's Geist family dinner is ${tonight.title}, tagged ${tonight.tag}. $missingSpeech",
        )
    }

    fun buildBerksGroceryDetourDrawerItems(settings: Map<String, String>): List<CarMediaDeckItem> {
        val sorter = BerksAisleGrocerySorterEngine.parse(settings[BerksAisleGrocerySorterEngine.SETTINGS_KEY])
        val openCnt = sorter.items.count { !it.checked }
        return berksGroceryDetours().map { stop ->
            CarMediaDeckItem(
                mediaId = "berks_gro:${stop.id}",
                title = "🛒 +${stop.detourMinutes}m · ${stop.storeName}",
                subtitle = "${stop.corridorNote} · $openCnt aisle items open · Tap to Route",
                isBrowsable = false,
                navigationQuery = stop.navigationAddress,
                spokenScript = "Routing to ${stop.storeName}, approximately ${stop.detourMinutes} minutes detour on your drive home to Birdsboro 19508. You have $openCnt grocery items open.",
            )
        }
    }

    fun buildTournamentCoolerCarRow(settings: Map<String, String>): CarMediaDeckItem {
        val slots = KidsLunchAndCoolerPackingGridEngine.parseSlots(settings[KidsLunchAndCoolerPackingGridEngine.SETTINGS_KEY])
        val unpacked = slots.filter { !it.packedReady }
        val speech = if (unpacked.isEmpty()) {
            "All Aubree and Chase tournament coolers and lunch grids are packed and ready for departure."
        } else {
            "Cooler check before departure: ${unpacked.joinToString(". ") { "${it.dayOrEvent}: Aubree needs ${it.aubreePack}, Chase needs ${it.chasePack}" }}."
        }
        return CarMediaDeckItem(
            mediaId = CMD_TOURNAMENT_COOLER_READOUT,
            title = "🧊 Saturday Cooler & Concession Check (${slots.size - unpacked.size}/${slots.size} Packed)",
            subtitle = if (unpacked.isEmpty()) "All Aubree & Chase coolers ready!" else "Tap to hear unpacked cooler & sideline snacks",
            isBrowsable = false,
            spokenScript = speech,
        )
    }

    fun buildTakeoutPickupWindowCarRow(settings: Map<String, String>): CarMediaDeckItem {
        val takeout = FamilyTakeoutOrdersAndPizzaPollEngine.parse(settings[FamilyTakeoutOrdersAndPizzaPollEngine.SETTINGS_KEY])
        val orderSummary = takeout.orders.joinToString(". ") { "${it.memberName}: ${it.exactOrder}" }
        return CarMediaDeckItem(
            mediaId = CMD_TAKEOUT_PICKUP_WINDOW_READBACK,
            title = "🍕 Pickup-Window Takeout Readback (${takeout.orders.size} Orders)",
            subtitle = "${takeout.pizzaPollWinner} · Tap to hear everyone's exact order",
            isBrowsable = false,
            spokenScript = "Family takeout order for ${takeout.pizzaPollWinner}. $orderSummary.",
        )
    }
}
