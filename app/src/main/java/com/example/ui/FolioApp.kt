package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutGoogle
import com.example.data.FolioRepository
import com.example.model.DiaryEntry
import com.example.model.FolioTab
import com.example.model.ScheduledReminder
import com.example.model.UiState
import com.example.notifications.ReminderScheduler
import com.example.ui.components.FolioTopBar
import com.example.ui.components.LinenBackground
import com.example.ui.screens.AccountAndBackupSheet
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.EntryEditorDialog
import com.example.ui.screens.EntryReaderDialog
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.QuickReminderDialog
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.UnreadAlertsSheet
import com.example.util.FolioDate
import com.example.util.IcsAndBackupUtil
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

@Composable
fun FolioAuthenticatedApp(
    currentUser: FirebaseUser,
    openAlertsInitially: Boolean,
    onConsumedOpenAlerts: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = currentUser.uid

    val viewModel: FolioViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                FolioViewModel(
                    repository = FolioRepository(context.applicationContext),
                    appContext = context.applicationContext
                )
            }
        }
    )

    val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val filteredEntries by viewModel.filteredEntries.collectAsStateWithLifecycle()
    val onThisDayEntries by viewModel.onThisDayEntries.collectAsStateWithLifecycle()
    val alertItems by viewModel.alertItems.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadAlertsCount.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedMood by viewModel.selectedMoodFilter.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val displayedMonth by viewModel.displayedMonth.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val inAppBanner by viewModel.inAppAlertBanner.collectAsStateWithLifecycle()

    val entriesList = (entriesState as? UiState.Success)?.data ?: emptyList()
    val remindersList = (remindersState as? UiState.Success)?.data ?: emptyList()

    var hasNotifPerm by remember { mutableStateOf(ReminderScheduler.hasNotificationPermission(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            ReminderScheduler.ensureChannel(context)
            viewModel.emitMessage("Reminder notifications enabled.")
        } else {
            viewModel.emitMessage("Notifications disabled. You can still use the Unread Alerts drawer or .ics export.")
        }
    }

    val requestNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPerm = true
        }
    }

    // SAF JSON Backup Export & Restore (zero broad storage permissions)
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.buildJsonBackupString()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.emitMessage("JSON backup saved.")
                } catch (_: Exception) {
                    viewModel.emitMessage("Could not save backup file.")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    }
                    if (!text.isNullOrBlank()) {
                        viewModel.importBackupJson(text)
                    } else {
                        viewModel.emitMessage("Selected backup file is empty.")
                    }
                } catch (_: Exception) {
                    viewModel.emitMessage("Could not read selected file.")
                }
            }
        }
    }

    var showAlertsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var readingEntryId by remember { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<DiaryEntry?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editorInitialDate by remember { mutableStateOf(FolioDate.today()) }
    var editingReminder by remember { mutableStateOf<ScheduledReminder?>(null) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var reminderDialogDefaultDate by remember { mutableStateOf(FolioDate.today()) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        ReminderScheduler.ensureChannel(context)
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(openAlertsInitially) {
        if (openAlertsInitially) {
            showAlertsSheet = true
            onConsumedOpenAlerts()
        }
    }

    // Back button returns from secondary tabs to Journal Home
    BackHandler(enabled = activeTab != FolioTab.JOURNAL && !showEditor && readingEntryId == null) {
        viewModel.selectTab(FolioTab.JOURNAL)
    }

    val readingEntry = remember(entriesList, readingEntryId) {
        entriesList.firstOrNull { it.id == readingEntryId }
    }

    val credentialManager = remember(context) { CredentialManager.create(context) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        LinenBackground {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        FolioTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel(tab)
                                    )
                                },
                                label = { Text(tabLabel(tab)) }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Column {
                            val topTitle = when (activeTab) {
                                FolioTab.JOURNAL -> stringResource(R.string.app_name)
                                FolioTab.CALENDAR -> "Calendar"
                                FolioTab.REMINDERS -> "Reminders"
                            }
                            val topSub = when (activeTab) {
                                FolioTab.JOURNAL -> "Your warm paper sanctuary"
                                FolioTab.CALENDAR -> displayedMonth.formatTitle()
                                FolioTab.REMINDERS -> "$unreadCount unread ${if (unreadCount == 1) "alert" else "alerts"}"
                            }
                            FolioTopBar(
                                title = topTitle,
                                subtitle = topSub,
                                unreadCount = unreadCount,
                                onOpenAlerts = { showAlertsSheet = true },
                                onOpenSettings = { showSettingsSheet = true }
                            )

                            AnimatedVisibility(
                                visible = inAppBanner != null,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                inAppBanner?.let { banner ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.NotificationsActive,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Reminder due: ${banner.reminder.title}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = { showAlertsSheet = true }) {
                                                Text("View")
                                            }
                                            IconButton(onClick = { viewModel.dismissInAppBanner() }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = "Dismiss alert banner",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        FloatingActionButton(
                            onClick = {
                                editingEntry = null
                                editorInitialDate = if (activeTab == FolioTab.CALENDAR) selectedDate else FolioDate.today()
                                showEditor = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("new_entry_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = stringResource(R.string.cd_new_entry)
                            )
                        }
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 2.dp
                            ) {
                                FolioTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tabLabel(tab)
                                            )
                                        },
                                        label = { Text(tabLabel(tab)) },
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                            when (activeTab) {
                                FolioTab.JOURNAL -> JournalScreen(
                                    entriesState = entriesState,
                                    filteredEntries = filteredEntries,
                                    onThisDayEntries = onThisDayEntries,
                                    searchQuery = searchQuery,
                                    selectedMood = selectedMood,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onMoodToggle = viewModel::toggleMoodFilter,
                                    onOpenEntry = { readingEntryId = it.id },
                                    onCreateFirstEntry = {
                                        editingEntry = null
                                        editorInitialDate = FolioDate.today()
                                        showEditor = true
                                    }
                                )

                                FolioTab.CALENDAR -> CalendarScreen(
                                    displayedMonth = displayedMonth,
                                    selectedDate = selectedDate,
                                    entries = entriesList,
                                    reminders = remindersList,
                                    onShiftMonth = viewModel::shiftMonth,
                                    onSelectDate = viewModel::selectDate,
                                    onJumpToToday = viewModel::jumpToToday,
                                    onOpenEntry = { readingEntryId = it.id },
                                    onNewEntryForDate = { d ->
                                        editingEntry = null
                                        editorInitialDate = d
                                        showEditor = true
                                    },
                                    onNewReminderForDate = { d ->
                                        editingReminder = null
                                        reminderDialogDefaultDate = d
                                        showReminderDialog = true
                                    },
                                    onExportDateIcs = { date, dayReminders ->
                                        val ics = if (dayReminders.isNotEmpty()) {
                                            IcsAndBackupUtil.buildIcsContent(dayReminders, "Folio ${date.formatShort()}")
                                        } else {
                                            val firstTitle = entriesList.firstOrNull { it.entryDate == date.toIsoString() }?.title
                                                ?: "Folio Diary Memory"
                                            IcsAndBackupUtil.buildDateEntryIcs(
                                                dateIso = date.toIsoString(),
                                                title = firstTitle,
                                                note = "Saved from Folio Diary"
                                            )
                                        }
                                        IcsAndBackupUtil.shareIcsFile(context, "folio_${date.toIsoString()}.ics", ics)
                                    }
                                )

                                FolioTab.REMINDERS -> RemindersScreen(
                                    reminders = remindersList,
                                    onThisDayEntries = onThisDayEntries,
                                    hasNotificationPermission = hasNotifPerm,
                                    onRequestNotificationPermission = requestNotifPermission,
                                    onNewReminder = {
                                        editingReminder = null
                                        reminderDialogDefaultDate = FolioDate.today()
                                        showReminderDialog = true
                                    },
                                    onEditReminder = { rem ->
                                        editingReminder = rem
                                        reminderDialogDefaultDate = FolioDate.parseOrNull(rem.triggerDate) ?: FolioDate.today()
                                        showReminderDialog = true
                                    },
                                    onToggleRead = { rem -> viewModel.markAlertRead(rem.id, !rem.alertRead) },
                                    onDeleteReminder = viewModel::deleteReminder,
                                    onExportReminderIcs = { rem ->
                                        val ics = IcsAndBackupUtil.buildIcsContent(listOf(rem))
                                        IcsAndBackupUtil.shareIcsFile(context, "folio_${rem.triggerDate}.ics", ics)
                                    },
                                    onOpenEntry = { readingEntryId = it.id }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (readingEntry != null) {
        val linkedRem = remindersList.firstOrNull { it.linkedEntryId == readingEntry.id }
        EntryReaderDialog(
            entry = readingEntry,
            linkedReminder = linkedRem,
            onDismiss = { readingEntryId = null },
            onEdit = {
                editingEntry = readingEntry
                editorInitialDate = FolioDate.parseOrNull(readingEntry.entryDate) ?: FolioDate.today()
                readingEntryId = null
                showEditor = true
            },
            onDelete = {
                viewModel.deleteEntry(readingEntry, remindersList) {
                    readingEntryId = null
                }
            },
            onToggleChecklist = { updatedMd ->
                viewModel.toggleChecklistInEntry(readingEntry, updatedMd)
            },
            onExportIcs = {
                val ics = if (linkedRem != null) {
                    IcsAndBackupUtil.buildIcsContent(listOf(linkedRem))
                } else {
                    IcsAndBackupUtil.buildDateEntryIcs(
                        dateIso = readingEntry.entryDate,
                        title = readingEntry.title,
                        note = "Revisit this Folio diary page"
                    )
                }
                IcsAndBackupUtil.shareIcsFile(context, "folio_${readingEntry.entryDate}.ics", ics)
            }
        )
    }

    if (showEditor) {
        val linkedRem = editingEntry?.let { e -> remindersList.firstOrNull { it.linkedEntryId == e.id } }
        EntryEditorDialog(
            initialEntry = editingEntry,
            initialDate = editorInitialDate,
            linkedReminder = linkedRem,
            isBusy = isBusy,
            onDismiss = { showEditor = false },
            onSave = { title, content, mood, entryDate, tags, attachRem, remDate, remTime, remRec, remNote ->
                if (attachRem && !hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestNotifPermission()
                }
                viewModel.saveEntryWithOptionalReminder(
                    entryId = editingEntry?.id,
                    title = title,
                    content = content,
                    mood = mood,
                    entryDate = entryDate,
                    tags = tags,
                    attachReminder = attachRem,
                    reminderId = linkedRem?.id,
                    reminderDate = remDate,
                    reminderTime = remTime,
                    reminderRecurrence = remRec,
                    reminderNote = remNote
                ) {
                    showEditor = false
                    editingEntry = null
                }
            }
        )
    }

    if (showReminderDialog) {
        QuickReminderDialog(
            initialReminder = editingReminder,
            defaultDate = reminderDialogDefaultDate,
            onDismiss = { showReminderDialog = false },
            onSave = { title, note, dateIso, timeHHmm, recurrence ->
                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestNotifPermission()
                }
                viewModel.saveStandaloneReminder(
                    reminderId = editingReminder?.id,
                    title = title,
                    note = note,
                    linkedEntryId = editingReminder?.linkedEntryId,
                    triggerDate = dateIso,
                    triggerTime = timeHHmm,
                    recurrence = recurrence
                ) {
                    showReminderDialog = false
                    editingReminder = null
                }
            }
        )
    }

    if (showAlertsSheet) {
        UnreadAlertsSheet(
            alerts = alertItems,
            onDismiss = { showAlertsSheet = false },
            onMarkRead = viewModel::markAlertRead,
            onMarkAllRead = viewModel::markAllAlertsRead,
            onOpenAlert = { item ->
                val linked = item.reminder.linkedEntryId
                showAlertsSheet = false
                if (!linked.isNullOrBlank() && entriesList.any { it.id == linked }) {
                    readingEntryId = linked
                } else {
                    FolioDate.parseOrNull(item.reminder.triggerDate)?.let {
                        viewModel.selectDate(it)
                        viewModel.selectTab(FolioTab.CALENDAR)
                    }
                }
            },
            onExportIcs = { rem ->
                val ics = IcsAndBackupUtil.buildIcsContent(listOf(rem))
                IcsAndBackupUtil.shareIcsFile(context, "folio_${rem.triggerDate}.ics", ics)
            }
        )
    }

    if (showSettingsSheet) {
        AccountAndBackupSheet(
            userEmail = currentUser.email ?: "",
            userName = currentUser.displayName,
            entryCount = entriesList.size,
            reminderCount = remindersList.size,
            hasNotificationPermission = hasNotifPerm,
            onDismiss = { showSettingsSheet = false },
            onRequestNotificationPermission = requestNotifPermission,
            onExportJsonBackup = {
                exportJsonLauncher.launch("folio_backup_${FolioDate.today().toIsoString()}.json")
            },
            onRestoreJsonBackup = {
                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onSignOut = {
                showSettingsSheet = false
                signOutGoogle(credentialManager, scope)
            }
        )
    }
}

private fun tabLabel(tab: FolioTab): String = when (tab) {
    FolioTab.JOURNAL -> "Journal"
    FolioTab.CALENDAR -> "Calendar"
    FolioTab.REMINDERS -> "Reminders"
}

private fun tabIcon(tab: FolioTab, selected: Boolean) = when (tab) {
    FolioTab.JOURNAL -> if (selected) Icons.Filled.AutoStories else Icons.Outlined.AutoStories
    FolioTab.CALENDAR -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
    FolioTab.REMINDERS -> if (selected) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsActive
}
