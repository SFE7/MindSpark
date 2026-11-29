package com.mindspark.compose.features.ai.logic

import com.mindspark.compose.core.network.apiErrorBody
import retrofit2.HttpException
import java.io.IOException

enum class AiErrorCode {
    VALIDATION_ERROR,
    DAILY_LIMIT_REACHED,
    PROVIDER_BUSY,
    AI_UNAVAILABLE,
    BAD_MODEL_OUTPUT,
    UNKNOWN_ERROR,
}

data class NormalizedAiError(
    val code: AiErrorCode,
    val message: String,
    val retryAfterSeconds: Int? = null,
    val canRetry: Boolean,
)

fun normalizeAiError(t: Throwable): NormalizedAiError {
    if (t is HttpException) {
        val body = apiErrorBody(t)
        val status = t.code()
        val backendCode = body?.code
        val backendMessage = body?.message?.takeIf { it.isNotBlank() }

        if (status == 400 || backendCode == "VALIDATION_ERROR") {
            return NormalizedAiError(
                code = AiErrorCode.VALIDATION_ERROR,
                message = backendMessage ?: "Invalid request parameters.",
                canRetry = false,
            )
        }
        if (status == 429) {
            if (backendCode == "DAILY_LIMIT_REACHED") {
                return NormalizedAiError(
                    code = AiErrorCode.DAILY_LIMIT_REACHED,
                    message = backendMessage ?: "Daily AI request limit reached. Resets at midnight UTC.",
                    canRetry = false,
                )
            }
            return NormalizedAiError(
                code = AiErrorCode.PROVIDER_BUSY,
                message = backendMessage ?: "The AI provider is currently busy. Please try again soon.",
                retryAfterSeconds = body?.retryAfterSeconds ?: 60,
                canRetry = true,
            )
        }
        if (status == 502 || backendCode == "BAD_MODEL_OUTPUT") {
            return NormalizedAiError(
                code = AiErrorCode.BAD_MODEL_OUTPUT,
                message = backendMessage ?: "The AI model returned an unparseable response. Please try again.",
                canRetry = true,
            )
        }
        if (status == 503 || backendCode == "AI_UNAVAILABLE") {
            return NormalizedAiError(
                code = AiErrorCode.AI_UNAVAILABLE,
                message = backendMessage ?: "The AI service is temporarily unavailable. Please try again later.",
                canRetry = true,
            )
        }
        return NormalizedAiError(
            code = AiErrorCode.UNKNOWN_ERROR,
            message = backendMessage ?: t.message() ?: "An unexpected error occurred while processing your AI request.",
            canRetry = true,
        )
    }
    if (t is IOException) {
        return NormalizedAiError(
            code = AiErrorCode.UNKNOWN_ERROR,
            message = "Connection error. Please check your network and try again.",
            canRetry = true,
        )
    }
    return NormalizedAiError(
        code = AiErrorCode.UNKNOWN_ERROR,
        message = t.message?.takeIf { it.isNotBlank() } ?: "An unexpected error occurred.",
        canRetry = true,
    )
}
