package com.example

import com.example.data.model.FacingDirection
import com.example.data.model.FloorPlanConfig
import com.example.data.model.LayoutPreset
import com.example.data.model.formatFeetInches
import com.example.data.model.formatInr
import com.example.data.model.formatInrShort
import com.example.data.repository.PlanStorageRepository
import com.example.domain.FloorPlanGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FloorPlanGeneratorTest {

    @Test
    fun default20x60Plan_hasValidAreasAndNoOverlaps() {
        val plan = FloorPlanGenerator.generate(FloorPlanConfig())
        assertEquals(1200f, plan.totalPlotAreaSqFt, 0.1f)
        assertTrue(plan.builtUpAreaSqFt > 500f)
        assertEquals(plan.totalPlotAreaSqFt, plan.builtUpAreaSqFt + plan.openAndOtsAreaSqFt, 0.5f)
        assertTrue(plan.rooms.all { it.widthFt > 0f && it.lengthFt > 0f })

        // Verify no pair of rooms overlaps significantly
        for (i in plan.rooms.indices) {
            for (j in i + 1 until plan.rooms.size) {
                val a = plan.rooms[i]
                val b = plan.rooms[j]
                val overlapX = minOf(a.xFt + a.widthFt, b.xFt + b.widthFt) - maxOf(a.xFt, b.xFt)
                val overlapY = minOf(a.yFt + a.lengthFt, b.yFt + b.lengthFt) - maxOf(a.yFt, b.yFt)
                val overlapArea = if (overlapX > 0.05f && overlapY > 0.05f) overlapX * overlapY else 0f
                assertTrue("Overlap detected between ${a.id} and ${b.id}: $overlapArea", overlapArea < 0.1f)
            }
        }
    }

    @Test
    fun vastuFacingDirections_produceAccurateCornerLabels() {
        val north = FloorPlanGenerator.computeCornerLabels(FacingDirection.NORTH)
        assertEquals("NE", north.bottomLeft)
        assertEquals("SW", north.topRight)

        val east = FloorPlanGenerator.computeCornerLabels(FacingDirection.EAST)
        assertEquals("SE", east.bottomLeft)
        assertEquals("SW", east.topLeft)
    }

    @Test
    fun customRoomNames_persistThroughRegeneration() {
        val config = FloorPlanConfig(
            layoutPreset = LayoutPreset.TWO_BHK,
            customRoomNames = mapOf("master_bedroom" to "Parents Suite")
        )
        val plan = FloorPlanGenerator.generate(config)
        val master = plan.rooms.first { it.id == "master_bedroom" }
        assertEquals("Parents Suite", master.displayName)
    }

    @Test
    fun formattingHelpers_matchIndianStandards() {
        assertEquals("11'6\"", formatFeetInches(11.5f))
        assertEquals("12'0\"", formatFeetInches(12.0f))
        assertEquals("₹17,76,000", formatInr(1_776_000L))
        assertEquals("₹17.8 L", formatInrShort(1_776_000L))
    }

    @Test
    fun configSerialization_roundTripsCleanly() {
        val original = FloorPlanConfig(
            planId = "test_plan",
            planTitle = "My 25x50 Home",
            plotWidthFt = 25f,
            plotLengthFt = 50f,
            facing = FacingDirection.EAST,
            vastuEnabled = true,
            costRatePerSqFt = 2000f,
            customRoomNames = mapOf("kitchen" to "Modular Kitchen")
        )
        val encoded = PlanStorageRepository.encodeConfig(original).toString()
        val decoded = PlanStorageRepository.decodeConfigOrDefault(encoded)
        assertEquals(original.planId, decoded.planId)
        assertEquals(original.planTitle, decoded.planTitle)
        assertEquals(original.plotWidthFt, decoded.plotWidthFt, 0.01f)
        assertEquals(original.facing, decoded.facing)
        assertEquals("Modular Kitchen", decoded.customRoomNames["kitchen"])
    }

    @Test
    fun customRoomAndResize_recalculateAreaAndCost() {
        val basePlan = FloorPlanGenerator.generate(FloorPlanConfig())
        val updatedConfig = FloorPlanConfig(
            customRooms = listOf(
                com.example.data.model.CustomRoomSpec(
                    id = "custom_study",
                    name = "Study Room",
                    type = com.example.data.model.RoomType.BEDROOM,
                    widthFt = 10f,
                    lengthFt = 12f,
                    anchor = com.example.data.model.RoomAnchor.AUTO
                )
            ),
            globalOpenings = com.example.data.model.GlobalOpeningSizes(
                mainDoorWidthFt = 4.0f,
                standardWindowWidthFt = 5.0f
            ),
            roomSizeOverrides = mapOf(
                "master_bedroom" to com.example.data.model.RoomSizeOverride(15f, 14f)
            )
        )
        val updatedPlan = FloorPlanGenerator.generate(updatedConfig)
        val study = updatedPlan.rooms.first { it.id == "custom_study" }
        assertEquals(120f, study.areaSqFt, 0.01f)
        assertTrue(study.isCustom)
        assertTrue(updatedPlan.builtUpAreaSqFt > basePlan.builtUpAreaSqFt)
        assertTrue(updatedPlan.estimatedCostInr > basePlan.estimatedCostInr)

        val living = updatedPlan.rooms.first { it.id == "living" }
        assertEquals(4.0f, living.doors.first().widthFt, 0.01f)
        assertEquals("MD 4'", living.doors.first().label)
    }

    @Test
    fun fullConfigWithCustomRoomsAndOpenings_serializesAndDeserializes() {
        val original = FloorPlanConfig(
            customRooms = listOf(
                com.example.data.model.CustomRoomSpec(
                    id = "c1",
                    name = "Dress Area",
                    type = com.example.data.model.RoomType.UTILITY,
                    widthFt = 6.5f,
                    lengthFt = 8.0f,
                    anchor = com.example.data.model.RoomAnchor.BACK
                )
            ),
            roomSizeOverrides = mapOf(
                "kitchen" to com.example.data.model.RoomSizeOverride(10.5f, 11.0f)
            ),
            customOpeningPresets = listOf(
                com.example.data.model.OpeningPreset(
                    id = "p1",
                    label = "French Window",
                    kind = com.example.data.model.OpeningKind.WINDOW,
                    widthFt = 6.0f,
                    heightFt = 5.0f
                )
            ),
            globalOpenings = com.example.data.model.GlobalOpeningSizes(
                mainDoorWidthFt = 4.5f,
                kitchenWindowWidthFt = 3.5f
            ),
            roomOpeningsOverrides = mapOf(
                "living" to listOf(
                    com.example.data.model.OpeningItem(
                        id = "o1",
                        kind = com.example.data.model.OpeningKind.WINDOW,
                        side = com.example.data.model.WallSide.BOTTOM,
                        widthFt = 6.0f,
                        heightFt = 5.0f,
                        label = "W 6'"
                    )
                )
            )
        )
        val json = PlanStorageRepository.encodeConfig(original).toString()
        val decoded = PlanStorageRepository.decodeConfigOrDefault(json)
        assertEquals(1, decoded.customRooms.size)
        assertEquals("Dress Area", decoded.customRooms.first().name)
        assertEquals(10.5f, decoded.roomSizeOverrides["kitchen"]!!.widthFt, 0.01f)
        assertEquals(1, decoded.customOpeningPresets.size)
        assertEquals(4.5f, decoded.globalOpenings.mainDoorWidthFt, 0.01f)
        assertEquals(1, decoded.roomOpeningsOverrides["living"]?.size)
    }

    @Test
    fun cardinalWallMapping_matchesCompassOrientation() {
        val northPlotBottom = FloorPlanGenerator.cardinalToWallSide(FacingDirection.NORTH, FacingDirection.NORTH)
        assertEquals(com.example.data.model.WallSide.BOTTOM, northPlotBottom)
        assertEquals(FacingDirection.NORTH, FloorPlanGenerator.wallSideToCardinal(northPlotBottom, FacingDirection.NORTH))

        val eastPlotSouth = FloorPlanGenerator.cardinalToWallSide(FacingDirection.SOUTH, FacingDirection.EAST)
        assertEquals(com.example.data.model.WallSide.LEFT, eastPlotSouth)
    }
}
