package com.mindspark.compose.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mindspark.compose.ui.theme.MsColors

enum class MsButtonKind {
    Primary,
    Coral,
    Ghost
}

@Composable
fun MsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: MsButtonKind = MsButtonKind.Primary,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    if (kind == MsButtonKind.Ghost) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(46.dp),
            enabled = enabled,
            shape = shape,
            border = BorderStroke(1.dp, MsColors.BorderGlass),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MsColors.TextSecondary,
                disabledContentColor = MsColors.TextSecondary.copy(alpha = 0.6f)
            ),
            contentPadding = contentPadding,
            content = content
        )
    } else {
        val containerColor = if (kind == MsButtonKind.Primary) MsColors.Primary else MsColors.Coral
        val contentColor = if (kind == MsButtonKind.Primary) Color.White else MsColors.Bg
        Button(
            onClick = onClick,
            modifier = modifier.height(46.dp),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
                disabledContainerColor = MsColors.Disabled.copy(alpha = 0.6f),
                disabledContentColor = MsColors.TextMuted.copy(alpha = 0.6f)
            ),
            contentPadding = contentPadding,
            content = content
        )
    }
}
