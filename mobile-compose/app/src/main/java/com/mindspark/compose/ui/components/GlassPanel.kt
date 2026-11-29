package com.mindspark.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    heavy: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val brush = if (heavy) MsColors.GlassHeavyBrush else MsColors.GlassBrush
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
            .border(1.dp, MsColors.BorderGlass, shape),
        content = content
    )
}
