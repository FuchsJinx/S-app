package com.example.s_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppExposedDropdown(
    label: String,
    selectedLabel: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    menuContent: @Composable ColumnScope.() -> Unit,
) {
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
            singleLine = true,
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
        ) {
            menuContent()
        }
    }
}

@Composable
fun AppFilterableDropdown(
    label: String,
    selectedLabel: String,
    options: List<String>,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enableSearchWhenSize: Int = 8,
) {
    var dialogOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Text("▼", fontSize = 10.sp, color = LocalAppPalette.current.textMuted) },
            modifier = Modifier
                .fillMaxWidth()
                .clickable { dialogOpen = true },
            singleLine = true,
        )
    }
    if (dialogOpen) {
        SearchableListDialog(
            title = label,
            options = options,
            enableSearch = options.size >= enableSearchWhenSize,
            onDismiss = { dialogOpen = false },
            onSelect = { index ->
                onItemSelected(index)
                dialogOpen = false
            },
        )
    }
}

@Composable
fun SearchableListDialog(
    title: String,
    options: List<String>,
    enableSearch: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val palette = LocalAppPalette.current
    var search by remember { mutableStateOf("") }
    val visibleIndices = remember(options, search) {
        val query = search.trim()
        if (query.isBlank()) options.indices.toList()
        else options.indices.filter { options[it].contains(query, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (enableSearch) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Поиск...") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    if (visibleIndices.isEmpty()) {
                        item {
                            Text("Ничего не найдено", color = palette.textMuted, modifier = Modifier.padding(12.dp))
                        }
                    } else {
                        itemsIndexed(visibleIndices) { visibleIndex, optionIndex ->
                            if (visibleIndex > 0) {
                                HorizontalDivider(color = palette.border)
                            }
                            Text(
                                text = options[optionIndex],
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(optionIndex) }
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                color = palette.textPrimary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}

@Composable
fun FilterableDropdownMenuItems(
    items: List<String>,
    onItemClick: (Int) -> Unit,
    enableSearchWhenSize: Int = 8,
) {
    val palette = LocalAppPalette.current
    var search by remember { mutableStateOf("") }
    val visibleIndices = remember(items, search) {
        val query = search.trim()
        if (query.isBlank()) {
            items.indices.toList()
        } else {
            items.indices.filter { items[it].contains(query, ignoreCase = true) }
        }
    }
    if (items.size >= enableSearchWhenSize) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Поиск...") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            singleLine = true,
        )
    }
    if (visibleIndices.isEmpty()) {
        DropdownMenuItem(
            text = { Text("Ничего не найдено", color = palette.textMuted) },
            onClick = {},
            enabled = false,
        )
    } else {
        visibleIndices.forEach { index ->
            DropdownMenuItem(
                text = { Text(items[index]) },
                onClick = { onItemClick(index) },
            )
        }
    }
}

@Composable
fun AppDatePickerField(
    label: String,
    isoDate: String,
    onDateChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    minDate: String? = null,
    maxDate: String? = null,
) {
    var showDialog by remember { mutableStateOf(false) }
    val palette = LocalAppPalette.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable { showDialog = true },
        color = palette.surface,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("📅", fontSize = 18.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontSize = 12.sp, color = palette.textMuted)
                Text(
                    formatDateRu(isoDate),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary,
                )
            }
            Text("▼", fontSize = 10.sp, color = palette.textMuted)
        }
    }

    if (showDialog) {
        AppDateSelectDialog(
            initialDate = isoDate,
            minDate = minDate,
            maxDate = maxDate,
            onDismiss = { showDialog = false },
            onConfirm = {
                onDateChange(it)
                showDialog = false
            },
        )
    }
}

