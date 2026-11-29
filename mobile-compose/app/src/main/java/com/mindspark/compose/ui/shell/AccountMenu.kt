package com.mindspark.compose.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun AccountMenu(
    username: String?,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onEditPassword: () -> Unit = {},
    onDeleteAccount: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Outlined.AccountCircle,
                contentDescription = "Account menu",
                tint = MsColors.Text
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MsColors.Surface
        ) {
            if (!username.isNullOrBlank()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = username,
                            color = MsColors.TextMuted,
                            fontFamily = MsFonts.Body
                        )
                    },
                    onClick = {},
                    enabled = false
                )
                HorizontalDivider(color = MsColors.Border)
            }
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Edit password",
                        color = MsColors.Text,
                        fontFamily = MsFonts.Body
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MsColors.TextSecondary
                    )
                },
                onClick = {
                    expanded = false
                    onEditPassword()
                }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Delete account",
                        color = MsColors.Error,
                        fontFamily = MsFonts.Body
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MsColors.Error
                    )
                },
                onClick = {
                    expanded = false
                    confirmDelete = true
                }
            )
            HorizontalDivider(color = MsColors.Border)
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Log out",
                        color = MsColors.Coral,
                        fontFamily = MsFonts.Body
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ExitToApp,
                        contentDescription = null,
                        tint = MsColors.Coral
                    )
                },
                onClick = {
                    expanded = false
                    onSignOut()
                }
            )
        }
    }

    if (confirmDelete) {
        MsDialog(onDismissRequest = { confirmDelete = false }) {
            Text(
                text = "Delete account?",
                color = MsColors.Text,
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This permanently deletes your MindSpark account and cannot be undone.",
                color = MsColors.TextSecondary,
                fontFamily = MsFonts.Body,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, androidx.compose.ui.Alignment.End)
            ) {
                MsButton(
                    onClick = { confirmDelete = false },
                    kind = MsButtonKind.Ghost
                ) {
                    Text("Cancel", fontFamily = MsFonts.Body)
                }
                MsButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteAccount()
                    },
                    kind = MsButtonKind.Coral
                ) {
                    Text("Delete account", fontFamily = MsFonts.Body)
                }
            }
        }
    }
}
