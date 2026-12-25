package com.example.ui.canvas

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.model.DoorOpening
import com.example.data.model.FloorRoom
import com.example.data.model.GeneratedFloorPlan
import com.example.data.model.RoomType
import com.example.data.model.WallSide
import com.example.data.model.WindowOpening
import com.example.data.model.formatFeetInches
import com.example.data.model.formatInr
import com.example.data.model.formatNumberSqFt
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class PlanViewport(
    val originX: Float,
    val originY: Float,
    val pxPerFoot: Float,
    val plotRect: RectF
)

object FloorPlanCanvasDrawer {

    private const val OUTER_WALL_FT = 0.75f   // ~9 inches
    private const val INNER_WALL_FT = 0.375f  // ~4.5 inches

    /**
     * Computes a centered viewport inside [bounds] leaving clean margins for dimension lines,
     * road indicator, and compass rose.
     */
    fun computeViewport(plan: GeneratedFloorPlan, bounds: RectF): PlanViewport {
        val marginLeft = bounds.width() * 0.13f
        val marginRight = bounds.width() * 0.13f
        val marginTop = bounds.height() * 0.10f
        val marginBottom = bounds.height() * 0.14f

        val availW = (bounds.width() - marginLeft - marginRight).coerceAtLeast(100f)
        val availH = (bounds.height() - marginTop - marginBottom).coerceAtLeast(100f)

        // Include custom or resized rooms so nothing ever clips outside the viewport
        val minXFt = min(0f, plan.rooms.minOfOrNull { it.xFt } ?: 0f)
        val maxXFt = max(plan.plotWidthFt, plan.rooms.maxOfOrNull { it.xFt + it.widthFt } ?: plan.plotWidthFt)
        val minYFt = min(0f, plan.rooms.minOfOrNull { it.yFt } ?: 0f)
        val maxYFt = max(plan.plotLengthFt, plan.rooms.maxOfOrNull { it.yFt + it.lengthFt } ?: plan.plotLengthFt)

        val totalSpanW = (maxXFt - minXFt).coerceAtLeast(plan.plotWidthFt)
        val totalSpanH = (maxYFt - minYFt).coerceAtLeast(plan.plotLengthFt)

        val pxPerFt = min(availW / totalSpanW, availH / totalSpanH)
        val drawnSpanW = totalSpanW * pxPerFt
        val drawnSpanH = totalSpanH * pxPerFt

        val ox = bounds.left + marginLeft + (availW - drawnSpanW) / 2f - minXFt * pxPerFt
        val oy = bounds.top + marginTop + (availH - drawnSpanH) / 2f - minYFt * pxPerFt

        return PlanViewport(
            originX = ox,
            originY = oy,
            pxPerFoot = pxPerFt,
            plotRect = RectF(ox, oy, ox + plan.plotWidthFt * pxPerFt, oy + plan.plotLengthFt * pxPerFt)
        )
    }

    /**
     * Hit-tests a tap point in unzoomed blueprint coordinates against rendered rooms.
     */
    fun findRoomAt(plan: GeneratedFloorPlan, viewport: PlanViewport, x: Float, y: Float): FloorRoom? {
        val ftX = (x - viewport.originX) / viewport.pxPerFoot
        val ftY = (y - viewport.originY) / viewport.pxPerFoot
        return plan.rooms.lastOrNull { room ->
            ftX >= room.xFt && ftX <= room.xFt + room.widthFt &&
                ftY >= room.yFt && ftY <= room.yFt + room.lengthFt
        }
    }

    fun drawPlan(
        canvas: Canvas,
        plan: GeneratedFloorPlan,
        bounds: RectF,
        selectedRoomId: String? = null,
        showTitleBlock: Boolean = false,
        zoomScale: Float = 1f
    ): PlanViewport {
        val palette = BlueprintPalette.forTheme(plan.config.blueprintTheme)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.background }
        canvas.drawRect(bounds, bgPaint)

