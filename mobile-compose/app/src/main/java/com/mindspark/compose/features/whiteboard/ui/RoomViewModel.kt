package com.mindspark.compose.features.whiteboard.ui

import com.mindspark.compose.features.whiteboard.logic.CARD_HEIGHT
import com.mindspark.compose.features.whiteboard.logic.CARD_WIDTH
import com.mindspark.compose.features.whiteboard.logic.DEFAULT_DRAW_COLOR
import com.mindspark.compose.features.whiteboard.logic.DEFAULT_IDEA_COLOR
import com.mindspark.compose.features.whiteboard.logic.defaultIdeaCentre

import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mindspark.compose.MindSparkApplication
import com.mindspark.compose.core.network.ConnectionStatus
import com.mindspark.compose.core.network.Throttler
import com.mindspark.compose.core.network.WsService
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.sessions.data.SessionRepository
import com.mindspark.compose.features.sessions.model.CreateSnapshotRequest
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.features.sessions.model.ExportedFile
import com.mindspark.compose.features.votepool.data.VotePoolRepository
import com.mindspark.compose.features.votepool.ui.VotePoolHolder
import com.mindspark.compose.features.whiteboard.data.CategoryRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRequest
import com.mindspark.compose.features.whiteboard.data.IdeaPayload
import com.mindspark.compose.features.whiteboard.data.IdeaRepository
import com.mindspark.compose.features.whiteboard.data.WhiteboardPrefsStore
import kotlinx.coroutines.flow.first
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.logic.DrawingCommand
import com.mindspark.compose.features.whiteboard.logic.PositionGuard
import com.mindspark.compose.features.whiteboard.logic.RealtimeState
import com.mindspark.compose.features.whiteboard.logic.RoomBanner
import com.mindspark.compose.features.whiteboard.logic.RoomPermissions
import com.mindspark.compose.features.whiteboard.logic.Tombstones
import com.mindspark.compose.features.whiteboard.logic.UndoRedoStack
import com.mindspark.compose.features.whiteboard.logic.applyRemote
import com.mindspark.compose.features.whiteboard.logic.clampIdeaPosition
import com.mindspark.compose.features.whiteboard.logic.expire
import com.mindspark.compose.features.whiteboard.logic.reduce
import com.mindspark.compose.features.whiteboard.logic.simplifyPoints
import com.mindspark.compose.features.whiteboard.logic.topHit
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.DrawingElement
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.model.RoomEvent
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.model.WorldPoint
import com.mindspark.compose.features.whiteboard.model.toElement
import com.mindspark.compose.features.whiteboard.model.toRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class RoomViewModel(
    val roomId: String,
    private val roomRepository: RoomRepository,
    private val ideaRepository: IdeaRepository,
    private val categoryRepository: CategoryRepository,
    private val drawingRepository: DrawingRepository,
    private val wsService: WsService? = null,
    private val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private var selfUserId: Long = 0L,
    votePoolRepository: VotePoolRepository? = null,
    mediaRepository: com.mindspark.compose.features.media.data.MediaRepository? = null,
    imagePreparer: com.mindspark.compose.features.media.data.ImagePreparer? = null,
    imageCache: com.mindspark.compose.features.media.data.ImageCache? = null,
    private val sessionRepository: SessionRepository? = null,
    private val random: kotlin.random.Random = kotlin.random.Random.Default,
    private val whiteboardPrefsStore: WhiteboardPrefsStore? = null,
) : ViewModel() {

    fun setSelfUserId(userId: Long) {
        if (userId > 0L && selfUserId != userId) {
            selfUserId = userId
            _permissions.update { perms ->
                RoomPermissions(perms.room, selfUserId)
            }
        }
    }

    private val _uiState = MutableStateFlow<RoomUiState>(RoomUiState.Loading)
    val uiState: StateFlow<RoomUiState> = _uiState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun messageShown() {
        _message.value = null
    }

    // Exit message for removal or deletion
    private val _exitMessage = MutableStateFlow<String?>(null)
    val exitMessage: StateFlow<String?> = _exitMessage.asStateFlow()

    fun exitHandled() {
        _exitMessage.value = null
    }

    private val _savingSnapshot = MutableStateFlow(false)
    val savingSnapshot: StateFlow<Boolean> = _savingSnapshot.asStateFlow()

    private val _savedSnapshot = MutableStateFlow<SavedSnapshot?>(null)
    val savedSnapshot: StateFlow<SavedSnapshot?> = _savedSnapshot.asStateFlow()

    fun savedShown() {
        _savedSnapshot.value = null
    }

    private val _exportFile = MutableStateFlow<ExportedFile?>(null)
    val exportFile: StateFlow<ExportedFile?> = _exportFile.asStateFlow()

    fun exportHandled() {
        _exportFile.value = null
    }

    private val _permissions = MutableStateFlow(
        RoomPermissions(
            room = Room(id = roomId, name = "", invitationCode = ""),
            userId = selfUserId
        )
    )
    val permissions: StateFlow<RoomPermissions> = _permissions.asStateFlow()

    // Realtime state
    private val _realtime = MutableStateFlow(RealtimeState())
    val realtime: StateFlow<RealtimeState> = _realtime.asStateFlow()

    val connection: StateFlow<ConnectionStatus> = wsService?.status ?: MutableStateFlow(ConnectionStatus.Disconnected).asStateFlow()

    val positionGuard = PositionGuard()
    val tombstones = Tombstones()
    val undoRedoStack = UndoRedoStack()

    // Throttlers
    private val cursorThrottler = Throttler(50L)
    private val cardMoveThrottler = Throttler(120L)
    private val drawingMoveThrottler = Throttler(80L)
    private val strokePointsThrottler = Throttler(50L)

    // Active stroke id for real-time stroke points
    private var activeStrokeId: String? = null
    private var activeIdeaDragSnapshot: Pair<String, Pair<Double?, Double?>>? = null

    // Client presence id created once per room visit
    val clientId = UUID.randomUUID().toString()

    // Loop jobs
    private var heartbeatJob: Job? = null
    private var pollJob: Job? = null
    private var syncJob: Job? = null
    private var expireJob: Job? = null

    // Tooling state
    private val _currentTool = MutableStateFlow(CanvasTool.Hand)
    val currentTool: StateFlow<CanvasTool> = _currentTool.asStateFlow()

    private val _currentColor = MutableStateFlow(DEFAULT_DRAW_COLOR)
    val currentColor: StateFlow<String> = _currentColor.asStateFlow()

    private val _currentShape = MutableStateFlow("rectangle")
    val currentShape: StateFlow<String> = _currentShape.asStateFlow()

    private val _preview = MutableStateFlow<DrawingElement?>(null)
    val preview: StateFlow<DrawingElement?> = _preview.asStateFlow()

    private val _selectedElement = MutableStateFlow<DrawingElement?>(null)
    val selectedElement: StateFlow<DrawingElement?> = _selectedElement.asStateFlow()

    // Temporary drag state for drawing in progress
    private var inProgressPoints = mutableListOf<WorldPoint>()
    private var inProgressStart = Offset.Zero
    private var selectDragStart = Offset.Zero
    private var initialSelectedOffset = Offset.Zero

    var searchQuery = ""
        private set
    var selectedCategoryId: Long? = null
        private set
    var sortBy = "createdAt"
        private set

    private var searchJob: Job? = null

    val votePoolHolder: VotePoolHolder? = votePoolRepository?.let { repo ->
        VotePoolHolder(
            roomId = roomId,
            scope = viewModelScope,
            repo = repo,
            canEditProvider = { _permissions.value.canEdit },
            isOwnerProvider = { _permissions.value.isOwner },
            refreshRoom = { refreshRoomForSubFeature() }
        )
    }

    val roomMediaHolder: com.mindspark.compose.features.media.ui.RoomMediaHolder? =
        if (mediaRepository != null && imagePreparer != null) {
            com.mindspark.compose.features.media.ui.RoomMediaHolder(
                roomId = roomId,
                scope = viewModelScope,
                repo = mediaRepository,
                preparer = imagePreparer,
                canEditProvider = { _permissions.value.canEdit },
                myIdProvider = { if (selfUserId > 0L) selfUserId else null },
                isOwnerProvider = { _permissions.value.isOwner },
                refreshRoom = { refreshRoomForSubFeature() },
                imageCache = imageCache,
            )
        } else null

    init {
        loadRoomData()
        votePoolHolder?.load()
        roomMediaHolder?.load()
        wsService?.onResync {
            resync()
        }
    }

    fun setTool(tool: CanvasTool) {
        _currentTool.value = tool
        _preview.value = null
        if (tool != CanvasTool.Select) {
            _selectedElement.value = null
        }
    }

    fun setColor(color: String) {
        _currentColor.value = color
        whiteboardPrefsStore?.let { store ->
            viewModelScope.launch { store.setDrawColor(color) }
        }
    }

    fun setShape(shape: String) {
        _currentShape.value = shape
    }

    fun loadRoomData() {
        viewModelScope.launch {
            _uiState.value = RoomUiState.Loading
            try {
                try {
                    whiteboardPrefsStore?.prefs?.first()?.let { prefs ->
                        sortBy = prefs.sortBy
                        _currentColor.value = prefs.drawColor
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Use default sort/color if prefs fail to load.
                }
                coroutineScope {
                    val roomDeferred = async { roomRepository.getRoom(roomId) }
                    val ideasDeferred = async { ideaRepository.list(roomId, selectedCategoryId, searchQuery, sortBy) }
                    val categoriesDeferred = async { categoryRepository.list(roomId) }
                    val drawingsDeferred = async { drawingRepository.list(roomId) }

                    val room = roomDeferred.await()
                    val ideas = ideasDeferred.await()
                    val categories = categoriesDeferred.await()
                    val drawings = drawingsDeferred.await()

                    val elements = drawings.map { it.toElement() }

                    ideas.forEach { idea ->
                        if (idea.x != null && idea.y != null) {
                            positionGuard.trackConfirmedPosition("idea:${idea.id}", idea.x, idea.y)
                        }
                    }

                    _permissions.value = RoomPermissions(room, selfUserId)
                    _uiState.value = RoomUiState.Ready(
                        canvas = CanvasUiState(
                            ideas = positionGuard.applyIdeas(ideas),
                            elements = positionGuard.applyDrawings(elements),
                            categories = categories
                        ),
                        room = room
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _uiState.value = RoomUiState.Error(e.message() ?: "Server error (${e.code()})")
            } catch (e: IOException) {
                _uiState.value = RoomUiState.Error("Network error: ${e.message}")
            } catch (e: Exception) {
                _uiState.value = RoomUiState.Error(e.message ?: "Failed to load room")
            }
        }
    }

    // --- Drawing Tool Actions ---

    private fun clampWorld(p: Offset): Offset {
        return Offset(
            x = max(0f, min(1000f, p.x)),
            y = max(0f, min(500f, p.y))
        )
    }

    fun beginDraw(world: Offset) {
        if (!_permissions.value.canEdit) return
        val clamped = clampWorld(world)
        val tool = _currentTool.value
        val color = _currentColor.value

        when (tool) {
            CanvasTool.Pen, CanvasTool.Highlighter -> {
                activeStrokeId = "str-${UUID.randomUUID()}"
                inProgressPoints = mutableListOf(WorldPoint(clamped.x, clamped.y))
                val isHighlighter = tool == CanvasTool.Highlighter
                val stroke = StrokeElement(
                    id = activeStrokeId ?: "preview-${UUID.randomUUID()}",
                    authorId = selfUserId,
                    tool = if (isHighlighter) "highlighter" else "pen",
                    color = color,
                    width = if (isHighlighter) 30f else 5f,
                    opacity = if (isHighlighter) 0.35f else 1f,
                    points = inProgressPoints.toList(),
                    offsetX = 0f,
                    offsetY = 0f
                )
                _preview.value = stroke
                sendStrokePoints(clamped.x, clamped.y)
            }
            CanvasTool.Shapes -> {
                inProgressStart = clamped
                val shapeKind = _currentShape.value
                val shape = ShapeElement(
                    id = "preview-${UUID.randomUUID()}",
                    authorId = selfUserId,
                    kind = shapeKind,
                    color = color,
                    x = clamped.x,
                    y = clamped.y,
                    width = 12f,
                    height = 12f,
                    offsetX = 0f,
                    offsetY = 0f,
                    strokeWidth = 2f,
                    opacity = 1f
                )
                _preview.value = shape
            }
            else -> Unit
        }
    }

    fun updateDraw(world: Offset) {
        if (!_permissions.value.canEdit) return
        val clamped = clampWorld(world)
        val tool = _currentTool.value

        when (tool) {
            CanvasTool.Pen, CanvasTool.Highlighter -> {
                inProgressPoints.add(WorldPoint(clamped.x, clamped.y))
                val current = _preview.value as? StrokeElement ?: return
                _preview.value = current.copy(points = inProgressPoints.toList())
                if (strokePointsThrottler.shouldEmit()) {
                    sendStrokePoints(clamped.x, clamped.y)
                }
            }
            CanvasTool.Shapes -> {
                val current = _preview.value as? ShapeElement ?: return
                val minX = min(inProgressStart.x, clamped.x)
                val minY = min(inProgressStart.y, clamped.y)
                val w = max(abs(clamped.x - inProgressStart.x), 12f)
                val h = max(abs(clamped.y - inProgressStart.y), 12f)
                _preview.value = current.copy(x = minX, y = minY, width = w, height = h)
            }
            else -> Unit
        }
    }

    fun endDraw() {
        val previewElement = _preview.value ?: return
        _preview.value = null
        activeStrokeId = null

        if (!_permissions.value.canEdit) {
            return
        }

        val finalizedElement = when (previewElement) {
            is StrokeElement -> {
                val simplified = simplifyPoints(previewElement.points, 1.5f)
                previewElement.copy(id = UUID.randomUUID().toString(), points = simplified)
            }
            is ShapeElement -> previewElement.copy(id = UUID.randomUUID().toString())
            else -> previewElement
        }

        tombstones.unmark(finalizedElement.id)

        // Optimistically add to UI state
        _uiState.update { curr ->
            if (curr is RoomUiState.Ready) {
                curr.copy(canvas = curr.canvas.copy(elements = curr.canvas.elements + finalizedElement))
            } else curr
        }

        undoRedoStack.push(DrawingCommand.CreateDrawing(finalizedElement))

        viewModelScope.launch {
            try {
                val req = finalizedElement.toRequest()
                drawingRepository.create(roomId, req)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to save drawing"
            }
        }
    }

    fun selectAt(world: Offset, tolerance: Float = 6f) {
        if (!_permissions.value.canEdit) return
        val ready = _uiState.value as? RoomUiState.Ready ?: return
        val hit = topHit(ready.canvas.elements, world, tolerance)
        _selectedElement.value = hit
        if (hit != null) {
            when (hit) {
                is StrokeElement -> initialSelectedOffset = Offset(hit.offsetX, hit.offsetY)
                is ShapeElement -> initialSelectedOffset = Offset(hit.offsetX, hit.offsetY)
                else -> initialSelectedOffset = Offset.Zero
            }
            selectDragStart = world
        }
    }

    fun dragSelected(deltaWorld: Offset) {
        if (!_permissions.value.canEdit) return
        val selected = _selectedElement.value ?: return
        val lock = _realtime.value.locks["drawing:${selected.id}"]
        if (lock != null && selfUserId > 0L && lock.userId != selfUserId) {
            return
        }

        val (currentOx, currentOy) = when (selected) {
            is StrokeElement -> Pair(selected.offsetX, selected.offsetY)
            is ShapeElement -> Pair(selected.offsetX, selected.offsetY)
            else -> return
        }

        val newOx = currentOx + deltaWorld.x
        val newOy = currentOy + deltaWorld.y

        val updated = when (selected) {
            is StrokeElement -> selected.copy(offsetX = newOx, offsetY = newOy)
            is ShapeElement -> selected.copy(offsetX = newOx, offsetY = newOy)
            else -> selected
        }
        _selectedElement.value = updated

        if (drawingMoveThrottler.shouldEmit()) {
            sendDrawingMove(selected.id, newOx, newOy)
        }

        _uiState.update { curr ->
            if (curr is RoomUiState.Ready) {
                val list = curr.canvas.elements.map { if (it.id == updated.id) updated else it }
                curr.copy(canvas = curr.canvas.copy(elements = list))
            } else curr
        }
    }

    fun dropSelected() {
        if (!_permissions.value.canEdit) return
        val selected = _selectedElement.value ?: return
        val id = selected.id
        val lock = _realtime.value.locks["drawing:$id"]
        if (lock != null && selfUserId > 0L && lock.userId != selfUserId) {
            return
        }
        val (ox, oy) = when (selected) {
            is StrokeElement -> Pair(selected.offsetX, selected.offsetY)
            is ShapeElement -> Pair(selected.offsetX, selected.offsetY)
            else -> return
        }

        val seq = positionGuard.registerDrop("drawing:$id", ox.toDouble(), oy.toDouble())

        // Send final drawing-move and unlock
        sendDrawingMove(id, ox, oy)
        sendUnlock("drawing", id)

        viewModelScope.launch {
            try {
                drawingRepository.move(roomId, id, ox, oy)
                positionGuard.onSaveSuccess("drawing:$id", seq, ox.toDouble(), oy.toDouble())
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                positionGuard.onSaveFailure("drawing:$id", seq)
                _message.value = e.message ?: "Failed to move drawing"
            }
        }
    }

    fun eraseAt(world: Offset, tolerance: Float = 6f, currentUserId: Long?) {
        if (!_permissions.value.canEdit) return
        val ready = _uiState.value as? RoomUiState.Ready ?: return
        val isOwner = currentUserId != null && ready.room.owner?.id == currentUserId

        // Try hit testing drawings first
        val drawingHit = topHit(ready.canvas.elements, world, tolerance)
        if (drawingHit != null) {
            val authorId = when (drawingHit) {
                is StrokeElement -> drawingHit.authorId
                is ShapeElement -> drawingHit.authorId
                else -> null
            }

            if (isOwner || (currentUserId != null && authorId == currentUserId)) {
                // Delete drawing
                deleteDrawingInternal(drawingHit.id)
                undoRedoStack.push(DrawingCommand.DeleteDrawing(drawingHit))
            } else {
                _message.value = "You can only erase your own drawings"
            }
            return
        }

        // Check if hit an idea
        val halfW = CARD_WIDTH / 2f
        val halfH = CARD_HEIGHT / 2f
        val ideaHit = ready.canvas.ideas.withIndex().firstOrNull { (index, idea) ->
            val center = if (idea.x != null && idea.y != null) {
                Offset(idea.x.toFloat(), idea.y.toFloat())
            } else {
                defaultIdeaCentre(index)
            }
            world.x >= center.x - halfW && world.x <= center.x + halfW &&
                world.y >= center.y - halfH && world.y <= center.y + halfH
        }?.value

        if (ideaHit != null) {
            if (isOwner || (currentUserId != null && ideaHit.author?.id == currentUserId)) {
                deleteIdea(ideaHit.id)
            }
        }
    }

    private fun deleteDrawingInternal(id: String) {
        tombstones.mark(id, System.currentTimeMillis())
        _uiState.update { curr ->
            if (curr is RoomUiState.Ready) {
                val filtered = curr.canvas.elements.filterNot { it.id == id }
                curr.copy(canvas = curr.canvas.copy(elements = filtered))
            } else curr
        }

        if (_selectedElement.value?.id == id) {
            _selectedElement.value = null
        }

        viewModelScope.launch {
            try {
                drawingRepository.delete(roomId, id)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to delete drawing"
            }
        }
    }

    fun undo() {
        val inverse = undoRedoStack.undo() ?: return
        when (inverse) {
            is DrawingCommand.DeleteDrawing -> {
                deleteDrawingInternal(inverse.element.id)
            }
            is DrawingCommand.CreateDrawing -> {
                val element = inverse.element
                tombstones.unmark(element.id)
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        curr.copy(canvas = curr.canvas.copy(elements = curr.canvas.elements + element))
                    } else curr
                }
                viewModelScope.launch {
                    try {
                        drawingRepository.create(roomId, element.toRequest())
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        _message.value = e.message ?: "Failed to recreate drawing"
                    }
                }
            }
        }
    }

    fun redo() {
        val command = undoRedoStack.redo() ?: return
        when (command) {
            is DrawingCommand.CreateDrawing -> {
                val element = command.element
                tombstones.unmark(element.id)
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        curr.copy(canvas = curr.canvas.copy(elements = curr.canvas.elements + element))
                    } else curr
                }
                viewModelScope.launch {
                    try {
                        drawingRepository.create(roomId, element.toRequest())
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        _message.value = e.message ?: "Failed to recreate drawing"
                    }
                }
            }
            is DrawingCommand.DeleteDrawing -> {
                deleteDrawingInternal(command.element.id)
            }
        }
    }

    fun setCanvasElementsForTest(elements: List<DrawingElement>) {
        _uiState.update { curr ->
            if (curr is RoomUiState.Ready) {
                curr.copy(canvas = curr.canvas.copy(elements = elements))
            } else curr
        }
    }

    // --- Idea Actions ---

    fun onIdeaDrag(id: String, worldX: Float, worldY: Float) {
        if (!_permissions.value.canEdit) return
        val (clampedX, clampedY) = clampIdeaPosition(worldX, worldY)
        _uiState.update { current ->
            if (current is RoomUiState.Ready) {
                val updatedIdeas = current.canvas.ideas.map { idea ->
                    if (idea.id == id) {
                        idea.copy(x = clampedX.toDouble(), y = clampedY.toDouble())
                    } else idea
                }
                current.copy(canvas = current.canvas.copy(ideas = updatedIdeas))
            } else current
        }
    }

    fun onIdeaDragDelta(id: String, deltaX: Float, deltaY: Float) {
        if (!_permissions.value.canEdit) return
        val lock = _realtime.value.locks["card:$id"]
        if (lock != null && selfUserId > 0L && lock.userId != selfUserId) {
            return
        }

        _uiState.update { current ->
            if (current is RoomUiState.Ready) {
                val index = current.canvas.ideas.indexOfFirst { it.id == id }
                if (index >= 0) {
                    val targetIdea = current.canvas.ideas[index]
                    if (activeIdeaDragSnapshot?.first != id) {
                        activeIdeaDragSnapshot = id to (targetIdea.x to targetIdea.y)
                    }
                    val (curX, curY) = if (targetIdea.x != null && targetIdea.y != null) {
                        targetIdea.x to targetIdea.y
                    } else {
                        val fallback = defaultIdeaCentre(index)
                        fallback.x.toDouble() to fallback.y.toDouble()
                    }
                    val nextX = (curX + deltaX.toDouble()).coerceIn(30.0, 970.0)
                    val nextY = (curY + deltaY.toDouble()).coerceIn(20.0, 480.0)
                    val updatedIdeas = current.canvas.ideas.map { idea ->
                        if (idea.id == id) {
                            idea.copy(x = nextX, y = nextY)
                        } else idea
                    }
                    if (cardMoveThrottler.shouldEmit()) {
                        sendCardMove(id, nextX.toFloat(), nextY.toFloat())
                    }
                    current.copy(canvas = current.canvas.copy(ideas = updatedIdeas))
                } else current
            } else current
        }
    }

    fun onIdeaDrop(id: String) {
        if (activeIdeaDragSnapshot?.first == id) {
            activeIdeaDragSnapshot = null
        }
        if (!_permissions.value.canEdit) return
        val lock = _realtime.value.locks["card:$id"]
        if (lock != null && selfUserId > 0L && lock.userId != selfUserId) {
            return
        }
        val ready = _uiState.value as? RoomUiState.Ready ?: return
        val currentIdea = ready.canvas.ideas.find { it.id == id } ?: return
        val x = currentIdea.x ?: return
        val y = currentIdea.y ?: return

        val (clampedX, clampedY) = clampIdeaPosition(x.toFloat(), y.toFloat())
        val seq = positionGuard.registerDrop("idea:$id", clampedX.toDouble(), clampedY.toDouble())

        // Always send final card-move and object-unlock
        sendCardMove(id, clampedX.toFloat(), clampedY.toFloat())
        sendUnlock("card", id)

        viewModelScope.launch {
            try {
                val payload = IdeaPayload(
                    title = currentIdea.title,
                    description = currentIdea.description,
                    text = currentIdea.text.ifEmpty { currentIdea.title },
                    x = clampedX.toDouble(),
                    y = clampedY.toDouble(),
                    color = currentIdea.color,
                    categoryId = currentIdea.category?.id
                )
                val updated = ideaRepository.update(id, payload)
                val confirmedX = updated.x ?: clampedX.toDouble()
                val confirmedY = updated.y ?: clampedY.toDouble()
                positionGuard.onSaveSuccess("idea:$id", seq, confirmedX, confirmedY)

                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        val list = curr.canvas.ideas.map { if (it.id == id) updated else it }
                        curr.copy(canvas = curr.canvas.copy(ideas = list))
                    } else curr
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val rollback = positionGuard.onSaveFailure("idea:$id", seq)
                if (rollback != null) {
                    _uiState.update { curr ->
                        if (curr is RoomUiState.Ready) {
                            val list = curr.canvas.ideas.map {
                                if (it.id == id) it.copy(x = rollback.first, y = rollback.second) else it
                            }
                            curr.copy(canvas = curr.canvas.copy(ideas = list))
                        } else curr
                    }
                }
            }
        }
    }

    fun toggleVote(id: String) {
        if (!_permissions.value.canEdit) return
        val ready = _uiState.value as? RoomUiState.Ready ?: return
        val idea = ready.canvas.ideas.find { it.id == id } ?: return
        val currentlyVoted = idea.voted
        val currentVoteCount = idea.voteCount

        val optimisticVoted = !currentlyVoted
        val optimisticCount = if (optimisticVoted) currentVoteCount + 1 else currentVoteCount - 1

        _uiState.update { curr ->
            if (curr is RoomUiState.Ready) {
                val list = curr.canvas.ideas.map {
                    if (it.id == id) it.copy(voted = optimisticVoted, voteCount = optimisticCount) else it
                }
                curr.copy(canvas = curr.canvas.copy(ideas = list))
            } else curr
        }

        viewModelScope.launch {
            try {
                if (optimisticVoted) {
                    ideaRepository.vote(id)
                } else {
                    ideaRepository.removeVote(id)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        val list = curr.canvas.ideas.map {
                            if (it.id == id) it.copy(voted = currentlyVoted, voteCount = currentVoteCount) else it
                        }
                        curr.copy(canvas = curr.canvas.copy(ideas = list))
                    } else curr
                }
            }
        }
    }

    fun createIdea(title: String, description: String?, categoryId: Long?, x: Float, y: Float) {
        createIdea(title, description, DEFAULT_IDEA_COLOR, categoryId, Offset(x, y))
    }

    fun createIdea(title: String, description: String?, color: String, categoryId: Long?, atWorld: Offset) {
        if (!_permissions.value.canEdit) return
        val (clampedX, clampedY) = clampIdeaPosition(atWorld.x, atWorld.y)
        viewModelScope.launch {
            try {
                val payload = IdeaPayload(
                    title = title,
                    description = description,
                    text = title,
                    x = clampedX.toDouble(),
                    y = clampedY.toDouble(),
                    color = color,
                    categoryId = categoryId
                )
                val created = ideaRepository.create(roomId, payload)
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        curr.copy(canvas = curr.canvas.copy(ideas = curr.canvas.ideas + created))
                    } else curr
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val code = (e as? HttpException)?.code()
                if (code == 403) {
                    pollOnce()
                } else {
                    _message.value = e.message ?: "Failed to create idea"
                }
            }
        }
    }

    fun updateIdea(id: String, title: String, description: String?, color: String, categoryId: Long?) {
        if (!_permissions.value.canEdit) return
        val ready = _uiState.value as? RoomUiState.Ready ?: return
        val currentIdea = ready.canvas.ideas.find { it.id == id } ?: return

        viewModelScope.launch {
            try {
                val payload = IdeaPayload(
                    title = title,
                    description = description,
                    text = title,
                    x = currentIdea.x,
                    y = currentIdea.y,
                    color = color,
                    categoryId = categoryId
                )
                val updated = ideaRepository.update(id, payload)
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        val list = curr.canvas.ideas.map { if (it.id == id) updated else it }
                        curr.copy(canvas = curr.canvas.copy(ideas = list))
                    } else curr
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to update idea"
            }
        }
    }

    fun currentAiIdeas(): List<com.mindspark.compose.features.ai.model.AiRoomIdea> {
        val ready = _uiState.value as? RoomUiState.Ready ?: return emptyList()
        return ready.canvas.ideas.map { idea ->
            com.mindspark.compose.features.ai.model.AiRoomIdea(
                id = idea.id,
                title = idea.title,
                description = idea.description,
                text = idea.text,
                voteCount = idea.voteCount.toInt(),
                category = idea.category?.let {
                    com.mindspark.compose.features.ai.model.AiIdeaCategory(it.id, it.title)
                },
            )
        }
    }

    fun addIdeaFromAi(title: String, description: String) {
        if (!_permissions.value.canEdit) return
        val (clampedTitle, clampedDesc) = com.mindspark.compose.features.ai.logic.clampIdeaText(title, description)
        val x = 250f + random.nextInt(451).toFloat()
        val y = 150f + random.nextInt(201).toFloat()
        createIdea(clampedTitle, clampedDesc, _currentColor.value, null, Offset(x, y))
    }

    fun updateIdeaFromAi(id: String, title: String, text: String) {
        if (!_permissions.value.canEdit) return
        val ready = _uiState.value as? RoomUiState.Ready ?: return
        val currentIdea = ready.canvas.ideas.find { it.id == id } ?: return
        val (clampedTitle, clampedText) = com.mindspark.compose.features.ai.logic.clampIdeaText(title, text)
        updateIdea(id, clampedTitle, clampedText, currentIdea.color, currentIdea.category?.id)
    }

    fun deleteIdea(id: String) {
        if (!_permissions.value.canEdit) return
        tombstones.mark(id, System.currentTimeMillis())
        viewModelScope.launch {
            try {
                ideaRepository.delete(id)
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        val filtered = curr.canvas.ideas.filterNot { it.id == id }
                        curr.copy(canvas = curr.canvas.copy(ideas = filtered))
                    } else curr
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to delete idea"
            }
        }
    }

    fun setSearch(text: String) {
        searchQuery = text
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            reloadIdeas()
        }
    }

    fun setCategoryFilter(categoryId: Long?) {
        selectedCategoryId = categoryId
        viewModelScope.launch {
            reloadIdeas()
        }
    }

    fun setSort(sort: String) {
        sortBy = sort
        viewModelScope.launch {
            whiteboardPrefsStore?.setSortBy(sort)
            reloadIdeas()
        }
    }

    private suspend fun reloadIdeas() {
        val gen = positionGuard.nextPollGeneration()
        try {
            val ideas = ideaRepository.list(roomId, selectedCategoryId, searchQuery, sortBy)
            _uiState.update { curr ->
                if (curr is RoomUiState.Ready) {
                    curr.copy(canvas = curr.canvas.copy(ideas = positionGuard.applyIdeas(ideas)))
                } else curr
            }
            positionGuard.onPollReceived(gen)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _message.value = e.message ?: "Failed to reload ideas"
        }
    }

    fun createCategory(title: String) {
        if (!_permissions.value.canEdit) return
        viewModelScope.launch {
            try {
                val created = categoryRepository.create(roomId, title)
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        val list = if (curr.canvas.categories.any { it.id == created.id }) {
                            curr.canvas.categories.map { if (it.id == created.id) created else it }
                        } else {
                            curr.canvas.categories + created
                        }
                        curr.copy(canvas = curr.canvas.copy(categories = list))
                    } else curr
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to create category"
            }
        }
    }

    fun renameCategory(id: Long, title: String) {
        if (!_permissions.value.canEdit) return
        viewModelScope.launch {
            try {
                val updated = categoryRepository.rename(id, title)
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        val list = curr.canvas.categories.map { if (it.id == id) updated else it }
                        curr.copy(canvas = curr.canvas.copy(categories = list))
                    } else curr
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to rename category"
            }
        }
    }

    fun deleteCategory(id: Long) {
        if (!_permissions.value.canEdit) return
        viewModelScope.launch {
            try {
                categoryRepository.delete(id)
                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        val list = curr.canvas.categories.filterNot { it.id == id }
                        curr.copy(canvas = curr.canvas.copy(categories = list))
                    } else curr
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to delete category"
            }
        }
    }

    // --- Realtime WebSocket Outgoing Helpers ---

    fun sendCursor(world: Offset) {
        if (cursorThrottler.shouldEmit()) {
            val json = buildJsonObject {
                put("type", "cursor-move")
                put("x", world.x)
                put("y", world.y)
            }.toString()
            wsService?.send(json)
        }
    }

    fun sendCursorLeave() {
        val json = buildJsonObject {
            put("type", "cursor-leave")
        }.toString()
        wsService?.send(json)
    }

    fun sendCardMove(id: String, x: Float, y: Float) {
        val json = buildJsonObject {
            put("type", "card-move")
            put("id", id)
            put("x", x)
            put("y", y)
        }.toString()
        wsService?.send(json)
    }

    fun sendDrawingMove(id: String, offsetX: Float, offsetY: Float) {
        val json = buildJsonObject {
            put("type", "drawing-move")
            put("id", id)
            put("offsetX", offsetX)
            put("offsetY", offsetY)
        }.toString()
        wsService?.send(json)
    }

    fun sendStrokePoints(x: Float, y: Float) {
        val strokeId = activeStrokeId ?: return
        val tool = _currentTool.value
        val isHighlighter = tool == CanvasTool.Highlighter
        val color = _currentColor.value
        val width = if (isHighlighter) 30f else 5f
        val opacity = if (isHighlighter) 0.35f else 1f
        val json = buildJsonObject {
            put("type", "stroke-points")
            put("strokeId", strokeId)
            put("color", color)
            put("width", width)
            put("opacity", opacity)
            put("points", buildJsonArray {
                addJsonArray {
                    add(x)
                    add(y)
                }
            })
        }.toString()
        wsService?.send(json)
    }

    fun sendUnlock(objectType: String, id: String) {
        val json = buildJsonObject {
            put("type", "object-unlock")
            put("objectType", objectType)
            put("id", id)
        }.toString()
        wsService?.send(json)
    }

    // --- Realtime Incoming & Sync Loops ---

    fun onRemoteEvent(event: RoomEvent) {
        if (event is RoomEvent.SocketClosed) {
            when (event.code) {
                4403 -> {
                    stopLoops()
                    _exitMessage.value = "You were removed from this room"
                }
                4404 -> {
                    stopLoops()
                    _exitMessage.value = "This room was deleted"
                }
            }
            return
        }
        if (event is RoomEvent.AuthSuccess) {
            setSelfUserId(event.userId)
        }
        if (event is RoomEvent.VotePoolUpdated) {
            votePoolHolder?.onPoolEvent()
            return
        }
        if (event is RoomEvent.MediaChanged) {
            roomMediaHolder?.onMediaEvent()
            return
        }
        val now = System.currentTimeMillis()
        _realtime.update { reduce(it, event, now, selfUserId) }

        _uiState.update { curr ->
            if (curr is RoomUiState.Ready) {
                curr.copy(canvas = applyRemote(curr.canvas, event, selfUserId, tombstones, positionGuard, now))
            } else curr
        }
    }

    fun startLoops() {
        stopLoops()

        wsService?.connect(roomId) { event ->
            onRemoteEvent(event)
        }

        // Heartbeat loop every 10s
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                try {
                    roomRepository.sendHeartbeat(roomId, clientId)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                }
                delay(10000L)
            }
        }

        // Room metadata poll every 3s
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(3000L)
                pollOnce()
            }
        }

        // Resync loop every 15s
        syncJob = viewModelScope.launch {
            while (isActive) {
                delay(15000L)
                resync()
            }
        }

        // Expiry tick loop every 1s
        expireJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _realtime.update { expire(it, System.currentTimeMillis()) }
            }
        }
    }

    fun stopLoops() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        pollJob?.cancel()
        pollJob = null
        syncJob?.cancel()
        syncJob = null
        expireJob?.cancel()
        expireJob = null
    }

    fun resyncNow() {
        viewModelScope.launch { resync() }
    }

    private fun rollbackActiveGestures() {
        _preview.value = null
        _selectedElement.value = null
        activeStrokeId = null
        activeIdeaDragSnapshot?.let { (ideaId, coords) ->
            _uiState.update { curr ->
                if (curr is RoomUiState.Ready) {
                    val restored = curr.canvas.ideas.map { idea ->
                        if (idea.id == ideaId) idea.copy(x = coords.first, y = coords.second) else idea
                    }
                    curr.copy(canvas = curr.canvas.copy(ideas = restored))
                } else curr
            }
            activeIdeaDragSnapshot = null
        }
        roomMediaHolder?.discardActiveGestures()
    }

    suspend fun resync() {
        val gen = positionGuard.nextPollGeneration()
        try {
            coroutineScope {
                val roomDeferred = async { roomRepository.getRoom(roomId) }
                val ideasDeferred = async { ideaRepository.list(roomId, selectedCategoryId, searchQuery, sortBy) }
                val categoriesDeferred = async { categoryRepository.list(roomId) }
                val drawingsDeferred = async { drawingRepository.list(roomId) }

                val room = roomDeferred.await()
                val ideas = ideasDeferred.await()
                val categories = categoriesDeferred.await()
                val drawings = drawingsDeferred.await()

                val perms = RoomPermissions(room, selfUserId)
                _permissions.value = perms
                if (!perms.canEdit) {
                    rollbackActiveGestures()
                }

                val now = System.currentTimeMillis()
                val activeIdeas = ideas.filterNot { tombstones.isDeleted(it.id, now) }
                val activeDrawings = drawings
                    .filterNot { tombstones.isDeleted(it.id, now) }
                    .map { it.toElement() }

                val guardedIdeas = positionGuard.applyIdeas(activeIdeas)
                val guardedDrawings = positionGuard.applyDrawings(activeDrawings)

                _uiState.update { curr ->
                    if (curr is RoomUiState.Ready) {
                        curr.copy(
                            canvas = curr.canvas.copy(
                                ideas = guardedIdeas,
                                elements = guardedDrawings,
                                categories = categories
                            ),
                            room = room
                        )
                    } else curr
                }
                positionGuard.onPollReceived(gen)
            }
            votePoolHolder?.load()
            roomMediaHolder?.load()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val code = (e as? HttpException)?.code()
            when (code) {
                403 -> {
                    stopLoops()
                    _exitMessage.value = "You were removed from this room"
                }
                404 -> {
                    stopLoops()
                    _exitMessage.value = "This room was deleted"
                }
                else -> if (e !is IOException) {
                    _message.value = e.message ?: "Failed to resync"
                }
            }
        }
    }

    suspend fun pollOnce() {
        try {
            val room = roomRepository.getRoom(roomId)
            val perms = RoomPermissions(room, selfUserId)
            _permissions.value = perms
            if (!perms.canEdit) {
                rollbackActiveGestures()
            }
            _uiState.update { curr ->
                if (curr is RoomUiState.Ready) curr.copy(room = room) else curr
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val code = (e as? HttpException)?.code()
            when (code) {
                403 -> {
                    stopLoops()
                    _exitMessage.value = "You were removed from this room"
                }
                404 -> {
                    stopLoops()
                    _exitMessage.value = "This room was deleted"
                }
                else -> { /* connection error, ignore */ }
            }
        }
    }

    fun renameRoom(name: String) {
        if (!_permissions.value.isOwner) return
        viewModelScope.launch {
            try {
                val updated = roomRepository.renameRoom(roomId, name)
                _uiState.update { curr -> if (curr is RoomUiState.Ready) curr.copy(room = updated) else curr }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to rename room"
            }
        }
    }

    fun closeOrReopenRoom() {
        if (!_permissions.value.isOwner) return
        viewModelScope.launch {
            try {
                val isCurrentlyClosed = (_uiState.value as? RoomUiState.Ready)?.room?.closed ?: false
                val updated = if (isCurrentlyClosed) {
                    roomRepository.openRoom(roomId)
                } else {
                    roomRepository.closeRoom(roomId)
                }
                _permissions.value = RoomPermissions(updated, selfUserId)
                _uiState.update { curr -> if (curr is RoomUiState.Ready) curr.copy(room = updated) else curr }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to toggle room status"
            }
        }
    }

    fun leaveRoom(onLeft: () -> Unit) {
        viewModelScope.launch {
            try {
                roomRepository.leaveRoom(roomId)
                onLeft()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to leave room"
            }
        }
    }

    fun deleteRoom(onDeleted: () -> Unit) {
        if (!_permissions.value.isOwner) return
        viewModelScope.launch {
            try {
                roomRepository.deleteRoom(roomId)
                onDeleted()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to delete room"
            }
        }
    }

    fun removeMember(memberId: Long) {
        if (!_permissions.value.isOwner) return
        viewModelScope.launch {
            try {
                roomRepository.removeMember(roomId, memberId)
                pollOnce()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = e.message ?: "Failed to remove member"
            }
        }
    }

    fun saveSnapshot(
        title: String?,
        notes: String?,
        includeAi: Boolean,
        aiSummaryText: String? = null,
    ) {
        val repo = sessionRepository ?: return
        if (_savingSnapshot.value) return
        _savingSnapshot.value = true
        viewModelScope.launch {
            try {
                val request = CreateSnapshotRequest(
                    roomId = roomId,
                    title = title?.trim()?.takeIf { it.isNotEmpty() },
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    aiSummary = if (includeAi) aiSummaryText?.trim()?.takeIf { it.isNotEmpty() } else null,
                )
                val detail = repo.save(request)
                _savedSnapshot.value = SavedSnapshot(id = detail.id, title = detail.title)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = "Failed to save session snapshot."
            } finally {
                _savingSnapshot.value = false
            }
        }
    }

    fun exportLive(format: ExportFormat) {
        val repo = sessionRepository ?: return
        viewModelScope.launch {
            try {
                _exportFile.value = repo.exportLiveRoom(roomId, format)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _message.value = "Failed to export room."
            }
        }
    }

    private suspend fun refreshRoomForSubFeature(): Boolean {
        return try {
            val room = roomRepository.getRoom(roomId)
            val perms = RoomPermissions(room, selfUserId)
            _permissions.value = perms
            if (!perms.canEdit) {
                _preview.value = null
                _selectedElement.value = null
                activeStrokeId = null
            }
            _uiState.update { curr ->
                if (curr is RoomUiState.Ready) curr.copy(room = room) else curr
            }
            perms.canEdit
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 403 || e.code() == 404) {
                stopLoops()
                _exitMessage.value = if (e.code() == 403) "You were removed from this room" else "This room was deleted"
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    fun cleanUpForTest() {
        onCleared()
    }

    override fun onCleared() {
        super.onCleared()
        roomMediaHolder?.clearCache()
        stopLoops()
        wsService?.close()
        appScope.launch {
            try {
                roomRepository.sendLeave(roomId, clientId)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        fun provideFactory(roomId: String, selfUserId: Long = 0L): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MindSparkApplication
                val container = app.container
                RoomViewModel(
                    roomId = roomId,
                    roomRepository = container.roomRepository,
                    ideaRepository = container.ideaRepository,
                    categoryRepository = container.categoryRepository,
                    drawingRepository = container.drawingRepository,
                    wsService = container.wsService,
                    appScope = container.appScope,
                    selfUserId = selfUserId,
                    votePoolRepository = container.votePoolRepository,
                    mediaRepository = container.mediaRepository,
                    imagePreparer = container.imagePreparer,
                    imageCache = container.imageCache,
                    sessionRepository = container.sessionRepository,
                    whiteboardPrefsStore = container.whiteboardPrefsStore,
                )
            }
        }
    }
}

data class SavedSnapshot(
    val id: String,
    val title: String,
)
