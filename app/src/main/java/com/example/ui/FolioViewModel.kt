package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FolioRepository
import com.example.model.AlertItem
import com.example.model.BackupImportSummary
import com.example.model.DiaryEntry
import com.example.model.FolioTab
import com.example.model.MoodTag
import com.example.model.ReminderRecurrence
import com.example.model.ScheduledReminder
import com.example.model.UiState
import com.example.notifications.ReminderScheduler
import com.example.util.FolioDate
import com.example.util.FolioYearMonth
import com.example.util.IcsAndBackupUtil
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FolioViewModel(
    private val repository: FolioRepository,
    private val appContext: Context
) : ViewModel() {

    val entriesState: StateFlow<UiState<List<DiaryEntry>>> = repository.observeEntries()
        .map<List<DiaryEntry>, UiState<List<DiaryEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Unable to load diary entries."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val remindersState: StateFlow<UiState<List<ScheduledReminder>>> = repository.observeReminders()
        .map<List<ScheduledReminder>, UiState<List<ScheduledReminder>>> { reminders ->
            ReminderScheduler.syncUpcomingAlarms(appContext, reminders)
            UiState.Success(reminders)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Unable to load reminders."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _activeTab = MutableStateFlow(FolioTab.JOURNAL)
    val activeTab: StateFlow<FolioTab> = _activeTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedMoodFilter = MutableStateFlow<MoodTag?>(null)
    val selectedMoodFilter: StateFlow<MoodTag?> = _selectedMoodFilter.asStateFlow()

    private val _selectedDate = MutableStateFlow(FolioDate.today())
    val selectedDate: StateFlow<FolioDate> = _selectedDate.asStateFlow()

    private val _displayedMonth = MutableStateFlow(FolioDate.today().toYearMonth())
    val displayedMonth: StateFlow<FolioYearMonth> = _displayedMonth.asStateFlow()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _inAppAlertBanner = MutableStateFlow<AlertItem?>(null)
    val inAppAlertBanner: StateFlow<AlertItem?> = _inAppAlertBanner.asStateFlow()

    private val seenLiveBannerIds = mutableSetOf<String>()

    init {
        // Tick clock every 30 seconds while app is open so due alerts surface in-app promptly.
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                _nowMillis.value = System.currentTimeMillis()
            }
        }
    }

    val filteredEntries: StateFlow<List<DiaryEntry>> = combine(
        entriesState,
        _searchQuery,
        _selectedMoodFilter
    ) { state, query, mood ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        val q = query.trim().lowercase()
        list.filter { entry ->
            val moodOk = mood == null || entry.moodTag == mood
            val queryOk = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                entry.content.lowercase().contains(q) ||
                entry.tags.any { it.lowercase().contains(q) } ||
                entry.moodTag.label.lowercase().contains(q)
            moodOk && queryOk
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val onThisDayEntries: StateFlow<List<DiaryEntry>> = entriesState.map { state ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        val today = FolioDate.today()
        val mdKey = today.toMonthDayKey()
        list.filter { entry ->
            val d = FolioDate.parseOrNull(entry.entryDate) ?: return@filter false
            d.toMonthDayKey() == mdKey && d.year < today.year
        }.sortedByDescending { it.entryDate }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val alertItems: StateFlow<List<AlertItem>> = combine(
        remindersState,
        _nowMillis
    ) { state, now ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        val todayKey = FolioDate.fromEpochMillis(now).toMonthDayKey()
        val alerts = list.mapNotNull { rem ->
            val d = FolioDate.parseOrNull(rem.triggerDate)
            val isOnThisDay = rem.recurrenceMode == ReminderRecurrence.YEARLY && d?.toMonthDayKey() == todayKey
            val isDue = rem.triggerAtEpochMs in 1..now
            if (isDue || isOnThisDay) {
                AlertItem(
                    id = rem.id,
                    reminder = rem,
                    isOnThisDayMatch = isOnThisDay,
                    isDue = isDue
                )
            } else {
                null
            }
        }.sortedWith(
            compareBy<AlertItem> { it.reminder.alertRead }
                .thenByDescending { it.reminder.triggerAtEpochMs }
        )

        val newestUnread = alerts.firstOrNull { !it.reminder.alertRead && it.id !in seenLiveBannerIds }
        if (newestUnread != null) {
            seenLiveBannerIds.add(newestUnread.id)
            _inAppAlertBanner.value = newestUnread
        }
        alerts
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val unreadAlertsCount: StateFlow<Int> = alertItems.map { items ->
        items.count { !it.reminder.alertRead }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    fun dismissInAppBanner() {
        _inAppAlertBanner.value = null
    }

    fun selectTab(tab: FolioTab) {
        _activeTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleMoodFilter(mood: MoodTag?) {
        _selectedMoodFilter.value = if (_selectedMoodFilter.value == mood) null else mood
    }

    fun selectDate(date: FolioDate) {
        _selectedDate.value = date
        _displayedMonth.value = date.toYearMonth()
    }

    fun shiftMonth(delta: Int) {
        _displayedMonth.value = _displayedMonth.value.plusMonths(delta)
    }

    fun jumpToToday() {
        val today = FolioDate.today()
        _selectedDate.value = today
        _displayedMonth.value = today.toYearMonth()
    }

    fun saveEntryWithOptionalReminder(
        entryId: String?,
        title: String,
        content: String,
        mood: MoodTag,
        entryDate: String,
        tags: List<String>,
        attachReminder: Boolean,
        reminderId: String?,
        reminderDate: String,
        reminderTime: String,
        reminderRecurrence: ReminderRecurrence,
        reminderNote: String?,
        onSaved: () -> Unit
    ) {
        if (title.trim().isEmpty()) {
            _snackbarEvents.tryEmit("Please add a title for your diary page.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val entryResult = repository.saveEntry(
                entryId = entryId,
                title = title,
                content = content,
                mood = mood,
                entryDate = entryDate,
                tags = tags,
                hasReminder = attachReminder
            )
            entryResult.fold(
                onSuccess = { savedEntryId ->
                    if (attachReminder) {
                        val remResult = repository.saveReminder(
                            reminderId = reminderId,
                            title = title.trim(),
                            note = reminderNote,
                            linkedEntryId = savedEntryId,
                            triggerDate = reminderDate,
                            triggerTime = reminderTime,
                            recurrence = reminderRecurrence,
                            alertRead = false
                        )
                        remResult.fold(
                            onSuccess = { remId ->
                                val scheduled = ScheduledReminder(
                                    id = remId,
                                    title = title.trim(),
                                    note = reminderNote,
                                    linkedEntryId = savedEntryId,
                                    triggerDate = reminderDate,
                                    triggerTime = reminderTime,
                                    triggerAtEpochMs = FolioDate.parseOrNull(reminderDate)?.toEpochMillis(reminderTime)
                                        ?: System.currentTimeMillis(),
                                    recurrence = reminderRecurrence.wireKey
                                )
                                ReminderScheduler.scheduleReminder(appContext, scheduled)
                                _snackbarEvents.tryEmit("Page saved with reminder scheduled.")
                            },
                            onFailure = {
                                _snackbarEvents.tryEmit("Page saved, but reminder failed to schedule.")
                            }
                        )
                    } else {
                        if (!reminderId.isNullOrBlank()) {
                            repository.deleteReminder(reminderId)
                            ReminderScheduler.cancelReminder(appContext, reminderId)
                        }
                        _snackbarEvents.tryEmit(if (entryId == null) "Diary page saved." else "Diary page updated.")
                    }
                    _nowMillis.value = System.currentTimeMillis()
                    onSaved()
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Could not save diary page.")
                }
            )
            _isBusy.value = false
        }
    }

    fun toggleChecklistInEntry(entry: DiaryEntry, updatedMarkdown: String) {
        viewModelScope.launch {
            val result = repository.saveEntry(
                entryId = entry.id,
                title = entry.title,
                content = updatedMarkdown,
                mood = entry.moodTag,
                entryDate = entry.entryDate,
                tags = entry.tags,
                hasReminder = entry.hasReminder
            )
            result.onFailure {
                _snackbarEvents.tryEmit("Could not update checklist item.")
            }
        }
    }

    fun deleteEntry(entry: DiaryEntry, linkedReminders: List<ScheduledReminder>, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteEntry(entry.id)
            result.fold(
                onSuccess = {
                    linkedReminders.filter { it.linkedEntryId == entry.id }.forEach { rem ->
                        repository.deleteReminder(rem.id)
                        ReminderScheduler.cancelReminder(appContext, rem.id)
                    }
                    _snackbarEvents.tryEmit("Entry deleted.")
                    onDeleted()
                },
                onFailure = {
                    _snackbarEvents.tryEmit("Could not delete entry.")
                }
            )
            _isBusy.value = false
        }
    }

    fun saveStandaloneReminder(
        reminderId: String?,
        title: String,
        note: String?,
        linkedEntryId: String?,
        triggerDate: String,
        triggerTime: String,
        recurrence: ReminderRecurrence,
        onSaved: () -> Unit
    ) {
        if (title.trim().isEmpty()) {
            _snackbarEvents.tryEmit("Please add a reminder title.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveReminder(
                reminderId = reminderId,
                title = title,
                note = note,
                linkedEntryId = linkedEntryId,
                triggerDate = triggerDate,
                triggerTime = triggerTime,
                recurrence = recurrence,
                alertRead = false
            )
            result.fold(
                onSuccess = { savedId ->
                    if (!linkedEntryId.isNullOrBlank()) {
                        repository.updateEntryReminderFlag(linkedEntryId, true)
                    }
                    ReminderScheduler.scheduleReminder(
                        appContext,
                        ScheduledReminder(
                            id = savedId,
                            title = title.trim(),
                            note = note,
                            linkedEntryId = linkedEntryId,
                            triggerDate = triggerDate,
                            triggerTime = triggerTime,
                            recurrence = recurrence.wireKey
                        )
                    )
                    _nowMillis.value = System.currentTimeMillis()
                    _snackbarEvents.tryEmit("Reminder saved.")
                    onSaved()
                },
                onFailure = {
                    _snackbarEvents.tryEmit("Could not save reminder.")
                }
            )
            _isBusy.value = false
        }
    }

    fun markAlertRead(reminderId: String, read: Boolean) {
        viewModelScope.launch {
            val result = repository.setReminderRead(reminderId, read)
            result.onSuccess {
                if (read && _inAppAlertBanner.value?.id == reminderId) {
                    _inAppAlertBanner.value = null
                }
            }.onFailure {
                _snackbarEvents.tryEmit("Could not update alert status.")
            }
        }
    }

    fun markAllAlertsRead() {
        val unreadIds = alertItems.value.filter { !it.reminder.alertRead }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            val result = repository.markAllRemindersRead(unreadIds)
            result.fold(
                onSuccess = {
                    _inAppAlertBanner.value = null
                    _snackbarEvents.tryEmit("All alerts marked as read.")
                },
                onFailure = {
                    _snackbarEvents.tryEmit("Could not mark all alerts read.")
                }
            )
        }
    }

    fun deleteReminder(reminder: ScheduledReminder) {
        viewModelScope.launch {
            val result = repository.deleteReminder(reminder.id)
            result.fold(
                onSuccess = {
                    ReminderScheduler.cancelReminder(appContext, reminder.id)
                    if (!reminder.linkedEntryId.isNullOrBlank()) {
                        val remaining = (remindersState.value as? UiState.Success)?.data
                            ?.any { it.id != reminder.id && it.linkedEntryId == reminder.linkedEntryId } == true
                        if (!remaining) {
                            repository.updateEntryReminderFlag(reminder.linkedEntryId, false)
                        }
                    }
                    _snackbarEvents.tryEmit("Reminder removed.")
                },
                onFailure = {
                    _snackbarEvents.tryEmit("Could not remove reminder.")
                }
            )
        }
    }

    fun buildJsonBackupString(): String {
        val entries = (entriesState.value as? UiState.Success)?.data ?: emptyList()
        val reminders = (remindersState.value as? UiState.Success)?.data ?: emptyList()
        return IcsAndBackupUtil.exportBackupJson(entries, reminders)
    }

    fun importBackupJson(rawJson: String, onComplete: (BackupImportSummary) -> Unit = {}) {
        val parsed = IcsAndBackupUtil.parseBackupJson(rawJson)
        parsed.fold(
            onSuccess = { data ->
                if (data.entries.isEmpty() && data.reminders.isEmpty()) {
                    _snackbarEvents.tryEmit("Backup file contains no entries or reminders.")
                    return@fold
                }
                viewModelScope.launch {
                    _isBusy.value = true
                    val result = repository.importBackup(data.entries, data.reminders)
                    result.fold(
                        onSuccess = { summary ->
                            _snackbarEvents.tryEmit(
                                "Restored ${summary.entriesImported} pages and ${summary.remindersImported} reminders."
                            )
                            onComplete(summary)
                        },
                        onFailure = {
                            _snackbarEvents.tryEmit("Failed to restore backup into cloud sync.")
                        }
                    )
                    _isBusy.value = false
                }
            },
            onFailure = { err ->
                _snackbarEvents.tryEmit(err.message ?: "Invalid backup JSON file.")
            }
        )
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }
}