        // Subtle sheet border for exported PNG/PDF
        if (showTitleBlock) {
            val borderMargin = bounds.width() * 0.025f
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(2f, bounds.width() * 0.0028f)
                color = palette.titleBlockBorder
            }
            canvas.drawRect(
                bounds.left + borderMargin,
                bounds.top + borderMargin,
                bounds.right - borderMargin,
                bounds.bottom - borderMargin,
                borderPaint
            )
        }

        val planAreaBounds = if (showTitleBlock) {
            val pad = bounds.width() * 0.045f
            val headerH = bounds.height() * 0.09f
            val footerH = bounds.height() * 0.16f
            drawExportHeader(canvas, plan, palette, RectF(bounds.left + pad, bounds.top + pad * 0.7f, bounds.right - pad, bounds.top + headerH))
            RectF(bounds.left + pad, bounds.top + headerH, bounds.right - pad, bounds.bottom - footerH)
        } else {
            bounds
        }

        val viewport = computeViewport(plan, planAreaBounds)
        val s = viewport.pxPerFoot
        val ox = viewport.originX
        val oy = viewport.originY
        val plotRect = viewport.plotRect

        // 1. Background Grid
        if (plan.config.showGrid) {
            drawGrid(canvas, planAreaBounds, viewport, palette)
        }

        // 2. Plot boundary fill (setback open area)
        val setbackFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.setbackFill }
        canvas.drawRect(plotRect, setbackFillPaint)

        // Setback dashed outline
        val setbackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.2f, s * 0.06f)
            color = palette.setbackBorder
            pathEffect = DashPathEffect(floatArrayOf(s * 0.55f, s * 0.35f), 0f)
        }
        canvas.drawRect(plotRect, setbackBorderPaint)

        // 3. Room fills
        plan.rooms.forEach { room ->
            val rRect = RectF(
                ox + room.xFt * s,
                oy + room.yFt * s,
                ox + (room.xFt + room.widthFt) * s,
                oy + (room.yFt + room.lengthFt) * s
            )
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.roomFills[room.type] ?: palette.background
            }
            canvas.drawRect(rRect, fillPaint)

            if (room.type == RoomType.OTS) {
                drawOtsHatch(canvas, rRect, s, palette)
            }
        }

        // 4. Furniture silhouettes (under labels & walls)
        if (plan.config.showFurniture) {
            plan.rooms.forEach { room ->
                val rRect = RectF(
                    ox + room.xFt * s,
                    oy + room.yFt * s,
                    ox + (room.xFt + room.widthFt) * s,
                    oy + (room.yFt + room.lengthFt) * s
                )
                drawFurniture(canvas, room, rRect, s, palette)
            }
        }

        // 5. Staircases
        plan.rooms.forEach { room ->
            if (room.stairSpec != null) {
                val rRect = RectF(
                    ox + room.xFt * s,
                    oy + room.yFt * s,
                    ox + (room.xFt + room.widthFt) * s,
                    oy + (room.yFt + room.lengthFt) * s
                )
                drawStaircase(canvas, room, rRect, s, palette)
            }
        }

        // 6. Partition & Outer Walls (inner 4.5" first, outer 9" bold over buildable perimeter)
        val innerStroke = max(1.6f, INNER_WALL_FT * s)
        val outerStroke = max(3.2f, OUTER_WALL_FT * s)

        val innerWallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.wallInner
            style = Paint.Style.STROKE
            strokeWidth = innerStroke
            strokeCap = Paint.Cap.SQUARE
        }
        val outerWallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.wallOuter
            style = Paint.Style.STROKE
            strokeWidth = outerStroke
            strokeCap = Paint.Cap.SQUARE
        }

        plan.rooms.forEach { room ->
            val rRect = RectF(
                ox + room.xFt * s,
                oy + room.yFt * s,
                ox + (room.xFt + room.widthFt) * s,
                oy + (room.yFt + room.lengthFt) * s
            )
            WallSide.entries.forEach { side ->
                if (side !in room.openWalls) {
                    val isOuter = isOuterEdge(plan, room, side)
                    val paint = if (isOuter) outerWallPaint else innerWallPaint
                    drawWallSegment(canvas, rRect, side, paint)
                }
            }
        }

        // Outer structural envelope border (9-inch crisp frame for non-open sides)
        val buildRect = RectF(
            ox + plan.buildableXFt * s,
            oy + plan.buildableYFt * s,
            ox + (plan.buildableXFt + plan.buildableWidthFt) * s,
            oy + (plan.buildableYFt + plan.buildableLengthFt) * s
        )
        canvas.drawRect(buildRect, outerWallPaint)

        // 7. Cutouts & Architectural Symbols for Doors and Windows
        val showOpeningLabels = zoomScale >= 1.25f || showTitleBlock
        val wallClearColor = palette.background
        plan.rooms.forEach { room ->
            val rRect = RectF(
                ox + room.xFt * s,
                oy + room.yFt * s,
                ox + (room.xFt + room.widthFt) * s,
                oy + (room.yFt + room.lengthFt) * s
            )
            if (room.isCustom) {
                val customBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(1.4f, s * 0.07f)
                    color = palette.compassAccent
                    pathEffect = DashPathEffect(floatArrayOf(s * 0.45f, s * 0.25f), 0f)
                }
                canvas.drawRect(rRect, customBorder)
            }
            room.windows.forEach { w ->
                drawWindow(canvas, rRect, w, s, outerStroke, palette, wallClearColor, showOpeningLabels)
            }
            room.doors.forEach { d ->
                val isOuter = isOuterEdge(plan, room, d.side)
                val thick = if (isOuter) outerStroke else innerStroke
                drawDoor(canvas, rRect, d, s, thick, palette, wallClearColor, showOpeningLabels)
            }
        }

        // 8. Selected room highlight
        if (selectedRoomId != null) {
            plan.rooms.firstOrNull { it.id == selectedRoomId }?.let { sel ->
                val selRect = RectF(
                    ox + sel.xFt * s,
                    oy + sel.yFt * s,
                    ox + (sel.xFt + sel.widthFt) * s,
                    oy + (sel.yFt + sel.lengthFt) * s
                )
                val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(2.5f, s * 0.14f)
                    color = palette.selectedOutline
                }
                canvas.drawRect(selRect, selPaint)
            }
        }

        // 9. Room Labels (Name + Dimensions + Vastu Tag)
        plan.rooms.forEach { room ->
            val rRect = RectF(
                ox + room.xFt * s,
                oy + room.yFt * s,
                ox + (room.xFt + room.widthFt) * s,
                oy + (room.yFt + room.lengthFt) * s
            )
            drawRoomLabel(canvas, room, rRect, s, palette)
        }

        // 10. Outer Dimension Lines & Setback Callouts
        drawDimensions(canvas, plan, viewport, palette)

        // 11. Road Bar & Facing Arrow
        drawRoadBanner(canvas, plan, viewport, palette)

        // 12. Vastu Corner Markers (NE, NW, SE, SW)
        if (plan.config.vastuEnabled) {
            drawVastuCorners(canvas, plan, viewport, palette)
        }

        // 13. Compass Rose
        val compassR = (planAreaBounds.width() * 0.052f).coerceIn(22f, 68f)
        val cx = (plotRect.right + compassR * 1.45f).coerceAtMost(planAreaBounds.right - compassR - 6f)
        val cy = planAreaBounds.top + compassR * 1.25f
        drawCompassRose(canvas, cx, cy, compassR, plan.config.facing.northAngleDeg, palette)

        // 14. Exported Title Block & Summary Footer
        if (showTitleBlock) {
            val pad = bounds.width() * 0.045f
            val footerTop = bounds.bottom - bounds.height() * 0.148f
            drawExportFooter(
                canvas,
                plan,
                palette,
                RectF(bounds.left + pad, footerTop, bounds.right - pad, bounds.bottom - bounds.width() * 0.04f)
            )
        }

        return viewport
    }

    private fun isOuterEdge(plan: GeneratedFloorPlan, room: FloorRoom, side: WallSide): Boolean {
        val tol = 0.08f
        return when (side) {
            WallSide.TOP -> abs(room.yFt - plan.buildableYFt) < tol
            WallSide.BOTTOM -> abs((room.yFt + room.lengthFt) - (plan.buildableYFt + plan.buildableLengthFt)) < tol
            WallSide.LEFT -> abs(room.xFt - plan.buildableXFt) < tol
            WallSide.RIGHT -> abs((room.xFt + room.widthFt) - (plan.buildableXFt + plan.buildableWidthFt)) < tol
        }
    }

    private fun drawWallSegment(canvas: Canvas, r: RectF, side: WallSide, paint: Paint) {
        when (side) {
            WallSide.TOP -> canvas.drawLine(r.left, r.top, r.right, r.top, paint)
            WallSide.BOTTOM -> canvas.drawLine(r.left, r.bottom, r.right, r.bottom, paint)
            WallSide.LEFT -> canvas.drawLine(r.left, r.top, r.left, r.bottom, paint)
            WallSide.RIGHT -> canvas.drawLine(r.right, r.top, r.right, r.bottom, paint)
        }
    }

    private fun drawGrid(canvas: Canvas, bounds: RectF, vp: PlanViewport, palette: BlueprintPalette) {
        val s = vp.pxPerFoot
        if (s < 3f) return
        val minorPaint = Paint().apply {
            color = palette.gridMinor
            strokeWidth = 1f
        }
        val majorPaint = Paint().apply {
            color = palette.gridMajor
            strokeWidth = 1.4f
        }

        val startXIdx = ((bounds.left - vp.originX) / s).toInt() - 1
        val endXIdx = ((bounds.right - vp.originX) / s).toInt() + 1
        for (i in startXIdx..endXIdx) {
            val x = vp.originX + i * s
            canvas.drawLine(x, bounds.top, x, bounds.bottom, if (i % 5 == 0) majorPaint else minorPaint)
        }

        val startYIdx = ((bounds.top - vp.originY) / s).toInt() - 1
        val endYIdx = ((bounds.bottom - vp.originY) / s).toInt() + 1
        for (j in startYIdx..endYIdx) {
            val y = vp.originY + j * s
            canvas.drawLine(bounds.left, y, bounds.right, y, if (j % 5 == 0) majorPaint else minorPaint)
        }
    }

    private fun drawOtsHatch(canvas: Canvas, r: RectF, s: Float, palette: BlueprintPalette) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.dimensionLine
            alpha = 110
            strokeWidth = max(1f, s * 0.045f)
            pathEffect = DashPathEffect(floatArrayOf(s * 0.35f, s * 0.28f), 0f)
        }
        canvas.drawLine(r.left, r.top, r.right, r.bottom, p)
        canvas.drawLine(r.right, r.top, r.left, r.bottom, p)
    }

    private fun drawWindow(
        canvas: Canvas,
        r: RectF,
        w: WindowOpening,
        s: Float,
        wallThickness: Float,
        palette: BlueprintPalette,
        clearColor: Int,
        showLabel: Boolean
    ) {
        val wPx = w.widthFt * s
        val clearPaint = Paint().apply {
            color = clearColor
            strokeWidth = wallThickness + 2f
            strokeCap = Paint.Cap.BUTT
        }
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.windowGlass
            strokeWidth = max(1.2f, s * 0.06f)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.windowGlass
            textAlign = Paint.Align.CENTER
            textSize = max(7f, s * 0.56f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val sep = wallThickness * 0.26f

        when (w.side) {
            WallSide.TOP, WallSide.BOTTOM -> {
                val y = if (w.side == WallSide.TOP) r.top else r.bottom
                val cx = (r.left + r.width() * w.offsetRatio).coerceIn(r.left + wPx / 2f + 2f, r.right - wPx / 2f - 2f)
                val x1 = cx - wPx / 2f
                val x2 = cx + wPx / 2f
                canvas.drawLine(x1, y, x2, y, clearPaint)
                canvas.drawLine(x1, y - sep, x2, y - sep, framePaint)
                canvas.drawLine(x1, y + sep, x2, y + sep, framePaint)
                canvas.drawLine(x1, y - wallThickness * 0.45f, x1, y + wallThickness * 0.45f, framePaint)
                canvas.drawLine(x2, y - wallThickness * 0.45f, x2, y + wallThickness * 0.45f, framePaint)
                if (showLabel && !w.label.isNullOrBlank()) {
                    val ly = if (w.side == WallSide.TOP) y + wallThickness + labelPaint.textSize else y - wallThickness * 0.7f
                    canvas.drawText(w.label, cx, ly, labelPaint)
                }
            }
            WallSide.LEFT, WallSide.RIGHT -> {
                val x = if (w.side == WallSide.LEFT) r.left else r.right
                val cy = (r.top + r.height() * w.offsetRatio).coerceIn(r.top + wPx / 2f + 2f, r.bottom - wPx / 2f - 2f)
                val y1 = cy - wPx / 2f
                val y2 = cy + wPx / 2f
                canvas.drawLine(x, y1, x, y2, clearPaint)
                canvas.drawLine(x - sep, y1, x - sep, y2, framePaint)
                canvas.drawLine(x + sep, y1, x + sep, y2, framePaint)
                canvas.drawLine(x - wallThickness * 0.45f, y1, x + wallThickness * 0.45f, y1, framePaint)
                canvas.drawLine(x - wallThickness * 0.45f, y2, x + wallThickness * 0.45f, y2, framePaint)
                if (showLabel && !w.label.isNullOrBlank()) {
                    val lx = if (w.side == WallSide.LEFT) x + wallThickness + labelPaint.textSize * 0.9f else x - wallThickness - labelPaint.textSize * 0.9f
                    canvas.save()
                    canvas.rotate(-90f, lx, cy)
                    canvas.drawText(w.label, lx, cy, labelPaint)
                    canvas.restore()
                }
            }
        }
    }

    private fun drawDoor(
        canvas: Canvas,
        r: RectF,
        d: DoorOpening,
        s: Float,
        wallThickness: Float,
        palette: BlueprintPalette,
        clearColor: Int,
        showLabel: Boolean
    ) {
        val dPx = d.widthFt * s
        val clearPaint = Paint().apply {
            color = clearColor
            strokeWidth = wallThickness + 3f
            strokeCap = Paint.Cap.BUTT
        }
        val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.doorLeaf
            strokeWidth = max(1.6f, s * 0.085f)
            strokeCap = Paint.Cap.ROUND
        }
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.doorArc
            style = Paint.Style.STROKE
            strokeWidth = max(1f, s * 0.045f)
            pathEffect = DashPathEffect(floatArrayOf(s * 0.25f, s * 0.2f), 0f)
        }

        if (d.isMainGate && (d.side == WallSide.BOTTOM || d.side == WallSide.TOP)) {
            val y = if (d.side == WallSide.BOTTOM) r.bottom else r.top
            val cx = (r.left + r.width() * d.offsetRatio).coerceIn(r.left + dPx / 2f + 2f, r.right - dPx / 2f - 2f)
            val x1 = cx - dPx / 2f
            val x2 = cx + dPx / 2f
            val half = dPx / 2f
            val dir = if (d.side == WallSide.BOTTOM) -1f else 1f
            canvas.drawLine(x1, y, x2, y, clearPaint)
            // Gate posts
            val postPaint = Paint().apply { color = palette.wallOuter }
            canvas.drawCircle(x1, y, wallThickness * 0.55f, postPaint)
            canvas.drawCircle(x2, y, wallThickness * 0.55f, postPaint)
            // Double leaf swing
            canvas.drawLine(x1, y, x1, y + dir * half * 0.75f, leafPaint)
            canvas.drawLine(x2, y, x2, y + dir * half * 0.75f, leafPaint)
            val arc1 = RectF(x1 - half * 0.75f, y - half * 0.75f, x1 + half * 0.75f, y + half * 0.75f)
            val arc2 = RectF(x2 - half * 0.75f, y - half * 0.75f, x2 + half * 0.75f, y + half * 0.75f)
            canvas.drawArc(arc1, if (dir < 0) -90f else 0f, 90f, false, arcPaint)
            canvas.drawArc(arc2, if (dir < 0) 180f else 90f, 90f, false, arcPaint)
            return
        }

        when (d.side) {
            WallSide.TOP, WallSide.BOTTOM -> {
                val y = if (d.side == WallSide.TOP) r.top else r.bottom
                val cx = (r.left + r.width() * d.offsetRatio).coerceIn(r.left + dPx / 2f + 1f, r.right - dPx / 2f - 1f)
                val x1 = cx - dPx / 2f
                val x2 = cx + dPx / 2f
                canvas.drawLine(x1, y, x2, y, clearPaint)
                val dirY = when {
                    d.side == WallSide.TOP && d.swingInward -> 1f
                    d.side == WallSide.TOP && !d.swingInward -> -1f
                    d.side == WallSide.BOTTOM && d.swingInward -> -1f
                    else -> 1f
                }
                val hx = if (d.hingeAtStart) x1 else x2
                canvas.drawLine(hx, y, hx, y + dirY * dPx, leafPaint)
                val oval = RectF(hx - dPx, y - dPx, hx + dPx, y + dPx)
                val startAngle = when {
                    d.hingeAtStart && dirY > 0 -> 0f
                    d.hingeAtStart && dirY < 0 -> -90f
                    !d.hingeAtStart && dirY > 0 -> 90f
                    else -> 180f
                }
                canvas.drawArc(oval, startAngle, 90f, false, arcPaint)
                if (showLabel && !d.label.isNullOrBlank()) {
                    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = palette.doorLeaf
                        textAlign = Paint.Align.CENTER
                        textSize = max(7f, s * 0.56f)
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    }
                    canvas.drawText(d.label, cx, y + dirY * (dPx * 0.55f), labelPaint)
                }
            }
            WallSide.LEFT, WallSide.RIGHT -> {
                val x = if (d.side == WallSide.LEFT) r.left else r.right
                val cy = (r.top + r.height() * d.offsetRatio).coerceIn(r.top + dPx / 2f + 1f, r.bottom - dPx / 2f - 1f)
                val y1 = cy - dPx / 2f
                val y2 = cy + dPx / 2f
                canvas.drawLine(x, y1, x, y2, clearPaint)
                val dirX = when {
                    d.side == WallSide.LEFT && d.swingInward -> 1f
                    d.side == WallSide.LEFT && !d.swingInward -> -1f
                    d.side == WallSide.RIGHT && d.swingInward -> -1f
                    else -> 1f
                }
                val hy = if (d.hingeAtStart) y1 else y2
                canvas.drawLine(x, hy, x + dirX * dPx, hy, leafPaint)
                val oval = RectF(x - dPx, hy - dPx, x + dPx, hy + dPx)
                val startAngle = when {
                    d.hingeAtStart && dirX > 0 -> 0f
                    d.hingeAtStart && dirX < 0 -> 90f
                    !d.hingeAtStart && dirX > 0 -> -90f
                    else -> 180f
                }
                canvas.drawArc(oval, startAngle, 90f, false, arcPaint)
                if (showLabel && !d.label.isNullOrBlank()) {
                    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = palette.doorLeaf
                        textAlign = Paint.Align.CENTER
                        textSize = max(7f, s * 0.56f)
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    }
                    canvas.drawText(d.label, x + dirX * (dPx * 0.58f), cy, labelPaint)
                }
            }
        }
    }

    private fun drawStaircase(canvas: Canvas, room: FloorRoom, r: RectF, s: Float, palette: BlueprintPalette) {
        val spec = room.stairSpec ?: return
        val inset = s * 0.35f
        val inner = RectF(r.left + inset, r.top + inset, r.right - inset, r.bottom - inset)
        if (inner.width() < 8f || inner.height() < 8f) return

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.stairLine
            strokeWidth = max(1.1f, s * 0.055f)
            style = Paint.Style.STROKE
        }
        canvas.drawRect(inner, linePaint)

        val steps = spec.steps.coerceIn(6, 18)
        val stepH = inner.height() / steps
        for (i in 1 until steps) {
            val y = inner.top + i * stepH
            canvas.drawLine(inner.left, y, inner.right, y, linePaint)
        }

        // Center handrail arrow pointing UP
        val midX = inner.centerX()
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.dimensionLine
            strokeWidth = max(1.4f, s * 0.075f)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val yStart = inner.bottom - stepH * 0.7f
        val yEnd = inner.top + stepH * 0.8f
        canvas.drawLine(midX, yStart, midX, yEnd, arrowPaint)
        val head = min(s * 0.55f, inner.width() * 0.22f)
        canvas.drawLine(midX - head, yEnd + head, midX, yEnd, arrowPaint)
        canvas.drawLine(midX + head, yEnd + head, midX, yEnd, arrowPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomTextPrimary
            textAlign = Paint.Align.CENTER
            textSize = max(9f, s * 0.72f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(spec.label, midX, inner.bottom - stepH * 0.18f, textPaint)
    }

    private fun drawFurniture(canvas: Canvas, room: FloorRoom, r: RectF, s: Float, palette: BlueprintPalette) {
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.furnitureFill
            style = Paint.Style.FILL
        }
        val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.furnitureStroke
            style = Paint.Style.STROKE
            strokeWidth = max(1f, s * 0.045f)
        }

        when (room.type) {
            RoomType.MASTER_BEDROOM, RoomType.BEDROOM -> {
                val bw = min(r.width() * 0.56f, 6.0f * s)
                val bl = min(r.height() * 0.56f, 6.4f * s)
                val left = r.centerX() - bw / 2f
                val top = r.top + max(s * 0.5f, r.height() * 0.08f)
                val bed = RectF(left, top, left + bw, top + bl)
                canvas.drawRoundRect(bed, s * 0.15f, s * 0.15f, fillP)
                canvas.drawRoundRect(bed, s * 0.15f, s * 0.15f, strokeP)
                // Pillows
                val pw = bw * 0.36f
                val ph = bl * 0.18f
                val p1 = RectF(bed.left + bw * 0.08f, bed.top + bl * 0.08f, bed.left + bw * 0.08f + pw, bed.top + bl * 0.08f + ph)
                val p2 = RectF(bed.right - bw * 0.08f - pw, bed.top + bl * 0.08f, bed.right - bw * 0.08f, bed.top + bl * 0.08f + ph)
                canvas.drawRoundRect(p1, s * 0.1f, s * 0.1f, strokeP)
                canvas.drawRoundRect(p2, s * 0.1f, s * 0.1f, strokeP)
                // Blanket fold line
                canvas.drawLine(bed.left, bed.top + bl * 0.38f, bed.right, bed.top + bl * 0.38f, strokeP)
            }

            RoomType.LIVING -> {
                val sofaW = min(r.width() * 0.58f, 7.5f * s)
                val sofaD = min(r.height() * 0.24f, 2.5f * s)
                val sx = r.left + r.width() * 0.12f
                val sy = r.top + r.height() * 0.14f
                val sofa = RectF(sx, sy, sx + sofaW, sy + sofaD)
                canvas.drawRoundRect(sofa, s * 0.12f, s * 0.12f, fillP)
                canvas.drawRoundRect(sofa, s * 0.12f, s * 0.12f, strokeP)
                // Backrest line
                canvas.drawLine(sofa.left, sofa.top + sofaD * 0.28f, sofa.right, sofa.top + sofaD * 0.28f, strokeP)
                // Coffee table
                val tw = sofaW * 0.55f
                val th = sofaD * 0.72f
                val table = RectF(sofa.centerX() - tw / 2f, sofa.bottom + s * 0.55f, sofa.centerX() + tw / 2f, sofa.bottom + s * 0.55f + th)
                if (table.bottom < r.bottom - s * 0.5f) {
                    canvas.drawRoundRect(table, s * 0.1f, s * 0.1f, strokeP)
                }
            }

            RoomType.DINING -> {
                val tw = min(r.width() * 0.54f, 4.8f * s)
                val th = min(r.height() * 0.38f, 3.0f * s)
                val table = RectF(r.centerX() - tw / 2f, r.centerY() - th / 2f, r.centerX() + tw / 2f, r.centerY() + th / 2f)
                canvas.drawRoundRect(table, s * 0.15f, s * 0.15f, fillP)
                canvas.drawRoundRect(table, s * 0.15f, s * 0.15f, strokeP)
                val cr = min(s * 0.32f, tw * 0.12f)
                listOf(table.left + tw * 0.28f, table.right - tw * 0.28f).forEach { cx ->
                    canvas.drawCircle(cx, table.top - cr * 1.1f, cr, strokeP)
                    canvas.drawCircle(cx, table.bottom + cr * 1.1f, cr, strokeP)
                }
            }

            RoomType.KITCHEN -> {
                val slabD = min(2.0f * s, min(r.width(), r.height()) * 0.26f)
                // L-shaped counter slab
                val topSlab = RectF(r.left + 2f, r.top + 2f, r.right - 2f, r.top + slabD)
                val leftSlab = RectF(r.left + 2f, r.top + 2f, r.left + slabD, r.bottom - 2f)
                canvas.drawRect(topSlab, fillP)
                canvas.drawRect(leftSlab, fillP)
                canvas.drawRect(topSlab, strokeP)
                canvas.drawRect(leftSlab, strokeP)
                // Double burner gas hob
                val br = slabD * 0.22f
                canvas.drawCircle(r.left + slabD * 0.5f, r.centerY() - br * 1.4f, br, strokeP)
                canvas.drawCircle(r.left + slabD * 0.5f, r.centerY() + br * 1.4f, br, strokeP)
                // Sink icon on top slab
                val sinkW = slabD * 0.9f
                val sinkH = slabD * 0.65f
                val sink = RectF(r.right - sinkW - slabD * 0.3f, r.top + (slabD - sinkH) / 2f, r.right - slabD * 0.3f, r.top + (slabD + sinkH) / 2f)
                canvas.drawRoundRect(sink, s * 0.08f, s * 0.08f, strokeP)
                canvas.drawCircle(sink.centerX(), sink.centerY(), br * 0.45f, strokeP)
            }

            RoomType.BATHROOM -> {
                // WC oval bowl
                val wcW = min(1.35f * s, r.width() * 0.28f)
                val wcH = min(1.9f * s, r.height() * 0.30f)
                val wcTank = RectF(r.left + s * 0.45f, r.top + s * 0.4f, r.left + s * 0.45f + wcW, r.top + s * 0.4f + wcH * 0.36f)
                val wcBowl = RectF(wcTank.left + wcW * 0.1f, wcTank.bottom, wcTank.right - wcW * 0.1f, wcTank.top + wcH)
                canvas.drawRect(wcTank, fillP)
                canvas.drawRect(wcTank, strokeP)
                canvas.drawOval(wcBowl, strokeP)
                // Washbasin
                val br = min(0.65f * s, r.width() * 0.14f)
                canvas.drawCircle(r.right - br * 1.6f, r.top + br * 1.6f, br, strokeP)
                canvas.drawCircle(r.right - br * 1.6f, r.top + br * 1.6f, br * 0.25f, strokeP)
            }

            RoomType.PARKING -> {
                val carW = min(r.width() * 0.48f, 5.8f * s)
                val carL = min(r.height() * 0.72f, 11.2f * s)
                if (carW > 20f && carL > 28f) {
                    val car = RectF(r.centerX() - carW / 2f, r.centerY() - carL / 2f, r.centerX() + carW / 2f, r.centerY() + carL / 2f)
                    canvas.drawRoundRect(car, carW * 0.22f, carW * 0.22f, fillP)
                    canvas.drawRoundRect(car, carW * 0.22f, carW * 0.22f, strokeP)
                    val roof = RectF(car.left + carW * 0.16f, car.top + carL * 0.24f, car.right - carW * 0.16f, car.bottom - carL * 0.22f)
                    canvas.drawRoundRect(roof, carW * 0.12f, carW * 0.12f, strokeP)
                    // Windshield lines
                    canvas.drawLine(car.left + carW * 0.14f, car.top + carL * 0.18f, car.right - carW * 0.14f, car.top + carL * 0.18f, strokeP)
                    canvas.drawLine(car.left + carW * 0.14f, car.bottom - carL * 0.16f, car.right - carW * 0.14f, car.bottom - carL * 0.16f, strokeP)
                }
            }

            RoomType.POOJA -> {
                val dr = min(r.width(), r.height()) * 0.22f
                val cx = r.centerX()
                val cy = r.top + r.height() * 0.26f
                val diamond = Path().apply {
                    moveTo(cx, cy - dr)
                    lineTo(cx + dr, cy)
                    lineTo(cx, cy + dr)
                    lineTo(cx - dr, cy)
                    close()
                }
                canvas.drawPath(diamond, fillP)
                canvas.drawPath(diamond, strokeP)
                canvas.drawCircle(cx, cy, dr * 0.25f, strokeP)
            }

            else -> Unit
        }
    }

    private fun drawRoomLabel(canvas: Canvas, room: FloorRoom, r: RectF, s: Float, palette: BlueprintPalette) {
        val minDim = min(r.width(), r.height())
        if (minDim < 18f) return

        val titleSize = (minDim * 0.17f).coerceIn(7.5f, max(10f, s * 0.92f))
        val dimSize = (titleSize * 0.80f).coerceIn(6.5f, max(8.5f, s * 0.72f))

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomTextPrimary
            textAlign = Paint.Align.CENTER
            textSize = titleSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomTextSecondary
            textAlign = Paint.Align.CENTER
            textSize = dimSize
            typeface = Typeface.MONOSPACE
        }

        // For staircase, shift label slightly above center so UP label has room
        val centerY = when (room.type) {
            RoomType.STAIRCASE -> r.top + r.height() * 0.34f
            RoomType.MASTER_BEDROOM, RoomType.BEDROOM -> r.centerY() + r.height() * 0.16f
            RoomType.LIVING -> r.centerY() + r.height() * 0.14f
            else -> r.centerY()
        }

        val name = if (room.displayName.length > 16 && r.width() < s * 5.2f) {
            room.displayName.take(14) + "…"
        } else {
            room.displayName
        }

        // Subtle label halo for effortless readability over furniture
        val textW = max(titlePaint.measureText(name), dimPaint.measureText(room.dimensionLabel))
        val haloRect = RectF(
            r.centerX() - textW / 2f - 6f,
            centerY - titleSize * 1.05f,
            r.centerX() + textW / 2f + 6f,
            centerY + dimSize * 1.45f
        )
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomFills[room.type] ?: palette.background
            alpha = 215
        }
        canvas.drawRoundRect(haloRect, 4f, 4f, haloPaint)

        canvas.drawText(name, r.centerX(), centerY, titlePaint)
        canvas.drawText(room.dimensionLabel, r.centerX(), centerY + dimSize * 1.25f, dimPaint)

        // Subtle Vastu tag chip inside room if space permits
        if (room.vastuTag != null && r.width() > s * 4.5f && r.height() > s * 4.5f) {
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.vastuBadgeText
                textAlign = Paint.Align.CENTER
                textSize = (dimSize * 0.85f).coerceAtLeast(6.5f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(room.vastuTag, r.centerX(), centerY + dimSize * 2.4f, tagPaint)
        }
    }

    private fun drawDimensions(
        canvas: Canvas,
        plan: GeneratedFloorPlan,
        vp: PlanViewport,
        palette: BlueprintPalette
    ) {
        val pr = vp.plotRect
        val offset = max(16f, vp.pxPerFoot * 1.8f)
        val tick = max(4f, vp.pxPerFoot * 0.45f)
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.dimensionLine
            strokeWidth = max(1.2f, vp.pxPerFoot * 0.055f)
        }
        val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.dimensionText
            textAlign = Paint.Align.CENTER
            textSize = max(9.5f, vp.pxPerFoot * 0.86f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        // Top width dimension line
        val topY = pr.top - offset
        canvas.drawLine(pr.left, topY, pr.right, topY, lineP)
        canvas.drawLine(pr.left, pr.top - 4f, pr.left, topY - tick, lineP)
        canvas.drawLine(pr.right, pr.top - 4f, pr.right, topY - tick, lineP)
        drawSlashTick(canvas, pr.left, topY, tick, lineP)
        drawSlashTick(canvas, pr.right, topY, tick, lineP)
        canvas.drawText("${formatFeetInches(plan.plotWidthFt)} (${plan.cornerLabels.topEdge})", pr.centerX(), topY - tick * 0.9f, textP)

        // Left length dimension line
        val leftX = pr.left - offset
        canvas.drawLine(leftX, pr.top, leftX, pr.bottom, lineP)
        canvas.drawLine(pr.left - 4f, pr.top, leftX - tick, pr.top, lineP)
        canvas.drawLine(pr.left - 4f, pr.bottom, leftX - tick, pr.bottom, lineP)
        drawSlashTick(canvas, leftX, pr.top, tick, lineP)
        drawSlashTick(canvas, leftX, pr.bottom, tick, lineP)

        canvas.save()
        canvas.rotate(-90f, leftX - tick * 1.1f, pr.centerY())
        canvas.drawText("${formatFeetInches(plan.plotLengthFt)} (${plan.cornerLabels.leftEdge})", leftX - tick * 1.1f, pr.centerY(), textP)
        canvas.restore()

        // Right edge directional label
        canvas.save()
        canvas.rotate(90f, pr.right + offset * 0.72f, pr.centerY())
        canvas.drawText(plan.cornerLabels.rightEdge, pr.right + offset * 0.72f, pr.centerY(), textP)
        canvas.restore()
    }

    private fun drawSlashTick(canvas: Canvas, x: Float, y: Float, size: Float, paint: Paint) {
        canvas.drawLine(x - size * 0.6f, y + size * 0.6f, x + size * 0.6f, y - size * 0.6f, paint)
    }

    private fun drawRoadBanner(
        canvas: Canvas,
        plan: GeneratedFloorPlan,
        vp: PlanViewport,
        palette: BlueprintPalette
    ) {
        val pr = vp.plotRect
        val gap = max(8f, vp.pxPerFoot * 0.85f)
        val roadH = max(18f, vp.pxPerFoot * 2.2f)
        val roadRect = RectF(pr.left - roadH * 0.4f, pr.bottom + gap, pr.right + roadH * 0.4f, pr.bottom + gap + roadH)

        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.roadBg }
        canvas.drawRoundRect(roadRect, 4f, 4f, bgP)

        val stripeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roadStripe
            alpha = 140
            strokeWidth = max(1f, roadH * 0.06f)
            pathEffect = DashPathEffect(floatArrayOf(roadH * 0.65f, roadH * 0.45f), 0f)
        }
        canvas.drawLine(roadRect.left + 8f, roadRect.centerY(), roadRect.right - 8f, roadRect.centerY(), stripeP)

        val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roadText
            textAlign = Paint.Align.CENTER
            textSize = max(8.5f, roadH * 0.42f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val label = "ROAD • ${plan.config.facing.label.uppercase()} FACING (${plan.cornerLabels.bottomEdge})"
        val haloW = textP.measureText(label) + 16f
        canvas.drawRect(
            roadRect.centerX() - haloW / 2f,
            roadRect.top + roadH * 0.14f,
            roadRect.centerX() + haloW / 2f,
            roadRect.bottom - roadH * 0.14f,
            bgP
        )
        canvas.drawText(label, roadRect.centerX(), roadRect.centerY() + textP.textSize * 0.34f, textP)
    }

    private fun drawVastuCorners(
        canvas: Canvas,
        plan: GeneratedFloorPlan,
        vp: PlanViewport,
        palette: BlueprintPalette
    ) {
        val pr = vp.plotRect
        val ts = max(8f, vp.pxPerFoot * 0.68f)
        val badgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.vastuBadgeBg }
        val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.vastuBadgeText
            textAlign = Paint.Align.CENTER
            textSize = ts
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val corners = listOf(
            Triple(plan.cornerLabels.topLeft, pr.left + ts * 1.4f, pr.top - ts * 0.55f),
            Triple(plan.cornerLabels.topRight, pr.right - ts * 1.4f, pr.top - ts * 0.55f),
            Triple(plan.cornerLabels.bottomLeft, pr.left + ts * 1.4f, pr.bottom + ts * 1.05f),
            Triple(plan.cornerLabels.bottomRight, pr.right - ts * 1.4f, pr.bottom + ts * 1.05f)
        )
        corners.forEach { (label, cx, cy) ->
            val rect = RectF(cx - ts * 1.15f, cy - ts * 0.85f, cx + ts * 1.15f, cy + ts * 0.3f)
            canvas.drawRoundRect(rect, 4f, 4f, badgeP)
            canvas.drawText(label, cx, cy, textP)
        }
    }

    private fun drawCompassRose(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        northAngleDeg: Float,
        palette: BlueprintPalette
    ) {
        val ringP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.4f, radius * 0.06f)
            color = palette.compassRing
        }
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = palette.background
            alpha = 225
        }
        canvas.drawCircle(cx, cy, radius, bgP)
        canvas.drawCircle(cx, cy, radius, ringP)

        val rad = Math.toRadians((northAngleDeg - 90f).toDouble())
        val tipX = cx + (radius * 0.72f * cos(rad)).toFloat()
        val tipY = cy + (radius * 0.72f * sin(rad)).toFloat()
        val tailX = cx - (radius * 0.45f * cos(rad)).toFloat()
        val tailY = cy - (radius * 0.45f * sin(rad)).toFloat()
        val perpRad = rad + Math.PI / 2.0
        val wing = radius * 0.24f
        val leftX = cx + (wing * cos(perpRad)).toFloat()
        val leftY = cy + (wing * sin(perpRad)).toFloat()
        val rightX = cx - (wing * cos(perpRad)).toFloat()
        val rightY = cy - (wing * sin(perpRad)).toFloat()

        val northNeedle = Path().apply {
            moveTo(tipX, tipY)
            lineTo(leftX, leftY)
            lineTo(cx, cy)
            close()
        }
        val northNeedleLight = Path().apply {
            moveTo(tipX, tipY)
            lineTo(rightX, rightY)
            lineTo(cx, cy)
            close()
        }
        val southNeedle = Path().apply {
            moveTo(tailX, tailY)
            lineTo(leftX, leftY)
            lineTo(rightX, rightY)
            close()
        }

        val accentP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.compassAccent }
        val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.compassRing
            style = Paint.Style.STROKE
            strokeWidth = max(1f, radius * 0.04f)
        }
        canvas.drawPath(northNeedle, accentP)
        canvas.drawPath(northNeedleLight, strokeP)
        canvas.drawPath(southNeedle, strokeP)

        val nLabelX = cx + (radius * 0.88f * cos(rad)).toFloat()
        val nLabelY = cy + (radius * 0.88f * sin(rad)).toFloat() + radius * 0.14f
        val nText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.compassAccent
            textAlign = Paint.Align.CENTER
            textSize = max(9f, radius * 0.36f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("N", nLabelX, nLabelY, nText)
    }

    private fun drawExportHeader(
        canvas: Canvas,
        plan: GeneratedFloorPlan,
        palette: BlueprintPalette,
        rect: RectF
    ) {
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomTextPrimary
            textSize = rect.height() * 0.34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomTextSecondary
            textSize = rect.height() * 0.21f
            typeface = Typeface.MONOSPACE
        }
        val badgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.compassAccent
            textAlign = Paint.Align.RIGHT
            textSize = rect.height() * 0.21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(plan.config.planTitle, rect.left + 8f, rect.top + rect.height() * 0.42f, titleP)
        val meta = "${formatFeetInches(plan.plotWidthFt)} × ${formatFeetInches(plan.plotLengthFt)} • ${plan.config.layoutPreset.label} • ${plan.config.facing.label} Facing"
        canvas.drawText(meta, rect.left + 8f, rect.top + rect.height() * 0.72f, subP)
        if (plan.config.vastuEnabled) {
            canvas.drawText("VASTU ALIGNED", rect.right - 8f, rect.top + rect.height() * 0.46f, badgeP)
        }
        val divider = Paint().apply {
            color = palette.titleBlockBorder
            strokeWidth = max(1.5f, rect.height() * 0.025f)
        }
        canvas.drawLine(rect.left, rect.bottom - 4f, rect.right, rect.bottom - 4f, divider)
    }

    private fun drawExportFooter(
        canvas: Canvas,
        plan: GeneratedFloorPlan,
        palette: BlueprintPalette,
        rect: RectF
    ) {
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.titleBlockBg }
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, rect.height() * 0.014f)
            color = palette.titleBlockBorder
        }
        canvas.drawRect(rect, bgP)
        canvas.drawRect(rect, borderP)

        val colW = rect.width() / 4f
        val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomTextSecondary
            textSize = rect.height() * 0.13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomTextPrimary
            textSize = rect.height() * 0.21f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val items = listOf(
            "TOTAL PLOT" to "${formatNumberSqFt(plan.totalPlotAreaSqFt)} sq ft",
            "BUILT-UP AREA" to "${formatNumberSqFt(plan.builtUpAreaSqFt)} sq ft",
            "OPEN / OTS" to "${formatNumberSqFt(plan.openAndOtsAreaSqFt)} sq ft",
            "EST. BUDGET" to formatInr(plan.estimatedCostInr)
        )
        items.forEachIndexed { idx, (label, value) ->
            val lx = rect.left + colW * idx + rect.width() * 0.02f
            if (idx > 0) {
                canvas.drawLine(rect.left + colW * idx, rect.top, rect.left + colW * idx, rect.top + rect.height() * 0.62f, borderP)
            }
            canvas.drawText(label, lx, rect.top + rect.height() * 0.24f, labelP)
            canvas.drawText(value, lx, rect.top + rect.height() * 0.48f, valP)
        }

        // Disclaimer & brand line
        val discTop = rect.top + rect.height() * 0.62f
        canvas.drawLine(rect.left, discTop, rect.right, discTop, borderP)
        val discP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.roomTextSecondary
            textSize = rect.height() * 0.115f
        }
        canvas.drawText(
            "Concept 2D layout for planning only. Consult a structural engineer before construction.  •  Rate: ₹${plan.config.costRatePerSqFt.toInt()}/sq ft",
            rect.left + rect.width() * 0.02f,
            discTop + rect.height() * 0.24f,
            discP
        )
    }
}
