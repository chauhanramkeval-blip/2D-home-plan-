package com.example.data.model

import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class PlotPreset(val label: String, val widthFt: Float, val lengthFt: Float) {
    P_20X40("20×40", 20f, 40f),
    P_20X60("20×60", 20f, 60f),
    P_25X50("25×50", 25f, 50f),
    P_30X40("30×40", 30f, 40f),
    CUSTOM("Custom", 20f, 60f)
}

enum class FacingDirection(val label: String, val shortLabel: String, val northAngleDeg: Float) {
    NORTH("North", "N", 180f),
    SOUTH("South", "S", 0f),
    EAST("East", "E", 90f),
    WEST("West", "W", 270f)
}

enum class LayoutPreset(val label: String, val subtitle: String) {
    ONE_BHK("1 BHK", "Compact Starter Home"),
    TWO_BHK("2 BHK", "Family Standard Plan"),
    DUPLEX_GROUND("Duplex (GF)", "Grand Hall + Internal Stair")
}

enum class KitchenType(val label: String) {
    OPEN("Open"),
    CLOSED("Closed")
}

enum class StaircasePlacement(val label: String) {
    INSIDE_HALL("Inside Hall"),
    OUTSIDE_PARKING("Outside / Front")
}

enum class BlueprintTheme(val label: String) {
    WHITE("White Blueprint"),
    CLASSIC_BLUE("Classic Blue")
}

enum class RoomType(val label: String) {
    LIVING("Living Hall"),
    MASTER_BEDROOM("Master Bedroom"),
    BEDROOM("Bedroom"),
    KITCHEN("Kitchen"),
    BATHROOM("Bathroom"),
    STAIRCASE("Staircase"),
    PARKING("Parking"),
    POOJA("Pooja Room"),
    STORE("Store Room"),
    OTS("OTS Duct"),
    PASSAGE("Passage"),
    DINING("Dining"),
    UTILITY("Utility / Balcony"),
    OTHER("Other")
}

enum class RoomAnchor(val label: String) {
    AUTO("Auto-place"),
    NEAR_HALL("Near Hall"),
    FRONT("Front"),
    BACK("Back")
}

enum class OpeningKind(val label: String, val shortPrefix: String) {
    DOOR("Door", "D"),
    WINDOW("Window", "W")
}

enum class WallSide {
    TOP, BOTTOM, LEFT, RIGHT
}

data class Setbacks(
    val frontFt: Float = 3f,
    val backFt: Float = 2f,
    val leftFt: Float = 0f,
    val rightFt: Float = 0f
)

data class RoomSizeOverride(
    val widthFt: Float,
    val lengthFt: Float
)

data class CustomRoomSpec(
    val id: String,
    val name: String,
    val type: RoomType,
    val widthFt: Float,
    val lengthFt: Float,
    val anchor: RoomAnchor = RoomAnchor.AUTO
)

data class OpeningPreset(
    val id: String,
    val label: String,
    val kind: OpeningKind,
    val widthFt: Float,
    val heightFt: Float
)

data class GlobalOpeningSizes(
    val mainDoorWidthFt: Float = 3.5f,
    val mainDoorHeightFt: Float = 7.0f,
    val roomDoorWidthFt: Float = 3.0f,
    val roomDoorHeightFt: Float = 7.0f,
    val bathDoorWidthFt: Float = 2.5f,
    val bathDoorHeightFt: Float = 7.0f,
    val standardWindowWidthFt: Float = 4.0f,
    val standardWindowHeightFt: Float = 4.0f,
    val kitchenWindowWidthFt: Float = 3.0f,
    val kitchenWindowHeightFt: Float = 3.0f,
    val ventilatorWidthFt: Float = 2.0f,
    val ventilatorHeightFt: Float = 1.5f
)

data class OpeningItem(
    val id: String,
    val kind: OpeningKind,
    val side: WallSide,
    val widthFt: Float,
    val heightFt: Float,
    val offsetRatio: Float = 0.5f,
    val label: String? = null
)

data class DoorOpening(
    val side: WallSide,
    val offsetRatio: Float, // 0..1 along that wall from start (left/top)
    val widthFt: Float,
    val heightFt: Float = 7.0f,
    val swingInward: Boolean = true,
    val hingeAtStart: Boolean = true,
    val isMainGate: Boolean = false,
    val label: String? = null
)

data class WindowOpening(
    val side: WallSide,
    val offsetRatio: Float, // center position 0..1 along that wall
    val widthFt: Float,
    val heightFt: Float = 4.0f,
    val label: String? = null
)

data class StairSpec(
    val horizontal: Boolean = false,
    val upTowardEnd: Boolean = true,
    val steps: Int = 11,
    val label: String = "UP"
)

