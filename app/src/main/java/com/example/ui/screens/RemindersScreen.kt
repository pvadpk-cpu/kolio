package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAlert
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DiaryEntry
import com.example.model.ReminderRecurrence
import com.example.model.ScheduledReminder
import com.example.ui.components.FolioEmptyState
import com.example.ui.components.OnThisDayBannerCard
import com.example.ui.theme.LoraFontFamily
import com.example.util.FolioDate

@Composable
fun RemindersScreen(
    reminders: List<ScheduledReminder>,
    onThisDayEntries: List<DiaryEntry>,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onNewReminder: () -> Unit,
    onEditReminder: (ScheduledReminder) -> Unit,
    onToggleRead: (ScheduledReminder) -> Unit,
    onDeleteReminder: (ScheduledReminder) -> Unit,
    onExportReminderIcs: (ScheduledReminder) -> Unit,
    onOpenEntry: (DiaryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val yearly = reminders.filter { it.recurrenceMode == ReminderRecurrence.YEARLY }
    val scheduled = reminders.filter { it.recurrenceMode == ReminderRecurrence.ONCE }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasNotificationPermission) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable gentle alerts",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Allow notifications so scheduled reminders chime right on time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier.testTag("enable_notifications_button")
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onNewReminder,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("reminders_new_button")
            ) {
                Icon(imageVector = Icons.Outlined.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Schedule a reminder or On This Day alert")
            }
        }

        if (onThisDayEntries.isNotEmpty()) {
            item {
                Text(
                    text = "Memories from today",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = LoraFontFamily),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(onThisDayEntries, key = { "otd_mem_${it.id}" }) { entry ->
                OnThisDayBannerCard(entry = entry, onClick = { onOpenEntry(entry) })
            }
        }

        if (yearly.isNotEmpty()) {
            item {
                Text(
                    text = "Annual On This Day alerts",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = LoraFontFamily),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(yearly, key = { "rem_y_${it.id}" }) { rem ->
                ReminderCard(
                    reminder = rem,
                    onEdit = { onEditReminder(rem) },
                    onToggleRead = { onToggleRead(rem) },
                    onDelete = { onDeleteReminder(rem) },
                    onExportIcs = { onExportReminderIcs(rem) }
                )
            }
        }

        if (scheduled.isNotEmpty()) {
            item {
                Text(
                    text = "Scheduled reminders",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = LoraFontFamily),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(scheduled, key = { "rem_s_${it.id}" }) { rem ->
                ReminderCard(
                    reminder = rem,
                    onEdit = { onEditReminder(rem) },
                    onToggleRead = { onToggleRead(rem) },
                    onDelete = { onDeleteReminder(rem) },
                    onExportIcs = { onExportReminderIcs(rem) }
                )
            }
        }

        if (reminders.isEmpty() && onThisDayEntries.isEmpty()) {
            item {
                FolioEmptyState(
                    imageRes = R.drawable.img_empty_alerts,
                    imageContentDescription = "Brass desk bell with warm ochre ribbon and dried lavender sprig",
                    title = "No reminders scheduled",
                    body = "Attach a reminder to any diary page or calendar date, or export it as an .ics invite to your phone calendar.",
                    action = {
                        Button(
                            onClick = onNewReminder,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Create reminder")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: ScheduledReminder,
    onEdit: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit,
    onExportIcs: () -> Unit
) {
    val dateDisplay = FolioDate.parseOrNull(reminder.triggerDate)?.formatDisplay() ?: reminder.triggerDate
    val isYearly = reminder.recurrenceMode == ReminderRecurrence.YEARLY
    val isPast = reminder.triggerAtEpochMs in 1..System.currentTimeMillis()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = if (!reminder.alertRead && isPast) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().testTag("reminder_card_${reminder.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isYearly) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = if (isYearly) Icons.Outlined.Repeat else Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = if (isYearly) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(8.dp).size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$dateDisplay · ${FolioDate.formatTime12(reminder.triggerTime)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isYearly) {
                        Text(
                            text = "Repeats yearly · On This Day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                if (isPast && !reminder.alertRead) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Unread",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (!reminder.note.isNullOrBlank()) {
                Text(
                    text = reminder.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onExportIcs,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = stringResource(R.string.cd_export_ics),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.export_ics_action), style = MaterialTheme.typography.labelMedium)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPast) {
                        IconButton(onClick = onToggleRead) {
                            Icon(
                                imageVector = Icons.Outlined.MarkEmailRead,
                                contentDescription = if (reminder.alertRead) "Mark as unread" else "Mark as read",
                                tint = if (reminder.alertRead) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                }
                            )
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit reminder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete reminder",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
