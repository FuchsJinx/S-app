package com.example.s_app.export

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.s_app.database.appContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

internal object AndroidPublicDownloads {

    fun saveFile(
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit,
    ): String {
        val context = appContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/S-app",
                )
            }
            val uri = context.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                values,
            ) ?: error("Не удалось создать файл в папке «Загрузки»")
            context.contentResolver.openOutputStream(uri)?.use(writer)
                ?: error("Не удалось записать файл в «Загрузки»")
            return "Загрузки/S-app/$fileName"
        }

        @Suppress("DEPRECATION")
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "S-app",
        )
        dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use(writer)
        return file.absolutePath
    }

    fun mimeTypeFor(format: ExportFormat): String = when (format) {
        ExportFormat.Excel -> "text/csv"
        ExportFormat.Word -> "application/msword"
        ExportFormat.Pdf -> "application/pdf"
    }

    fun fileNameFor(format: ExportFormat, fileNameStem: String): String = when (format) {
        ExportFormat.Excel -> "$fileNameStem.csv"
        else -> "$fileNameStem.${format.extension}"
    }
}
