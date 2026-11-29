package com.mindspark.compose.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.mindspark.compose.ui.theme.MsColors

private val starPositions = listOf(
    0.12f to 0.08f, 0.28f to 0.14f, 0.45f to 0.06f, 0.68f to 0.11f, 0.87f to 0.09f,
    0.07f to 0.27f, 0.34f to 0.23f, 0.56f to 0.29f, 0.78f to 0.22f, 0.93f to 0.31f,
    0.16f to 0.46f, 0.41f to 0.41f, 0.63f to 0.49f, 0.84f to 0.44f, 0.22f to 0.65f,
    0.49f to 0.62f, 0.72f to 0.68f, 0.91f to 0.61f, 0.11f to 0.82f, 0.37f to 0.87f,
    0.61f to 0.79f, 0.82f to 0.86f
)

@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MsColors.Bg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        MsColors.Primary.copy(alpha = 0.18f),
                        MsColors.Bg.copy(alpha = 0f)
                    ),
                    center = Offset(size.width * 0.2f, size.height * 0.15f),
                    radius = size.maxDimension * 0.55f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        MsColors.Coral.copy(alpha = 0.10f),
                        MsColors.Bg.copy(alpha = 0f)
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.35f),
                    radius = size.maxDimension * 0.45f
                )
            )
            starPositions.forEachIndexed { idx, (fx, fy) ->
                val radius = if (idx % 3 == 0) 2.2f else 1.4f
                val alpha = if (idx % 2 == 0) 0.45f else 0.25f
                drawCircle(
                    color = MsColors.Text.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(size.width * fx, size.height * fy)
                )
            }
        }
        content()
    }
}
