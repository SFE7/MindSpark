package com.mindspark.compose.features.whiteboard.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Text
import com.mindspark.compose.ui.theme.MsColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.logic.ViewportState
import com.mindspark.compose.features.whiteboard.logic.screenDeltaToWorld
import com.mindspark.compose.features.whiteboard.logic.screenToWorld
import com.mindspark.compose.features.whiteboard.logic.zoomAround

@Composable
fun CanvasViewport(
    viewport: ViewportState,
    onViewportChange: (ViewportState) -> Unit,
    modifier: Modifier = Modifier,
    tool: CanvasTool = CanvasTool.Hand,
    canEdit: Boolean = true,
    onBeginDraw: ((Offset) -> Unit)? = null,
    onUpdateDraw: ((Offset) -> Unit)? = null,
    onEndDraw: (() -> Unit)? = null,
    onSelectTap: ((Offset) -> Unit)? = null,
    onSelectDrag: ((Offset) -> Unit)? = null,
    onSelectDrop: (() -> Unit)? = null,
    onEraserTap: ((Offset) -> Unit)? = null,
    onIdeaTap: ((Offset) -> Unit)? = null,
    onCursorMove: ((Offset) -> Unit)? = null,
    onCursorLeave: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val currentViewport by rememberUpdatedState(viewport)
    val currentCanEdit by rememberUpdatedState(canEdit)
    val currentOnBeginDraw by rememberUpdatedState(onBeginDraw)
    val currentOnUpdateDraw by rememberUpdatedState(onUpdateDraw)
    val currentOnEndDraw by rememberUpdatedState(onEndDraw)
    val currentOnSelectTap by rememberUpdatedState(onSelectTap)
    val currentOnSelectDrag by rememberUpdatedState(onSelectDrag)
    val currentOnSelectDrop by rememberUpdatedState(onSelectDrop)
    val currentOnEraserTap by rememberUpdatedState(onEraserTap)
    val currentOnIdeaTap by rememberUpdatedState(onIdeaTap)
    val currentOnCursorMove by rememberUpdatedState(onCursorMove)
    val currentOnCursorLeave by rememberUpdatedState(onCursorLeave)

    val density = LocalDensity.current.density
    var screenWidth by remember { mutableFloatStateOf(0f) }
    var screenHeight by remember { mutableFloatStateOf(0f) }

    // Modifier 1: Pan/Zoom or Drag gestures depending on tool
    val gestureModifier1 = Modifier.pointerInput(tool) {
        when (tool) {
            CanvasTool.Hand -> {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val zoomed = zoomAround(currentViewport, centroid, zoom)
                    val updated = zoomed.copy(
                        translation = zoomed.translation + pan
                    )
                    onViewportChange(updated)
                }
            }
            CanvasTool.Pen, CanvasTool.Highlighter, CanvasTool.Shapes -> {
                if (currentCanEdit) {
                    detectDragGestures(
                        onDragStart = { screenOffset ->
                            val world = screenToWorld(screenOffset, currentViewport, density)
                            currentOnBeginDraw?.invoke(world)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val world = screenToWorld(change.position, currentViewport, density)
                            currentOnUpdateDraw?.invoke(world)
                        },
                        onDragEnd = {
                            currentOnEndDraw?.invoke()
                        },
                        onDragCancel = {
                            currentOnEndDraw?.invoke()
                        }
                    )
                }
            }
            CanvasTool.Select -> {
                if (currentCanEdit) {
                    detectDragGestures(
                        onDragStart = { screenOffset ->
                            val world = screenToWorld(screenOffset, currentViewport, density)
                            currentOnSelectTap?.invoke(world)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val worldDelta = screenDeltaToWorld(dragAmount, currentViewport, density)
                            currentOnSelectDrag?.invoke(worldDelta)
                        },
                        onDragEnd = {
                            currentOnSelectDrop?.invoke()
                        },
                        onDragCancel = {
                            currentOnSelectDrop?.invoke()
                        }
                    )
                }
            }
            else -> Unit
        }
    }

    // Modifier 2: Chained tap gestures for tools needing tap handling (Pen 1-point tap, Eraser, Idea, Select tap)
    val gestureModifier2 = Modifier.pointerInput(tool) {
        when (tool) {
            CanvasTool.Pen, CanvasTool.Highlighter -> {
                if (currentCanEdit) {
                    detectTapGestures { screenOffset ->
                        val world = screenToWorld(screenOffset, currentViewport, density)
                        currentOnBeginDraw?.invoke(world)
                        currentOnEndDraw?.invoke()
                    }
                }
            }
            CanvasTool.Eraser -> {
                if (currentCanEdit) {
                    detectTapGestures { screenOffset ->
                        val world = screenToWorld(screenOffset, currentViewport, density)
                        currentOnEraserTap?.invoke(world)
                    }
                }
            }
            CanvasTool.Idea -> {
                if (currentCanEdit) {
                    detectTapGestures { screenOffset ->
                        val world = screenToWorld(screenOffset, currentViewport, density)
                        currentOnIdeaTap?.invoke(world)
                    }
                }
            }
            CanvasTool.Select -> {
                if (currentCanEdit) {
                    detectTapGestures { screenOffset ->
                        val world = screenToWorld(screenOffset, currentViewport, density)
                        currentOnSelectTap?.invoke(world)
                    }
                }
            }
            else -> Unit
        }
    }

    val cursorModifier = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val downPointer = event.changes.firstOrNull { it.pressed }
                if (downPointer != null) {
                    val world = screenToWorld(downPointer.position, currentViewport, density)
                    currentOnCursorMove?.invoke(world)
                } else {
                    currentOnCursorLeave?.invoke()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MsColors.CanvasBg)
            .onSizeChanged {
                screenWidth = it.width.toFloat()
                screenHeight = it.height.toFloat()
            }
            .then(cursorModifier)
            .then(gestureModifier1)
            .then(gestureModifier2)
    ) {
        // Inner world box — 1000 x 500 dp anchored strictly at top-start (0, 0)
        Box(
            modifier = Modifier
                .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                .layout { measurable, _ ->
                    val placeable = measurable.measure(
                        androidx.compose.ui.unit.Constraints.fixed(
                            width = (1000f * density).toInt(),
                            height = (500f * density).toInt()
                        )
                    )
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }
                .testTag("world_box")
                .graphicsLayer(
                    scaleX = currentViewport.scale,
                    scaleY = currentViewport.scale,
                    translationX = currentViewport.translation.x,
                    translationY = currentViewport.translation.y,
                    transformOrigin = TransformOrigin(0f, 0f)
                )
        ) {
            DotGrid()
            content()
        }

        // Navigation controls: +, -, Reset (Available in all tools)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 72.dp, end = 16.dp),
            horizontalAlignment = Alignment.End
        ) {
            FloatingActionButton(
                onClick = {
                    val center = Offset(screenWidth / 2f, screenHeight / 2f)
                    onViewportChange(zoomAround(currentViewport, center, 1.25f))
                },
                modifier = Modifier.padding(bottom = 8.dp),
                containerColor = MsColors.SurfaceRaised,
                contentColor = MsColors.Text
            ) {
                Text("+")
            }
            FloatingActionButton(
                onClick = {
                    val center = Offset(screenWidth / 2f, screenHeight / 2f)
                    onViewportChange(zoomAround(currentViewport, center, 0.8f))
                },
                modifier = Modifier.padding(bottom = 8.dp),
                containerColor = MsColors.SurfaceRaised,
                contentColor = MsColors.Text
            ) {
                Text("-")
            }
            FloatingActionButton(
                onClick = {
                    onViewportChange(ViewportState(scale = 1f, translation = Offset.Zero))
                },
                modifier = Modifier.padding(bottom = 8.dp),
                containerColor = MsColors.SurfaceRaised,
                contentColor = MsColors.Text
            ) {
                Text("Reset")
            }
        }
    }
}
