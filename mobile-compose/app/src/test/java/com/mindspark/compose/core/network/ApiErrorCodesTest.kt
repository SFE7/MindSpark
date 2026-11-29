package com.mindspark.compose.core.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ApiErrorCodesTest {

    private fun httpException(status: Int, body: String, mediaType: String = "application/json"): HttpException {
        return HttpException(
            Response.error<String>(
                status,
                body.toResponseBody(mediaType.toMediaType())
            )
        )
    }

    private fun loadV2Fixture(name: String): String {
        val stream = javaClass.classLoader!!.getResourceAsStream("fixtures/v2/$name")
            ?: error("Missing fixture: fixtures/v2/$name")
        return stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun parsesRoomLimitReachedAndFields() {
        val body = loadV2Fixture("error_room_limit.json")
        assertEquals("ROOM_LIMIT_REACHED", apiErrorCode(httpException(403, body)))

        val parsed = apiErrorBody(httpException(403, body))
        assertEquals("ROOM_LIMIT_REACHED", parsed?.code)
        assertEquals(3, parsed?.current)
        assertEquals(3, parsed?.limit)
        assertEquals("Active room limit reached for your plan.", parsed?.message)
    }

    @Test
    fun parsesCodeFromMessageWhenErrorIsAbsentOrHumanReadable() {
        val statusOnlyMessage = httpException(409, """{"status":409,"message":"ROOM_CLOSED"}""")
        assertEquals("ROOM_CLOSED", apiErrorCode(statusOnlyMessage))

        val humanReadableError = httpException(409, """{"error":"Conflict","message":"ROOM_CLOSED"}""")
        assertEquals("ROOM_CLOSED", apiErrorCode(humanReadableError))
    }

    @Test
    fun returnsNullOnEmptyHtmlNullOrConsumedBody() {
        assertNull(apiErrorCode(httpException(500, "")))
        assertNull(apiErrorCode(httpException(502, "<html><body>Bad Gateway</body></html>", "text/html")))
        assertNull(apiErrorCode(IOException("offline")))
        assertNull(apiErrorBody(IOException("offline")))

        val consumed = httpException(409, """{"error":"ROOM_CLOSED"}""")
        // Consume the errorBody once
        consumed.response()?.errorBody()?.string()
        assertNull(apiErrorCode(consumed))
        assertNull(apiErrorBody(consumed))
    }

    @Test
    fun parsesPolarStatusFromPaymentNotCompletedFixture() {
        val body = loadV2Fixture("error_payment_not_completed.json")
        val ex = httpException(409, body)

        val parsed = apiErrorBody(ex)
        assertEquals("PAYMENT_NOT_COMPLETED", parsed?.code)
        assertEquals("open", parsed?.polarStatus)
    }

    @Test
    fun parsesVoteBudgetAndAiProviderBusyFixtures() {
        val voteEx = httpException(409, loadV2Fixture("error_vote_budget.json"))
        val voteBody = apiErrorBody(voteEx)
        assertEquals("VOTE_BUDGET_EXCEEDED", voteBody?.code)
        assertEquals(0, voteBody?.remaining)
        assertEquals(3, voteBody?.limit)

        val aiEx = httpException(503, loadV2Fixture("error_ai_provider_busy.json"))
        val aiBody = apiErrorBody(aiEx)
        assertEquals("PROVIDER_BUSY", aiBody?.code)
        assertEquals(60, aiBody?.retryAfterSeconds)
    }

    @Test
    fun isRoomStateErrorHandlesBothNoCodeSpringBodyAndRoomClosedCode() {
        // Shape 1: backend ResponseStatusException status-only body (no code)
        val backend409Body = loadV2Fixture("error_backend_409_no_code.json")
        assertNull(apiErrorCode(httpException(409, backend409Body)))
        assertTrue(isRoomStateError(httpException(409, backend409Body)))

        val roomClosed409Body = loadV2Fixture("error_room_closed_409.json")
        assertNull(apiErrorCode(httpException(409, roomClosed409Body)))
        assertTrue(isRoomStateError(httpException(409, roomClosed409Body)))

        val backend403Body = loadV2Fixture("error_backend_403_no_code.json")
        assertNull(apiErrorCode(httpException(403, backend403Body)))
        assertTrue(isRoomStateError(httpException(403, backend403Body)))

        // Shape 2: media-service explicit ROOM_CLOSED body
        val mediaRoomClosedBody = """{"error":"ROOM_CLOSED","message":"ROOM_CLOSED"}"""
        assertEquals("ROOM_CLOSED", apiErrorCode(httpException(409, mediaRoomClosedBody)))
        assertTrue(isRoomStateError(httpException(409, mediaRoomClosedBody)))

        // Plain 403 with empty body
        assertTrue(isRoomStateError(httpException(403, "")))
    }

    @Test
    fun isRoomStateErrorIsFalseForExplicitOtherCodesOtherStatusesAndIo() {
        assertFalse(isRoomStateError(httpException(403, loadV2Fixture("error_room_limit.json"))))
        assertFalse(isRoomStateError(httpException(409, loadV2Fixture("error_vote_budget.json"))))
        assertFalse(isRoomStateError(httpException(403, """{"error":"NOT_ROOM_MEMBER"}""")))
        assertFalse(isRoomStateError(httpException(500, """{"error":"INTERNAL_ERROR"}""")))
        assertFalse(isRoomStateError(httpException(500, "")))
        assertFalse(isRoomStateError(IOException("timeout")))
    }
}
