package com.example.s_app

expect fun todayIsoDate(): String

expect fun currentEpochMs(): Long

fun isFutureDate(isoDate: String): Boolean = isoDate > todayIsoDate()

fun isLessonDateEditable(isoDate: String, scheduledWeekdays: Set<Int>): Boolean =
    !isFutureDate(isoDate) && isoWeekdayMonFirst(isoDate) in scheduledWeekdays

fun isoDateFromParts(year: Int, month: Int, day: Int): String =
    "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

fun monthYearFromIso(isoDate: String): Pair<Int, Int> {
    val parts = isoDate.split("-").map { it.toInt() }
    return parts[1] to parts[0]
}

fun shiftMonthYear(month: Int, year: Int, offset: Int): Pair<Int, Int> {
    var m = month + offset
    var y = year
    while (m > 12) {
        m -= 12
        y += 1
    }
    while (m < 1) {
        m += 12
        y -= 1
    }
    return m to y
}

fun daysInMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
    else -> 30
}

private val monthNamesRu = listOf(
    1 to "января", 2 to "февраля", 3 to "марта", 4 to "апреля",
    5 to "мая", 6 to "июня", 7 to "июля", 8 to "августа",
    9 to "сентября", 10 to "октября", 11 to "ноября", 12 to "декабря",
)

private val monthTitlesRu = listOf(
    1 to "Январь", 2 to "Февраль", 3 to "Март", 4 to "Апрель",
    5 to "Май", 6 to "Июнь", 7 to "Июль", 8 to "Август",
    9 to "Сентябрь", 10 to "Октябрь", 11 to "Ноябрь", 12 to "Декабрь",
)

fun formatDateRu(isoDate: String): String {
    val parts = isoDate.split("-")
    if (parts.size != 3) return isoDate
    val day = parts[2].trimStart('0').ifEmpty { "0" }
    val month = monthNamesRu.getOrNull(parts[1].toInt() - 1)?.second ?: parts[1]
    val year = parts[0]
    return if (year == todayIsoDate().substringBefore("-")) {
        "$day $month"
    } else {
        "$day $month $year"
    }
}

fun formatMonthYearTitle(month: Int, year: Int): String {
    val title = monthTitlesRu.firstOrNull { it.first == month }?.second ?: month.toString()
    return "$title $year"
}

fun monthTitleRu(month: Int): String =
    monthTitlesRu.firstOrNull { it.first == month }?.second ?: month.toString()

fun normalizePhoneDigits(phone: String): String = phone.filter { it.isDigit() }

fun phonesMatch(parentPhone: String, studentParentPhone: String): Boolean {
    val a = normalizePhoneDigits(parentPhone)
    val b = normalizePhoneDigits(studentParentPhone)
    if (a.isEmpty() || b.isEmpty()) return false
    if (a == b) return true
    val tailLen = minOf(a.length, b.length, 10)
    return a.takeLast(tailLen) == b.takeLast(tailLen)
}

/** Маска +7 (999) 123-45-67 */
fun formatPhoneRuMask(input: String): String {
    val digits = normalizePhoneDigits(input)
    val local = when {
        digits.startsWith("8") && digits.length > 1 -> digits.drop(1)
        digits.startsWith("7") && digits.length > 1 -> digits.drop(1)
        else -> digits
    }.take(10)
    if (local.isEmpty()) return if (digits.isEmpty()) "" else "+7"
    return buildString {
        append("+7")
        append(" (")
        append(local.take(3))
        if (local.length >= 3) append(")")
        if (local.length > 3) {
            append(" ")
            append(local.drop(3).take(3))
        }
        if (local.length > 6) {
            append("-")
            append(local.drop(6).take(2))
        }
        if (local.length > 8) {
            append("-")
            append(local.drop(8).take(2))
        }
    }
}

fun normalizePhoneForDb(input: String): String {
    val digits = normalizePhoneDigits(input)
    val normalized = when {
        digits.startsWith("8") && digits.length >= 11 -> "7" + digits.drop(1)
        digits.startsWith("7") -> digits
        digits.isNotEmpty() -> "7" + digits
        else -> ""
    }.take(11)
    return if (normalized.length == 11) "+$normalized" else input.trim()
}

/** Маска ЧЧ:ММ */
fun formatTimeMask(input: String): String {
    val digits = input.filter { it.isDigit() }.take(4)
    return when (digits.length) {
        0 -> ""
        1, 2 -> digits
        3 -> "${digits.take(2)}:${digits[2]}"
        else -> "${digits.take(2)}:${digits.drop(2).take(2)}"
    }
}

fun normalizeTimeForDb(input: String): String {
    val masked = formatTimeMask(input)
    if (!masked.contains(":")) return "08:30:00"
    val parts = masked.split(":")
    if (parts.size != 2) return "08:30:00"
    val hour = parts[0].padStart(2, '0').take(2).toIntOrNull()?.coerceIn(0, 23) ?: 8
    val minute = parts[1].padStart(2, '0').take(2).toIntOrNull()?.coerceIn(0, 59) ?: 0
    return "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}:00"
}

