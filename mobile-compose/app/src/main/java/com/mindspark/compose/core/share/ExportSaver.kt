package com.mindspark.compose.core.share

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.mindspark.compose.features.sessions.logic.sanitizeFilename
import com.mindspark.compose.features.sessions.model.ExportedFile
import java.io.File

class ExportSaver(private val context: Context) {

    fun share(file: ExportedFile) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = sanitizeFilename(file.filename, "export")
        val target = File(dir, safeName)
        target.writeBytes(file.bytes)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            target
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = file.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share $safeName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
