package com.example.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.MoodAnxiousBg
import com.example.ui.theme.MoodAnxiousTint
import com.example.ui.theme.MoodCalmBg
import com.example.ui.theme.MoodCalmTint
import com.example.ui.theme.MoodEnergeticBg
import com.example.ui.theme.MoodEnergeticTint
import com.example.ui.theme.MoodGratefulBg
import com.example.ui.theme.MoodGratefulTint
import com.example.ui.theme.MoodInspiredBg
import com.example.ui.theme.MoodInspiredTint
import com.example.ui.theme.MoodJoyfulBg
import com.example.ui.theme.MoodJoyfulTint
import com.example.ui.theme.MoodReflectiveBg
import com.example.ui.theme.MoodReflectiveTint
import com.example.ui.theme.MoodTiredBg
import com.example.ui.theme.MoodTiredTint
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MoodTag(
    val wireKey: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val containerLight: Color
) {
    JOYFUL("joyful", "Joyful", Icons.Outlined.SentimentSatisfied, MoodJoyfulTint, MoodJoyfulBg),
    CALM("calm", "Calm", Icons.Outlined.Spa, MoodCalmTint, MoodCalmBg),
    GRATEFUL("grateful", "Grateful", Icons.Outlined.FavoriteBorder, MoodGratefulTint, MoodGratefulBg),
    REFLECTIVE("reflective", "Reflective", Icons.Outlined.MenuBook, MoodReflectiveTint, MoodReflectiveBg),
    ENERGETIC("energetic", "Energetic", Icons.Outlined.Bolt, MoodEnergeticTint, MoodEnergeticBg),
    ANXIOUS("anxious", "Anxious", Icons.Outlined.WaterDrop, MoodAnxiousTint, MoodAnxiousBg),
    TIRED("tired", "Tired", Icons.Outlined.Bedtime, MoodTiredTint, MoodTiredBg),
    INSPIRED("inspired", "Inspired", Icons.Outlined.AutoAwesome, MoodInspiredTint, MoodInspiredBg);

    companion object {
        fun fromWireKey(raw: String?): MoodTag {
            if (raw.isNullOrBlank()) return REFLECTIVE
            return entries.firstOrNull { it.wireKey.equals(raw, ignoreCase = true) } ?: REFLECTIVE
        }
    }
}

enum class ReminderRecurrence(val wireKey: String, val label: String) {
    ONCE("once", "Once"),
    YEARLY("yearly", "Yearly (On This Day)");

    companion object {
        fun fromWireKey(raw: String?): ReminderRecurrence {
            return entries.firstOrNull { it.wireKey.equals(raw, ignoreCase = true) } ?: ONCE
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DiaryEntry(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val mood: String = MoodTag.REFLECTIVE.wireKey,
    val entryDate: String = "",
    val tags: List<String> = emptyList(),
    val hasReminder: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val moodTag: MoodTag
        get() = MoodTag.fromWireKey(mood)
}

@Keep
@IgnoreExtraProperties
data class ScheduledReminder(
    @DocumentId val id: String = "",
    val title: String = "",
    val note: String? = null,
    val linkedEntryId: String? = null,
    val triggerDate: String = "",
    val triggerTime: String = "09:00",
    val triggerAtEpochMs: Long = 0L,
    val recurrence: String = ReminderRecurrence.ONCE.wireKey,
    val alertRead: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val recurrenceMode: ReminderRecurrence
        get() = ReminderRecurrence.fromWireKey(recurrence)
}

data class AlertItem(
    val id: String,
    val reminder: ScheduledReminder,
    val isOnThisDayMatch: Boolean,
    val isDue: Boolean
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BackupImportSummary(
    val entriesImported: Int,
    val remindersImported: Int
)

enum class FolioTab(val route: String) {
    JOURNAL("journal"),
    CALENDAR("calendar"),
    REMINDERS("reminders")
}
