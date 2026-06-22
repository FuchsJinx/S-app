package com.example.s_app.export

import com.lowagie.text.Document
import com.lowagie.text.Element
import com.lowagie.text.Font
import com.lowagie.text.PageSize
import com.lowagie.text.Paragraph
import com.lowagie.text.Phrase
import com.lowagie.text.pdf.BaseFont
import com.lowagie.text.pdf.PdfPCell
import com.lowagie.text.pdf.PdfPTable
import com.lowagie.text.pdf.PdfWriter
import org.apache.poi.ss.usermodel.BorderStyle
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.usermodel.VerticalAlignment
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.usermodel.XSSFCellStyle
import org.apache.poi.xssf.usermodel.XSSFColor
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.ParagraphAlignment
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFTableCell
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder
import java.awt.Color
import java.io.File
import java.io.FileOutputStream
import java.math.BigInteger
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

actual object PlatformReportExporter {

    actual fun export(table: ReportTable, format: ExportFormat, fileNameStem: String): ExportResult {
        return runCatching {
            val dir = exportsDirectory()
            dir.mkdirs()
            val file = File(dir, "$fileNameStem.${format.extension}")
            when (format) {
                ExportFormat.Excel -> writeExcel(table, file)
                ExportFormat.Word -> writeWord(table, file)
                ExportFormat.Pdf -> writePdf(table, file)
            }
            ExportResult(
                success = true,
                filePath = file.absolutePath,
                message = "Данные успешно экспортированы в ${format.label}",
            )
        }.getOrElse { error ->
            ExportResult(
                success = false,
                filePath = null,
                message = error.message ?: "Не удалось выполнить экспорт",
            )
        }
    }

    private fun exportsDirectory(): File {
        val home = System.getProperty("user.home")
        val downloads = File(home, "Downloads")
        return if (downloads.isDirectory) {
            File(downloads, "S-app-reports")
        } else {
            File(home, ".s-app/exports")
        }
    }

    private fun writeExcel(table: ReportTable, file: File) {
        when (table.style) {
            ReportTableStyle.ScheduleGrid -> writeStyledScheduleExcel(table, file)
            ReportTableStyle.Replacements -> writeStyledReplacementsExcel(table, file)
            ReportTableStyle.Default -> writeDefaultExcel(table, file)
        }
    }

    private fun writeDefaultExcel(table: ReportTable, file: File) {
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet("Отчёт")
            val styles = ExcelStyles(workbook)
            var rowIndex = 0
            sheet.createRow(rowIndex++).createCell(0).apply {
                setCellValue(table.title)
                cellStyle = styles.title
            }
            if (table.subtitle.isNotBlank()) {
                sheet.createRow(rowIndex++).createCell(0).apply {
                    setCellValue(table.subtitle)
                    cellStyle = styles.subtitle
                }
            }
            sheet.createRow(rowIndex++).createCell(0).apply {
                setCellValue("Сформировано: ${nowFormatted()}")
                cellStyle = styles.meta
            }
            rowIndex++

            val headerRow = sheet.createRow(rowIndex++)
            table.headers.forEachIndexed { index, header ->
                headerRow.createCell(index).apply {
                    setCellValue(header)
                    cellStyle = styles.header
                }
            }
            table.rows.forEachIndexed { dataIndex, values ->
                val row = sheet.createRow(rowIndex++)
                values.forEachIndexed { index, value ->
                    row.createCell(index).apply {
                        setCellValue(value)
                        cellStyle = if (dataIndex % 2 == 0) styles.body else styles.bodyAlt
                    }
                }
            }
            autoSizeColumns(sheet, table.headers.size)
            FileOutputStream(file).use { workbook.write(it) }
        }
    }

    private fun writeStyledScheduleExcel(table: ReportTable, file: File) {
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet("Расписание")
            val styles = ExcelStyles(workbook)
            var rowIndex = 0

            val titleRow = sheet.createRow(rowIndex++)
            titleRow.createCell(0).apply {
                setCellValue(table.title)
                cellStyle = styles.titleLarge
            }
            sheet.addMergedRegion(CellRangeAddress(0, 0, 0, table.headers.lastIndex.coerceAtLeast(0)))

            if (table.subtitle.isNotBlank()) {
                val subtitleRow = sheet.createRow(rowIndex++)
                subtitleRow.createCell(0).apply {
                    setCellValue(table.subtitle)
                    cellStyle = styles.subtitle
                }
                sheet.addMergedRegion(CellRangeAddress(1, 1, 0, table.headers.lastIndex.coerceAtLeast(0)))
            }

            val metaRow = sheet.createRow(rowIndex++)
            metaRow.createCell(0).apply {
                setCellValue("Сформировано: ${nowFormatted()}")
                cellStyle = styles.meta
            }
            sheet.addMergedRegion(CellRangeAddress(metaRow.rowNum, metaRow.rowNum, 0, table.headers.lastIndex.coerceAtLeast(0)))
            rowIndex++

            val headerRow = sheet.createRow(rowIndex++)
            table.headers.forEachIndexed { index, header ->
                headerRow.createCell(index).apply {
                    setCellValue(header)
                    cellStyle = styles.scheduleHeader
                }
            }

            var currentDay = ""
            var dayStripe = false
            table.rows.forEach { values ->
                val day = values.firstOrNull().orEmpty()
                if (day.isNotBlank() && day != currentDay) {
                    currentDay = day
                    dayStripe = !dayStripe
                }
                val row = sheet.createRow(rowIndex++)
                values.forEachIndexed { index, value ->
                    row.createCell(index).apply {
                        setCellValue(value)
                        cellStyle = when {
                            index == 0 -> if (dayStripe) styles.dayCellAlt else styles.dayCell
                            index <= 2 -> if (dayStripe) styles.bodyAlt else styles.body
                            else -> if (dayStripe) styles.lessonCellAlt else styles.lessonCell
                        }
                    }
                }
            }

            autoSizeColumns(sheet, table.headers.size)
            sheet.setColumnWidth(0, 14 * 256)
            sheet.setColumnWidth(1, 8 * 256)
            sheet.setColumnWidth(2, 14 * 256)
            FileOutputStream(file).use { workbook.write(it) }
        }
    }

    private fun writeStyledReplacementsExcel(table: ReportTable, file: File) {
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet("Замены")
            val styles = ExcelStyles(workbook)
            var rowIndex = 0

            sheet.createRow(rowIndex++).createCell(0).apply {
                setCellValue(table.title)
                cellStyle = styles.titleLarge
            }
            sheet.addMergedRegion(CellRangeAddress(0, 0, 0, table.headers.lastIndex.coerceAtLeast(0)))

            if (table.subtitle.isNotBlank()) {
                sheet.createRow(rowIndex++).createCell(0).apply {
                    setCellValue(table.subtitle)
                    cellStyle = styles.subtitle
                }
                sheet.addMergedRegion(CellRangeAddress(1, 1, 0, table.headers.lastIndex.coerceAtLeast(0)))
            }

            sheet.createRow(rowIndex++).createCell(0).apply {
                setCellValue("Сформировано: ${nowFormatted()}")
                cellStyle = styles.meta
            }
            rowIndex++

            val headerRow = sheet.createRow(rowIndex++)
            table.headers.forEachIndexed { index, header ->
                headerRow.createCell(index).apply {
                    setCellValue(header)
                    cellStyle = styles.replacementHeader
                }
            }

            table.rows.forEachIndexed { dataIndex, values ->
                val row = sheet.createRow(rowIndex++)
                values.forEachIndexed { index, value ->
                    row.createCell(index).apply {
                        setCellValue(value)
                        cellStyle = when (index) {
                            2 -> if (dataIndex % 2 == 0) styles.replacedCell else styles.replacedCellAlt
                            3 -> if (dataIndex % 2 == 0) styles.replacementCell else styles.replacementCellAlt
                            else -> if (dataIndex % 2 == 0) styles.body else styles.bodyAlt
                        }
                    }
                }
            }

            autoSizeColumns(sheet, table.headers.size)
            FileOutputStream(file).use { workbook.write(it) }
        }
    }

    private fun writeWord(table: ReportTable, file: File) {
        XWPFDocument().use { document ->
            val title = document.createParagraph().apply {
                alignment = ParagraphAlignment.CENTER
            }
            title.createRun().apply {
                setText(table.title)
                isBold = true
                fontSize = 16
                fontFamily = "Calibri"
            }

            if (table.subtitle.isNotBlank()) {
                document.createParagraph().apply {
                    alignment = ParagraphAlignment.CENTER
                    createRun().apply {
                        setText(table.subtitle)
                        fontSize = 12
                        fontFamily = "Calibri"
                        color = "5B6B82"
                    }
                }
            }

            document.createParagraph().apply {
                alignment = ParagraphAlignment.RIGHT
                createRun().apply {
                    setText("Сформировано: ${nowFormatted()}")
                    fontSize = 10
                    fontFamily = "Calibri"
                    isItalic = true
                    color = "8A97A8"
                }
            }

            document.createParagraph()

            val wordTable = document.createTable(table.rows.size + 1, table.headers.size)
            wordTable.width = 5000

            table.headers.forEachIndexed { index, header ->
                val cell = wordTable.getRow(0).getCell(index)
                styleWordHeaderCell(cell, header)
            }

            table.rows.forEachIndexed { rowIndex, values ->
                val row = wordTable.getRow(rowIndex + 1)
                values.forEachIndexed { colIndex, value ->
                    styleWordBodyCell(row.getCell(colIndex), value, rowIndex % 2 == 1)
                }
            }

            FileOutputStream(file).use { document.write(it) }
        }
    }

    private fun styleWordHeaderCell(cell: XWPFTableCell, text: String) {
        cell.removeParagraph(0)
        cell.setColor("2F6FED")
        cell.verticalAlignment = XWPFTableCell.XWPFVertAlign.CENTER
        cell.paragraphs.firstOrNull()?.let { cell.removeParagraph(0) }
        val paragraph = cell.addParagraph().apply { alignment = ParagraphAlignment.CENTER }
        paragraph.createRun().apply {
            setText(text)
            isBold = true
            fontSize = 10
            fontFamily = "Calibri"
            color = "FFFFFF"
        }
        cell.setVerticalAlignment(XWPFTableCell.XWPFVertAlign.CENTER)
        applyWordCellBorders(cell)
    }

    private fun styleWordBodyCell(cell: XWPFTableCell, text: String, alternate: Boolean) {
        cell.removeParagraph(0)
        if (alternate) cell.setColor("F4F8FF")
        cell.verticalAlignment = XWPFTableCell.XWPFVertAlign.CENTER
        val paragraph = cell.addParagraph()
        paragraph.createRun().apply {
            setText(text)
            fontSize = 10
            fontFamily = "Calibri"
        }
        applyWordCellBorders(cell)
    }

    private fun applyWordCellBorders(cell: XWPFTableCell) {
        val tcPr = cell.ctTc.addNewTcPr()
        val borders = tcPr.addNewTcBorders()
        listOf("top", "bottom", "left", "right").forEach { side ->
            val border = when (side) {
                "top" -> borders.addNewTop()
                "bottom" -> borders.addNewBottom()
                "left" -> borders.addNewLeft()
                else -> borders.addNewRight()
            }
            border.`val` = STBorder.SINGLE
            border.sz = BigInteger.valueOf(4)
            border.color = "D8E2EE"
        }
    }

    private fun writePdf(table: ReportTable, file: File) {
        val font = resolvePdfFont()
        val titleFont = Font(font, 14f, Font.BOLD)
        val bodyFont = Font(font, 10f, Font.NORMAL)
        val headerFont = Font(font, 10f, Font.BOLD)

        Document(PageSize.A4, 36f, 36f, 36f, 36f).use { document ->
            PdfWriter.getInstance(document, FileOutputStream(file))
            document.open()
            document.add(Paragraph(table.title, titleFont))
            if (table.subtitle.isNotBlank()) {
                document.add(Paragraph(table.subtitle, bodyFont))
            }
            document.add(
                Paragraph(
                    "Сформировано: ${nowFormatted()}",
                    bodyFont,
                ),
            )
            document.add(Paragraph(" ", bodyFont))

            val pdfTable = PdfPTable(table.headers.size).apply { widthPercentage = 100f }
            table.headers.forEach { header ->
                pdfTable.addCell(PdfPCell(Phrase(header, headerFont)).apply {
                    horizontalAlignment = Element.ALIGN_CENTER
                })
            }
            table.rows.forEach { row ->
                row.forEach { value ->
                    pdfTable.addCell(PdfPCell(Phrase(value, bodyFont)))
                }
            }
            document.add(pdfTable)
        }
    }

    private fun autoSizeColumns(sheet: org.apache.poi.ss.usermodel.Sheet, count: Int) {
        repeat(count) { index ->
            sheet.autoSizeColumn(index)
            val width = sheet.getColumnWidth(index)
            sheet.setColumnWidth(index, (width + 512).coerceAtMost(256 * 60))
        }
    }

    private fun nowFormatted(): String =
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))

    private fun resolvePdfFont(): BaseFont {
        val candidates = listOfNotNull(
            System.getenv("WINDIR")?.let { "$it\\Fonts\\arial.ttf" },
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
            "/System/Library/Fonts/Supplemental/Arial.ttf",
        )
        for (path in candidates) {
            if (File(path).exists()) {
                return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED)
            }
        }
        error("Не найден системный шрифт для PDF (Arial/DejaVu)")
    }

    private class ExcelStyles(workbook: XSSFWorkbook) {
        val title = styled(workbook, bold = true, size = 14, rgb = Color(47, 111, 237))
        val titleLarge = styled(workbook, bold = true, size = 16, rgb = Color(47, 111, 237))
        val subtitle = styled(workbook, size = 12, rgb = Color(91, 107, 130))
        val meta = styled(workbook, size = 10, rgb = Color(138, 151, 168), italic = true)
        val header = headerStyle(workbook, Color(47, 111, 237), Color.WHITE)
        val scheduleHeader = headerStyle(workbook, Color(47, 111, 237), Color.WHITE)
        val replacementHeader = headerStyle(workbook, Color(31, 157, 85), Color.WHITE)
        val body = bordered(workbook, Color.WHITE)
        val bodyAlt = bordered(workbook, Color(244, 248, 255))
        val dayCell = bordered(workbook, Color(232, 241, 255), bold = true)
        val dayCellAlt = bordered(workbook, Color(219, 232, 255), bold = true)
        val lessonCell = bordered(workbook, Color(255, 255, 255), wrap = true)
        val lessonCellAlt = bordered(workbook, Color(248, 251, 255), wrap = true)
        val replacedCell = bordered(workbook, Color(255, 243, 224), wrap = true)
        val replacedCellAlt = bordered(workbook, Color(255, 236, 204), wrap = true)
        val replacementCell = bordered(workbook, Color(232, 248, 236), wrap = true)
        val replacementCellAlt = bordered(workbook, Color(214, 241, 221), wrap = true)

        private fun styled(
            workbook: XSSFWorkbook,
            bold: Boolean = false,
            size: Int = 11,
            rgb: Color,
            italic: Boolean = false,
        ): XSSFCellStyle = workbook.createCellStyle().apply {
            val font = workbook.createFont().apply {
                this.bold = bold
                this.italic = italic
                fontHeightInPoints = size.toShort()
                setColor(XSSFColor(rgb, null))
            }
            setFont(font)
        }

        private fun headerStyle(workbook: XSSFWorkbook, bg: Color, fg: Color): XSSFCellStyle =
            workbook.createCellStyle().apply {
                val font = workbook.createFont().apply {
                    bold = true
                    fontHeightInPoints = 11
                    setColor(XSSFColor(fg, null))
                }
                setFont(font)
                setFillForegroundColor(XSSFColor(bg, null))
                fillPattern = FillPatternType.SOLID_FOREGROUND
                alignment = HorizontalAlignment.CENTER
                verticalAlignment = VerticalAlignment.CENTER
                setAllBorders(this)
            }

        private fun bordered(
            workbook: XSSFWorkbook,
            bg: Color,
            bold: Boolean = false,
            wrap: Boolean = false,
        ): XSSFCellStyle = workbook.createCellStyle().apply {
            val font = workbook.createFont().apply {
                this.bold = bold
                fontHeightInPoints = 10
            }
            setFont(font)
            setFillForegroundColor(XSSFColor(bg, null))
            fillPattern = FillPatternType.SOLID_FOREGROUND
            wrapText = wrap
            verticalAlignment = VerticalAlignment.TOP
            setAllBorders(this)
        }

        private fun setAllBorders(style: XSSFCellStyle) {
            style.borderTop = BorderStyle.THIN
            style.borderBottom = BorderStyle.THIN
            style.borderLeft = BorderStyle.THIN
            style.borderRight = BorderStyle.THIN
            style.topBorderColor = IndexedColors.GREY_25_PERCENT.index
            style.bottomBorderColor = IndexedColors.GREY_25_PERCENT.index
            style.leftBorderColor = IndexedColors.GREY_25_PERCENT.index
            style.rightBorderColor = IndexedColors.GREY_25_PERCENT.index
        }
    }
}

private inline fun Document.use(block: (Document) -> Unit) {
    try {
        block(this)
    } finally {
        close()
    }
}
