package com.mindspark.compose.features.whiteboard.ui.widgets

import com.mindspark.compose.ui.theme.MsColors

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.whiteboard.logic.RemoteCursor
import com.mindspark.compose.features.whiteboard.logic.colorFromHex

@Composable
fun CursorOverlay(
    cursors: Map<Long, RemoteCursor>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        cursors.values.forEach { cursor ->
            key(cursor.userId) {
                val cursorColor = try {
                    colorFromHex(cursor.color)
                } catch (_: Exception) {
                    MsColors.Coral
                }

                Row(
                    modifier = Modifier
                        .offset(x = cursor.x.dp, y = cursor.y.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(cursorColor)
                            .border(1.dp, Color.White, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(cursorColor.copy(alpha = 0.85f))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = cursor.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
