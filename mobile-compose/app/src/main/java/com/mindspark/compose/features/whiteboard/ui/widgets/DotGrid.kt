package com.mindspark.compose.features.whiteboard.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.mindspark.compose.ui.theme.MsColors

private const val DOT_SPACING = 25f
private const val WORLD_W = 1000f
private const val WORLD_H = 500f

@Composable
fun DotGrid(modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    Canvas(modifier = modifier.fillMaxSize()) {
        val radius = 1.5.dp.toPx()
        var x = DOT_SPACING
        while (x < WORLD_W) {
            var y = DOT_SPACING
            while (y < WORLD_H) {
                drawCircle(
                    color = MsColors.CanvasDot,
                    radius = radius,
                    center = Offset(x * density, y * density)
                )
                y += DOT_SPACING
            }
            x += DOT_SPACING
        }
    }
}
