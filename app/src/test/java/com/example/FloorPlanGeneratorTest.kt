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
}
