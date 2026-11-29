package com.mindspark.compose.features.votepool

import com.mindspark.compose.features.votepool.data.VotePoolRepository
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.features.votepool.ui.VotePoolHolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class VotePoolHolderTest {

    private class FakeVotePoolRepo : VotePoolRepository {
        var activeCalls = 0
        var castCalls = 0
        var closeCalls = 0
        var pool: VotePool? = VotePool(
            id = "p1",
            roomId = "r1",
            title = "Priorities",
            votesPerParticipant = 3,
            allowMultipleVotesPerIdea = true,
            status = "OPEN",
            myVotesUsed = 0,
            myVotesRemaining = 3
        )
        var gate: CompletableDeferred<Unit>? = null
        var nextCastError: Throwable? = null
        var nextCreateError: Throwable? = null

        override suspend fun active(roomId: String, includeLatestClosed: Boolean): VotePool? {
            activeCalls++
            gate?.await()
            return pool
        }

        override suspend fun create(
            roomId: String,
            title: String,
            votesPerParticipant: Int,
            allowMultiple: Boolean
        ): VotePool {
            nextCreateError?.let { throw it }
            return pool!!
        }

        override suspend fun cast(roomId: String, poolId: String, ideaId: String): VotePool {
            castCalls++
            nextCastError?.let { throw it }
            return pool!!
        }

        override suspend fun remove(roomId: String, poolId: String, ideaId: String): VotePool {
            return pool!!
        }

        override suspend fun close(roomId: String, poolId: String): VotePool {
            closeCalls++
            return pool!!.copy(status = "CLOSED")
        }
    }

    private fun httpException(code: Int, jsonBody: String): HttpException {
        return HttpException(
            Response.error<Any>(
                code,
                jsonBody.toResponseBody("application/json".toMediaType())
            )
        )
    }

    @Test
    fun `five rapid onPoolEvent calls coalesce into at most 2 active calls`() = runTest {
        val repo = FakeVotePoolRepo()
        val gate = CompletableDeferred<Unit>()
        repo.gate = gate

        val holder = VotePoolHolder(
            roomId = "r1",
            scope = this,
            repo = repo,
            canEditProvider = { true },
            isOwnerProvider = { true },
            refreshRoom = { true }
        )

        repeat(5) { holder.onPoolEvent() }
        repo.gate = null
        gate.complete(Unit)
        testScheduler.advanceUntilIdle()
        org.junit.Assert.assertTrue(repo.activeCalls in 1..2)
    }

    @Test
    fun `cast on 409 VOTE_BUDGET_EXCEEDED sets message and reloads`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val repo = FakeVotePoolRepo()
        val holder = VotePoolHolder(
            roomId = "r1",
            scope = scope,
            repo = repo,
            canEditProvider = { true },
            isOwnerProvider = { false },
            refreshRoom = { true }
        )
        holder.load()
        scope.advanceUntilIdle()
        repo.activeCalls = 0

        repo.nextCastError = httpException(409, """{"error":"VOTE_BUDGET_EXCEEDED","remaining":0,"limit":3}""")
        holder.cast("idea-1")
        scope.advanceUntilIdle()

        assertEquals("You have used all your pool votes.", holder.error.value)
        assertEquals(1, repo.activeCalls)
    }

    @Test
    fun `cast on 409 without code refreshes room first and shows fallback when room open`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val repo = FakeVotePoolRepo()
        var refreshCalls = 0
        val holder = VotePoolHolder(
            roomId = "r1",
            scope = scope,
            repo = repo,
            canEditProvider = { true },
            isOwnerProvider = { false },
            refreshRoom = {
                refreshCalls++
                true
            }
        )
        holder.load()
        scope.advanceUntilIdle()
        repo.activeCalls = 0

        repo.nextCastError = httpException(409, """{"timestamp":"2026-11-29T15:57:32Z","status":409,"error":"Conflict","path":"/x"}""")
        holder.cast("idea-1")
        scope.advanceUntilIdle()

        assertEquals(1, refreshCalls)
        assertEquals("The vote pool changed, so it was reloaded.", holder.error.value)
        assertEquals(1, repo.activeCalls)
    }

    @Test
    fun `cast on 409 without code with refreshRoom false sets no pool error`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val repo = FakeVotePoolRepo()
        var refreshCalls = 0
        val holder = VotePoolHolder(
            roomId = "r1",
            scope = scope,
            repo = repo,
            canEditProvider = { true },
            isOwnerProvider = { false },
            refreshRoom = {
                refreshCalls++
                false
            }
        )
        holder.load()
        scope.advanceUntilIdle()
        repo.activeCalls = 0

        repo.nextCastError = httpException(409, """{"status":409,"error":"Conflict"}""")
        holder.cast("idea-1")
        scope.advanceUntilIdle()

        assertEquals(1, refreshCalls)
        assertNull(holder.error.value)
        assertEquals(0, repo.activeCalls)
    }

    @Test
    fun `cast when canEdit false makes no request`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val repo = FakeVotePoolRepo()
        val holder = VotePoolHolder(
            roomId = "r1",
            scope = scope,
            repo = repo,
            canEditProvider = { false },
            isOwnerProvider = { true },
            refreshRoom = { true }
        )
        holder.load()
        scope.advanceUntilIdle()

        holder.cast("idea-1")
        scope.advanceUntilIdle()

        assertEquals(0, repo.castCalls)
    }

    @Test
    fun `end by non-owner does nothing`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val repo = FakeVotePoolRepo()
        val holder = VotePoolHolder(
            roomId = "r1",
            scope = scope,
            repo = repo,
            canEditProvider = { true },
            isOwnerProvider = { false },
            refreshRoom = { true }
        )
        holder.load()
        scope.advanceUntilIdle()

        holder.end()
        scope.advanceUntilIdle()

        assertEquals(0, repo.closeCalls)
    }
}
