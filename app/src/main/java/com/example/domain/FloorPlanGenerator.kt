package com.example.domain

import com.example.data.model.CornerLabels
import com.example.data.model.DoorOpening
import com.example.data.model.FacingDirection
import com.example.data.model.FloorPlanConfig
import com.example.data.model.FloorRoom
import com.example.data.model.GeneratedFloorPlan
import com.example.data.model.KitchenType
import com.example.data.model.LayoutPreset
import com.example.data.model.RoomType
import com.example.data.model.StairSpec
import com.example.data.model.StaircasePlacement
import com.example.data.model.WallSide
import com.example.data.model.WindowOpening
import com.example.data.model.computeEstimatedCost
import kotlin.math.max
import kotlin.math.min

object FloorPlanGenerator {

    fun generate(config: FloorPlanConfig): GeneratedFloorPlan {
        val plotW = config.plotWidthFt.coerceIn(12f, 100f)
        val plotL = config.plotLengthFt.coerceIn(20f, 120f)

        // Clamp setbacks so buildable area always stays spacious and valid
        val maxLeftRight = (plotW - 10f).coerceAtLeast(0f)
        val leftSetback = config.setbacks.leftFt.coerceIn(0f, maxLeftRight / 2f)
        val rightSetback = config.setbacks.rightFt.coerceIn(0f, maxLeftRight / 2f)

        val maxFrontBack = (plotL - 18f).coerceAtLeast(0f)
        val frontSetback = config.setbacks.frontFt.coerceIn(0f, maxFrontBack / 2f)
        val backSetback = config.setbacks.backFt.coerceIn(0f, maxFrontBack / 2f)

        val buildX = leftSetback
        val buildY = backSetback
        val buildW = (plotW - leftSetback - rightSetback).coerceAtLeast(10f)
        val buildL = (plotL - frontSetback - backSetback).coerceAtLeast(18f)

        val corners = computeCornerLabels(config.facing)
        // Determine horizontal side for Vastu quadrants:
        // Master Bed prefers SW (Nairutya), Kitchen prefers SE (Agni Kon), Pooja prefers NE (Ishanya).
        // When mirrorX = false: Master Bed is on RIGHT (rear-right), Kitchen/Service on LEFT.
        val mirrorForMaster = when (config.facing) {
            FacingDirection.NORTH -> false // Top-Right is SW
            FacingDirection.EAST -> true   // Top-Left is SW
            FacingDirection.SOUTH -> true  // Bottom-Left is SW (keep rear mirror aligned to left)
            FacingDirection.WEST -> false  // Bottom-Right is SW
        }
        val mirrorX = if (config.vastuEnabled) mirrorForMaster else false

        val isDuplex = config.layoutPreset == LayoutPreset.DUPLEX_GROUND
        val effectiveBedrooms = when (config.layoutPreset) {
            LayoutPreset.ONE_BHK -> 1
            LayoutPreset.TWO_BHK -> config.bedroomCount.coerceIn(1, 2)
            LayoutPreset.DUPLEX_GROUND -> config.bedroomCount.coerceIn(1, 2)
        }
        val effectiveStairOutside =
            if (isDuplex) false else config.staircasePlacement == StaircasePlacement.OUTSIDE_PARKING

        val rawRooms = mutableListOf<FloorRoom>()
        val vastuNotes = mutableListOf<String>()

        fun makeRoom(
            id: String,
            defaultName: String,
            type: RoomType,
            rx: Float,
            ry: Float,
            rw: Float,
            rl: Float,
            isBuiltUp: Boolean = true,
            doors: List<DoorOpening> = emptyList(),
            windows: List<WindowOpening> = emptyList(),
            stairSpec: StairSpec? = null,
            vastuTag: String? = null,
            openWalls: Set<WallSide> = emptySet()
        ): FloorRoom {
            val custom = config.customRoomNames[id]?.takeIf { it.isNotBlank() }
            return FloorRoom(
                id = id,
                defaultName = defaultName,
                displayName = custom ?: defaultName,
                type = type,
                xFt = rx,
                yFt = ry,
                widthFt = rw,
                lengthFt = rl,
                isBuiltUp = isBuiltUp,
                doors = doors,
                windows = windows,
                stairSpec = stairSpec,
                vastuTag = if (config.vastuEnabled) vastuTag else null,
                openWalls = openWalls
            )
        }

        // Compute normalized band depths along Y (0 = rear/top, buildL = front/bottom)
        val hasFrontBand = config.includeParking || effectiveStairOutside
        val hasSecondBed = effectiveBedrooms >= 2
        val hasLiving = config.includeLiving

        val wMaster = 12.0f
        val wBed2 = if (hasSecondBed) 10.6f else 0f
        val wKitchen = 9.4f
        val wLiving = if (hasLiving) {
            if (isDuplex) 14.0f else 11.4f
        } else 0f
        val wFront = when {
            config.includeParking -> 12.4f
            effectiveStairOutside -> 10.0f
            else -> 0f
        }

        val totalWeight = wMaster + wBed2 + wKitchen + wLiving + wFront
        val scaleY = buildL / totalWeight

        val hMaster = wMaster * scaleY
        val hBed2 = wBed2 * scaleY
        val hKitchen = wKitchen * scaleY
        val hLiving = wLiving * scaleY
        val hFront = buildL - (hMaster + hBed2 + hKitchen + hLiving)

        var cursorY = 0f

        // --- BAND 1: REAR (Master Bedroom + Attached Bath + optional Rear OTS) ---
        val masterTopY = cursorY
        val showMasterSideStrip = config.attachedBathEnabled || config.includeOts
        val sideStripW = if (showMasterSideStrip) (buildW * 0.34f).coerceIn(5.2f, 8.2f) else 0f
        val masterW = buildW - sideStripW

        val masterDoors = mutableListOf(
            DoorOpening(
                side = WallSide.BOTTOM,
                offsetRatio = 0.22f,
                widthFt = 3.0f,
                swingInward = true,
                hingeAtStart = true
            )
        )
        if (config.attachedBathEnabled) {
            masterDoors.add(
                DoorOpening(
                    side = WallSide.LEFT,
                    offsetRatio = 0.32f,
                    widthFt = 2.5f,
                    swingInward = false,
                    hingeAtStart = true
                )
            )
        }
        val masterWindows = mutableListOf(
            WindowOpening(WallSide.TOP, 0.5f, min(4.5f, masterW * 0.48f))
        )
        if (config.includeOts) {
            masterWindows.add(WindowOpening(WallSide.LEFT, 0.78f, 3.0f))
        } else if (rightSetback >= 1.5f) {
            masterWindows.add(WindowOpening(WallSide.RIGHT, 0.5f, 4.0f))
        }

        rawRooms += makeRoom(
            id = "master_bedroom",
            defaultName = "Master Bedroom",
            type = RoomType.MASTER_BEDROOM,
            rx = sideStripW,
            ry = masterTopY,
            rw = masterW,
            rl = hMaster,
            doors = masterDoors,
            windows = masterWindows,
            vastuTag = if (config.facing == FacingDirection.NORTH || config.facing == FacingDirection.EAST) "SW" else "Nairutya"
        )
        if (config.vastuEnabled) {
            vastuNotes += "Master Bed → ${if (mirrorX) corners.topLeft else corners.topRight} (Nairutya preferred)"
        }

        if (config.attachedBathEnabled && config.includeOts) {
            val bathH = hMaster * 0.56f
            val otsH = hMaster - bathH
            rawRooms += makeRoom(
                id = "bath_attached",
                defaultName = "Attached Bath",
                type = RoomType.BATHROOM,
                rx = 0f,
                ry = masterTopY,
                rw = sideStripW,
                rl = bathH,
                windows = listOf(WindowOpening(WallSide.BOTTOM, 0.5f, 2.0f))
            )
            rawRooms += makeRoom(
                id = "ots_rear",
                defaultName = "OTS Duct",
                type = RoomType.OTS,
                rx = 0f,
                ry = masterTopY + bathH,
                rw = sideStripW,
                rl = otsH,
                isBuiltUp = false,
                windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, min(2.6f, otsH * 0.55f))),
                vastuTag = "Ventilation"
            )
        } else if (config.attachedBathEnabled) {
            rawRooms += makeRoom(
                id = "bath_attached",
                defaultName = "Attached Bath",
                type = RoomType.BATHROOM,
                rx = 0f,
                ry = masterTopY,
                rw = sideStripW,
                rl = hMaster,
                windows = listOf(WindowOpening(WallSide.TOP, 0.5f, 2.0f))
            )
        } else if (config.includeOts) {
            rawRooms += makeRoom(
                id = "ots_rear",
                defaultName = "OTS Duct",
                type = RoomType.OTS,
                rx = 0f,
                ry = masterTopY,
                rw = sideStripW,
                rl = hMaster,
                isBuiltUp = false,
                vastuTag = "Light & Air"
            )
        }
        cursorY += hMaster

        // --- BAND 2: BEDROOM 2 + PASSAGE + COMMON BATH (for 2 BHK / Duplex) ---
        if (hasSecondBed) {
            val bandY = cursorY
            val passageW = (buildW * 0.19f).coerceIn(3.3f, 4.2f)
            val hasCommonBath = config.commonBathEnabled
            val bathColW = if (hasCommonBath) (buildW * 0.25f).coerceIn(4.5f, 6.2f) else 0f
            val bed2W = buildW - passageW - bathColW

            // Bedroom 2 on left, Passage beside Master entry, Common Bath on right (or mirrored)
            val bed2Doors = listOf(
                DoorOpening(
                    side = WallSide.RIGHT,
                    offsetRatio = 0.72f,
                    widthFt = 2.9f,
                    swingInward = true,
                    hingeAtStart = false
                )
            )
            val bed2Windows = mutableListOf<WindowOpening>()
            if (config.includeOts) {
                bed2Windows += WindowOpening(WallSide.TOP, 0.35f, min(3.2f, bed2W * 0.38f))
            } else if (leftSetback >= 1.5f) {
                bed2Windows += WindowOpening(WallSide.LEFT, 0.5f, 3.8f)
            } else {
                bed2Windows += WindowOpening(WallSide.TOP, 0.38f, 3.0f)
            }

            rawRooms += makeRoom(
                id = "bedroom_2",
                defaultName = if (isDuplex) "Guest Bedroom" else "Bedroom 2",
                type = RoomType.BEDROOM,
                rx = 0f,
                ry = bandY,
                rw = bed2W,
                rl = hBed2,
                doors = bed2Doors,
                windows = bed2Windows
            )

            rawRooms += makeRoom(
                id = "passage",
                defaultName = "Passage",
                type = RoomType.PASSAGE,
                rx = bed2W,
                ry = bandY,
                rw = passageW,
                rl = hBed2,
                openWalls = setOf(WallSide.BOTTOM)
            )

            if (hasCommonBath) {
                val bathX = bed2W + passageW
                if (config.includeStore && hBed2 >= 9.0f) {
                    val storeH = hBed2 * 0.42f
                    val cBathH = hBed2 - storeH
                    rawRooms += makeRoom(
                        id = "store_room",
                        defaultName = "Store Room",
                        type = RoomType.STORE,
                        rx = bathX,
                        ry = bandY,
                        rw = bathColW,
                        rl = storeH,
                        doors = listOf(
                            DoorOpening(WallSide.LEFT, 0.5f, 2.3f, swingInward = true, hingeAtStart = true)
                        )
                    )
                    rawRooms += makeRoom(
                        id = "bath_common",
                        defaultName = "Common Bath",
                        type = RoomType.BATHROOM,
                        rx = bathX,
                        ry = bandY + storeH,
                        rw = bathColW,
                        rl = cBathH,
                        doors = listOf(
                            DoorOpening(WallSide.LEFT, 0.52f, 2.4f, swingInward = true, hingeAtStart = false)
                        ),
                        windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, 1.8f))
                    )
                } else {
                    rawRooms += makeRoom(
                        id = "bath_common",
                        defaultName = "Common Bath",
                        type = RoomType.BATHROOM,
                        rx = bathX,
                        ry = bandY,
                        rw = bathColW,
                        rl = hBed2,
                        doors = listOf(
                            DoorOpening(WallSide.LEFT, 0.62f, 2.5f, swingInward = true, hingeAtStart = false)
                        ),
                        windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, 2.0f))
                    )
                }
            }
            cursorY += hBed2
        }

        // --- BAND 3: KITCHEN + DINING (+ Pooja / Store if enabled) ---
        val kitchenY = cursorY
        val kitchenW = (buildW * 0.44f).coerceIn(7.0f, 11.5f)
        val diningTotalW = buildW - kitchenW

        val kitchenOpenWalls = if (config.kitchenType == KitchenType.OPEN) setOf(WallSide.RIGHT) else emptySet()
        val kitchenDoors = if (config.kitchenType == KitchenType.CLOSED) {
            listOf(
                DoorOpening(
                    side = WallSide.RIGHT,
                    offsetRatio = 0.5f,
                    widthFt = 2.8f,
                    swingInward = true,
                    hingeAtStart = true
                )
            )
        } else emptyList()
        val kitchenWindows = listOf(
            WindowOpening(WallSide.LEFT, 0.5f, min(3.5f, hKitchen * 0.45f))
        )

        rawRooms += makeRoom(
            id = "kitchen",
            defaultName = if (config.kitchenType == KitchenType.OPEN) "Open Kitchen" else "Kitchen",
            type = RoomType.KITCHEN,
            rx = 0f,
            ry = kitchenY,
            rw = kitchenW,
            rl = hKitchen,
            doors = kitchenDoors,
            windows = kitchenWindows,
            vastuTag = "SE • Agni",
            openWalls = kitchenOpenWalls
        )
        if (config.vastuEnabled) {
            vastuNotes += "Kitchen → Agni Kon (SE alignment)"
        }

        // Right portion of Kitchen band: Dining + optional Pooja / Store / Common Bath (for 1 BHK)
        val showSideUtility = config.includePooja || (!hasSecondBed && config.commonBathEnabled) || (config.includeStore && !hasSecondBed)
        if (showSideUtility && diningTotalW >= 9.0f) {
            val utilW = (diningTotalW * 0.36f).coerceIn(3.5f, 5.2f)
            val diningW = diningTotalW - utilW
            rawRooms += makeRoom(
                id = "dining",
                defaultName = "Dining Area",
                type = RoomType.DINING,
                rx = kitchenW,
                ry = kitchenY,
                rw = diningW,
                rl = hKitchen,
                openWalls = if (hasLiving) setOf(WallSide.BOTTOM) else emptySet()
            )
            val utilX = kitchenW + diningW
            when {
                !hasSecondBed && config.commonBathEnabled && config.includePooja -> {
                    val poojaH = hKitchen * 0.44f
                    val cBathH = hKitchen - poojaH
                    rawRooms += makeRoom(
                        id = "bath_common",
                        defaultName = "Common Bath",
                        type = RoomType.BATHROOM,
                        rx = utilX,
                        ry = kitchenY,
                        rw = utilW,
                        rl = cBathH,
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.5f, 2.4f, swingInward = true)),
                        windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, 1.8f))
                    )
                    rawRooms += makeRoom(
                        id = "pooja",
                        defaultName = "Pooja",
                        type = RoomType.POOJA,
                        rx = utilX,
                        ry = kitchenY + cBathH,
                        rw = utilW,
                        rl = poojaH,
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.5f, 2.2f, swingInward = true)),
                        vastuTag = "NE • Ishanya"
                    )
                    if (config.vastuEnabled) vastuNotes += "Pooja → Ishanya corner"
                }
                !hasSecondBed && config.commonBathEnabled -> {
                    rawRooms += makeRoom(
                        id = "bath_common",
                        defaultName = "Common Bath",
                        type = RoomType.BATHROOM,
                        rx = utilX,
                        ry = kitchenY,
                        rw = utilW,
                        rl = hKitchen,
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.5f, 2.4f, swingInward = true)),
                        windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, 1.8f))
                    )
                }
                config.includePooja -> {
                    rawRooms += makeRoom(
                        id = "pooja",
                        defaultName = "Pooja Room",
                        type = RoomType.POOJA,
                        rx = utilX,
                        ry = kitchenY,
                        rw = utilW,
                        rl = hKitchen,
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.55f, 2.4f, swingInward = true)),
                        vastuTag = "NE • Ishanya"
                    )
                    if (config.vastuEnabled) vastuNotes += "Pooja → Ishanya corner"
                }
                config.includeStore -> {
                    rawRooms += makeRoom(
                        id = "store_room",
                        defaultName = "Store Room",
                        type = RoomType.STORE,
                        rx = utilX,
                        ry = kitchenY,
                        rw = utilW,
                        rl = hKitchen,
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.5f, 2.4f, swingInward = true))
                    )
                }
            }
        } else {
            rawRooms += makeRoom(
                id = "dining",
                defaultName = "Dining Area",
                type = RoomType.DINING,
                rx = kitchenW,
                ry = kitchenY,
                rw = diningTotalW,
                rl = hKitchen,
                windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, min(3.2f, hKitchen * 0.45f))),
                openWalls = if (hasLiving) setOf(WallSide.BOTTOM) else emptySet()
            )
            if (config.includePooja) {
                // Small corner pooja tucked at right edge of kitchen if space allows
                val pW = min(3.6f, diningTotalW * 0.34f)
                val pH = min(3.6f, hKitchen * 0.42f)
                if (pW >= 2.8f && pH >= 2.8f && config.vastuEnabled) {
                    vastuNotes += "Pooja → NE niche in Living/Dining"
                }
            }
        }
        cursorY += hKitchen

        // --- BAND 4: LIVING ROOM / HALL (+ Inside Staircase if enabled) ---
        if (hasLiving) {
            val livingY = cursorY
            val stairInside = !effectiveStairOutside
            val stairW = if (stairInside) (buildW * 0.33f).coerceIn(5.8f, 7.6f) else 0f
            val livingW = buildW - stairW

            if (stairInside) {
                rawRooms += makeRoom(
                    id = "staircase",
                    defaultName = if (isDuplex) "Duplex Stair" else "Staircase",
                    type = RoomType.STAIRCASE,
                    rx = 0f,
                    ry = livingY,
                    rw = stairW,
                    rl = hLiving,
                    stairSpec = StairSpec(
                        horizontal = false,
                        upTowardEnd = true,
                        steps = 11,
                        label = "UP"
                    ),
                    openWalls = setOf(WallSide.RIGHT)
                )
            }

            val livingDoors = listOf(
                DoorOpening(
                    side = WallSide.BOTTOM,
                    offsetRatio = if (hasFrontBand) 0.52f else 0.5f,
                    widthFt = 3.5f,
                    swingInward = true,
                    hingeAtStart = true,
                    isMainGate = !hasFrontBand
                )
            )
            val livingWindows = mutableListOf<WindowOpening>()
            if (hLiving >= 6f) {
                livingWindows += WindowOpening(WallSide.BOTTOM, 0.22f, min(4.2f, livingW * 0.28f))
            }
            if (!stairInside && leftSetback >= 1.5f) {
                livingWindows += WindowOpening(WallSide.LEFT, 0.5f, 4.0f)
            }
            if (rightSetback >= 1.5f) {
                livingWindows += WindowOpening(WallSide.RIGHT, 0.5f, 4.0f)
            }

            rawRooms += makeRoom(
                id = "living",
                defaultName = if (isDuplex) "Double-Height Hall" else "Living / Hall",
                type = RoomType.LIVING,
                rx = stairW,
                ry = livingY,
                rw = livingW,
                rl = hLiving,
                doors = livingDoors,
                windows = livingWindows,
                openWalls = setOf(WallSide.TOP)
            )
            cursorY += hLiving
        }

        // --- BAND 5: FRONT PARKING / PORCH (+ Outside Staircase if enabled) ---
        if (hasFrontBand && hFront >= 5f) {
            val frontY = cursorY
            if (effectiveStairOutside) {
                val stairW = (buildW * 0.32f).coerceIn(5.6f, 7.2f)
                val parkW = buildW - stairW

                rawRooms += makeRoom(
                    id = "staircase",
                    defaultName = "Staircase (Ext)",
                    type = RoomType.STAIRCASE,
                    rx = 0f,
                    ry = frontY,
                    rw = stairW,
                    rl = hFront,
                    isBuiltUp = true,
                    stairSpec = StairSpec(
                        horizontal = false,
                        upTowardEnd = true,
                        steps = 12,
                        label = "UP"
                    ),
                    doors = listOf(
                        DoorOpening(WallSide.BOTTOM, 0.5f, 3.0f, swingInward = true, hingeAtStart = true)
                    )
                )

                rawRooms += makeRoom(
                    id = "parking",
                    defaultName = if (config.includeParking) "Parking / Porch" else "Sit-out Porch",
                    type = RoomType.PARKING,
                    rx = stairW,
                    ry = frontY,
                    rw = parkW,
                    rl = hFront,
                    isBuiltUp = false,
                    doors = listOf(
                        DoorOpening(
                            side = WallSide.BOTTOM,
                            offsetRatio = 0.5f,
                            widthFt = min(9.5f, parkW * 0.72f),
                            swingInward = true,
                            isMainGate = true
                        )
                    ),
                    openWalls = setOf(WallSide.BOTTOM)
                )
            } else {
                rawRooms += makeRoom(
                    id = "parking",
                    defaultName = "Parking / Porch",
                    type = RoomType.PARKING,
                    rx = 0f,
                    ry = frontY,
                    rw = buildW,
                    rl = hFront,
                    isBuiltUp = false,
                    doors = listOf(
                        DoorOpening(
                            side = WallSide.BOTTOM,
                            offsetRatio = 0.52f,
                            widthFt = min(10.5f, buildW * 0.58f),
                            swingInward = true,
                            isMainGate = true
                        )
                    ),
                    openWalls = setOf(WallSide.BOTTOM)
                )
            }
        }

        // Apply horizontal Vastu mirror and translate into plot coordinates
        val finalRooms = rawRooms.map { room ->
            val positioned = if (mirrorX) mirrorRoomHorizontally(room, buildW) else room
            positioned.copy(
                xFt = positioned.xFt + buildX,
                yFt = positioned.yFt + buildY
            )
        }

        val totalPlotArea = plotW * plotL
        val builtUpArea = finalRooms.filter { it.isBuiltUp }.sumOf { it.areaSqFt.toDouble() }.toFloat()
        val openAndOtsArea = (totalPlotArea - builtUpArea).coerceAtLeast(0f)
        val estimatedCost = computeEstimatedCost(builtUpArea, config.costRatePerSqFt)

        return GeneratedFloorPlan(
            config = config.copy(
                plotWidthFt = plotW,
                plotLengthFt = plotL
            ),
            plotWidthFt = plotW,
            plotLengthFt = plotL,
            buildableXFt = buildX,
            buildableYFt = buildY,
            buildableWidthFt = buildW,
            buildableLengthFt = buildL,
            rooms = finalRooms,
            totalPlotAreaSqFt = totalPlotArea,
            builtUpAreaSqFt = builtUpArea,
            openAndOtsAreaSqFt = openAndOtsArea,
            estimatedCostInr = estimatedCost,
            vastuNotes = vastuNotes.distinct(),
            cornerLabels = corners
        )
    }

    private fun mirrorRoomHorizontally(room: FloorRoom, buildWidth: Float): FloorRoom {
        val newX = (buildWidth - (room.xFt + room.widthFt)).coerceAtLeast(0f)
        val mirroredDoors = room.doors.map { d ->
            val newSide = when (d.side) {
                WallSide.LEFT -> WallSide.RIGHT
                WallSide.RIGHT -> WallSide.LEFT
                else -> d.side
            }
            val newOffset = when (d.side) {
                WallSide.TOP, WallSide.BOTTOM -> (1f - d.offsetRatio).coerceIn(0.15f, 0.85f)
                else -> d.offsetRatio
            }
            val newHinge = when (d.side) {
                WallSide.TOP, WallSide.BOTTOM -> !d.hingeAtStart
                else -> d.hingeAtStart
            }
            d.copy(side = newSide, offsetRatio = newOffset, hingeAtStart = newHinge)
        }
        val mirroredWindows = room.windows.map { w ->
            val newSide = when (w.side) {
                WallSide.LEFT -> WallSide.RIGHT
                WallSide.RIGHT -> WallSide.LEFT
                else -> w.side
            }
            val newOffset = when (w.side) {
                WallSide.TOP, WallSide.BOTTOM -> (1f - w.offsetRatio).coerceIn(0.15f, 0.85f)
                else -> w.offsetRatio
            }
            w.copy(side = newSide, offsetRatio = newOffset)
        }
        val mirroredOpenWalls = room.openWalls.map { side ->
            when (side) {
                WallSide.LEFT -> WallSide.RIGHT
                WallSide.RIGHT -> WallSide.LEFT
                else -> side
            }
        }.toSet()

        return room.copy(
            xFt = newX,
            doors = mirroredDoors,
            windows = mirroredWindows,
            openWalls = mirroredOpenWalls
        )
    }

    fun computeCornerLabels(facing: FacingDirection): CornerLabels {
        // Front / Road is always at the bottom edge of the plan.
        return when (facing) {
            FacingDirection.NORTH -> CornerLabels(
                topLeft = "SE", topRight = "SW",
                bottomLeft = "NE", bottomRight = "NW",
                topEdge = "S", bottomEdge = "N", leftEdge = "E", rightEdge = "W"
            )
            FacingDirection.SOUTH -> CornerLabels(
                topLeft = "NW", topRight = "NE",
                bottomLeft = "SW", bottomRight = "SE",
                topEdge = "N", bottomEdge = "S", leftEdge = "W", rightEdge = "E"
            )
            FacingDirection.EAST -> CornerLabels(
                topLeft = "SW", topRight = "NW",
                bottomLeft = "SE", bottomRight = "NE",
                topEdge = "W", bottomEdge = "E", leftEdge = "S", rightEdge = "N"
            )
            FacingDirection.WEST -> CornerLabels(
                topLeft = "NE", topRight = "SE",
                bottomLeft = "NW", bottomRight = "SW",
                topEdge = "E", bottomEdge = "W", leftEdge = "N", rightEdge = "S"
            )
        }
    }
}
