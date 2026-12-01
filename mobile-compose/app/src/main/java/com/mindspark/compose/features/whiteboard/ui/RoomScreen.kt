package com.mindspark.compose.features.whiteboard.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.mindspark.compose.MindSparkApplication
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.theme.MsFonts
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindspark.compose.core.network.ConnectionStatus
import com.mindspark.compose.features.ai.ui.AiSheet
import com.mindspark.compose.features.ai.ui.AiViewModel
import com.mindspark.compose.features.votepool.ui.PoolBanner
import com.mindspark.compose.features.votepool.ui.StartPoolDialog
import com.mindspark.compose.features.votepool.ui.TalliesDialog
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.logic.ViewportState
import com.mindspark.compose.features.whiteboard.logic.defaultIdeaCentre
import com.mindspark.compose.features.whiteboard.logic.localDeltaToWorld
import com.mindspark.compose.features.whiteboard.logic.toolAllowsCardGestures
import com.mindspark.compose.features.whiteboard.logic.toleranceInWorldUnits
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.ui.widgets.CanvasImageLayer
import com.mindspark.compose.features.whiteboard.ui.widgets.CanvasViewport
import com.mindspark.compose.features.whiteboard.ui.widgets.ColorRow
import com.mindspark.compose.features.whiteboard.ui.widgets.CursorOverlay
import com.mindspark.compose.features.whiteboard.ui.widgets.DrawingLayer
import com.mindspark.compose.features.whiteboard.ui.widgets.IdeaCard
import com.mindspark.compose.features.whiteboard.ui.widgets.ObjectLockOverlay
import com.mindspark.compose.features.whiteboard.ui.widgets.ShapePicker
import com.mindspark.compose.features.whiteboard.ui.widgets.ToolBar
import com.mindspark.compose.ui.LoadingView
import com.mindspark.compose.ui.theme.MsColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(
    roomId: String,
    onBack: () -> Unit,
    onOpenBilling: () -> Unit = {},
    onOpenSession: (String) -> Unit = {},
    currentUserId: Long? = null,
    viewModel: RoomViewModel = viewModel(
        key = "room-$roomId",
        factory = RoomViewModel.provideFactory(
            roomId = roomId,
            selfUserId = currentUserId ?: 0L
        )
    )
) {
    val context = LocalContext.current
    val app = context.applicationContext as MindSparkApplication
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(currentUserId) {
        if (currentUserId != null && currentUserId > 0L) {
            viewModel.setSelfUserId(currentUserId)
        }
    }

    val permissions by viewModel.permissions.collectAsState()
    val realtime by viewModel.realtime.collectAsState()
    val exitMessage by viewModel.exitMessage.collectAsState()
    val connectionStatus by viewModel.connection.collectAsState()
    val aiViewModel: AiViewModel = viewModel(
        key = "ai-$roomId",
        factory = AiViewModel.provideFactory(
            roomId = roomId,
            ideasProvider = { viewModel.currentAiIdeas() },
            canEditProvider = { viewModel.permissions.value.canEdit },
            onAddIdea = { title, desc -> viewModel.addIdeaFromAi(title, desc) },
            onUpdateIdea = { id, title, text -> viewModel.updateIdeaFromAi(id, title, text) },
        )
    )
    val aiState by aiViewModel.state.collectAsState()
    val readyIdeasForAi = (uiState as? RoomUiState.Ready)?.canvas?.ideas
    LaunchedEffect(readyIdeasForAi) {
        if (readyIdeasForAi != null) {
            aiViewModel.syncIdeas(viewModel.currentAiIdeas())
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var stoppedOnce = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.startLoops()
                if (stoppedOnce) {
                    viewModel.resyncNow()
                }
            } else if (event == Lifecycle.Event.ON_STOP) {
                stoppedOnce = true
                viewModel.stopLoops()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(exitMessage) {
        exitMessage?.let {
            onBack()
            viewModel.exitHandled()
        }
    }

    val currentTool by viewModel.currentTool.collectAsState()
    val currentColor by viewModel.currentColor.collectAsState()
    val currentShape by viewModel.currentShape.collectAsState()
    val previewElement by viewModel.preview.collectAsState()
    val selectedElement by viewModel.selectedElement.collectAsState()

    val message by viewModel.message.collectAsState()
    val savingSnapshot by viewModel.savingSnapshot.collectAsState()
    val savedSnapshot by viewModel.savedSnapshot.collectAsState()
    val exportFile by viewModel.exportFile.collectAsState()

    var showSaveSnapshotDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    LaunchedEffect(savedSnapshot) {
        savedSnapshot?.let { saved ->
            showSaveSnapshotDialog = false
            viewModel.savedShown()
            val result = snackbarHostState.showSnackbar(
                message = "Snapshot saved: ${saved.title}",
                actionLabel = "Open",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onOpenSession(saved.id)
            }
        }
    }

    LaunchedEffect(exportFile) {
        exportFile?.let { file ->
            viewModel.exportHandled()
            app.container.exportSaver.share(file)
        }
    }

    val poolHolder = viewModel.votePoolHolder
    val activePool by (poolHolder?.active ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }).collectAsState()
    val latestClosedPool by (poolHolder?.latestClosed ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }).collectAsState()
    val poolError by (poolHolder?.error ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }).collectAsState()
    val poolResultsVisible by (poolHolder?.resultsVisible ?: remember { kotlinx.coroutines.flow.MutableStateFlow(false) }).collectAsState()
    val mediaHolder = viewModel.roomMediaHolder
    val mediaBundle by (mediaHolder?.bundle ?: remember { kotlinx.coroutines.flow.MutableStateFlow(com.mindspark.compose.features.media.model.RoomMediaBundle()) }).collectAsState()
    val mediaUploading by (mediaHolder?.uploading ?: remember { kotlinx.coroutines.flow.MutableStateFlow(false) }).collectAsState()
    val mediaError by (mediaHolder?.error ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }).collectAsState()
    val lightboxAttachment by (mediaHolder?.lightbox ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }).collectAsState()

    LaunchedEffect(poolError) {
        poolError?.let {
            snackbarHostState.showSnackbar(it)
            poolHolder?.clearError()
        }
    }

    LaunchedEffect(mediaError) {
        mediaError?.let {
            snackbarHostState.showSnackbar(it)
            mediaHolder?.clearError()
        }
    }

    var viewport by remember { mutableStateOf(ViewportState(scale = 1f, translation = Offset.Zero)) }
    var showIdeasSheet by rememberSaveable { mutableStateOf(false) }
    var showParticipantsSheet by rememberSaveable { mutableStateOf(false) }
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var editingIdeaId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailIdeaId by rememberSaveable { mutableStateOf<String?>(null) }
    var commentIdeaId by rememberSaveable { mutableStateOf<String?>(null) }
    var showStartPoolDialog by rememberSaveable { mutableStateOf(false) }
    var showTalliesDialog by rememberSaveable { mutableStateOf(false) }
    var showAiSheet by rememberSaveable { mutableStateOf(false) }
    var isCreatingIdea by rememberSaveable { mutableStateOf(false) }
    var creationWorldX by rememberSaveable { mutableFloatStateOf(500f) }
    var creationWorldY by rememberSaveable { mutableFloatStateOf(250f) }

    val density = LocalDensity.current.density
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MsColors.CanvasBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            val readyState = uiState as? RoomUiState.Ready
            val room = readyState?.room
            Column {
                RoomTopBar(
                    roomName = room?.name ?: "Whiteboard",
                    participantCount = room?.memberCount ?: realtime.online.size,
                    onBack = onBack,
                    onOpenAi = {
                        if (readyState != null) {
                            aiViewModel.open()
                            showAiSheet = true
                        }
                    },
                    onOpenParticipants = {
                        if (readyState != null) showParticipantsSheet = true
                    },
                    menuContent = {
                        if (readyState != null) {
                            RoomMenu(
                                permissions = permissions,
                                onRename = { showRenameDialog = true },
                                onCloseOrReopen = { viewModel.closeOrReopenRoom() },
                                onLeave = { viewModel.leaveRoom { onBack() } },
                                onDelete = { viewModel.deleteRoom { onBack() } },
                                onOpenIdeas = { showIdeasSheet = true },
                                onSaveSnapshot = { showSaveSnapshotDialog = true },
                                onExport = { format -> viewModel.exportLive(format) }
                            )
                        }
                    }
                )
                if (room != null) {
                    RoomStatusStrip(
                        invitationCode = room.invitationCode,
                        wsConnected = connectionStatus == ConnectionStatus.Connected,
                        isClosed = room.closed,
                        isOffline = room.offline,
                        onCopyCode = {
                            clipboardManager.setText(AnnotatedString(room.invitationCode))
                            scope.launch {
                                snackbarHostState.showSnackbar("Copied room code ${room.invitationCode}")
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MsColors.CanvasBg)
        ) {
            when (val state = uiState) {
                is RoomUiState.Loading -> {
                    LoadingView(modifier = Modifier.align(Alignment.Center))
                }
                is RoomUiState.Error -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is RoomUiState.Ready -> {
                    val canEdit = !state.room.closed && !state.room.offline
                    val cardGesturesAllowed = canEdit && toolAllowsCardGestures(currentTool)

                    CanvasViewport(
                        viewport = viewport,
                        onViewportChange = { viewport = it },
                        tool = currentTool,
                        canEdit = canEdit,
                        onBeginDraw = { viewModel.beginDraw(it) },
                        onUpdateDraw = { viewModel.updateDraw(it) },
                        onEndDraw = { viewModel.endDraw() },
                        onSelectTap = {
                            mediaHolder?.selectImage(null)
                            viewModel.selectAt(
                                it,
                                tolerance = toleranceInWorldUnits(18f * density, viewport, density)
                            )
                        },
                        onSelectDrag = { viewModel.dragSelected(it) },
                        onSelectDrop = { viewModel.dropSelected() },
                        onEraserTap = {
                            viewModel.eraseAt(
                                it,
                                tolerance = toleranceInWorldUnits(18f * density, viewport, density),
                                currentUserId = currentUserId
                            )
                        },
                        onIdeaTap = { tapPoint ->
                            creationWorldX = tapPoint.x
                            creationWorldY = tapPoint.y
                            isCreatingIdea = true
                        },
                        onCursorMove = { viewModel.sendCursor(it) },
                        onCursorLeave = { viewModel.sendCursorLeave() },
                        onEmptyTap = { mediaHolder?.selectImage(null) }
                    ) {
                        DrawingLayer(
                            elements = state.canvas.elements,
                            previewElement = previewElement,
                            selectedElement = selectedElement,
                            liveStrokes = realtime.liveStrokes
                        )

                        if (mediaHolder != null) {
                            val selectedImageId by mediaHolder.selectedImageId.collectAsState()
                            CanvasImageLayer(
                                images = mediaBundle.canvasImages,
                                selectedId = selectedImageId,
                                tool = currentTool,
                                canEdit = canEdit,
                                roomId = roomId,
                                mediaRepo = app.container.mediaRepository,
                                imageCache = app.container.imageCache,
                                onSelect = { mediaHolder.selectImage(it) },
                                onDrag = { id, x, y -> mediaHolder.onImageDrag(id, x, y) },
                                onResize = { id, w, h -> mediaHolder.onImageResize(id, w, h) },
                                onDrop = { id -> mediaHolder.onImageDrop(id) },
                                onDiscard = { id -> mediaHolder.discardImageGesture(id) },
                                onDelete = { img -> mediaHolder.deleteImage(img) },
                                onDragDelta = { id, dx, dy -> mediaHolder.onImageDragDelta(id, dx, dy) },
                                onResizeDelta = { id, dw, dh -> mediaHolder.onImageResizeDelta(id, dw, dh) },
                            )
                        }

                        state.canvas.ideas.forEachIndexed { index, idea ->
                            key(idea.id) {
                                IdeaCard(
                                    idea = idea,
                                    gesturesEnabled = cardGesturesAllowed,
                                    tapEnabled = toolAllowsCardGestures(currentTool),
                                    index = index,
                                    lock = realtime.locks["card:${idea.id}"],
                                    attachmentCount = mediaBundle.ideaAttachmentsByIdeaId[idea.id]?.size ?: 0,
                                    myPoolVotes = activePool?.myVotesByIdeaId?.get(idea.id) ?: 0,
                                    onDrag = { id, localDelta ->
                                        val worldDelta = localDeltaToWorld(localDelta, density)
                                        viewModel.onIdeaDragDelta(id, worldDelta.x, worldDelta.y)
                                    },
                                    onDrop = { id -> viewModel.onIdeaDrop(id) },
                                    onVote = if (canEdit) { { viewModel.toggleVote(idea.id) } } else null,
                                    onClick = {
                                        detailIdeaId = idea.id
                                    },
                                    onCommentClick = {
                                        commentIdeaId = idea.id
                                    }
                                )
                            }
                        }

                        ObjectLockOverlay(
                            elements = state.canvas.elements,
                            ideas = state.canvas.ideas,
                            locks = realtime.locks,
                            selfUserId = currentUserId ?: 0L
                        )

                        CursorOverlay(cursors = realtime.cursors)
                    }

                    PoolBanner(
                        activePool = activePool,
                        latestClosedPool = latestClosedPool,
                        isOwner = permissions.isOwner,
                        canEdit = canEdit,
                        onStartPoolClick = { showStartPoolDialog = true },
                        onViewTalliesClick = { showTalliesDialog = true },
                        onEndPoolClick = { poolHolder?.end() },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    // Floating Tool Bar & Palette Controls
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Sub-picker: ColorRow or ShapePicker (only when editable)
                        if (canEdit && (currentTool == CanvasTool.Pen || currentTool == CanvasTool.Highlighter || currentTool == CanvasTool.Shapes)) {
                            ColorRow(
                                selectedColor = currentColor,
                                onColorSelect = { viewModel.setColor(it) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        if (canEdit && currentTool == CanvasTool.Shapes) {
                            ShapePicker(
                                selectedShape = currentShape,
                                onShapeSelect = { viewModel.setShape(it) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        val imagePicker = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.GetContent()
                        ) { uri ->
                            uri?.let { mediaHolder?.addCanvasImage(it.toString()) }
                        }

                        ToolBar(
                            currentTool = currentTool,
                            onToolSelect = { viewModel.setTool(it) },
                            canUndo = viewModel.undoRedoStack.canUndo,
                            canRedo = viewModel.undoRedoStack.canRedo,
                            onUndo = { viewModel.undo() },
                            onRedo = { viewModel.redo() },
                            canEdit = canEdit,
                            onPickImage = { imagePicker.launch("image/*") }
                        )
                    }

                    if (showIdeasSheet) {
                        IdeasSheet(
                            ideas = state.canvas.ideas,
                            categories = state.canvas.categories,
                            selectedCategoryId = viewModel.selectedCategoryId,
                            searchQuery = viewModel.searchQuery,
                            sortBy = viewModel.sortBy,
                            isOwner = currentUserId != null && state.room.owner?.id == currentUserId,
                            onDismiss = { showIdeasSheet = false },
                            onSearchChange = { viewModel.setSearch(it) },
                            onCategorySelect = { viewModel.setCategoryFilter(it) },
                            onSortChange = { viewModel.setSort(it) },
                            onVoteToggle = { viewModel.toggleVote(it) },
                            onIdeaClick = { idea ->
                                showIdeasSheet = false
                                detailIdeaId = idea.id
                            },
                            onAddCategory = { viewModel.createCategory(it) },
                            onDeleteCategory = { viewModel.deleteCategory(it) },
                            canEdit = canEdit
                        )
                    }

                    if (isCreatingIdea) {
                        IdeaEditorDialog(
                            initialIdea = null,
                            categories = state.canvas.categories,
                            onDismiss = { isCreatingIdea = false },
                            onSave = { title, desc, color, catId ->
                                viewModel.createIdea(
                                    title = title,
                                    description = desc,
                                    color = color,
                                    categoryId = catId,
                                    atWorld = Offset(creationWorldX, creationWorldY)
                                )
                                isCreatingIdea = false
                            }
                        )
                    }

                    val editingIdea = editingIdeaId?.let { id ->
                        state.canvas.ideas.find { it.id == id }
                    }
                    if (editingIdea != null) {
                        IdeaEditorDialog(
                            initialIdea = editingIdea,
                            categories = state.canvas.categories,
                            onDismiss = { editingIdeaId = null },
                            onSave = { title, desc, color, catId ->
                                viewModel.updateIdea(
                                    id = editingIdea.id,
                                    title = title,
                                    description = desc,
                                    color = color,
                                    categoryId = catId
                                )
                                editingIdeaId = null
                            }
                        )
                    }

                    val commentIdea = commentIdeaId?.let { id ->
                        state.canvas.ideas.find { it.id == id }
                    }
                    if (commentIdea != null) {
                        CommentsSheet(
                            ideaId = commentIdea.id,
                            ideaTitle = commentIdea.title,
                            canEdit = canEdit,
                            currentUserId = currentUserId,
                            onDismiss = { commentIdeaId = null }
                        )
                    }

                    val selectedDetailIdea = detailIdeaId?.let { id ->
                        state.canvas.ideas.find { it.id == id }
                    }
                    if (selectedDetailIdea != null) {
                        val isAuthor = currentUserId != null && selectedDetailIdea.author?.id == currentUserId
                        IdeaDetailSheet(
                            idea = selectedDetailIdea,
                            canEdit = canEdit,
                            isAuthor = isAuthor,
                            isRoomOwner = permissions.isOwner,
                            activePool = activePool,
                            onDismiss = { detailIdeaId = null },
                            onToggleVote = { viewModel.toggleVote(selectedDetailIdea.id) },
                            onPoolAddVote = { poolHolder?.cast(selectedDetailIdea.id) },
                            onPoolRemoveVote = { poolHolder?.remove(selectedDetailIdea.id) },
                            onEdit = {
                                detailIdeaId = null
                                editingIdeaId = selectedDetailIdea.id
                            },
                            onDelete = {
                                detailIdeaId = null
                                viewModel.deleteIdea(selectedDetailIdea.id)
                            },
                            onComments = {
                                detailIdeaId = null
                                commentIdeaId = selectedDetailIdea.id
                            },
                            onAskAi = {
                                detailIdeaId = null
                                aiViewModel.open(selectedDetailIdea.id)
                                showAiSheet = true
                            },
                            aiEnabled = true,
                            attachmentsSection = {
                                com.mindspark.compose.features.media.ui.AttachmentStrip(
                                    roomId = roomId,
                                    attachments = mediaBundle.ideaAttachmentsByIdeaId[selectedDetailIdea.id].orEmpty(),
                                    canEdit = canEdit,
                                    uploading = mediaUploading,
                                    error = mediaError,
                                    repo = app.container.mediaRepository,
                                cache = app.container.imageCache,
                                    onPickUri = { uri -> mediaHolder?.attach(selectedDetailIdea.id, uri) },
                                    onOpenLightbox = { att -> mediaHolder?.openLightbox(att) },
                                )
                            },
                        )
                    }
                    val currentLightbox = lightboxAttachment
                    if (currentLightbox != null) {
                        com.mindspark.compose.features.media.ui.LightboxDialog(
                            attachment = currentLightbox,
                            canDelete = canEdit && com.mindspark.compose.features.media.logic.ImageRules.canDeleteMedia(
                                isOwner = permissions.isOwner,
                                uploaderId = currentLightbox.uploadedById,
                                myId = currentUserId,
                            ),
                            repo = app.container.mediaRepository,
                            cache = app.container.imageCache,
                            onDelete = { mediaHolder?.delete(currentLightbox) },
                            onDismiss = { mediaHolder?.closeLightbox() },
                        )
                    }

                    if (showStartPoolDialog) {
                        StartPoolDialog(
                            onDismiss = { showStartPoolDialog = false },
                            onStart = { title, votes, allowMultiple ->
                                poolHolder?.start(title, votes, allowMultiple)
                                showStartPoolDialog = false
                            }
                        )
                    }

                    val talliesPool = if (showTalliesDialog || poolResultsVisible) {
                        activePool ?: latestClosedPool
                    } else null
                    if (talliesPool != null) {
                        TalliesDialog(
                            pool = talliesPool,
                            onDismiss = {
                                showTalliesDialog = false
                                poolHolder?.dismissResults()
                            }
                        )
                    }

                    if (showParticipantsSheet) {
                        ParticipantsSheet(
                            owner = state.room.owner,
                            members = state.room.members,
                            onlineParticipants = realtime.online,
                            isOwner = permissions.isOwner,
                            onRemoveMember = { viewModel.removeMember(it) },
                            onDismiss = { showParticipantsSheet = false }
                        )
                    }

                    if (showAiSheet) {
                        AiSheet(
                            state = aiState,
                            ideas = viewModel.currentAiIdeas(),
                            canEdit = canEdit,
                            isOwnIdea = { id ->
                                currentUserId != null && state.canvas.ideas.find { it.id == id }?.author?.id == currentUserId
                            },
                            onClose = { showAiSheet = false },
                            onSetMode = aiViewModel::setMode,
                            onSetRoomTool = aiViewModel::setRoomTool,
                            onSetIdeaTool = aiViewModel::setIdeaTool,
                            onSelectIdea = aiViewModel::selectIdea,
                            onToggleCompare = aiViewModel::toggleCompare,
                            onGenerate = aiViewModel::generate,
                            onGroup = aiViewModel::group,
                            onSummarize = aiViewModel::summarize,
                            onCompare = aiViewModel::compare,
                            onImprove = aiViewModel::improve,
                            onActionPlan = aiViewModel::actionPlan,
                            onRisks = aiViewModel::risks,
                            onRetry = aiViewModel::retry,
                            onAddGenerated = aiViewModel::addGenerated,
                            onApplyImproved = aiViewModel::applyImproved,
                            onAddImprovedAsNew = aiViewModel::addImprovedAsNew,
                            onViewPlans = {
                                showAiSheet = false
                                onOpenBilling()
                            },
                        )
                    }

                    if (showRenameDialog) {
                        var newName by remember { mutableStateOf(state.room.name) }
                        MsDialog(onDismissRequest = { showRenameDialog = false }) {
                            Text(
                                text = "Rename Room",
                                fontFamily = MsFonts.Display,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MsColors.Text
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            MsTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                placeholder = "Room Name",
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                MsButton(
                                    onClick = { showRenameDialog = false },
                                    kind = MsButtonKind.Ghost
                                ) {
                                    Text("Cancel")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                MsButton(
                                    onClick = {
                                        if (newName.isNotBlank()) {
                                            viewModel.renameRoom(newName.trim())
                                        }
                                        showRenameDialog = false
                                    },
                                    enabled = newName.isNotBlank()
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
            }

            if (showSaveSnapshotDialog) {
                val summaryText = aiViewModel.activeSummaryText
                com.mindspark.compose.features.sessions.ui.SaveSnapshotDialog(
                    defaultTitle = (uiState as? RoomUiState.Ready)?.room?.name.orEmpty(),
                    hasAiSummary = summaryText != null,
                    saving = savingSnapshot,
                    onDismiss = { showSaveSnapshotDialog = false },
                    onSave = { title, notes, includeAi ->
                        viewModel.saveSnapshot(title, notes, includeAi, summaryText)
                    }
                )
            }
        }
    }
}
