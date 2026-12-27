package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.DiaryEntry
import com.example.model.MoodTag
import com.example.model.ReminderRecurrence
import com.example.model.ScheduledReminder
import com.example.ui.components.MoodFilterChip
import com.example.ui.theme.LoraFontFamily
import com.example.util.FolioDate
import com.example.util.FormatAction
import com.example.util.MarkdownDocumentView
import com.example.util.applyMarkdownFormat
import com.example.util.toggleChecklistLine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorDialog(
    initialEntry: DiaryEntry?,
    initialDate: FolioDate,
    linkedReminder: ScheduledReminder?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        content: String,
        mood: MoodTag,
        entryDate: String,
        tags: List<String>,
        attachReminder: Boolean,
        reminderDate: String,
        reminderTime: String,
        reminderRecurrence: ReminderRecurrence,
        reminderNote: String?
    ) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    var title by remember { mutableStateOf(initialEntry?.title ?: "") }
    var bodyValue by remember { mutableStateOf(TextFieldValue(initialEntry?.content ?: "")) }
    var mood by remember { mutableStateOf(initialEntry?.moodTag ?: MoodTag.REFLECTIVE) }
    var entryDate by remember {
        mutableStateOf(FolioDate.parseOrNull(initialEntry?.entryDate) ?: initialDate)
    }
    var tagsRaw by remember { mutableStateOf(initialEntry?.tags?.joinToString(", ") ?: "") }
    var isPreviewMode by remember { mutableStateOf(false) }

    var attachReminder by remember { mutableStateOf(linkedReminder != null) }
    var reminderDate by remember {
        mutableStateOf(FolioDate.parseOrNull(linkedReminder?.triggerDate) ?: entryDate)
    }
    var reminderTime by remember { mutableStateOf(linkedReminder?.triggerTime ?: "09:00") }
    var reminderYearly by remember {
        mutableStateOf(linkedReminder?.recurrenceMode == ReminderRecurrence.YEARLY)
    }
    var reminderNote by remember { mutableStateOf(linkedReminder?.note ?: "") }

    var showEntryDatePicker by remember { mutableStateOf(false) }
    var showReminderDatePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("editor_close_button")) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_close)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = if (initialEntry == null) "New page" else "Edit page",
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFontFamily)
                        )
                    },
                    actions = {
                        Button(
                            onClick = {
                                val parsedTags = tagsRaw.split(",")
                                    .map { it.trim().removePrefix("#").take(40) }
                                    .filter { it.isNotEmpty() }
                                    .distinct()
                                    .take(8)
                                onSave(
                                    title,
                                    bodyValue.text,
                                    mood,
                                    entryDate.toIsoString(),
                                    parsedTags,
                                    attachReminder,
                                    reminderDate.toIsoString(),
                                    reminderTime,
                                    if (reminderYearly) ReminderRecurrence.YEARLY else ReminderRecurrence.ONCE,
                                    reminderNote.takeIf { it.isNotBlank() }
                                )
                            },
                            enabled = !isBusy && title.trim().isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .testTag("editor_save_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Save")
                            }
                        }
                    }
                )
            },
            bottomBar = {
                // Docked Rich-Text Formatting Toolbar above IME / navigation bar
                if (!isPreviewMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FormatAction.entries.forEach { action ->
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                        .clickable {
                                            bodyValue = applyMarkdownFormat(bodyValue, action)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("format_${action.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = action.shortSymbol,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (action == FormatAction.BOLD || action == FormatAction.HEADING) FontWeight.Bold else FontWeight.Medium,
                                            fontStyle = if (action == FormatAction.ITALIC) FontStyle.Italic else FontStyle.Normal,
                                            textDecoration = if (action == FormatAction.UNDERLINE) TextDecoration.Underline else TextDecoration.None
                                        ),
                                        color = if (action == FormatAction.HIGHLIGHT) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Date pill + Write/Preview toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showEntryDatePicker = true }
                            .testTag("editor_date_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = entryDate.formatDisplay(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ModeChip("Write", selected = !isPreviewMode) { isPreviewMode = false }
                        ModeChip("Preview", selected = isPreviewMode) { isPreviewMode = true }
                    }
                }

                // Entry Title in Lora Serif
                BasicTextField(
                    value = title,
                    onValueChange = { if (it.length <= 160) title = it },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = LoraFontFamily,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    singleLine = false,
                    maxLines = 2,
                    decorationBox = { inner ->
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Give this page a title…",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = LoraFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("editor_title_input")
                )

                // Mood Tag Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoodTag.entries.forEach { item ->
                        MoodFilterChip(
                            label = item.label,
                            selected = mood == item,
                            mood = item,
                            onClick = { mood = item },
                            modifier = Modifier.testTag("editor_mood_${item.wireKey}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Body Area: Write or Live Rich-Text Preview
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isPreviewMode) {
                        MarkdownDocumentView(
                            markdown = bodyValue.text,
                            isDark = isDark,
                            modifier = Modifier.padding(16.dp),
                            onToggleChecklist = { idx ->
                                bodyValue = TextFieldValue(toggleChecklistLine(bodyValue.text, idx))
                            }
                        )
                    } else {
                        BasicTextField(
                            value = bodyValue,
                            onValueChange = { if (it.text.length <= 20000) bodyValue = it },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 24.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                ) {
                                    if (bodyValue.text.isEmpty()) {
                                        Text(
                                            text = "Begin writing… Use the toolbar below for headings, bold, highlights, quotes, or checklists.",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("editor_body_input")
                        )
                    }
                }

                // Tags Input
                OutlinedTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it },
                    label = { Text("Tags (comma separated)") },
                    placeholder = { Text("morning, travel, gratitude") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("editor_tags_input")
                )

                // Attach Scheduled Reminder / On This Day Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (attachReminder) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        if (attachReminder) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Attach reminder alert",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Get notified or revisit on this day",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = attachReminder,
                                onCheckedChange = { attachReminder = it },
                                modifier = Modifier.testTag("editor_reminder_switch")
                            )
                        }

                        AnimatedVisibility(visible = attachReminder) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { showReminderDatePicker = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CalendarToday,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = reminderDate.formatShort() + ", " + reminderDate.year,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { showReminderTimePicker = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Schedule,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = FolioDate.formatTime12(reminderTime),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { reminderYearly = !reminderYearly }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Repeat,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Repeat yearly (On This Day)",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Switch(
                                        checked = reminderYearly,
                                        onCheckedChange = { reminderYearly = it }
                                    )
                                }

                                OutlinedTextField(
                                    value = reminderNote,
                                    onValueChange = { if (it.length <= 1000) reminderNote = it },
                                    label = { Text("Reminder note (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showEntryDatePicker) {
        FolioDatePickerDialog(
            initialDate = entryDate,
            onDismiss = { showEntryDatePicker = false },
            onConfirm = { picked ->
                entryDate = picked
                if (linkedReminder == null) reminderDate = picked
                showEntryDatePicker = false
            }
        )
    }

    if (showReminderDatePicker) {
        FolioDatePickerDialog(
            initialDate = reminderDate,
            onDismiss = { showReminderDatePicker = false },
            onConfirm = { picked ->
                reminderDate = picked
                showReminderDatePicker = false
            }
        )
    }

    if (showReminderTimePicker) {
        FolioTimePickerDialog(
            initialTimeHHmm = reminderTime,
            onDismiss = { showReminderTimePicker = false },
            onConfirm = { picked ->
                reminderTime = picked
                showReminderTimePicker = false
            }
        )
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceContainerLowest
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
