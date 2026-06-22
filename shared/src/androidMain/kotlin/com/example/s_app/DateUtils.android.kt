package com.example.s_app

import java.time.LocalDate

actual fun todayIsoDate(): String {
    val now = LocalDate.now()
    return "%04d-%02d-%02d".format(now.year, now.monthValue, now.dayOfMonth)
}

actual fun currentEpochMs(): Long = System.currentTimeMillis()

actual fun isoWeekdayMonFirst(isoDate: String): Int =
    LocalDate.parse(isoDate).dayOfWeek.value
