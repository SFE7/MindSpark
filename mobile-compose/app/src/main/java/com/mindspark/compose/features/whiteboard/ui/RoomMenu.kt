package com.mindspark.compose.features.whiteboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.features.sessions.ui.SaveExportActions
import com.mindspark.compose.features.whiteboard.logic.RoomPermissions
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun RoomMenu(
    permissions: RoomPermissions,
    onRename: () -> Unit,
    onCloseOrReopen: () -> Unit,
    onLeave: () -> Unit,
    onDelete: () -> Unit,
    onOpenIdeas: (() -> Unit)? = null,
    onSaveSnapshot: (() -> Unit)? = null,
    onExport: ((ExportFormat) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true }
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Room options",
                tint = MsColors.Text
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MsColors.SurfaceRaised)
        ) {
        if (onOpenIdeas != null) {
            DropdownMenuItem(
                text = { Text("Room Ideas", color = MsColors.Text) },
                onClick = {
                    expanded = false
                    onOpenIdeas()
                }
            )
        }

        if (permissions.isOwner) {
            DropdownMenuItem(
                text = { Text("Rename Room", color = MsColors.Text) },
                onClick = {
                    expanded = false
                    onRename()
                }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        if (permissions.room.closed) "Reopen Room" else "Close Room",
                        color = MsColors.Text
                    )
                },
                onClick = {
                    expanded = false
                    onCloseOrReopen()
                }
            )
        }

        DropdownMenuItem(
            text = { Text("Leave Room", color = MsColors.Text) },
            onClick = {
                expanded = false
                onLeave()
            }
        )

        if (onSaveSnapshot != null && onExport != null) {
            SaveExportActions(
                onSaveSnapshot = {
                    expanded = false
                    onSaveSnapshot()
                },
                onExport = { format ->
                    expanded = false
                    onExport(format)
                }
            )
        }

        if (permissions.isOwner) {
            DropdownMenuItem(
                text = { Text("Delete Room", color = MsColors.Error) },
                onClick = {
                    expanded = false
                    onDelete()
                }
            )
        }
        }
    }
}
