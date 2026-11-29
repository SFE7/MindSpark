package com.mindspark.compose.features.ai

import com.mindspark.compose.features.ai.logic.AiErrorCode
import com.mindspark.compose.features.ai.logic.normalizeAiError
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

class AiErrorsTest {

    @Test
    fun mapsDailyLimitReachedFromFixture() {
        val ex = httpException(429, fixture("v2/error_ai_daily_limit.json"))
        val norm = normalizeAiError(ex)
        assertEquals(AiErrorCode.DAILY_LIMIT_REACHED, norm.code)
        assertEquals("Daily AI request limit reached. Resets at midnight UTC.", norm.message)
        assertFalse(norm.canRetry)
        assertNull(norm.retryAfterSeconds)
    }

    @Test
    fun mapsProviderBusyFromFixture() {
        val ex = httpException(429, fixture("v2/error_ai_provider_busy.json"))
        val norm = normalizeAiError(ex)
        assertEquals(AiErrorCode.PROVIDER_BUSY, norm.code)
        assertEquals(60, norm.retryAfterSeconds)
        assertTrue(norm.canRetry)
    }

    @Test
    fun mapsValidationBadModelUnavailableAndIoException() {
        val err400 = normalizeAiError(httpException(400, """{"error":"VALIDATION_ERROR","message":"Topic too long"}"""))
        assertEquals(AiErrorCode.VALIDATION_ERROR, err400.code)
        assertFalse(err400.canRetry)

        val err502 = normalizeAiError(httpException(502, """{"error":"BAD_MODEL_OUTPUT","message":"Bad JSON"}"""))
        assertEquals(AiErrorCode.BAD_MODEL_OUTPUT, err502.code)
        assertTrue(err502.canRetry)

        val err503 = normalizeAiError(httpException(503, """{"error":"AI_UNAVAILABLE","message":"Down"}"""))
        assertEquals(AiErrorCode.AI_UNAVAILABLE, err503.code)
        assertTrue(err503.canRetry)

        val errIo = normalizeAiError(IOException("timeout"))
        assertEquals(AiErrorCode.UNKNOWN_ERROR, errIo.code)
        assertTrue(errIo.canRetry)
    }

    private fun httpException(code: Int, body: String): HttpException =
        HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource("fixtures/$name")!!.readText()
}
