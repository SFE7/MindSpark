package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.ai.data.AiRepository
import com.mindspark.compose.features.ai.model.ActionPlanRequest
import com.mindspark.compose.features.ai.model.ActionPlanResult
import com.mindspark.compose.features.ai.model.AiMeta
import com.mindspark.compose.features.ai.model.AiResponse
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.features.ai.model.AiUsageResponse
import com.mindspark.compose.features.ai.model.AiUserResponse
import com.mindspark.compose.features.ai.model.CompareIdeasRequest
import com.mindspark.compose.features.ai.model.CompareIdeasResult
import com.mindspark.compose.features.ai.model.FindRisksRequest
import com.mindspark.compose.features.ai.model.FindRisksResult
import com.mindspark.compose.features.ai.model.GenerateIdeasRequest
import com.mindspark.compose.features.ai.model.GenerateIdeasResult
import com.mindspark.compose.features.ai.model.GeneratedIdeaItem
import com.mindspark.compose.features.ai.model.GroupIdeasRequest
import com.mindspark.compose.features.ai.model.GroupIdeasResult
import com.mindspark.compose.features.ai.model.ImproveIdeaRequest
import com.mindspark.compose.features.ai.model.ImproveIdeaResult
import com.mindspark.compose.features.ai.model.SummarizeSessionRequest
import com.mindspark.compose.features.ai.model.SummarizeSessionResult
import com.mindspark.compose.features.ai.ui.AiViewModel
import com.mindspark.compose.features.media.data.ImagePreparer
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.data.PrepareResult
import com.mindspark.compose.features.media.data.PreparedImage
import com.mindspark.compose.features.media.model.CanvasImage
import com.mindspark.compose.features.media.model.IdeaAttachment
import com.mindspark.compose.features.media.model.MediaUploadResponse
import com.mindspark.compose.features.media.model.RoomMediaBundle
import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.votepool.data.VotePoolRepository
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.features.whiteboard.data.CategoryRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRequest
import com.mindspark.compose.features.whiteboard.data.IdeaPayload
import com.mindspark.compose.features.whiteboard.data.IdeaRepository
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.DrawingDto
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.ui.RoomViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ClosedRoomMatrixTest {

    private val testDispatcher = StandardTestDispatcher()

    private class MatrixRoomRepo(var roomToReturn: Room) : RoomRepository {
        var getRoomCalls = 0
        override suspend fun listRooms(): List<Room> = emptyList()
        override suspend fun createRoom(name: String): Room = throw NotImplementedError()
        override suspend fun getRoom(id: String): Room {
            getRoomCalls++
            return roomToReturn
        }
        override suspend fun renameRoom(id: String, name: String): Room = throw NotImplementedError()
        override suspend fun joinByCode(code: String): Room = throw NotImplementedError()
        override suspend fun reopenRoom(id: String): Room = throw NotImplementedError()
        override suspend fun closeRoom(id: String): Room = throw NotImplementedError()
        override suspend fun openRoom(id: String): Room = throw NotImplementedError()
        override suspend fun leaveRoom(id: String) {}
        override suspend fun removeMember(id: String, memberId: Long) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) {}
        override suspend fun sendLeave(roomId: String, clientId: String) {}
    }

    private class MatrixIdeaRepo : IdeaRepository {
        var mutatingCalls = 0
        override suspend fun list(roomId: String, categoryId: Long?, search: String, sortBy: String): List<Idea> =
            listOf(Idea(id = "i1", title = "Idea 1", description = "Desc", x = 100.0, y = 100.0))
        override suspend fun create(roomId: String, payload: IdeaPayload): Idea { mutatingCalls++; return Idea(id = "i2", title = payload.title) }
        override suspend fun update(id: String, payload: IdeaPayload): Idea { mutatingCalls++; return Idea(id = id, title = payload.title) }
        override suspend fun delete(id: String) { mutatingCalls++ }
        override suspend fun vote(id: String): Idea { mutatingCalls++; return Idea(id = id, title = "Idea 1", voted = true, voteCount = 1) }
        override suspend fun removeVote(id: String): Idea { mutatingCalls++; return Idea(id = id, title = "Idea 1") }
    }

    private class MatrixCategoryRepo : CategoryRepository {
        override suspend fun list(roomId: String): List<Category> = emptyList()
        override suspend fun create(roomId: String, title: String): Category = throw NotImplementedError()
        override suspend fun rename(id: Long, title: String): Category = throw NotImplementedError()
        override suspend fun delete(id: Long) {}
    }

    private class MatrixDrawingRepo : DrawingRepository {
        override suspend fun list(roomId: String): List<DrawingDto> = emptyList()
        override suspend fun create(roomId: String, request: DrawingRequest): DrawingDto = throw NotImplementedError()
        override suspend fun move(roomId: String, id: String, offsetX: Float, offsetY: Float): DrawingDto = throw NotImplementedError()
        override suspend fun delete(roomId: String, id: String) {}
    }

    private class MatrixVotePoolRepo : VotePoolRepository {
        var mutatingCalls = 0
        var errorToThrow: Throwable? = null
        var activePool: VotePool? = VotePool(
            id = "p1",
            roomId = "r1",
            title = "Pool",
            votesPerParticipant = 3,
            allowMultipleVotesPerIdea = true,
            status = "OPEN",
            myVotesUsed = 1,
            myVotesRemaining = 2,
            myVotesByIdeaId = mapOf("i1" to 1)
        )
        override suspend fun active(roomId: String, includeLatestClosed: Boolean): VotePool? = activePool
        override suspend fun create(roomId: String, title: String, votesPerParticipant: Int, allowMultiple: Boolean): VotePool {
            mutatingCalls++; errorToThrow?.let { throw it }; return activePool!!
        }
        override suspend fun cast(roomId: String, poolId: String, ideaId: String): VotePool {
            mutatingCalls++; errorToThrow?.let { throw it }; return activePool!!
        }
        override suspend fun remove(roomId: String, poolId: String, ideaId: String): VotePool {
            mutatingCalls++; errorToThrow?.let { throw it }; return activePool!!
        }
        override suspend fun close(roomId: String, poolId: String): VotePool {
            mutatingCalls++; errorToThrow?.let { throw it }; return activePool!!.copy(status = "CLOSED")
        }
    }

    private class MatrixMediaRepo : MediaRepository {
        var mutatingCalls = 0
        var errorToThrow: Throwable? = null
        var initialBundle = RoomMediaBundle(
            ideaAttachmentsByIdeaId = mapOf("i1" to listOf(IdeaAttachment("att1", "r1", "i1", "m1", "image/jpeg", 100, 100, 1L, "sub", "Owner", null))),
            canvasImages = listOf(CanvasImage("img1", "r1", "m2", "image/jpeg", 100.0, 100.0, 120.0, 120.0, 120, 120, 1, 1L, "sub", "Owner", null))
        )
        override suspend fun upload(roomId: String, prepared: PreparedImage): MediaUploadResponse {
            mutatingCalls++; errorToThrow?.let { throw it }
            return MediaUploadResponse("m3", roomId, "/u", prepared.mime, prepared.width, prepared.height, prepared.bytes.size.toLong())
        }
        override suspend fun download(roomId: String, mediaId: String): ByteArray = ByteArray(0)
        override suspend fun bundle(roomId: String): RoomMediaBundle = initialBundle
        override suspend fun addAttachment(roomId: String, ideaId: String, upload: MediaUploadResponse): IdeaAttachment {
            mutatingCalls++; errorToThrow?.let { throw it }
            return IdeaAttachment("att2", roomId, ideaId, upload.mediaId, upload.contentType, upload.width, upload.height, 1L, "sub", "Owner", null)
        }
        override suspend fun deleteAttachment(roomId: String, ideaId: String, attachmentId: String) {
            mutatingCalls++; errorToThrow?.let { throw it }
        }
        override suspend fun addCanvasImage(roomId: String, mediaId: String, contentType: String, x: Int, y: Int, width: Int, height: Int, naturalWidth: Int, naturalHeight: Int, zIndex: Int): CanvasImage {
            mutatingCalls++; errorToThrow?.let { throw it }
            return CanvasImage("img2", roomId, mediaId, contentType, x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble(), naturalWidth, naturalHeight, zIndex, 1L, "sub", "Owner", null)
        }
        override suspend fun updateCanvasImage(roomId: String, imageId: String, x: Int, y: Int, width: Int, height: Int, zIndex: Int): CanvasImage {
            mutatingCalls++; errorToThrow?.let { throw it }
            return CanvasImage(imageId, roomId, "m2", "image/jpeg", x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble(), 120, 120, zIndex, 1L, "sub", "Owner", null)
        }
        override suspend fun deleteCanvasImage(roomId: String, imageId: String) {
            mutatingCalls++; errorToThrow?.let { throw it }
        }
    }

    private class MatrixPreparer : ImagePreparer {
        override suspend fun prepare(uriString: String): PrepareResult =
            PrepareResult.Ready(PreparedImage(byteArrayOf(1, 2, 3), "image/jpeg", 100, 100))
    }

    private class FakeAiRepo : AiRepository {
        override suspend fun me() = AiUserResponse("1", "PRO")
        override suspend fun usage() = AiUsageResponse("PRO", 50, 0, 50, "2026-12-01T00:00:00Z")
        override suspend fun generateIdeas(req: GenerateIdeasRequest) = AiResponse(GenerateIdeasResult(listOf(GeneratedIdeaItem("Gen", "Desc"))), AiMeta("m", "PRO"))
        override suspend fun improveIdea(req: ImproveIdeaRequest) = AiResponse(ImproveIdeaResult("Improved", "Text"), AiMeta("m", "PRO"))
        override suspend fun groupIdeas(req: GroupIdeasRequest) = AiResponse(GroupIdeasResult(emptyList()), AiMeta("m", "PRO"))
        override suspend fun actionPlan(req: ActionPlanRequest) = AiResponse(ActionPlanResult("P", emptyList()), AiMeta("m", "PRO"))
        override suspend fun findRisks(req: FindRisksRequest) = AiResponse(FindRisksResult(emptyList()), AiMeta("m", "PRO"))
        override suspend fun compareIdeas(req: CompareIdeasRequest) = AiResponse(CompareIdeasResult(emptyList()), AiMeta("m", "PRO"))
        override suspend fun summarizeSession(req: SummarizeSessionRequest) = AiResponse(SummarizeSessionResult("S"), AiMeta("m", "PRO"))
    }

    private fun httpError(status: Int, body: String): HttpException =
        HttpException(Response.error<Any>(status, body.toResponseBody("application/json".toMediaType())))

    @Before
    fun setUp() { Dispatchers.setMain(testDispatcher) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `all mutating methods in Tasks 29-34 make zero repo calls when canEdit is false`() = runTest {
        val owner = UserDto(id = 1L, username = "owner")
        val closedRoom = Room(id = "r1", name = "Room", invitationCode = "ABC123", owner = owner, closed = true)
        val roomRepo = MatrixRoomRepo(closedRoom)
        val ideaRepo = MatrixIdeaRepo()
        val poolRepo = MatrixVotePoolRepo()
        val mediaRepo = MatrixMediaRepo()

        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = MatrixCategoryRepo(),
            drawingRepository = MatrixDrawingRepo(),
            selfUserId = 1L,
            votePoolRepository = poolRepo,
            mediaRepository = mediaRepo,
            imagePreparer = MatrixPreparer()
        )
        advanceUntilIdle()

        val aiVm = AiViewModel(
            roomId = "r1",
            repo = FakeAiRepo(),
            ideasProvider = { vm.currentAiIdeas() },
            canEditProvider = { vm.permissions.value.canEdit },
            onAddIdea = { t, d -> vm.addIdeaFromAi(t, d) },
            onUpdateIdea = { id, t, txt -> vm.updateIdeaFromAi(id, t, txt) }
        )
        aiVm.open("i1")
        aiVm.improve()
        advanceUntilIdle()

        // Invoke every mutating method from Tasks 29-34 while canEdit == false
        val attachment = mediaRepo.initialBundle.ideaAttachmentsByIdeaId["i1"]!!.first()
        val canvasImage = mediaRepo.initialBundle.canvasImages.first()

        vm.toggleVote("i1")
        vm.votePoolHolder!!.start("New Pool", 3, true)
        vm.votePoolHolder!!.cast("i1")
        vm.votePoolHolder!!.remove("i1")
        vm.votePoolHolder!!.end()
        vm.roomMediaHolder!!.attach("i1", "content://img")
        vm.roomMediaHolder!!.delete(attachment)
        vm.roomMediaHolder!!.addCanvasImage("content://img")
        vm.roomMediaHolder!!.onImageDrop(canvasImage.id)
        vm.roomMediaHolder!!.deleteImage(canvasImage)
        aiVm.addGenerated(GeneratedIdeaItem("Gen", "Desc"))
        aiVm.applyImproved()
        aiVm.addImprovedAsNew()
        advanceUntilIdle()

        assertEquals(0, ideaRepo.mutatingCalls)
        assertEquals(0, poolRepo.mutatingCalls)
        assertEquals(0, mediaRepo.mutatingCalls)
    }

    @Test
    fun `409 or 403 no-code and ROOM_CLOSED refresh room once with no exit and show fallback when open`() = runTest {
        val noCode409 = """{"timestamp":"2026-11-29T15:57:32.658Z","status":409,"error":"Conflict","path":"/api/rooms/r1"}"""
        val noCode403 = """{"timestamp":"2026-11-29T15:57:32.658Z","status":403,"error":"Forbidden","path":"/api/rooms/r1"}"""
        val roomClosed409 = """{"error":"ROOM_CLOSED","message":"ROOM_CLOSED"}"""

        data class Case(val name: String, val error: HttpException, val action: (RoomViewModel) -> Unit, val readError: (RoomViewModel) -> String?)

        val owner = UserDto(id = 1L, username = "owner")
        val openRoom = Room(id = "r1", name = "Room", invitationCode = "ABC123", owner = owner, closed = false)

        val cases = listOf(
            Case("pool cast 409 no-code", httpError(409, noCode409), { it.votePoolHolder!!.cast("i1") }, { it.votePoolHolder!!.error.value }),
            Case("pool start 409 no-code", httpError(409, noCode409), { it.votePoolHolder!!.start("P", 3, true) }, { it.votePoolHolder!!.error.value }),
            Case("pool end 403 no-code", httpError(403, noCode403), { it.votePoolHolder!!.end() }, { it.votePoolHolder!!.error.value }),
            Case("attach 409 ROOM_CLOSED", httpError(409, roomClosed409), { it.roomMediaHolder!!.attach("i1", "content://x") }, { it.roomMediaHolder!!.error.value }),
            Case("addCanvasImage 409 no-code", httpError(409, noCode409), { it.roomMediaHolder!!.addCanvasImage("content://x") }, { it.roomMediaHolder!!.error.value }),
            Case("onImageDrop 409 no-code", httpError(409, noCode409), { it.roomMediaHolder!!.onImageDrop("img1") }, { it.roomMediaHolder!!.error.value }),
            Case("deleteImage 403 no-code", httpError(403, noCode403), {
                val img = it.roomMediaHolder!!.bundle.value.canvasImages.first()
                it.roomMediaHolder!!.deleteImage(img)
            }, { it.roomMediaHolder!!.error.value })
        )

        for (c in cases) {
            val roomRepo = MatrixRoomRepo(openRoom)
            val poolRepo = MatrixVotePoolRepo().apply { errorToThrow = c.error }
            val mediaRepo = MatrixMediaRepo().apply { errorToThrow = c.error }
            val vm = RoomViewModel(
                roomId = "r1",
                roomRepository = roomRepo,
                ideaRepository = MatrixIdeaRepo(),
                categoryRepository = MatrixCategoryRepo(),
                drawingRepository = MatrixDrawingRepo(),
                selfUserId = 1L,
                votePoolRepository = poolRepo,
                mediaRepository = mediaRepo,
                imagePreparer = MatrixPreparer()
            )
            advanceUntilIdle()
            roomRepo.getRoomCalls = 0

            c.action(vm)
            advanceUntilIdle()

            assertEquals("${c.name}: should refresh room once", 1, roomRepo.getRoomCalls)
            assertNull("${c.name}: must not emit exitMessage", vm.exitMessage.value)
            assertNotNull("${c.name}: should set transient fallback error when room is still open", c.readError(vm))
        }
    }
}
