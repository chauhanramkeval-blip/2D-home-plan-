package com.example.domain

import com.example.data.model.CornerLabels
import com.example.data.model.CustomRoomSpec
import com.example.data.model.DoorOpening
import com.example.data.model.FacingDirection
import com.example.data.model.FloorPlanConfig
import com.example.data.model.FloorRoom
import com.example.data.model.GeneratedFloorPlan
import com.example.data.model.KitchenType
import com.example.data.model.LayoutPreset
import com.example.data.model.OpeningKind
import com.example.data.model.RoomAnchor
import com.example.data.model.RoomType
import com.example.data.model.StairSpec
import com.example.data.model.StaircasePlacement
import com.example.data.model.WallSide
import com.example.data.model.WindowOpening
import com.example.data.model.computeEstimatedCost
import com.example.data.model.formatOpeningTag
import kotlin.math.min

object FloorPlanGenerator {

    fun generate(config: FloorPlanConfig): GeneratedFloorPlan {
        val plotW = config.plotWidthFt.coerceIn(12f, 100f)
        val plotL = config.plotLengthFt.coerceIn(20f, 120f)
        val g = config.globalOpenings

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
        val mirrorForMaster = when (config.facing) {
            FacingDirection.NORTH -> false
            FacingDirection.EAST -> true
            FacingDirection.SOUTH -> true
            FacingDirection.WEST -> false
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
                widthFt = g.roomDoorWidthFt.coerceIn(2.0f, 5.0f),
                heightFt = g.roomDoorHeightFt,
                swingInward = true,
                hingeAtStart = true,
                label = formatOpeningTag("D", g.roomDoorWidthFt)
            )
        )
        if (config.attachedBathEnabled) {
            masterDoors.add(
                DoorOpening(
                    side = WallSide.LEFT,
                    offsetRatio = 0.32f,
                    widthFt = g.bathDoorWidthFt.coerceIn(2.0f, 4.0f),
                    heightFt = g.bathDoorHeightFt,
                    swingInward = false,
                    hingeAtStart = true,
                    label = formatOpeningTag("D", g.bathDoorWidthFt)
                )
            )
        }
        val stdWinW = g.standardWindowWidthFt.coerceIn(1.5f, 8.0f)
        val ventW = g.ventilatorWidthFt.coerceIn(1.0f, 4.0f)
        val kitWinW = g.kitchenWindowWidthFt.coerceIn(1.5f, 6.0f)

