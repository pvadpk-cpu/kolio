package com.example.data

import android.content.Context
import com.example.R
import com.example.model.BackupImportSummary
import com.example.model.DiaryEntry
import com.example.model.MoodTag
import com.example.model.ReminderRecurrence
import com.example.model.ScheduledReminder
import com.example.util.FolioDate
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FolioRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google before accessing Folio.")
        }
        return uid
    }

    private fun entriesCollection(uid: String) =
        db.collection("users").document(uid).collection("entries")

    private fun remindersCollection(uid: String) =
        db.collection("users").document(uid).collection("reminders")

    fun observeEntries(): Flow<List<DiaryEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/entries"
        emitAll(
            entriesCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DiaryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<DiaryEntry> { it.entryDate }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeReminders(): Flow<List<ScheduledReminder>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/reminders"
        emitAll(
            remindersCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduledReminder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.triggerAtEpochMs }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveEntry(
        entryId: String?,
        title: String,
        content: String,
        mood: MoodTag,
        entryDate: String,
        tags: List<String>,
        hasReminder: Boolean
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Entry title cannot be empty." }
        val boundedTitle = cleanTitle.take(160)
        val boundedContent = content.take(20000)
        val validDate = if (FolioDate.parseOrNull(entryDate) != null) entryDate else FolioDate.today().toIsoString()
        val boundedTags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(8)

        val isCreate = entryId.isNullOrBlank()
        val docRef = if (isCreate) entriesCollection(uid).document() else entriesCollection(uid).document(entryId!!)
        val op = if (isCreate) OperationType.CREATE else OperationType.UPDATE

        return try {
            if (isCreate) {
                val payload = mapOf<String, Any?>(
                    "title" to boundedTitle,
                    "content" to boundedContent,
                    "mood" to mood.wireKey,
                    "entryDate" to validDate,
                    "tags" to boundedTags,
                    "hasReminder" to hasReminder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "title" to boundedTitle,
                    "content" to boundedContent,
                    "mood" to mood.wireKey,
                    "entryDate" to validDate,
                    "tags" to boundedTags,
                    "hasReminder" to hasReminder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateEntryReminderFlag(entryId: String, hasReminder: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/entries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Entry ID required" }
            val docRef = entriesCollection(uid).document(entryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "hasReminder" to hasReminder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/entries/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Entry ID required" }
            val docRef = entriesCollection(uid).document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveReminder(
        reminderId: String?,
        title: String,
        note: String?,
        linkedEntryId: String?,
        triggerDate: String,
        triggerTime: String,
        recurrence: ReminderRecurrence,
        alertRead: Boolean
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Reminder title cannot be empty." }
        val boundedTitle = cleanTitle.take(160)
        val cleanNote = note?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }
        val cleanLinkedEntryId = linkedEntryId?.trim()?.take(128)?.takeIf {
            it.isNotEmpty() && SAFE_ID_REGEX.matches(it)
        }
        val validDate = if (FolioDate.parseOrNull(triggerDate) != null) triggerDate else FolioDate.today().toIsoString()
        val validTime = if (FolioDate.isValidTime24(triggerTime)) triggerTime else "09:00"
        val epochMs = FolioDate.parseOrNull(validDate)?.toEpochMillis(validTime)?.coerceAtLeast(1L)
            ?: System.currentTimeMillis()

        val isCreate = reminderId.isNullOrBlank()
        val docRef = if (isCreate) remindersCollection(uid).document() else remindersCollection(uid).document(reminderId!!)
        val op = if (isCreate) OperationType.CREATE else OperationType.UPDATE

        return try {
            if (isCreate) {
                val payload = mapOf<String, Any?>(
                    "title" to boundedTitle,
                    "note" to cleanNote,
                    "linkedEntryId" to cleanLinkedEntryId,
                    "triggerDate" to validDate,
                    "triggerTime" to validTime,
                    "triggerAtEpochMs" to epochMs,
                    "recurrence" to recurrence.wireKey,
                    "alertRead" to alertRead,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to boundedTitle,
                    "triggerDate" to validDate,
                    "triggerTime" to validTime,
                    "triggerAtEpochMs" to epochMs,
                    "recurrence" to recurrence.wireKey,
                    "alertRead" to alertRead,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["note"] = cleanNote ?: FieldValue.delete()
                updates["linkedEntryId"] = cleanLinkedEntryId ?: FieldValue.delete()
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun setReminderRead(reminderId: String, read: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            require(reminderId.isNotBlank()) { "Reminder ID required" }
            val docRef = remindersCollection(uid).document(reminderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "alertRead" to read,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllRemindersRead(reminderIds: List<String>): Result<Unit> {
        if (reminderIds.isEmpty()) return Result.success(Unit)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders"
        return try {
            val uid = requireUserId()
            path = "users/$uid/reminders"
            reminderIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(
                        remindersCollection(uid).document(id),
                        mapOf("alertRead" to true, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(reminderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            require(reminderId.isNotBlank()) { "Reminder ID required" }
            val docRef = remindersCollection(uid).document(reminderId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importBackup(
        entries: List<DiaryEntry>,
        reminders: List<ScheduledReminder>
    ): Result<BackupImportSummary> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            var entryCount = 0
            var reminderCount = 0
            val idMap = mutableMapOf<String, String>()

            entries.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { entry ->
                    val newDoc = entriesCollection(uid).document()
                    if (entry.id.isNotBlank()) {
                        idMap[entry.id] = newDoc.id
                    }
                    val payload = mapOf<String, Any>(
                        "title" to entry.title.trim().take(160).ifEmpty { "Untitled page" },
                        "content" to entry.content.take(20000),
                        "mood" to MoodTag.fromWireKey(entry.mood).wireKey,
                        "entryDate" to (if (FolioDate.parseOrNull(entry.entryDate) != null) entry.entryDate else FolioDate.today().toIsoString()),
                        "tags" to entry.tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(8),
                        "hasReminder" to entry.hasReminder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(newDoc, payload)
                    entryCount++
                }
                batch.commit().await()
            }

            reminders.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { rem ->
                    val newDoc = remindersCollection(uid).document()
                    val validDate = if (FolioDate.parseOrNull(rem.triggerDate) != null) rem.triggerDate else FolioDate.today().toIsoString()
                    val validTime = if (FolioDate.isValidTime24(rem.triggerTime)) rem.triggerTime else "09:00"
                    val epoch = FolioDate.parseOrNull(validDate)?.toEpochMillis(validTime)?.coerceAtLeast(1L)
                        ?: System.currentTimeMillis()
                    val mappedLinked = rem.linkedEntryId?.let { idMap[it] }
                    val payload = mapOf<String, Any?>(
                        "title" to rem.title.trim().take(160).ifEmpty { "Reminder" },
                        "note" to rem.note?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                        "linkedEntryId" to mappedLinked,
                        "triggerDate" to validDate,
                        "triggerTime" to validTime,
                        "triggerAtEpochMs" to epoch,
                        "recurrence" to ReminderRecurrence.fromWireKey(rem.recurrence).wireKey,
                        "alertRead" to rem.alertRead,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(newDoc, payload)
                    reminderCount++
                }
                batch.commit().await()
            }

            Result.success(BackupImportSummary(entryCount, reminderCount))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    companion object {
        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
