package com.example.s_app

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter

actual fun todayIsoDate(): String {
    val formatter = NSDateFormatter()
    formatter.dateFormat = "yyyy-MM-dd"
    return formatter.stringFromDate(NSDate()) ?: "2026-01-01"
}

actual fun currentEpochMs(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun isoWeekdayMonFirst(isoDate: String): Int {
    val formatter = NSDateFormatter()
    formatter.dateFormat = "yyyy-MM-dd"
    val date = formatter.dateFromString(isoDate) ?: return 1
    val calendar = platform.Foundation.NSCalendar.currentCalendar
    val weekday = calendar.component(platform.Foundation.NSCalendarUnitWeekday, fromDate = date).toInt()
    return if (weekday == 1) 7 else weekday - 1
}
