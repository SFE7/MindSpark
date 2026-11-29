package com.mindspark.compose.features.whiteboard.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mindspark.compose.R
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun ToolBar(
    currentTool: CanvasTool,
    onToolSelect: (CanvasTool) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    canEdit: Boolean = true,
    onPickImage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MsColors.GlassHeavyBrush)
            .border(1.dp, MsColors.BorderGlass, CircleShape)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolIcon(
                selected = currentTool == CanvasTool.Hand,
                enabled = true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToolSelect(CanvasTool.Hand)
                },
                icon = Icons.Default.PanTool,
                description = "Hand"
            )

            ToolIcon(
                selected = currentTool == CanvasTool.Select,
                enabled = canEdit,
                onClick = {
                    if (canEdit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToolSelect(CanvasTool.Select)
                    }
                },
                icon = Icons.Default.TouchApp,
                description = "Select"
            )

            ToolDrawable(
                selected = currentTool == CanvasTool.Pen,
                enabled = canEdit,
                onClick = {
                    if (canEdit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToolSelect(CanvasTool.Pen)
                    }
                },
                drawableRes = R.drawable.pen,
                description = "Pen"
            )

            ToolDrawable(
                selected = currentTool == CanvasTool.Highlighter,
                enabled = canEdit,
                onClick = {
                    if (canEdit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToolSelect(CanvasTool.Highlighter)
                    }
                },
                drawableRes = R.drawable.highlighter,
                description = "Highlighter"
            )

            ToolDrawable(
                selected = currentTool == CanvasTool.Shapes,
                enabled = canEdit,
                onClick = {
                    if (canEdit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToolSelect(CanvasTool.Shapes)
                    }
                },
                drawableRes = R.drawable.shapes,
                description = "Shapes"
            )

            ToolDrawable(
                selected = currentTool == CanvasTool.Idea,
                enabled = canEdit,
                onClick = {
                    if (canEdit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToolSelect(CanvasTool.Idea)
                    }
                },
                drawableRes = R.drawable.idea,
                description = "Idea"
            )

            IconButton(
                onClick = {
                    if (canEdit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPickImage()
                    }
                },
                enabled = canEdit,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = "Add image",
                    tint = if (canEdit) MsColors.Text else MsColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            ToolDrawable(
                selected = currentTool == CanvasTool.Eraser,
                enabled = canEdit,
                onClick = {
                    if (canEdit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToolSelect(CanvasTool.Eraser)
                    }
                },
                drawableRes = R.drawable.eraser,
                description = "Eraser"
            )

            val undoEnabled = canEdit && canUndo
            IconButton(
                onClick = onUndo,
                enabled = undoEnabled,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (undoEnabled) MsColors.TextSecondary else MsColors.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }

            val redoEnabled = canEdit && canRedo
            IconButton(
                onClick = onRedo,
                enabled = redoEnabled,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (redoEnabled) MsColors.TextSecondary else MsColors.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolIcon(
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    icon: ImageVector,
    description: String
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .then(
                if (selected) {
                    Modifier
                        .background(MsColors.Primary.copy(alpha = 0.18f))
                        .border(1.dp, MsColors.Primary.copy(alpha = 0.45f), CircleShape)
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = when {
                !enabled -> MsColors.TextMuted.copy(alpha = 0.35f)
                selected -> MsColors.PrimaryLight
                else -> MsColors.TextSecondary
            },
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ToolDrawable(
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    drawableRes: Int,
    description: String
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .then(
                if (selected) {
                    Modifier
                        .background(MsColors.Primary.copy(alpha = 0.18f))
                        .border(1.dp, MsColors.Primary.copy(alpha = 0.45f), CircleShape)
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = description,
            modifier = Modifier
                .size(20.dp)
                .alpha(if (enabled) 1f else 0.35f)
        )
    }
}