fun formatTimeRangeLabel(start: String?, end: String?): String {
    val s = start?.take(5).orEmpty()
    val e = end?.take(5).orEmpty()
    return if (s.isNotBlank() && e.isNotBlank()) "$s - $e" else ""
}

fun calendarYearRange(minDate: String?, maxDate: String?, selectedYear: Int): IntRange {
    val anchor = todayIsoDate().substringBefore("-").toIntOrNull() ?: selectedYear
    val minY = minDate?.take(4)?.toIntOrNull() ?: (anchor - 20)
    val maxY = maxDate?.take(4)?.toIntOrNull() ?: (anchor + 3)
    return minY.coerceAtMost(maxY)..maxY.coerceAtLeast(minY)
}

expect fun isoWeekdayMonFirst(isoDate: String): Int

fun mondayOfIsoWeek(isoDate: String): String {
    val weekday = isoWeekdayMonFirst(isoDate)
    return shiftIsoDateByDays(isoDate, -(weekday - 1))
}

fun shiftIsoDateByDays(isoDate: String, days: Int): String {
    val parts = isoDate.split("-").map { it.toInt() }
    var y = parts[0]
    var m = parts[1]
    var d = parts[2] + days
    while (d > daysInMonth(y, m)) {
        d -= daysInMonth(y, m)
        m += 1
        if (m > 12) {
            m = 1
            y += 1
        }
    }
    while (d < 1) {
        m -= 1
        if (m < 1) {
            m = 12
            y -= 1
        }
        d += daysInMonth(y, m)
    }
    return isoDateFromParts(y, m, d)
}

fun shiftIsoDateByYears(isoDate: String, years: Int): String {
    val parts = isoDate.split("-").map { it.toInt() }
    var y = parts[0] + years
    val m = parts[1]
    var d = parts[2]
    val maxDay = daysInMonth(y, m)
    if (d > maxDay) d = maxDay
    return isoDateFromParts(y, m, d)
}

fun studentBirthDateRange(): Pair<String, String> {
    val today = todayIsoDate()
    return shiftIsoDateByYears(today, -18) to shiftIsoDateByYears(today, -6)
}

fun validateStudentBirthDate(isoDate: String): String? {
    val (minBirth, maxBirth) = studentBirthDateRange()
    return when {
        isoDate < minBirth -> "Возраст ученика не может быть больше 18 лет"
        isoDate > maxBirth -> "Возраст ученика не может быть меньше 6 лет"
        else -> null
    }
}

fun validateDateRange(from: String, to: String, fromLabel: String = "С", toLabel: String = "До"): String? =
    if (from > to) "Дата «$toLabel» не может быть раньше даты «$fromLabel»" else null

fun isDateInRange(isoDate: String, minDate: String?, maxDate: String?): Boolean {
    if (minDate != null && isoDate < minDate) return false
    if (maxDate != null && isoDate > maxDate) return false
    return true
}

enum class WeekParityMode(val dbValue: String, val shortLabel: String, val label: String) {
    Every("every", "—", "Каждую неделю"),
    Numerator("numerator", "Ч", "Числитель"),
    Denominator("denominator", "Зн", "Знаменатель"),
    ;

    companion object {
        fun fromDbValue(value: String?): WeekParityMode =
            entries.firstOrNull { it.dbValue == value } ?: Every
    }
}

fun isoDaysBetween(startIso: String, endIso: String): Int {
    val start = startIso.split("-").map { it.toInt() }
    val end = endIso.split("-").map { it.toInt() }
    var y = start[0]
    var m = start[1]
    var d = start[2]
    var days = 0
    while (y < end[0] || m < end[1] || (y == end[0] && m == end[1] && d < end[2])) {
        d += 1
        val maxDay = daysInMonth(y, m)
        if (d > maxDay) {
            d = 1
            m += 1
            if (m > 12) {
                m = 1
                y += 1
            }
        }
        days += 1
    }
    return days
}

fun weekParityDbValueForDate(isoDate: String, periodStartIso: String?): String {
    val start = periodStartIso?.takeIf { it.isNotBlank() } ?: isoDate
    val weekNumber = isoDaysBetween(start, isoDate) / 7 + 1
    return if (weekNumber % 2 == 1) WeekParityMode.Numerator.dbValue else WeekParityMode.Denominator.dbValue
}

fun weekParityLabel(dbValue: String?): String = WeekParityMode.fromDbValue(dbValue).shortLabel

fun cellMatchesWeekParity(cellParityDb: String?, activeParityDb: String): Boolean =
    when (WeekParityMode.fromDbValue(cellParityDb)) {
        WeekParityMode.Every -> true
        WeekParityMode.Numerator -> activeParityDb == WeekParityMode.Numerator.dbValue
        WeekParityMode.Denominator -> activeParityDb == WeekParityMode.Denominator.dbValue
    }

