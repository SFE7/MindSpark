package com.mindspark.compose.features.whiteboard.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.media.data.ImageCache
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.logic.CanvasImageMath
import com.mindspark.compose.features.media.model.CanvasImage
import com.mindspark.compose.features.media.ui.AuthImage
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.logic.localDeltaToWorld

@Composable
fun CanvasImageLayer(
    images: List<CanvasImage>,
    selectedId: String?,
    tool: CanvasTool,
    canEdit: Boolean,
    roomId: String,
    mediaRepo: MediaRepository?,
    imageCache: ImageCache?,
    onSelect: (String?) -> Unit,
    onDrag: (String, Int, Int) -> Unit,
    onResize: (String, Int, Int) -> Unit,
    onDrop: (String) -> Unit,
    onDiscard: (String) -> Unit,
    onDelete: (CanvasImage) -> Unit,
    onDragDelta: ((String, Float, Float) -> Unit)? = null,
    onResizeDelta: ((String, Float, Float) -> Unit)? = null,
) {
    val density = LocalDensity.current.density
    val currentCanEdit by rememberUpdatedState(canEdit)
    val currentTool by rememberUpdatedState(tool)
    val ordered = images.sortedBy { it.zIndex }

    ordered.forEach { img ->
        key(img.id) {
            val currentImg by rememberUpdatedState(img)
            val isSelected = selectedId == img.id &&
                currentCanEdit &&
                (currentTool == CanvasTool.Hand || currentTool == CanvasTool.Select)
            val canDrag = currentCanEdit && (currentTool == CanvasTool.Hand || currentTool == CanvasTool.Select)
            val canTap = currentCanEdit && (
                currentTool == CanvasTool.Hand ||
                    currentTool == CanvasTool.Select ||
                    currentTool == CanvasTool.Eraser
                )

            val tapModifier = if (canTap) {
                Modifier.pointerInput(img.id, currentTool, currentCanEdit) {
                    detectTapGestures {
                        if (!currentCanEdit) return@detectTapGestures
                        if (currentTool == CanvasTool.Eraser) {
                            onDelete(currentImg)
                        } else {
                            onSelect(currentImg.id)
                        }
                    }
                }
            } else {
                Modifier
            }

            val dragModifier = if (canDrag) {
                Modifier.pointerInput(img.id, currentTool, currentCanEdit) {
                    detectDragGestures(
                        onDragStart = {
                            if (currentCanEdit) onSelect(currentImg.id)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (!currentCanEdit) {
                                onDiscard(currentImg.id)
                                return@detectDragGestures
                            }
                            val worldDelta = localDeltaToWorld(dragAmount, density)
                            if (onDragDelta != null) {
                                onDragDelta(currentImg.id, worldDelta.x, worldDelta.y)
                            } else {
                                val (nx, ny) = CanvasImageMath.clampImagePosition(
                                    (currentImg.x + worldDelta.x).toFloat(),
                                    (currentImg.y + worldDelta.y).toFloat(),
                                    currentImg.width.toInt(),
                                    currentImg.height.toInt(),
                                )
                                onDrag(currentImg.id, nx, ny)
                            }
                        },
                        onDragEnd = {
                            if (currentCanEdit) onDrop(currentImg.id) else onDiscard(currentImg.id)
                        },
                        onDragCancel = {
                            onDiscard(currentImg.id)
                        },
                    )
                }
            } else {
                Modifier
            }

            Box(
                modifier = Modifier
                    .offset(x = img.x.dp, y = img.y.dp)
                    .requiredSize(width = img.width.dp, height = img.height.dp)
                    .testTag("canvas_image_${img.id}")
                    .then(
                        if (isSelected) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                        } else {
                            Modifier
                        }
                    )
                    .then(tapModifier)
                    .then(dragModifier)
            ) {
                if (mediaRepo != null && imageCache != null) {
                    AuthImage(
                        roomId = roomId,
                        mediaId = img.mediaId,
                        repo = mediaRepo,
                        cache = imageCache,
                        contentDescription = "Canvas image",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }

                if (isSelected) {
                    IconButton(
                        onClick = { onDelete(currentImg) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(28.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                            .testTag("canvas_image_delete_${img.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Delete image",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 4.dp))
                            .testTag("canvas_image_resize_${img.id}")
                            .pointerInput(img.id, currentCanEdit) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (!currentCanEdit) {
                                            onDiscard(currentImg.id)
                                            return@detectDragGestures
                                        }
                                        val worldDelta = localDeltaToWorld(dragAmount, density)
                                        if (onResizeDelta != null) {
                                            onResizeDelta(currentImg.id, worldDelta.x, worldDelta.y)
                                        } else {
                                            val (nw, nh) = CanvasImageMath.resizeImage(
                                                currentImg.width.toInt(),
                                                currentImg.height.toInt(),
                                                worldDelta.x,
                                                worldDelta.y,
                                            )
                                            onResize(currentImg.id, nw, nh)
                                        }
                                    },
                                    onDragEnd = {
                                        if (currentCanEdit) onDrop(currentImg.id) else onDiscard(currentImg.id)
                                    },
                                    onDragCancel = {
                                        onDiscard(currentImg.id)
                                    },
                                )
                            }
                    )
                }
            }
        }
    }
}
