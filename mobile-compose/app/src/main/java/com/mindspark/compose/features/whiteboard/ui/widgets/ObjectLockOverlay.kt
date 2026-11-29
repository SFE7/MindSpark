package com.mindspark.compose.features.whiteboard.ui.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.whiteboard.logic.Lock
import com.mindspark.compose.features.whiteboard.logic.boundingBox
import com.mindspark.compose.features.whiteboard.logic.defaultIdeaCentre
import com.mindspark.compose.features.whiteboard.logic.ideaTopLeft
import com.mindspark.compose.features.whiteboard.model.DrawingElement
import com.mindspark.compose.features.whiteboard.model.Idea

@Composable
fun ObjectLockOverlay(
    elements: List<DrawingElement>,
    ideas: List<Idea>,
    locks: Map<String, Lock>,
    selfUserId: Long,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        // Floating badges for drawings
        elements.forEach { element ->
            val lock = locks["drawing:${element.id}"]
            if (lock != null && (selfUserId == 0L || lock.userId != selfUserId)) {
                key("drawing-lock-${element.id}") {
                    val box = boundingBox(element)
                    val displayUser = lock.userName.ifBlank { "User #${lock.userId}" }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .offset(
                                x = box.left.coerceAtLeast(0f).dp,
                                y = (box.top - 24f).coerceAtLeast(0f).dp
                            )
                    ) {
                        Text(
                            text = "Moved by $displayUser",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Floating badges for idea cards
        ideas.forEachIndexed { index, idea ->
            val lock = locks["card:${idea.id}"]
            if (lock != null && (selfUserId == 0L || lock.userId != selfUserId)) {
                key("card-lock-${idea.id}") {
                    val center = if (idea.x != null && idea.y != null) {
                        Offset(idea.x.toFloat(), idea.y.toFloat())
                    } else {
                        defaultIdeaCentre(index)
                    }
                    val topLeft = ideaTopLeft(center.x, center.y)
                    val displayUser = lock.userName.ifBlank { "User #${lock.userId}" }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .offset(
                                x = topLeft.x.coerceAtLeast(0f).dp,
                                y = (topLeft.y - 24f).coerceAtLeast(0f).dp
                            )
                    ) {
                        Text(
                            text = "Moved by $displayUser",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
