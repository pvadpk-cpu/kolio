package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.model.DiaryEntry
import com.example.model.MoodTag
import com.example.model.ReminderRecurrence
import com.example.model.ScheduledReminder
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ParsedBackup(
    val entries: List<DiaryEntry>,
    val reminders: List<ScheduledReminder>
)

object IcsAndBackupUtil {

    private const val BACKUP_VERSION = 1

    /** Build standards-compliant RFC 5545 .ics content for one or more reminders. */
    fun buildIcsContent(reminders: List<ScheduledReminder>, calendarTitle: String = "Folio"): String {
        val dtStamp = formatUtcIcs(System.currentTimeMillis())
        return buildString {
            appendLine("BEGIN:VCALENDAR")
            appendLine("VERSION:2.0")
            appendLine("PRODID:-//Folio//Diary and Calendar//EN")
            appendLine("CALSCALE:GREGORIAN")
            appendLine("METHOD:PUBLISH")
            appendLine("X-WR-CALNAME:${escapeIcs(calendarTitle)}")
            reminders.forEach { reminder ->
                val startMs = FolioDate.parseOrNull(reminder.triggerDate)
                    ?.toEpochMillis(reminder.triggerTime)
                    ?: reminder.triggerAtEpochMs.takeIf { it > 0L }
                    ?: System.currentTimeMillis()
                val endMs = startMs + 30L * 60L * 1000L // 30-min event block
                val uid = "${reminder.id.ifBlank { startMs.toString() }}@folio.diary"
                appendLine("BEGIN:VEVENT")
                appendLine("UID:${escapeIcs(uid)}")
                appendLine("DTSTAMP:$dtStamp")
                appendLine("DTSTART:${formatUtcIcs(startMs)}")
                appendLine("DTEND:${formatUtcIcs(endMs)}")
                appendLine("SUMMARY:${escapeIcs(reminder.title)}")
                val desc = reminder.note?.takeIf { it.isNotBlank() } ?: "Scheduled from Folio Diary"
                appendLine("DESCRIPTION:${escapeIcs(desc)}")
                if (reminder.recurrenceMode == ReminderRecurrence.YEARLY) {
                    appendLine("RRULE:FREQ=YEARLY")
                }
                appendLine("BEGIN:VALARM")
                appendLine("ACTION:DISPLAY")
                appendLine("DESCRIPTION:${escapeIcs(reminder.title)}")
                appendLine("TRIGGER:-PT5M")
                appendLine("END:VALARM")
                appendLine("END:VEVENT")
            }
            appendLine("END:VCALENDAR")
        }
    }

    /** Convenience builder for exporting a diary date without a specific time reminder. */
    fun buildDateEntryIcs(dateIso: String, title: String, note: String?): String {
        val date = FolioDate.parseOrNull(dateIso) ?: FolioDate.today()
        val temp = ScheduledReminder(
            id = "date-${date.toIsoString()}",
            title = title,
            note = note,
            triggerDate = date.toIsoString(),
            triggerTime = "09:00",
            triggerAtEpochMs = date.toEpochMillis("09:00"),
            recurrence = ReminderRecurrence.YEARLY.wireKey
        )
        return buildIcsContent(listOf(temp))
    }

