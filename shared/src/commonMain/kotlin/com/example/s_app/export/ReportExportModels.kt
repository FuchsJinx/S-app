package com.example.s_app.export

enum class ExportFormat(val extension: String, val label: String) {
    Excel("xlsx", "Excel"),
    Word("docx", "Word"),
    Pdf("pdf", "PDF"),
}

enum class ReportTableStyle {
    Default,
    ScheduleGrid,
    Replacements,
}

enum class AnalyticsExportKind(val filePrefix: String, val title: String) {
    ClassPerformance("Отчет_1_Успеваемость_по_классам", "Отчёт 1 — Успеваемость по классам"),
    TeacherLoad("Отчет_2_Нагрузка_учителей", "Отчёт 2 — Нагрузка учителей"),
    ClassDetail("Отчет_3_Детализация_по_классам", "Отчёт 3 — Детализация по классам"),
    AbsenceRisk("Отчет_4_Риск_пропусков", "Отчёт 4 — Риск пропусков по классам"),
    TeacherMultiSubject("Отчет_5_Многопредметность_учителей", "Отчёт 5 — Многопредметность учителей"),
}

data class ReportTable(
    val title: String,
    val subtitle: String = "",
    val headers: List<String>,
    val rows: List<List<String>>,
    val style: ReportTableStyle = ReportTableStyle.Default,
)

data class ExportResult(
    val success: Boolean,
    val filePath: String?,
    val message: String,
)

data class PrintResult(
    val success: Boolean,
    val message: String,
)

expect object PlatformReportExporter {
    fun export(table: ReportTable, format: ExportFormat, fileNameStem: String): ExportResult
}

expect object PlatformReportPrinter {
    fun print(filePath: String): PrintResult
}
