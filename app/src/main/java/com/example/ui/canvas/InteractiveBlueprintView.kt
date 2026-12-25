package com.example.ui.canvas

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.example.data.model.BlueprintTheme
import com.example.data.model.FloorRoom
import com.example.data.model.GeneratedFloorPlan

@Composable
fun InteractiveBlueprintView(
    plan: GeneratedFloorPlan,
    zoomScale: Float,
    panOffset: Offset,
    selectedRoomId: String?,
    onTransform: (zoomDelta: Float, panDelta: Offset) -> Unit,
    onRoomTapped: (FloorRoom) -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var lastViewport by remember { mutableStateOf<PlanViewport?>(null) }

    val canvasBg = remember(plan.config.blueprintTheme) {
        if (plan.config.blueprintTheme == BlueprintTheme.CLASSIC_BLUE) {
            Color(0xFF0C355C)
        } else {
            Color(0xFFFFFFFF)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBg)
            .onSizeChanged { canvasSize = it }
            .pointerInput(plan) {
                detectTransformGestures { _, pan, zoom, _ ->
                    onTransform(zoom, pan)
                }
            }
            .pointerInput(plan, zoomScale, panOffset, canvasSize, lastViewport) {
                detectTapGestures { tap ->
                    val vp = lastViewport ?: return@detectTapGestures
                    if (canvasSize.width == 0 || canvasSize.height == 0) return@detectTapGestures
                    val cx = canvasSize.width / 2f
                    val cy = canvasSize.height / 2f
                    // Invert graphicsLayer translation + center scaling
                    val unscaledX = (tap.x - panOffset.x - cx) / zoomScale + cx
                    val unscaledY = (tap.y - panOffset.y - cy) / zoomScale + cy
                    val hitRoom = FloorPlanCanvasDrawer.findRoomAt(plan, vp, unscaledX, unscaledY)
                    if (hitRoom != null) {
                        onRoomTapped(hitRoom)
                    }
                }
            }
            .testTag("blueprint_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                }
        ) {
            drawIntoCanvas { canvas ->
                val bounds = RectF(0f, 0f, size.width, size.height)
                lastViewport = FloorPlanCanvasDrawer.drawPlan(
                    canvas = canvas.nativeCanvas,
                    plan = plan,
                    bounds = bounds,
                    selectedRoomId = selectedRoomId,
                    showTitleBlock = false,
                    zoomScale = zoomScale
                )
            }
        }
    }
}
