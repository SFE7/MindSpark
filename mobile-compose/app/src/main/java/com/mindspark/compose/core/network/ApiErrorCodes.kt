package com.mindspark.compose.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import retrofit2.HttpException

private val UPPER_SNAKE = Regex("^[A-Z][A-Z0-9_]+$")

data class ApiErrorBody(
    val code: String?,
    val message: String?,
    val current: Int?,
    val limit: Int?,
    val remaining: Int?,
    val retryAfterSeconds: Int?,
    val polarStatus: String?
)

fun apiErrorCode(t: Throwable): String? = apiErrorBody(t)?.code

fun apiErrorBody(t: Throwable): ApiErrorBody? {
    val http = t as? HttpException ?: return null
    val raw = try {
        http.response()?.errorBody()?.string()
    } catch (_: Exception) {
        null
    } ?: return null
    if (raw.isBlank()) return null

    val obj = try {
        Json.parseToJsonElement(raw).jsonObject
    } catch (_: Exception) {
        return null
    }

    val errorField = obj.stringOrNull("error")
    val messageField = obj.stringOrNull("message")
    val code = when {
        errorField != null && UPPER_SNAKE.matches(errorField) -> errorField
        messageField != null && UPPER_SNAKE.matches(messageField) -> messageField
        else -> null
    }

    return ApiErrorBody(
        code = code,
        message = messageField,
        current = obj.intValueOrNull("current"),
        limit = obj.intValueOrNull("limit"),
        remaining = obj.intValueOrNull("remaining"),
        retryAfterSeconds = obj.intValueOrNull("retryAfterSeconds"),
        polarStatus = obj.stringOrNull("polarStatus")
    )
}

private fun JsonObject.stringOrNull(key: String): String? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return if (primitive.isString) primitive.content else null
}

private fun JsonObject.intValueOrNull(key: String): Int? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return primitive.intOrNull
}
