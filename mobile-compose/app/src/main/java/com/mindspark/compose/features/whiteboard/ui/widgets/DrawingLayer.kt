package com.mindspark.compose.features.whiteboard.ui.widgets

import com.mindspark.compose.ui.theme.MsColors

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import com.mindspark.compose.features.whiteboard.logic.LiveStroke
import com.mindspark.compose.features.whiteboard.logic.boundingBox
import com.mindspark.compose.features.whiteboard.logic.colorFromHex
import com.mindspark.compose.features.whiteboard.logic.renderColor
import com.mindspark.compose.features.whiteboard.model.DrawingElement
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.model.UnknownElement

@Composable
fun DrawingLayer(
    elements: List<DrawingElement>,
    modifier: Modifier = Modifier,
    previewElement: DrawingElement? = null,
    selectedElement: DrawingElement? = null,
    liveStrokes: Map<String, LiveStroke> = emptyMap()
) {
    val density = LocalDensity.current.density

    Canvas(modifier = modifier.fillMaxSize()) {
        // Scale by device density so world units (0..1000, 0..500) match the 1000.dp x 500.dp canvas box
        scale(scaleX = density, scaleY = density, pivot = Offset.Zero) {
            for (element in elements) {
                drawElement(element)
            }

            // Draw remote live strokes
            for (stroke in liveStrokes.values) {
                drawLiveStroke(stroke)
            }

            // Draw preview layer
            if (previewElement != null) {
                drawElement(previewElement)
            }

            // Draw selection box around selected element
            if (selectedElement != null) {
                val box = boundingBox(selectedElement)
                drawRect(
                    color = MsColors.Primary,
                    topLeft = Offset(box.left - 4f, box.top - 4f),
                    size = Size(box.width + 8f, box.height + 8f),
                    style = Stroke(
                        width = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                    )
                )
            }
        }
    }
}

private fun DrawScope.drawElement(element: DrawingElement) {
    when (element) {
        is StrokeElement -> {
            val color = colorFromHex(renderColor(element.color)).copy(alpha = element.opacity)
            val strokeStyle = Stroke(
                width = element.width,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            if (element.points.isEmpty()) return

            val ox = element.offsetX
            val oy = element.offsetY

            if (element.points.size == 1) {
                // RF4: Single point tap draws a dot of stroke width
                val p = element.points[0]
                drawCircle(
                    color = color,
                    radius = element.width / 2f,
                    center = Offset(p.x + ox, p.y + oy)
                )
            } else {
                val path = Path().apply {
                    val first = element.points[0]
                    moveTo(first.x + ox, first.y + oy)
                    for (i in 1 until element.points.size) {
                        val pt = element.points[i]
                        lineTo(pt.x + ox, pt.y + oy)
                    }
                }
                drawPath(path = path, color = color, style = strokeStyle)
            }
        }

        is ShapeElement -> {
            if (element.width <= 0f || element.height <= 0f) return
            val color = colorFromHex(renderColor(element.color)).copy(alpha = element.opacity)
            val strokeStyle = Stroke(
                width = element.strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            val ox = element.offsetX
            val oy = element.offsetY
            val x = element.x + ox
            val y = element.y + oy

            when (element.kind) {
                "rectangle" -> {
                    drawRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(element.width, element.height),
                        style = strokeStyle
                    )
                }
                "circle" -> {
                    drawOval(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(element.width, element.height),
                        style = strokeStyle
                    )
                }
                "triangle" -> {
                    val path = Path().apply {
                        moveTo(x + element.width / 2f, y)
                        lineTo(x, y + element.height)
                        lineTo(x + element.width, y + element.height)
                        close()
                    }
                    drawPath(path = path, color = color, style = strokeStyle)
                }
            }
        }

        is UnknownElement -> Unit
    }
}

private fun DrawScope.drawLiveStroke(stroke: LiveStroke) {
    if (stroke.points.isEmpty()) return
    val color = colorFromHex(renderColor(stroke.color)).copy(alpha = stroke.opacity)
    val strokeStyle = Stroke(
        width = stroke.width,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    if (stroke.points.size == 1) {
        val pt = stroke.points[0]
        if (pt.size >= 2) {
            drawCircle(
                color = color,
                radius = stroke.width / 2f,
                center = Offset(pt[0], pt[1])
            )
        }
    } else {
        val path = Path().apply {
            val first = stroke.points[0]
            if (first.size >= 2) {
                moveTo(first[0], first[1])
                for (i in 1 until stroke.points.size) {
                    val p = stroke.points[i]
                    if (p.size >= 2) {
                        lineTo(p[0], p[1])
                    }
                }
            }
        }
        drawPath(path = path, color = color, style = strokeStyle)
    }
}