data class FloorRoom(
    val id: String,
    val defaultName: String,
    val displayName: String,
    val type: RoomType,
    val xFt: Float,
    val yFt: Float,
    val widthFt: Float,
    val lengthFt: Float,
    val isBuiltUp: Boolean = true,
    val doors: List<DoorOpening> = emptyList(),
    val windows: List<WindowOpening> = emptyList(),
    val stairSpec: StairSpec? = null,
    val vastuTag: String? = null,
    val openWalls: Set<WallSide> = emptySet(),
    val isCustom: Boolean = false,
    val anchor: RoomAnchor? = null
) {
    val areaSqFt: Float
        get() = widthFt * lengthFt

    val dimensionLabel: String
        get() = "${formatFeetInches(widthFt)} × ${formatFeetInches(lengthFt)}"

    val decimalSizeLabel: String
        get() = "${formatFeetDecimal(widthFt)}' × ${formatFeetDecimal(lengthFt)}'"
}

/** Alias matching common naming conventions */
typealias RoomItem = FloorRoom
typealias PlanConfig = FloorPlanConfig

data class FloorPlanConfig(
    val planId: String = "default_20x60",
    val planTitle: String = "20×60 Indian Family Home",
    val plotWidthFt: Float = 20f,
    val plotLengthFt: Float = 60f,
    val facing: FacingDirection = FacingDirection.NORTH,
    val vastuEnabled: Boolean = true,
    val setbacks: Setbacks = Setbacks(frontFt = 3f, backFt = 2f, leftFt = 0f, rightFt = 0f),
    val layoutPreset: LayoutPreset = LayoutPreset.TWO_BHK,
    val includeLiving: Boolean = true,
    val bedroomCount: Int = 2,
    val attachedBathEnabled: Boolean = true,
    val commonBathEnabled: Boolean = true,
    val kitchenType: KitchenType = KitchenType.OPEN,
    val staircasePlacement: StaircasePlacement = StaircasePlacement.OUTSIDE_PARKING,
    val includeParking: Boolean = true,
    val includePooja: Boolean = true,
    val includeStore: Boolean = false,
    val includeOts: Boolean = true,
    val showFurniture: Boolean = true,
    val showGrid: Boolean = true,
    val blueprintTheme: BlueprintTheme = BlueprintTheme.WHITE,
    val costRatePerSqFt: Float = 1850f,
    val customRoomNames: Map<String, String> = emptyMap(),
    val roomSizeOverrides: Map<String, RoomSizeOverride> = emptyMap(),
    val customRooms: List<CustomRoomSpec> = emptyList(),
    val globalOpenings: GlobalOpeningSizes = GlobalOpeningSizes(),
    val customOpeningPresets: List<OpeningPreset> = emptyList(),
    val roomOpeningsOverrides: Map<String, List<OpeningItem>> = emptyMap()
)

data class GeneratedFloorPlan(
    val config: FloorPlanConfig,
    val plotWidthFt: Float,
    val plotLengthFt: Float,
    val buildableXFt: Float,
    val buildableYFt: Float,
    val buildableWidthFt: Float,
    val buildableLengthFt: Float,
    val rooms: List<FloorRoom>,
    val totalPlotAreaSqFt: Float,
    val builtUpAreaSqFt: Float,
    val openAndOtsAreaSqFt: Float,
    val estimatedCostInr: Long,
    val vastuNotes: List<String>,
    val cornerLabels: CornerLabels
)

data class CornerLabels(
    val topLeft: String,
    val topRight: String,
    val bottomLeft: String,
    val bottomRight: String,
    val topEdge: String,
    val bottomEdge: String,
    val leftEdge: String,
    val rightEdge: String
)

data class SavedPlanEntry(
    val id: String,
    val title: String,
    val updatedAtMillis: Long,
    val config: FloorPlanConfig
)

fun formatFeetInches(feet: Float): String {
    val safe = feet.coerceAtLeast(0f)
    val totalInches = (safe * 12f).roundToInt()
    val ft = totalInches / 12
    val inches = totalInches % 12
    return "$ft'$inches\""
}

fun formatFeetDecimal(feet: Float): String {
    val rounded = (feet * 10f).roundToInt() / 10f
    return if (rounded % 1f == 0f) {
        String.format(Locale.US, "%.1f", rounded)
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}

fun formatOpeningTag(prefix: String, widthFt: Float): String {
    val clean = if (widthFt % 1f == 0f) {
        widthFt.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", widthFt).trimEnd('0').trimEnd('.')
    }
    return "$prefix $clean'"
}

fun formatNumberSqFt(value: Float): String {
    return String.format(Locale.US, "%,d", value.roundToInt())
}

fun formatInr(amount: Long): String {
    if (amount <= 0L) return "₹0"
    val digits = amount.toString()
    if (digits.length <= 3) return "₹$digits"
    val lastThree = digits.takeLast(3)
    val remaining = digits.dropLast(3)
    val grouped = remaining.reversed().chunked(2).joinToString(",").reversed()
    return "₹$grouped,$lastThree"
}

fun formatInrShort(amount: Long): String {
    return when {
        amount >= 10_000_000L -> String.format(Locale.US, "₹%.2f Cr", amount / 10_000_000.0)
        amount >= 100_000L -> String.format(Locale.US, "₹%.1f L", amount / 100_000.0)
        else -> formatInr(amount)
    }
}

fun computeEstimatedCost(builtUpSqFt: Float, ratePerSqFt: Float): Long {
    return (builtUpSqFt * ratePerSqFt).roundToLong()
}
