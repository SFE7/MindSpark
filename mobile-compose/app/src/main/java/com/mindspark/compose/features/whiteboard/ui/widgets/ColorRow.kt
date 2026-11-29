package com.mindspark.compose.features.whiteboard.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.whiteboard.logic.colorFromHex
import com.mindspark.compose.features.whiteboard.logic.palette
import com.mindspark.compose.ui.theme.MsColors

val BRAND_COLORS = palette.map { it.hex }

@Composable
fun ColorRow(
    selectedColor: String,
    onColorSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MsColors.GlassHeavyBrush)
            .border(1.dp, MsColors.BorderGlass, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BRAND_COLORS.forEach { hex ->
            val color = colorFromHex(hex)
            val isSelected = selectedColor.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(color)
                    .clickable { onColorSelect(hex) }
                    .then(
                        if (isSelected) Modifier.border(2.dp, MsColors.Text, CircleShape)
                        else Modifier.border(1.dp, MsColors.BorderGlass, CircleShape)
                    )
            )
        }
    }
}
