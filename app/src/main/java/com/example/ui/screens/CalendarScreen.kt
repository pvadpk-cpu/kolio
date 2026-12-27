package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddAlert
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DiaryEntry
import com.example.model.ReminderRecurrence
import com.example.model.ScheduledReminder
import com.example.ui.components.EntryPaperCard
import com.example.ui.components.FolioEmptyState
import com.example.ui.theme.LoraFontFamily
import com.example.util.FolioDate
import com.example.util.FolioYearMonth

@Composable
fun CalendarScreen(
    displayedMonth: FolioYearMonth,
    selectedDate: FolioDate,
    entries: List<DiaryEntry>,
    reminders: List<ScheduledReminder>,
    onShiftMonth: (Int) -> Unit,
    onSelectDate: (FolioDate) -> Unit,
    onJumpToToday: () -> Unit,
    onOpenEntry: (DiaryEntry) -> Unit,
    onNewEntryForDate: (FolioDate) -> Unit,
    onNewReminderForDate: (FolioDate) -> Unit,
    onExportDateIcs: (FolioDate, List<ScheduledReminder>) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = FolioDate.today()
    val cells = remember(displayedMonth) { displayedMonth.buildCalendarCells() }
    val entryDates = remember(entries) { entries.map { it.entryDate }.toSet() }
    val reminderDates = remember(reminders) { reminders.map { it.triggerDate }.toSet() }
    val yearlyMonthDays = remember(reminders) {
        reminders.filter { it.recurrenceMode == ReminderRecurrence.YEARLY }
            .mapNotNull { FolioDate.parseOrNull(it.triggerDate)?.toMonthDayKey() }
            .toSet()
    }

    val selectedIso = selectedDate.toIsoString()
    val selectedMd = selectedDate.toMonthDayKey()
    val dayEntries = remember(entries, selectedIso) {
        entries.filter { it.entryDate == selectedIso }
    }
    val dayReminders = remember(reminders, selectedIso, selectedMd) {
        reminders.filter { rem ->
            rem.triggerDate == selectedIso ||
                (rem.recurrenceMode == ReminderRecurrence.YEARLY &&
                    FolioDate.parseOrNull(rem.triggerDate)?.toMonthDayKey() == selectedMd)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onShiftMonth(-1) },
                            modifier = Modifier.testTag("calendar_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_prev_month)
                            )
                        }
                        Text(
                            text = displayedMonth.formatTitle(),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onShiftMonth(1) },
                            modifier = Modifier.testTag("calendar_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_next_month)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { wd ->
                            Text(
                                text = wd,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val rows = cells.chunked(7)
                    rows.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            week.forEach { date ->
                                if (date == null) {
                                    Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val iso = date.toIsoString()
                                    val hasEntry = iso in entryDates
                                    val hasRem = iso in reminderDates || date.toMonthDayKey() in yearlyMonthDays
                                    val isSelected = date == selectedDate
                                    val isToday = date == today

                                    val cellBg = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        else -> Color.Transparent
                                    }
                                    val textColor = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(cellBg)
                                            .clickable { onSelectDate(date) }
                                            .testTag("calendar_day_${iso}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = date.day.toString(),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = textColor
                                            )
                                            if (hasEntry || hasRem) {
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    if (hasEntry) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                                    else MaterialTheme.colorScheme.primary
                                                                )
                                                        )
                                                    }
                                                    if (hasRem) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isSelected) MaterialTheme.colorScheme.tertiaryContainer
                                                                    else MaterialTheme.colorScheme.tertiary
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 6.dp)
                        ) {
                            LegendDot(color = MaterialTheme.colorScheme.primary, label = "Diary page")
                            LegendDot(color = MaterialTheme.colorScheme.tertiary, label = "Reminder")
                        }
                        if (selectedDate != today || displayedMonth != today.toYearMonth()) {
                            TextButton(onClick = onJumpToToday) {
                                Text("Today")
                            }
                        }
                    }
                }
            }
        }

        // Selected Day Header & Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selectedDate.formatDisplay(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LoraFontFamily),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (dayReminders.isNotEmpty() || dayEntries.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onExportDateIcs(selectedDate, dayReminders) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("calendar_export_ics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = stringResource(R.string.cd_export_ics),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.export_ics_action), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onNewEntryForDate(selectedDate) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("calendar_new_entry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Write page")
                    }
                    OutlinedButton(
                        onClick = { onNewReminderForDate(selectedDate) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("calendar_add_reminder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddAlert,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add alert")
                    }
                }
            }
        }

        if (dayReminders.isNotEmpty()) {
            item {
                Text(
                    text = "Reminders on this day",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(dayReminders, key = { "cal_rem_${it.id}" }) { rem ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (rem.recurrenceMode == ReminderRecurrence.YEARLY) {
                                Icons.Outlined.Repeat
                            } else {
                                Icons.Outlined.NotificationsActive
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rem.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "${FolioDate.formatTime12(rem.triggerTime)} · ${rem.recurrenceMode.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }

        if (dayEntries.isNotEmpty()) {
            item {
                Text(
                    text = "Journal pages",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(dayEntries, key = { "cal_entry_${it.id}" }) { entry ->
                EntryPaperCard(entry = entry, onClick = { onOpenEntry(entry) })
            }
        }

        if (dayEntries.isEmpty() && dayReminders.isEmpty()) {
            item {
                FolioEmptyState(
                    imageRes = R.drawable.img_empty_calendar,
                    imageContentDescription = "Paper calendar page with a pressed sage leaf and terracotta bookmark",
                    title = stringResource(R.string.empty_calendar_title),
                    body = stringResource(R.string.empty_calendar_body),
                    imageSize = 128.dp
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