    fun shareIcsFile(context: Context, fileName: String, icsContent: String) {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "folio_event.ics" }
        val finalName = if (safeName.endsWith(".ics")) safeName else "$safeName.ics"
        val dir = File(context.cacheDir, "ics").apply { mkdirs() }
        val outFile = File(dir, finalName)
        outFile.writeText(icsContent, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Folio Calendar Reminder")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export .ics to Calendar").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun formatUtcIcs(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMs))
    }

    private fun escapeIcs(raw: String): String =
        raw.replace("\\", "\\\\")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .replace(";", "\\;")
            .replace(",", "\\,")

    /** Serialize all synced entries and reminders into a clean versioned JSON backup string. */
    fun exportBackupJson(
        entries: List<DiaryEntry>,
        reminders: List<ScheduledReminder>
    ): String {
        val entriesArray = JSONArray()
        entries.forEach { entry ->
            entriesArray.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("title", entry.title)
                    put("content", entry.content)
                    put("mood", entry.mood)
                    put("entryDate", entry.entryDate)
                    put("tags", JSONArray(entry.tags))
                    put("hasReminder", entry.hasReminder)
                }
            )
        }
        val remindersArray = JSONArray()
        reminders.forEach { rem ->
            remindersArray.put(
                JSONObject().apply {
                    put("id", rem.id)
                    put("title", rem.title)
                    put("note", rem.note ?: "")
                    put("linkedEntryId", rem.linkedEntryId ?: "")
                    put("triggerDate", rem.triggerDate)
                    put("triggerTime", rem.triggerTime)
                    put("triggerAtEpochMs", rem.triggerAtEpochMs)
                    put("recurrence", rem.recurrence)
                    put("alertRead", rem.alertRead)
                }
            )
        }
        return JSONObject().apply {
            put("app", "Folio")
            put("version", BACKUP_VERSION)
            put("exportedAt", FolioDate.today().toIsoString())
            put("entries", entriesArray)
            put("reminders", remindersArray)
        }.toString(2)
    }

    /** Parse and sanitize JSON backup content safely before importing into Firestore. */
    fun parseBackupJson(rawJson: String): Result<ParsedBackup> {
        return try {
            val root = JSONObject(rawJson)
            val entries = mutableListOf<DiaryEntry>()
            val entriesArr = root.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until entriesArr.length()) {
                val obj = entriesArr.optJSONObject(i) ?: continue
                val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
                val tags = mutableListOf<String>()
                for (j in 0 until tagsArr.length()) {
                    val t = tagsArr.optString(j).trim().take(40)
                    if (t.isNotEmpty() && tags.size < 8) tags.add(t)
                }
                val rawDate = obj.optString("entryDate")
                val safeDate = if (FolioDate.parseOrNull(rawDate) != null) rawDate else FolioDate.today().toIsoString()
                entries.add(
                    DiaryEntry(
                        id = obj.optString("id"),
                        title = obj.optString("title").trim().take(160).ifEmpty { "Untitled page" },
                        content = obj.optString("content").take(20000),
                        mood = MoodTag.fromWireKey(obj.optString("mood")).wireKey,
                        entryDate = safeDate,
                        tags = tags,
                        hasReminder = obj.optBoolean("hasReminder", false)
                    )
                )
            }

            val reminders = mutableListOf<ScheduledReminder>()
            val remArr = root.optJSONArray("reminders") ?: JSONArray()
            for (i in 0 until remArr.length()) {
                val obj = remArr.optJSONObject(i) ?: continue
                val rawDate = obj.optString("triggerDate")
                val safeDate = if (FolioDate.parseOrNull(rawDate) != null) rawDate else FolioDate.today().toIsoString()
                val rawTime = obj.optString("triggerTime")
                val safeTime = if (FolioDate.isValidTime24(rawTime)) rawTime else "09:00"
                val epoch = FolioDate.parseOrNull(safeDate)?.toEpochMillis(safeTime)?.coerceAtLeast(1L)
                    ?: System.currentTimeMillis()
                reminders.add(
                    ScheduledReminder(
                        id = obj.optString("id"),
                        title = obj.optString("title").trim().take(160).ifEmpty { "Reminder" },
                        note = obj.optString("note").trim().take(1000).takeIf { it.isNotEmpty() },
                        linkedEntryId = obj.optString("linkedEntryId").trim().takeIf { it.isNotEmpty() },
                        triggerDate = safeDate,
                        triggerTime = safeTime,
                        triggerAtEpochMs = epoch,
                        recurrence = ReminderRecurrence.fromWireKey(obj.optString("recurrence")).wireKey,
                        alertRead = obj.optBoolean("alertRead", false)
                    )
                )
            }
            Result.success(ParsedBackup(entries, reminders))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Could not read backup file. Please choose a valid Folio JSON backup."))
        }
    }
}
