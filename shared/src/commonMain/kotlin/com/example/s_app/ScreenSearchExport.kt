package com.example.s_app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.s_app.export.ExportFormat
import com.example.s_app.export.ExportResult
import com.example.s_app.export.PlatformReportExporter
import com.example.s_app.export.ReportTable

fun exportTableToExcel(table: ReportTable, fileNameStem: String): ExportResult =
    PlatformReportExporter.export(table, ExportFormat.Excel, fileNameStem)

fun exportFeedbackFromResult(result: ExportResult): AppFeedbackState =
    if (result.success) {
        successFeedback(
            message = buildString {
                append(result.message)
                result.filePath?.let { append("\n").append(it) }
            },
        )
    } else {
        errorFeedback(result.message)
    }

@Composable
fun ScreenSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        leadingIcon = { Text("⌕") },
        singleLine = true,
    )
}

@Composable
fun ScreenExcelExportButton(
    onClick: () -> Unit,
    label: String = "Экспорт Excel",
    enabled: Boolean = true,
) {
    OutlinedButton(onClick = onClick, enabled = enabled) {
        Text(label)
    }
}

@Composable
fun ScreenSearchExportRow(
    search: String,
    onSearchChange: (String) -> Unit,
    searchPlaceholder: String,
    onExport: () -> Unit,
    exportLabel: String = "Экспорт Excel",
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ScreenSearchField(
            value = search,
            onValueChange = onSearchChange,
            placeholder = searchPlaceholder,
            modifier = Modifier.weight(1f),
        )
        ScreenExcelExportButton(onClick = onExport, label = exportLabel)
    }
}
