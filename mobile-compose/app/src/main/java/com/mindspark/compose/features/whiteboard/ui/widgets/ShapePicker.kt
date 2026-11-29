package com.mindspark.compose.features.whiteboard.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mindspark.compose.R
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun ShapePicker(
    selectedShape: String,
    onShapeSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shapes = listOf(
        Pair("rectangle", R.drawable.rectangle),
        Pair("circle", R.drawable.circle),
        Pair("triangle", R.drawable.triangle)
    )
    val containerShape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .clip(containerShape)
            .background(MsColors.GlassHeavyBrush)
            .border(1.dp, MsColors.BorderGlass, containerShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        shapes.forEach { (kind, resId) ->
            val isSelected = selectedShape == kind
            val itemShape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(itemShape)
                    .clickable { onShapeSelect(kind) }
                    .then(
                        if (isSelected) {
                            Modifier
                                .background(MsColors.Primary.copy(alpha = 0.18f))
                                .border(1.5.dp, MsColors.Primary, itemShape)
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = kind,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
