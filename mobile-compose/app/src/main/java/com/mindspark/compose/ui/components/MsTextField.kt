package com.mindspark.compose.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun MsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
        maxLines = maxLines,
        isError = isError,
        placeholder = if (placeholder.isNotEmpty()) {
            { Text(text = placeholder, color = MsColors.TextMuted.copy(alpha = 0.7f)) }
        } else {
            null
        },
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MsColors.SurfaceRaised,
            unfocusedContainerColor = MsColors.SurfaceRaised,
            disabledContainerColor = MsColors.SurfaceRaised.copy(alpha = 0.6f),
            focusedBorderColor = MsColors.Primary,
            unfocusedBorderColor = MsColors.Border,
            errorBorderColor = MsColors.Error,
            focusedTextColor = MsColors.Text,
            unfocusedTextColor = MsColors.Text,
            cursorColor = MsColors.PrimaryLight
        ),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions
    )
}
