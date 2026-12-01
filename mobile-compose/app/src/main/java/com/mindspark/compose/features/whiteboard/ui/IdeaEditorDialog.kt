package com.mindspark.compose.features.whiteboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.whiteboard.logic.DEFAULT_IDEA_COLOR
import com.mindspark.compose.features.whiteboard.logic.IDEA_DESCRIPTION_MAX
import com.mindspark.compose.features.whiteboard.logic.IDEA_TITLE_MAX
import com.mindspark.compose.features.whiteboard.logic.palette
import com.mindspark.compose.features.whiteboard.logic.validateIdeaInput
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

data class IdeaDraft(
    val title: String = "",
    val description: String = "",
    val color: String = DEFAULT_IDEA_COLOR,
    val categoryId: Long? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeaEditorDialog(
    initialIdea: Idea? = null,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String?, color: String, categoryId: Long?) -> Unit
) {
    var title by remember { mutableStateOf(initialIdea?.title.orEmpty()) }
    var description by remember { mutableStateOf(initialIdea?.description ?: initialIdea?.text.orEmpty()) }
    var selectedColor by remember { mutableStateOf(initialIdea?.color ?: DEFAULT_IDEA_COLOR) }
    var selectedCategoryId by remember { mutableStateOf(initialIdea?.category?.id) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isEditing = initialIdea != null
    val selectedCategoryTitle = categories.find { it.id == selectedCategoryId }?.title ?: "No category"

    MsDialog(onDismissRequest = onDismiss) {
        Text(
            text = if (isEditing) "Edit Idea" else "Create Idea",
            fontFamily = MsFonts.Display,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = MsColors.Text
        )

        Spacer(modifier = Modifier.height(12.dp))

        MsTextField(
            value = title,
            onValueChange = {
                if (it.length <= IDEA_TITLE_MAX || it.length < title.length) {
                    title = it
                    errorMessage = null
                }
            },
            placeholder = "Title (max $IDEA_TITLE_MAX)",
            isError = errorMessage != null,
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage!!,
                fontFamily = MsFonts.Body,
                fontSize = 12.sp,
                color = MsColors.Error
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        MsTextField(
            value = description,
            onValueChange = {
                if (it.length <= IDEA_DESCRIPTION_MAX || it.length < description.length) {
                    description = it
                }
            },
            placeholder = "Description (max $IDEA_DESCRIPTION_MAX)",
            singleLine = false,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Color",
            fontFamily = MsFonts.Body,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MsColors.TextSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            palette.forEach { p ->
                val isSelected = p.hex.equals(selectedColor, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(p.color)
                        .then(
                            if (isSelected) {
                                Modifier.border(2.dp, MsColors.Text, CircleShape)
                            } else {
                                Modifier.border(1.dp, MsColors.BorderGlass, CircleShape)
                            }
                        )
                        .clickable { selectedColor = p.hex }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        ExposedDropdownMenuBox(
            expanded = categoryDropdownExpanded,
            onExpandedChange = { categoryDropdownExpanded = it }
        ) {
            androidx.compose.material3.OutlinedTextField(
                value = selectedCategoryTitle,
                onValueChange = {},
                readOnly = true,
                label = { Text("Category", color = MsColors.TextMuted) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = categoryDropdownExpanded,
                onDismissRequest = { categoryDropdownExpanded = false },
                modifier = Modifier.background(MsColors.SurfaceRaised)
            ) {
                DropdownMenuItem(
                    text = { Text("No category", color = MsColors.Text) },
                    onClick = {
                        selectedCategoryId = null
                        categoryDropdownExpanded = false
                    }
                )
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat.title, color = MsColors.Text) },
                        onClick = {
                            selectedCategoryId = cat.id
                            categoryDropdownExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            MsButton(
                onClick = onDismiss,
                kind = MsButtonKind.Ghost
            ) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            MsButton(
                onClick = {
                    val err = validateIdeaInput(title, description)
                    if (err != null) {
                        errorMessage = err
                    } else {
                        onSave(
                            title.trim(),
                            description.trim().ifEmpty { null },
                            selectedColor,
                            selectedCategoryId
                        )
                    }
                }
            ) {
                Text("Save")
            }
        }
    }
}
