package com.mindspark.compose.features.media.ui

import com.mindspark.compose.core.network.apiErrorCode
import com.mindspark.compose.core.network.isRoomStateError
import com.mindspark.compose.features.media.data.ImageCache
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.data.PrepareResult
import com.mindspark.compose.features.media.data.ImagePreparer
import com.mindspark.compose.features.media.logic.CanvasImageMath
import com.mindspark.compose.features.media.logic.ImageRules
import com.mindspark.compose.features.media.model.CanvasImage
import com.mindspark.compose.features.media.model.IdeaAttachment
import com.mindspark.compose.features.media.model.RoomMediaBundle
import com.mindspark.compose.features.whiteboard.logic.PositionGuard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import kotlin.math.roundToInt

class RoomMediaHolder(
    private val roomId: String,
    private val scope: CoroutineScope,
    private val repo: MediaRepository,
    private val preparer: ImagePreparer,
    private val canEditProvider: () -> Boolean,
    private val myIdProvider: () -> Long?,
    private val isOwnerProvider: () -> Boolean,
    private val refreshRoom: suspend () -> Boolean,
    private val imageCache: ImageCache? = null,
    private val positionGuard: PositionGuard = PositionGuard(),
) {
    private val _bundle = MutableStateFlow(RoomMediaBundle())
    val bundle: StateFlow<RoomMediaBundle> = _bundle.asStateFlow()

    private val _uploading = MutableStateFlow(false)
    val uploading: StateFlow<Boolean> = _uploading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _lightbox = MutableStateFlow<IdeaAttachment?>(null)
    val lightbox: StateFlow<IdeaAttachment?> = _lightbox.asStateFlow()

    private val _selectedImageId = MutableStateFlow<String?>(null)
    val selectedImageId: StateFlow<String?> = _selectedImageId.asStateFlow()

    private var activeGestureImageId: String? = null
    private val preGestureSnapshot = mutableMapOf<String, CanvasImage>()

    private var loadingBundle = false
    private var pendingReload = false

    fun load() {
        if (loadingBundle) {
            pendingReload = true
            return
        }
        loadingBundle = true
        scope.launch {
            try {
                val pollGen = positionGuard.nextPollGeneration()
                val fetched = repo.bundle(roomId)
                positionGuard.onPollReceived(pollGen)
                val guardedImages = positionGuard.applyImages(fetched.canvasImages).map { img ->
                    if (img.id == activeGestureImageId) {
                        _bundle.value.canvasImages.find { it.id == img.id } ?: img
                    } else {
                        img
                    }
                }
                _bundle.value = fetched.copy(canvasImages = guardedImages)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                // Silent on background bundle refresh
            } finally {
                loadingBundle = false
                if (pendingReload) {
                    pendingReload = false
                    load()
                }
            }
        }
    }

    fun onMediaEvent() {
        load()
    }

    fun attach(ideaId: String, uriString: String) {
        if (!canEditProvider()) return
        val existingCount = _bundle.value.ideaAttachmentsByIdeaId[ideaId].orEmpty().size
        if (existingCount >= ImageRules.MAX_ATTACHMENTS_PER_IDEA) {
            _error.value = ImageRules.ATTACHMENT_LIMIT_MESSAGE
            return
        }
        if (_uploading.value) return

        scope.launch {
            _uploading.value = true
            _error.value = null
            try {
                val prepared = when (val res = preparer.prepare(uriString)) {
                    is PrepareResult.Rejected -> {
                        _error.value = res.message
                        return@launch
                    }
                    is PrepareResult.Ready -> res.image
                }
                val validationError = ImageRules.validateImage(prepared.bytes.size.toLong(), prepared.mime)
                if (validationError != null) {
                    _error.value = validationError
                    return@launch
                }

                val uploaded = repo.upload(roomId, prepared)
                val created = repo.addAttachment(roomId, ideaId, uploaded)
                val currentMap = _bundle.value.ideaAttachmentsByIdeaId.toMutableMap()
                val list = currentMap[ideaId].orEmpty() + created
                currentMap[ideaId] = list
                _bundle.value = _bundle.value.copy(ideaAttachmentsByIdeaId = currentMap)
            } catch (c: CancellationException) {
                throw c
            } catch (e: HttpException) {
                handleAttachHttpError(e, existingCount)
            } catch (_: IOException) {
                _error.value = "Network error. Please try again."
            } finally {
                _uploading.value = false
            }
        }
    }

    private suspend fun handleAttachHttpError(e: HttpException, existingCount: Int) {
        val code = apiErrorCode(e)
        when {
            code == "FILE_TOO_LARGE" -> _error.value = ImageRules.SIZE_LIMIT_MESSAGE
            code == "UNSUPPORTED_MEDIA_TYPE" -> _error.value = ImageRules.UNSUPPORTED_FORMAT_MESSAGE
            code == "INVALID_IMAGE" -> _error.value = "Invalid or corrupted image file."
            code == "IMAGE_DIMENSIONS_EXCEEDED" -> _error.value = "Image dimensions exceed 4096 px."
            code == "EMPTY_FILE" -> _error.value = "Selected image is empty."
            e.code() == 503 || code == "SERVICE_UNAVAILABLE" ->
                _error.value = "Upload took too long. Please try again."
            isRoomStateError(e) -> {
                val stillOpen = refreshRoom()
                if (stillOpen) {
                    load()
                    _error.value = if (existingCount >= ImageRules.MAX_ATTACHMENTS_PER_IDEA) {
                        ImageRules.ATTACHMENT_LIMIT_MESSAGE
                    } else {
                        "Could not add the image. Please try again."
                    }
                }
            }
            else -> _error.value = "Could not add the image. Please try again."
        }
    }

    fun delete(attachment: IdeaAttachment) {
        if (!canEditProvider()) return
        if (!ImageRules.canDeleteMedia(isOwnerProvider(), attachment.uploadedById, myIdProvider())) return

        scope.launch {
            try {
                repo.deleteAttachment(roomId, attachment.ideaId, attachment.id)
                val currentMap = _bundle.value.ideaAttachmentsByIdeaId.toMutableMap()
                val updated = currentMap[attachment.ideaId].orEmpty().filterNot { it.id == attachment.id }
                currentMap[attachment.ideaId] = updated
                _bundle.value = _bundle.value.copy(ideaAttachmentsByIdeaId = currentMap)
                if (_lightbox.value?.id == attachment.id) {
                    _lightbox.value = null
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: HttpException) {
                if (isRoomStateError(e)) {
                    val stillOpen = refreshRoom()
                    if (stillOpen) {
                        load()
                        _error.value = "You don't have permission to do that."
                    }
                } else {
                    _error.value = "Could not delete the image."
                }
            } catch (_: IOException) {
                _error.value = "Network error. Please try again."
            }
        }
    }

    fun openLightbox(attachment: IdeaAttachment) {
        _lightbox.value = attachment
    }

    fun closeLightbox() {
        _lightbox.value = null
    }

    fun clearError() {
        _error.value = null
    }

    fun clearCache() {
        imageCache?.clear()
    }

    fun selectImage(id: String?) {
        _selectedImageId.value = id
    }

    fun addCanvasImage(uriString: String) {
        if (!canEditProvider()) return
        if (_bundle.value.canvasImages.size >= CanvasImageMath.MAX_CANVAS_IMAGES) {
            _error.value = CanvasImageMath.MAX_CANVAS_IMAGES_MESSAGE
            return
        }
        if (_uploading.value) return

        scope.launch {
            _uploading.value = true
            _error.value = null
            try {
                val prepared = when (val res = preparer.prepare(uriString)) {
                    is PrepareResult.Rejected -> {
                        _error.value = res.message
                        return@launch
                    }
                    is PrepareResult.Ready -> res.image
                }
                val validationError = ImageRules.validateImage(prepared.bytes.size.toLong(), prepared.mime)
                if (validationError != null) {
                    _error.value = validationError
                    return@launch
                }

                val uploaded = repo.upload(roomId, prepared)
                val (w, h) = CanvasImageMath.initialImageSize(uploaded.width, uploaded.height)
                val created = repo.addCanvasImage(
                    roomId = roomId,
                    mediaId = uploaded.mediaId,
                    contentType = uploaded.contentType,
                    x = 380,
                    y = 160,
                    width = w,
                    height = h,
                    naturalWidth = if (uploaded.width > 0) uploaded.width else w,
                    naturalHeight = if (uploaded.height > 0) uploaded.height else h,
                    zIndex = 1,
                )
                val updatedList = _bundle.value.canvasImages.filterNot { it.id == created.id } + created
                _bundle.value = _bundle.value.copy(canvasImages = updatedList)
                _selectedImageId.value = created.id
            } catch (c: CancellationException) {
                throw c
            } catch (e: HttpException) {
                handleCanvasImageHttpError(e)
            } catch (_: IOException) {
                _error.value = "Network error. Please try again."
            } finally {
                _uploading.value = false
            }
        }
    }

    fun onImageDrag(id: String, x: Int, y: Int) {
        if (!canEditProvider()) return
        val current = _bundle.value.canvasImages.find { it.id == id } ?: return
        if (activeGestureImageId != id) {
            activeGestureImageId = id
            preGestureSnapshot[id] = current
        }
        val (cx, cy) = CanvasImageMath.clampImagePosition(x.toFloat(), y.toFloat(), current.width.toInt(), current.height.toInt())
        val updated = _bundle.value.canvasImages.map { if (it.id == id) it.copy(x = cx.toDouble(), y = cy.toDouble()) else it }
        _bundle.value = _bundle.value.copy(canvasImages = updated)
    }

    fun onImageDragDelta(id: String, dx: Float, dy: Float) {
        if (!canEditProvider()) return
        val current = _bundle.value.canvasImages.find { it.id == id } ?: return
        if (activeGestureImageId != id) {
            activeGestureImageId = id
            preGestureSnapshot[id] = current
        }
        val maxX = (1000.0 - current.width).coerceAtLeast(0.0)
        val maxY = (500.0 - current.height).coerceAtLeast(0.0)
        val nx = (current.x + dx.toDouble()).coerceIn(0.0, maxX)
        val ny = (current.y + dy.toDouble()).coerceIn(0.0, maxY)
        val updated = _bundle.value.canvasImages.map { if (it.id == id) it.copy(x = nx, y = ny) else it }
        _bundle.value = _bundle.value.copy(canvasImages = updated)
    }

    fun onImageResize(id: String, width: Int, height: Int) {
        if (!canEditProvider()) return
        val current = _bundle.value.canvasImages.find { it.id == id } ?: return
        if (activeGestureImageId != id) {
            activeGestureImageId = id
            preGestureSnapshot[id] = current
        }
        val cw = width.coerceIn(60, 1200)
        val ch = height.coerceIn(60, 1200)
        val updated = _bundle.value.canvasImages.map { if (it.id == id) it.copy(width = cw.toDouble(), height = ch.toDouble()) else it }
        _bundle.value = _bundle.value.copy(canvasImages = updated)
    }

    fun onImageResizeDelta(id: String, dw: Float, dh: Float) {
        if (!canEditProvider()) return
        val current = _bundle.value.canvasImages.find { it.id == id } ?: return
        if (activeGestureImageId != id) {
            activeGestureImageId = id
            preGestureSnapshot[id] = current
        }
        val nw = (current.width + dw.toDouble()).coerceIn(60.0, 1200.0)
        val nh = (current.height + dh.toDouble()).coerceIn(60.0, 1200.0)
        val updated = _bundle.value.canvasImages.map { if (it.id == id) it.copy(width = nw, height = nh) else it }
        _bundle.value = _bundle.value.copy(canvasImages = updated)
    }

    fun discardImageGesture(id: String) {
        if (activeGestureImageId == id) activeGestureImageId = null
        val snapshot = preGestureSnapshot.remove(id) ?: return
        val updated = _bundle.value.canvasImages.map { if (it.id == id) snapshot else it }
        _bundle.value = _bundle.value.copy(canvasImages = updated)
    }

    fun discardActiveGestures() {
        activeGestureImageId?.let { discardImageGesture(it) }
    }

    fun onImageDrop(id: String) {
        if (activeGestureImageId == id) activeGestureImageId = null
        if (!canEditProvider()) {
            discardImageGesture(id)
            return
        }
        val target = _bundle.value.canvasImages.find { it.id == id } ?: return
        val snapshot = preGestureSnapshot.remove(id)
        val key = "image:$id"
        if (snapshot != null) {
            positionGuard.trackConfirmedPosition(key, snapshot.x, snapshot.y)
        }
        val finalX = target.x.roundToInt()
        val finalY = target.y.roundToInt()
        val finalW = target.width.roundToInt()
        val finalH = target.height.roundToInt()
        val seq = positionGuard.registerDrop(key, finalX.toDouble(), finalY.toDouble())

        scope.launch {
            try {
                val saved = repo.updateCanvasImage(
                    roomId = roomId,
                    imageId = id,
                    x = finalX,
                    y = finalY,
                    width = finalW,
                    height = finalH,
                    zIndex = target.zIndex,
                )
                positionGuard.onSaveSuccess(key, seq, saved.x, saved.y)
            } catch (c: CancellationException) {
                throw c
            } catch (e: HttpException) {
                rollbackImage(key, seq, snapshot, id)
                if (isRoomStateError(e)) {
                    val stillOpen = refreshRoom()
                    if (stillOpen) {
                        load()
                        _error.value = "Could not update image position."
                    }
                }
            } catch (_: IOException) {
                rollbackImage(key, seq, snapshot, id)
            }
        }
    }

    private fun rollbackImage(key: String, seq: Int, snapshot: CanvasImage?, id: String) {
        positionGuard.onSaveFailure(key, seq)
        if (snapshot != null) {
            val updated = _bundle.value.canvasImages.map { if (it.id == id) snapshot else it }
            _bundle.value = _bundle.value.copy(canvasImages = updated)
        }
    }

    fun deleteImage(image: CanvasImage) {
        if (!canEditProvider()) return
        if (!CanvasImageMath.canEraseImage(isOwnerProvider(), image.uploadedById, myIdProvider())) {
            _error.value = CanvasImageMath.ERASE_OWN_ONLY_MESSAGE
            return
        }
        scope.launch {
            try {
                repo.deleteCanvasImage(roomId, image.id)
                val updated = _bundle.value.canvasImages.filterNot { it.id == image.id }
                _bundle.value = _bundle.value.copy(canvasImages = updated)
                if (_selectedImageId.value == image.id) {
                    _selectedImageId.value = null
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: HttpException) {
                if (isRoomStateError(e)) {
                    val stillOpen = refreshRoom()
                    if (stillOpen) {
                        load()
                        _error.value = "You don't have permission to do that."
                    }
                } else {
                    _error.value = "Could not delete the image."
                }
            } catch (_: IOException) {
                _error.value = "Network error. Please try again."
            }
        }
    }

    private suspend fun handleCanvasImageHttpError(e: HttpException) {
        val code = apiErrorCode(e)
        when {
            code == "FILE_TOO_LARGE" -> _error.value = ImageRules.SIZE_LIMIT_MESSAGE
            code == "UNSUPPORTED_MEDIA_TYPE" -> _error.value = ImageRules.UNSUPPORTED_FORMAT_MESSAGE
            code == "INVALID_IMAGE" -> _error.value = "Invalid or corrupted image file."
            code == "IMAGE_DIMENSIONS_EXCEEDED" -> _error.value = "Image dimensions exceed 4096 px."
            code == "EMPTY_FILE" -> _error.value = "Selected image is empty."
            e.code() == 503 || code == "SERVICE_UNAVAILABLE" ->
                _error.value = "Upload took too long. Please try again."
            isRoomStateError(e) -> {
                val stillOpen = refreshRoom()
                if (stillOpen) {
                    load()
                    _error.value = if (_bundle.value.canvasImages.size >= CanvasImageMath.MAX_CANVAS_IMAGES) {
                        CanvasImageMath.MAX_CANVAS_IMAGES_MESSAGE
                    } else {
                        "Failed to place image on canvas."
                    }
                }
            }
            else -> _error.value = "Failed to place image on canvas."
        }
    }
}
