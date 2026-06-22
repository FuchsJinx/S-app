package com.example.s_app.export

actual object PlatformReportExporter {
    actual fun export(table: ReportTable, format: ExportFormat, fileNameStem: String): ExportResult =
        ExportResult(
            success = false,
            filePath = null,
            message = "Экспорт отчётов на данной платформе пока не поддерживается",
        )
}
