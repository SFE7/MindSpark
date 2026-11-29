package com.mindspark.compose.features.media.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ImagePickerButton(
    enabled: Boolean,
    label: String = "Attach image",
    onPicked: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onPicked(uri.toString())
        }
    }
    OutlinedButton(
        onClick = { launcher.launch("image/*") },
        enabled = enabled,
        modifier = modifier,
    ) {
        Icon(imageVector = Icons.Default.AddPhotoAlternate, contentDescription = null)
        Text(text = label)
    }
}
