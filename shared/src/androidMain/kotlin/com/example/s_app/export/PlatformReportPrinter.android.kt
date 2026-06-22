package com.example.s_app.export

actual object PlatformReportPrinter {
    actual fun print(filePath: String): PrintResult =
        PrintResult(false, "Печать отчётов на Android пока не поддерживается")
}
