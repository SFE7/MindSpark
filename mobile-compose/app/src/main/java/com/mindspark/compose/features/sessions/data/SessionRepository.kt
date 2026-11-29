package com.mindspark.compose.features.sessions.data

import com.mindspark.compose.features.sessions.logic.filenameFromContentDisposition
import com.mindspark.compose.features.sessions.model.CreateSnapshotRequest
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.features.sessions.model.ExportedFile
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail
import com.mindspark.compose.features.sessions.model.SessionSnapshotSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response

class SessionRepository(private val api: SessionApi) {

    suspend fun list(roomId: String?, q: String?): List<SessionSnapshotSummary> {
        val cleanRoomId = roomId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanQ = q?.trim()?.takeIf { it.isNotEmpty() }
        return api.list(cleanRoomId, cleanQ)
    }

    suspend fun get(id: String): SessionSnapshotDetail = api.get(id)

    suspend fun save(request: CreateSnapshotRequest): SessionSnapshotDetail = api.save(request)

    suspend fun delete(id: String) {
        val response = api.delete(id)
        if (!response.isSuccessful) {
            throw HttpException(response)
        }
    }

    suspend fun exportSnapshot(id: String, format: ExportFormat): ExportedFile {
        return readExportResponse(
            response = api.exportSnapshot(id, format.apiValue),
            fallbackName = "session-$id.${format.extension}",
            mimeType = format.mimeType
        )
    }

    suspend fun exportLiveRoom(roomId: String, format: ExportFormat): ExportedFile {
        return readExportResponse(
            response = api.exportLiveRoom(roomId, format.apiValue),
            fallbackName = "room-$roomId.${format.extension}",
            mimeType = format.mimeType
        )
    }

    private suspend fun readExportResponse(
        response: Response<ResponseBody>,
        fallbackName: String,
        mimeType: String
    ): ExportedFile {
        if (!response.isSuccessful) {
            throw HttpException(response)
        }
        val body = response.body() ?: error("Empty export response")
        val header = response.headers()["Content-Disposition"]
        val filename = filenameFromContentDisposition(header, fallbackName)
        val bytes = withContext(Dispatchers.IO) {
            body.use { it.bytes() }
        }
        return ExportedFile(filename = filename, bytes = bytes, mimeType = mimeType)
    }
}
