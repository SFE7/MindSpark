package com.mindspark.compose.features.rooms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindspark.compose.R
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.rooms.logic.isCompleteJoinCode
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.ui.ConnectionErrorView
import com.mindspark.compose.ui.EmptyView
import com.mindspark.compose.ui.LoadingView
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.components.MindSparkWordmark
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.components.OtpField
import com.mindspark.compose.ui.components.StarfieldBackground
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenRoom: (String) -> Unit,
    onSignOut: () -> Unit,
    onUpgrade: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    currentUserId: Long? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val message by viewModel.message.collectAsState()
    val limitAlert by viewModel.limitAlert.collectAsState()
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val navigateToRoom by viewModel.navigateToRoom.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current

    var createName by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var roomToDelete by remember { mutableStateOf<Room?>(null) }

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
    }

    LaunchedEffect(navigateToRoom) {
        val roomId = navigateToRoom
        if (roomId != null) {
            viewModel.consumeNavigation()
            joinCode = ""
            onOpenRoom(roomId)
        }
    }

    LaunchedEffect(message) {
        val msg = message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        StarfieldBackground(modifier = Modifier.fillMaxSize()) {
            when (val state = uiState) {
                is HomeUiState.Loading -> {
                    LoadingView(modifier = Modifier.padding(innerPadding))
                }
                is HomeUiState.Error -> {
                    ConnectionErrorView(
                        message = state.message,
                        onRetry = { viewModel.refresh() },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
                is HomeUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "hero") {
                            HomeHero()
                        }

                        item(key = "create_card") {
                            CreateRoomCard(
                                name = createName,
                                onNameChange = { createName = it },
                                isSubmitting = isSubmitting,
                                onCreate = {
                                    viewModel.create(createName)
                                    createName = ""
                                }
                            )
                        }

                        item(key = "join_card") {
                            JoinRoomCard(
                                code = joinCode,
                                onCodeChange = { joinCode = it },
                                isSubmitting = isSubmitting,
                                onJoin = { viewModel.join(joinCode) }
                            )
                        }

                        if (limitAlert != null) {
                            item(key = "limit_alert") {
                                LimitAlertCard(
                                    alert = limitAlert!!,
                                    onUpgrade = onUpgrade
                                )
                            }
                        }

                        item(key = "rooms_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Your rooms",
                                    color = MsColors.Text,
                                    fontFamily = MsFonts.Display,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MsColors.SurfaceRaised)
                                        .border(1.dp, MsColors.Border, RoundedCornerShape(999.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${state.rooms.size}",
                                        color = MsColors.PrimaryLight,
                                        fontFamily = MsFonts.Mono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        if (state.rooms.isEmpty()) {
                            item(key = "empty_rooms") {
                                EmptyView(message = stringResource(R.string.home_empty_rooms))
                            }
                        } else {
                            itemsIndexed(
                                items = state.rooms,
                                key = { _, room -> room.id }
                            ) { index, room ->
                                RoomCard(
                                    room = room,
                                    index = index,
                                    currentUserId = currentUserId,
                                    onOpen = { onOpenRoom(room.id) },
                                    onCopyCode = {
                                        clipboard.setText(AnnotatedString(room.invitationCode))
                                    },
                                    onDelete = { roomToDelete = room }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingDelete = roomToDelete
    if (pendingDelete != null) {
        MsDialog(onDismissRequest = { roomToDelete = null }) {
            Text(
                text = "Delete room?",
                color = MsColors.Text,
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Delete \"${pendingDelete.name}\"? This cannot be undone.",
                color = MsColors.TextSecondary,
                fontFamily = MsFonts.Body,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                MsButton(onClick = { roomToDelete = null }, kind = MsButtonKind.Ghost) {
                    Text("Cancel")
                }
                MsButton(
                    onClick = {
                        viewModel.delete(pendingDelete)
                        roomToDelete = null
                    },
                    kind = MsButtonKind.Coral
                ) {
                    Text("Delete")
                }
            }
        }
    }
}

@Composable
private fun HomeHero() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = buildAnnotatedString {
                append("Turn bright ")
                withStyle(SpanStyle(color = MsColors.Gold)) {
                    append("sparks")
                }
                append(" into momentum.")
            },
            color = MsColors.Text,
            fontFamily = MsFonts.Display,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            lineHeight = 32.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Open a room, invite your crew, and shape the best ideas together.",
            color = MsColors.TextSecondary,
            fontFamily = MsFonts.Body,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun CreateRoomCard(
    name: String,
    onNameChange: (String) -> Unit,
    isSubmitting: Boolean,
    onCreate: () -> Unit
) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Create a room",
                color = MsColors.Text,
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            MsTextField(
                value = name,
                onValueChange = onNameChange,
                placeholder = "Room name (e.g. Sprint Retro)",
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = { if (name.isNotBlank() && !isSubmitting) onCreate() }
                )
            )
            MsButton(
                onClick = onCreate,
                enabled = name.isNotBlank() && !isSubmitting,
                kind = MsButtonKind.Primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.home_create_room),
                    fontFamily = MsFonts.Body,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun JoinRoomCard(
    code: String,
    onCodeChange: (String) -> Unit,
    isSubmitting: Boolean,
    onJoin: () -> Unit
) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Join with a code",
                color = MsColors.Text,
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.fillMaxWidth()
            )
            OtpField(
                code = code,
                onChange = onCodeChange,
                enabled = !isSubmitting,
                onDone = { if (isCompleteJoinCode(code) && !isSubmitting) onJoin() }
            )
            MsButton(
                onClick = onJoin,
                enabled = isCompleteJoinCode(code) && !isSubmitting,
                kind = MsButtonKind.Coral,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.home_join_room),
                    fontFamily = MsFonts.Body,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun LimitAlertCard(
    alert: LimitAlert,
    onUpgrade: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MsColors.Gold.copy(alpha = 0.12f))
            .border(1.dp, MsColors.Gold, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Room limit reached (${alert.current}/${alert.limit} active rooms)",
            color = MsColors.Gold,
            fontFamily = MsFonts.Display,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Text(
            text = alert.message,
            color = MsColors.TextSecondary,
            fontFamily = MsFonts.Body,
            fontSize = 13.sp
        )
        Text(
            text = "Upgrade Plan →",
            color = MsColors.Gold,
            fontFamily = MsFonts.Body,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier
                .padding(top = 4.dp)
                .clickable(onClick = onUpgrade)
        )
    }
}