        val masterWindows = mutableListOf(
            WindowOpening(
                WallSide.TOP, 0.5f,
                min(stdWinW, masterW * 0.65f),
                heightFt = g.standardWindowHeightFt,
                label = formatOpeningTag("W", stdWinW)
            )
        )
        if (config.includeOts) {
            masterWindows.add(
                WindowOpening(
                    WallSide.LEFT, 0.78f,
                    min(stdWinW * 0.75f, 3.8f),
                    heightFt = g.standardWindowHeightFt,
                    label = formatOpeningTag("W", min(stdWinW * 0.75f, 3.8f))
                )
            )
        } else if (rightSetback >= 1.5f) {
            masterWindows.add(
                WindowOpening(
                    WallSide.RIGHT, 0.5f,
                    min(stdWinW, hMaster * 0.5f),
                    heightFt = g.standardWindowHeightFt,
                    label = formatOpeningTag("W", stdWinW)
                )
            )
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
                windows = listOf(
                    WindowOpening(WallSide.BOTTOM, 0.5f, min(ventW, sideStripW * 0.6f), g.ventilatorHeightFt, formatOpeningTag("V", ventW))
                )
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
                windows = listOf(
                    WindowOpening(WallSide.RIGHT, 0.5f, min(ventW + 0.5f, otsH * 0.55f), g.ventilatorHeightFt, formatOpeningTag("V", ventW))
                ),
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
                windows = listOf(
                    WindowOpening(WallSide.TOP, 0.5f, min(ventW, sideStripW * 0.6f), g.ventilatorHeightFt, formatOpeningTag("V", ventW))
                )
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

        // --- BAND 2: BEDROOM 2 + PASSAGE + COMMON BATH ---
        if (hasSecondBed) {
            val bandY = cursorY
            val passageW = (buildW * 0.19f).coerceIn(3.3f, 4.2f)
            val hasCommonBath = config.commonBathEnabled
            val bathColW = if (hasCommonBath) (buildW * 0.25f).coerceIn(4.5f, 6.2f) else 0f
            val bed2W = buildW - passageW - bathColW

            val bed2Doors = listOf(
                DoorOpening(
                    side = WallSide.RIGHT,
                    offsetRatio = 0.72f,
                    widthFt = g.roomDoorWidthFt.coerceIn(2.0f, 4.5f),
                    heightFt = g.roomDoorHeightFt,
                    swingInward = true,
                    hingeAtStart = false,
                    label = formatOpeningTag("D", g.roomDoorWidthFt)
                )
            )
            val bed2Windows = listOf(
                WindowOpening(
                    side = if (!config.includeOts && leftSetback >= 1.5f) WallSide.LEFT else WallSide.TOP,
                    offsetRatio = 0.4f,
                    widthFt = min(stdWinW, bed2W * 0.55f),
                    heightFt = g.standardWindowHeightFt,
                    label = formatOpeningTag("W", stdWinW)
                )
            )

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
                            DoorOpening(WallSide.LEFT, 0.5f, min(g.bathDoorWidthFt, storeH * 0.65f), g.bathDoorHeightFt, swingInward = true, hingeAtStart = true, label = formatOpeningTag("D", g.bathDoorWidthFt))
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
                            DoorOpening(WallSide.LEFT, 0.52f, min(g.bathDoorWidthFt, cBathH * 0.65f), g.bathDoorHeightFt, swingInward = true, hingeAtStart = false, label = formatOpeningTag("D", g.bathDoorWidthFt))
                        ),
                        windows = listOf(
                            WindowOpening(WallSide.RIGHT, 0.5f, min(ventW, cBathH * 0.5f), g.ventilatorHeightFt, formatOpeningTag("V", ventW))
                        )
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
                            DoorOpening(WallSide.LEFT, 0.62f, min(g.bathDoorWidthFt, hBed2 * 0.5f), g.bathDoorHeightFt, swingInward = true, hingeAtStart = false, label = formatOpeningTag("D", g.bathDoorWidthFt))
                        ),
                        windows = listOf(
                            WindowOpening(WallSide.RIGHT, 0.5f, min(ventW, hBed2 * 0.4f), g.ventilatorHeightFt, formatOpeningTag("V", ventW))
                        )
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
                    widthFt = min(g.roomDoorWidthFt, hKitchen * 0.55f),
                    heightFt = g.roomDoorHeightFt,
                    swingInward = true,
                    hingeAtStart = true,
                    label = formatOpeningTag("D", g.roomDoorWidthFt)
                )
            )
        } else emptyList()
        val kitchenWindows = listOf(
            WindowOpening(
                WallSide.LEFT, 0.5f,
                min(kitWinW, hKitchen * 0.58f),
                heightFt = g.kitchenWindowHeightFt,
                label = formatOpeningTag("W", kitWinW)
            )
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
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.5f, min(g.bathDoorWidthFt, cBathH * 0.65f), g.bathDoorHeightFt, swingInward = true, label = formatOpeningTag("D", g.bathDoorWidthFt))),
                        windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, min(ventW, cBathH * 0.5f), g.ventilatorHeightFt, formatOpeningTag("V", ventW)))
                    )
                    rawRooms += makeRoom(
                        id = "pooja",
                        defaultName = "Pooja",
                        type = RoomType.POOJA,
                        rx = utilX,
                        ry = kitchenY + cBathH,
                        rw = utilW,
                        rl = poojaH,
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.5f, min(g.bathDoorWidthFt, poojaH * 0.65f), g.bathDoorHeightFt, swingInward = true, label = formatOpeningTag("D", g.bathDoorWidthFt))),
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
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.5f, min(g.bathDoorWidthFt, hKitchen * 0.55f), g.bathDoorHeightFt, swingInward = true, label = formatOpeningTag("D", g.bathDoorWidthFt))),
                        windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, min(ventW, hKitchen * 0.45f), g.ventilatorHeightFt, formatOpeningTag("V", ventW)))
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
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.55f, min(g.bathDoorWidthFt, hKitchen * 0.55f), g.bathDoorHeightFt, swingInward = true, label = formatOpeningTag("D", g.bathDoorWidthFt))),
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
                        doors = listOf(DoorOpening(WallSide.LEFT, 0.5f, min(g.bathDoorWidthFt, hKitchen * 0.55f), g.bathDoorHeightFt, swingInward = true, label = formatOpeningTag("D", g.bathDoorWidthFt)))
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
                windows = listOf(WindowOpening(WallSide.RIGHT, 0.5f, min(stdWinW, hKitchen * 0.55f), g.standardWindowHeightFt, formatOpeningTag("W", stdWinW))),
                openWalls = if (hasLiving) setOf(WallSide.BOTTOM) else emptySet()
            )
        }
        cursorY += hKitchen

        // --- BAND 4: LIVING ROOM / HALL (+ Inside Staircase if enabled) ---
        var livingCenterY = cursorY
        if (hasLiving) {
            val livingY = cursorY
            livingCenterY = livingY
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
                    stairSpec = StairSpec(horizontal = false, upTowardEnd = true, steps = 11, label = "UP"),
                    openWalls = setOf(WallSide.RIGHT)
                )
            }

            val mainDoorW = g.mainDoorWidthFt.coerceIn(2.5f, 6.0f)
            val livingDoors = listOf(
                DoorOpening(
                    side = WallSide.BOTTOM,
                    offsetRatio = if (hasFrontBand) 0.52f else 0.5f,
                    widthFt = min(mainDoorW, livingW * 0.45f),
                    heightFt = g.mainDoorHeightFt,
                    swingInward = true,
                    hingeAtStart = true,
                    isMainGate = !hasFrontBand,
                    label = formatOpeningTag("MD", mainDoorW)
                )
            )
            val livingWindows = mutableListOf<WindowOpening>()
            if (hLiving >= 6f) {
                livingWindows += WindowOpening(
                    WallSide.BOTTOM, 0.22f,
                    min(stdWinW, livingW * 0.36f),
                    heightFt = g.standardWindowHeightFt,
                    label = formatOpeningTag("W", stdWinW)
                )
            }
            if (!stairInside && leftSetback >= 1.5f) {
                livingWindows += WindowOpening(WallSide.LEFT, 0.5f, min(stdWinW, hLiving * 0.5f), g.standardWindowHeightFt, formatOpeningTag("W", stdWinW))
            }
            if (rightSetback >= 1.5f) {
                livingWindows += WindowOpening(WallSide.RIGHT, 0.5f, min(stdWinW, hLiving * 0.5f), g.standardWindowHeightFt, formatOpeningTag("W", stdWinW))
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
                    stairSpec = StairSpec(horizontal = false, upTowardEnd = true, steps = 12, label = "UP"),
                    doors = listOf(
                        DoorOpening(WallSide.BOTTOM, 0.5f, min(g.roomDoorWidthFt, stairW * 0.68f), g.roomDoorHeightFt, swingInward = true, hingeAtStart = true, label = formatOpeningTag("D", g.roomDoorWidthFt))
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
                            heightFt = 6.0f,
                            swingInward = true,
                            isMainGate = true,
                            label = "GATE"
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
                            heightFt = 6.0f,
                            swingInward = true,
                            isMainGate = true,
                            label = "GATE"
                        )
                    ),
                    openWalls = setOf(WallSide.BOTTOM)
                )
            }
        }

        // Apply horizontal Vastu mirror + translate into plot coordinates + apply preset size overrides
        val presetRooms = rawRooms.map { room ->
            val positioned = if (mirrorX) mirrorRoomHorizontally(room, buildW) else room
            val baseRoom = positioned.copy(
                xFt = positioned.xFt + buildX,
                yFt = positioned.yFt + buildY
            )
            val overrideSize = config.roomSizeOverrides[room.id]
            val resized = if (overrideSize != null) {
                val targetW = overrideSize.widthFt.coerceIn(2.5f, plotW * 1.4f)
                val targetL = overrideSize.lengthFt.coerceIn(2.5f, plotL * 0.8f)
                baseRoom.copy(widthFt = targetW, lengthFt = targetL)
            } else {
                baseRoom
            }
            applyPerRoomOpeningsOverride(resized, config)
        }

        // Place user-added Custom Rooms cleanly with zero overlap among annexes
        val customPlaced = placeCustomRooms(
            customSpecs = config.customRooms,
            config = config,
            plotW = plotW,
            plotL = plotL,
            buildX = buildX,
            buildY = buildY,
            buildW = buildW,
            livingAnchorY = buildY + livingCenterY
        ).map { applyPerRoomOpeningsOverride(it, config) }

        val finalRooms = presetRooms + customPlaced

        val totalPlotArea = plotW * plotL
        val builtUpArea = finalRooms.filter { it.isBuiltUp }.sumOf { it.areaSqFt.toDouble() }.toFloat()
        val openAndOtsArea = (totalPlotArea - builtUpArea).coerceAtLeast(0f)
        val estimatedCost = computeEstimatedCost(builtUpArea, config.costRatePerSqFt)

        return GeneratedFloorPlan(
            config = config.copy(plotWidthFt = plotW, plotLengthFt = plotL),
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

    private fun placeCustomRooms(
        customSpecs: List<CustomRoomSpec>,
        config: FloorPlanConfig,
        plotW: Float,
        plotL: Float,
        buildX: Float,
        buildY: Float,
        buildW: Float,
        livingAnchorY: Float
    ): List<FloorRoom> {
        if (customSpecs.isEmpty()) return emptyList()
        val g = config.globalOpenings
        val gap = 0.6f
        val placed = mutableListOf<FloorRoom>()

        var frontYCursor = plotL + 1.0f
        var backYCursor = 0f
        var hallRightYCursor = livingAnchorY.coerceIn(0f, plotL)
        var autoRightYCursor = buildY

        customSpecs.forEach { spec ->
            val rw = spec.widthFt.coerceIn(2.5f, 40f)
            val rl = spec.lengthFt.coerceIn(2.5f, 40f)

            val (rx, ry) = when (spec.anchor) {
                RoomAnchor.FRONT -> {
                    val x = buildX
                    val y = frontYCursor
                    frontYCursor += rl + gap
                    x to y
                }
                RoomAnchor.BACK -> {
                    backYCursor -= (rl + gap)
                    buildX to backYCursor
                }
                RoomAnchor.NEAR_HALL -> {
                    val x = (buildX + buildW).coerceAtLeast(plotW) + gap
                    val y = hallRightYCursor
                    hallRightYCursor += rl + gap
                    x to y
                }
                RoomAnchor.AUTO -> {
                    val x = maxOf(plotW, buildX + buildW) + gap
                    val y = autoRightYCursor
                    autoRightYCursor += rl + gap
                    x to y
                }
            }

            val doorW = when (spec.type) {
                RoomType.BATHROOM, RoomType.POOJA, RoomType.STORE -> g.bathDoorWidthFt
                RoomType.LIVING -> g.mainDoorWidthFt
                else -> g.roomDoorWidthFt
            }.coerceIn(2.0f, min(5.0f, rw * 0.72f))

            val winW = when (spec.type) {
                RoomType.BATHROOM -> g.ventilatorWidthFt
                RoomType.KITCHEN -> g.kitchenWindowWidthFt
                else -> g.standardWindowWidthFt
            }.coerceIn(1.5f, min(6.0f, rw * 0.7f))

            val defaultDoors = listOf(
                DoorOpening(
                    side = WallSide.LEFT,
                    offsetRatio = 0.5f,
                    widthFt = min(doorW, rl * 0.7f),
                    heightFt = g.roomDoorHeightFt,
                    swingInward = true,
                    hingeAtStart = true,
                    label = formatOpeningTag("D", doorW)
                )
            )
            val defaultWindows = if (spec.type != RoomType.STORE && spec.type != RoomType.POOJA) {
                listOf(
                    WindowOpening(
                        side = WallSide.RIGHT,
                        offsetRatio = 0.5f,
                        widthFt = min(winW, rl * 0.6f),
                        heightFt = if (spec.type == RoomType.BATHROOM) g.ventilatorHeightFt else g.standardWindowHeightFt,
                        label = formatOpeningTag(if (spec.type == RoomType.BATHROOM) "V" else "W", winW)
                    )
                )
            } else emptyList()

            val customName = config.customRoomNames[spec.id]?.takeIf { it.isNotBlank() } ?: spec.name
            placed += FloorRoom(
                id = spec.id,
                defaultName = spec.name,
                displayName = customName,
                type = spec.type,
                xFt = rx,
                yFt = ry,
                widthFt = rw,
                lengthFt = rl,
                isBuiltUp = spec.type != RoomType.OTS && spec.type != RoomType.PARKING,
                doors = defaultDoors,
                windows = defaultWindows,
                isCustom = true,
                anchor = spec.anchor
            )
        }
        return placed
    }

    private fun applyPerRoomOpeningsOverride(room: FloorRoom, config: FloorPlanConfig): FloorRoom {
        val overrides = config.roomOpeningsOverrides[room.id] ?: return room
        if (overrides.isEmpty()) return room
        val extraDoors = overrides.filter { it.kind == OpeningKind.DOOR }.map { o ->
            DoorOpening(
                side = o.side,
                offsetRatio = o.offsetRatio,
                widthFt = o.widthFt.coerceIn(1.5f, 10.0f),
                heightFt = o.heightFt,
                swingInward = true,
                hingeAtStart = true,
                label = o.label ?: formatOpeningTag("D", o.widthFt)
            )
        }
        val extraWindows = overrides.filter { it.kind == OpeningKind.WINDOW }.map { o ->
            WindowOpening(
                side = o.side,
                offsetRatio = o.offsetRatio,
                widthFt = o.widthFt.coerceIn(1.0f, 10.0f),
                heightFt = o.heightFt,
                label = o.label ?: formatOpeningTag("W", o.widthFt)
            )
        }
        val replacedDoorSides = extraDoors.map { it.side }.toSet()
        val replacedWindowSides = extraWindows.map { it.side }.toSet()
        return room.copy(
            doors = room.doors.filterNot { it.side in replacedDoorSides } + extraDoors,
            windows = room.windows.filterNot { it.side in replacedWindowSides } + extraWindows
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

    fun cardinalToWallSide(cardinal: FacingDirection, plotFacing: FacingDirection): WallSide {
        val corners = computeCornerLabels(plotFacing)
        val target = cardinal.shortLabel
        return when (target) {
            corners.topEdge -> WallSide.TOP
            corners.bottomEdge -> WallSide.BOTTOM
            corners.leftEdge -> WallSide.LEFT
            corners.rightEdge -> WallSide.RIGHT
            else -> WallSide.BOTTOM
        }
    }

    fun wallSideToCardinal(side: WallSide, plotFacing: FacingDirection): FacingDirection {
        val corners = computeCornerLabels(plotFacing)
        val short = when (side) {
            WallSide.TOP -> corners.topEdge
            WallSide.BOTTOM -> corners.bottomEdge
            WallSide.LEFT -> corners.leftEdge
            WallSide.RIGHT -> corners.rightEdge
        }
        return FacingDirection.entries.firstOrNull { it.shortLabel == short } ?: FacingDirection.NORTH
    }
}
