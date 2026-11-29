package com.mindspark.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun CodePill(
    code: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(6.dp)
    val base = modifier
        .clip(shape)
        .background(MsColors.SurfaceRaised)
        .border(1.dp, MsColors.Border, shape)
    val clickableModifier = if (onClick != null) base.clickable(onClick = onClick) else base
    Text(
        text = code,
        modifier = clickableModifier.padding(horizontal = 8.dp, vertical = 4.dp),
        color = MsColors.PrimaryLight,
        fontFamily = MsFonts.Mono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp
    )
}
