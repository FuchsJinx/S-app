package com.example.s_app.export

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

actual object PlatformReportExporter {

    actual fun export(table: ReportTable, format: ExportFormat, fileNameStem: String): ExportResult {
        return runCatching {
            val fileName = AndroidPublicDownloads.fileNameFor(format, fileNameStem)
            val mimeType = AndroidPublicDownloads.mimeTypeFor(format)
            val savedPath = AndroidPublicDownloads.saveFile(fileName, mimeType) { output ->
                when (format) {
                    ExportFormat.Excel -> writeCsv(table, output)
                    ExportFormat.Word -> writeWord(table, output)
                    ExportFormat.Pdf -> writePdf(table, output)
                }
            }
            val formatLabel = if (format == ExportFormat.Excel) "Excel (CSV)" else format.label
            ExportResult(
                success = true,
                filePath = savedPath,
                message = "Файл сохранён: $savedPath ($formatLabel)",
            )
        }.getOrElse { error ->
            ExportResult(
                success = false,
                filePath = null,
                message = error.message ?: "Не удалось выполнить экспорт",
            )
        }
    }

    private fun writeCsv(table: ReportTable, output: java.io.OutputStream) {
        val lines = buildList {
            add("\uFEFF${table.title}")
            if (table.subtitle.isNotBlank()) add(table.subtitle)
            add("Сформировано: ${nowFormatted()}")
            add("")
            add(table.headers.joinToString(";") { csvEscape(it) })
            table.rows.forEach { row ->
                add(row.joinToString(";") { csvEscape(it) })
            }
        }
        output.write(lines.joinToString("\n").toByteArray(Charsets.UTF_8))
    }

    private fun writeWord(table: ReportTable, output: java.io.OutputStream) {
        val html = buildString {
            append("<html><head><meta charset=\"utf-8\"></head><body>")
            append("<h2>").append(table.title).append("</h2>")
            if (table.subtitle.isNotBlank()) append("<p>").append(table.subtitle).append("</p>")
            append("<p><i>Сформировано: ").append(nowFormatted()).append("</i></p>")
            append("<table border=\"1\" cellspacing=\"0\" cellpadding=\"6\"><tr>")
            table.headers.forEach { append("<th>").append(it).append("</th>") }
            append("</tr>")
            table.rows.forEach { row ->
                append("<tr>")
                row.forEach { append("<td>").append(it).append("</td>") }
                append("</tr>")
            }
            append("</table></body></html>")
        }
        output.write(html.toByteArray(Charsets.UTF_8))
    }

    private fun writePdf(table: ReportTable, output: java.io.OutputStream) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val textPaint = Paint().apply {
            textSize = 11f
            isAntiAlias = true
        }
        val headerPaint = Paint().apply {
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        var y = 48f
        canvas.drawText(table.title, 40f, y, titlePaint)
        y += 24f
        if (table.subtitle.isNotBlank()) {
            canvas.drawText(table.subtitle, 40f, y, textPaint)
            y += 20f
        }
        canvas.drawText("Сформировано: ${nowFormatted()}", 40f, y, textPaint)
        y += 28f

        val colWidth = (515f / table.headers.size.coerceAtLeast(1))
        table.headers.forEachIndexed { index, header ->
            canvas.drawText(header, 40f + index * colWidth, y, headerPaint)
        }
        y += 18f

        table.rows.forEach { row ->
            if (y > 800f) return@forEach
            row.forEachIndexed { index, value ->
                val text = if (value.length > 28) value.take(25) + "…" else value
                canvas.drawText(text, 40f + index * colWidth, y, textPaint)
            }
            y += 16f
        }

        document.finishPage(page)
        val buffer = ByteArrayOutputStream()
        document.writeTo(buffer)
        document.close()
        output.write(buffer.toByteArray())
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(';') || escaped.contains('\n')) "\"$escaped\"" else escaped
    }

    private fun nowFormatted(): String =
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
}
