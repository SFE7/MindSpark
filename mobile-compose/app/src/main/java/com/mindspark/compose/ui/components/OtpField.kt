package com.mindspark.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.rooms.logic.JOIN_CODE_LENGTH
import com.mindspark.compose.features.rooms.logic.sanitizeJoinCode
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun OtpField(
    code: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = JOIN_CODE_LENGTH,
    enabled: Boolean = true,
    onDone: () -> Unit = {}
) {
    val sanitized = sanitizeJoinCode(code).take(length)
    BasicTextField(
        value = sanitized,
        onValueChange = { raw ->
            onChange(sanitizeJoinCode(raw).take(length))
        },
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(MsColors.PrimaryLight),
        textStyle = TextStyle(color = MsColors.Text, fontFamily = MsFonts.Mono),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.semantics { contentDescription = "Invitation code" },
        decorationBox = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (index in 0 until length) {
                    val ch = sanitized.getOrNull(index)?.toString().orEmpty()
                    val isFocusedSlot = index == sanitized.length.coerceAtMost(length - 1)
                    val borderColor = when {
                        ch.isNotEmpty() -> MsColors.Primary
                        isFocusedSlot -> MsColors.PrimaryLight
                        else -> MsColors.Border
                    }
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MsColors.SurfaceRaised)
                            .border(1.dp, borderColor, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ch,
                            color = MsColors.Text,
                            fontFamily = MsFonts.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }
    )
}
