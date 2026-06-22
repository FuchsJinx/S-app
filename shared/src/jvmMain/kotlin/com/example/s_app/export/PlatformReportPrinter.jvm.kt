package com.example.s_app.export

import java.awt.Desktop
import java.io.File

actual object PlatformReportPrinter {
    actual fun print(filePath: String): PrintResult = runCatching {
        val file = File(filePath)
        if (!file.exists()) {
            return PrintResult(false, "Файл для печати не найден")
        }
        if (!Desktop.isDesktopSupported()) {
            return PrintResult(false, "Печать на этой платформе не поддерживается")
        }
        val desktop = Desktop.getDesktop()
        if (!desktop.isSupported(Desktop.Action.PRINT)) {
            return PrintResult(false, "Операция печати не поддерживается системой")
        }
        desktop.print(file)
        PrintResult(true, "Файл отправлен на печать")
    }.getOrElse { error ->
        PrintResult(false, error.message ?: "Не удалось отправить файл на печать")
    }
}