@Composable
fun AppDateSelectDialog(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    minDate: String? = null,
    maxDate: String? = null,
) {
    val parts = initialDate.split("-").map { it.toIntOrNull() ?: 1 }
    var year by remember { mutableIntStateOf(parts.getOrElse(0) { 2026 }) }
    var month by remember { mutableIntStateOf(parts.getOrElse(1) { 6 }) }
    var day by remember { mutableIntStateOf(parts.getOrElse(2) { 1 }) }

    val maxDay = daysInMonth(year, month)
    if (day > maxDay) day = maxDay

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Выберите дату") },
        text = {
            AppCalendarMonthPicker(
                year = year,
                month = month,
                selectedDay = day,
                minDate = minDate,
                maxDate = maxDate,
                onMonthChange = { y, m ->
                    year = y
                    month = m
                    val newMax = daysInMonth(y, m)
                    if (day > newMax) day = newMax
                },
                onDaySelected = { day = it },
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(isoDateFromParts(year, month, day)) }) {
                Text("Выбрать")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

@Composable
fun AppCalendarMonthPicker(
    year: Int,
    month: Int,
    selectedDay: Int,
    onMonthChange: (Int, Int) -> Unit,
    onDaySelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minDate: String? = null,
    maxDate: String? = null,
) {
    val palette = LocalAppPalette.current
    val today = todayIsoDate()
    val todayParts = remember(today) { today.split("-").mapNotNull { it.toIntOrNull() } }
    val todayYear = todayParts.getOrNull(0)
    val todayMonth = todayParts.getOrNull(1)
    val todayDay = todayParts.getOrNull(2)
    var showYearPicker by remember { mutableStateOf(false) }
    val yearRange = remember(minDate, maxDate, year) { calendarYearRange(minDate, maxDate, year) }
    val yearScroll = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = {
                val (m, y) = shiftMonthYear(month, year, -1)
                onMonthChange(y, m)
            }) {
                Text("‹", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    monthTitleRu(month),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = palette.textPrimary,
                )
                Text(
                    buildString {
                        append(year)
                        if (showYearPicker) append(" ▲") else append(" ▼")
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showYearPicker = !showYearPicker }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            TextButton(onClick = {
                val (m, y) = shiftMonthYear(month, year, 1)
                onMonthChange(y, m)
            }) {
                Text("›", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (showYearPicker) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(yearScroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                yearRange.forEach { candidateYear ->
                    FilterChip(
                        selected = candidateYear == year,
                        onClick = {
                            onMonthChange(candidateYear, month)
                            showYearPicker = false
                        },
                        label = { Text(candidateYear.toString()) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = {
                    val y = (todayYear ?: year) - 1
                    if (y in yearRange) onMonthChange(y, month)
                }) { Text("← Год") }
                TextButton(onClick = {
                    todayYear?.let { onMonthChange(it, todayMonth ?: month) }
                }) { Text("Сегодня") }
                TextButton(onClick = {
                    val y = (todayYear ?: year) + 1
                    if (y in yearRange) onMonthChange(y, month)
                }) { Text("Год →") }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { title ->
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textMuted,
                )
            }
        }

        val firstWeekday = isoWeekdayMonFirst(isoDateFromParts(year, month, 1))
        val daysInMonthCount = daysInMonth(year, month)
        val totalCells = ((firstWeekday - 1) + daysInMonthCount + 6) / 7 * 7
        var dayCounter = 1

        for (weekStart in 0 until totalCells step 7) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (cell in weekStart until weekStart + 7) {
                    if (cell < firstWeekday - 1 || dayCounter > daysInMonthCount) {
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val currentDay = dayCounter++
                        val isSelected = currentDay == selectedDay
                        val isToday = year == todayYear && month == todayMonth && currentDay == todayDay
                        val cellIso = isoDateFromParts(year, month, currentDay)
                        val isEnabled = isDateInRange(cellIso, minDate, maxDate)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> palette.primary
                                        isToday && isEnabled -> palette.primary.copy(alpha = 0.15f)
                                        else -> androidx.compose.ui.graphics.Color.Transparent
                                    },
                                )
                                .then(
                                    if (isEnabled) Modifier.clickable { onDaySelected(currentDay) }
                                    else Modifier,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                currentDay.toString(),
                                fontSize = 13.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    !isEnabled -> palette.textMuted.copy(alpha = 0.35f)
                                    isSelected -> palette.onPrimary
                                    isToday -> palette.primary
                                    else -> palette.textPrimary
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhoneTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = formatPhoneRuMask(value),
        onValueChange = { onValueChange(formatPhoneRuMask(it)) },
        label = { Text(label) },
        placeholder = { Text("+7 (999) 123-45-67") },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun TimeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = formatTimeMask(value),
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }
            if (digits.length <= 4) onValueChange(formatTimeMask(digits))
        },
        label = { Text(label) },
        placeholder = { Text("08:30") },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}
