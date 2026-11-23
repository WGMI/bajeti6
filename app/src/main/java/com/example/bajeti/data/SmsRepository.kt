package com.example.bajeti.data

import android.content.Context
import android.provider.Telephony
import com.example.bajeti.monitoring.Monitoring
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

private const val BATCH_SIZE = 100

data class DeviceSmsMessage(val id: Long, val body: String, val timestampMillis: Long)

data class SmsImportResult(
    val found: Int = 0,
    val batchCount: Int = 0,
    val created: Int = 0,
    val duplicates: Int = 0,
    val ignored: Int = 0,
    val failed: Int = 0,
    val error: String? = null,
)

class SmsRepository(
    private val context: Context,
    private val prefs: SmsPreferences,
    private val api: SmsApiService,
) {
    private val importLocks = ConcurrentHashMap<String, Mutex>()

    private fun lockFor(sender: String): Mutex =
        importLocks.computeIfAbsent(normalizeSender(sender)) { Mutex() }

    fun isImporting(sender: String): Boolean = lockFor(sender).isLocked

    suspend fun loadNewMessages(sender: String): List<DeviceSmsMessage> {
        val afterId = prefs.getCursor(sender)
        val startAt = prefs.getStartDate(sender)
        val dismissed = prefs.getDismissedIds(sender) + SmsInboxSync(context).handledIds(sender)
        val messages = loadMessages(sender, afterId, startAt)
        return if (dismissed.isEmpty()) messages else messages.filter { it.id !in dismissed }
    }

    /** Timestamp of the last SMS message covered by the import cursor, or -1 if none. */
    suspend fun getLastImportedTimestamp(sender: String): Long {
        val cursorId = prefs.getCursor(sender)
        if (cursorId <= -1L) return -1L
        return getMessageTimestamp(cursorId) ?: -1L
    }

    /**
     * Moves the cursor to just before [startAtMillis] so messages from that date onward
     * appear as new again (for re-scan) while still respecting the cursor after import.
     */
    suspend fun rewindCursorForStartDate(sender: String, startAtMillis: Long) {
        val projection = arrayOf(Telephony.Sms._ID)
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            projection,
            "${Telephony.Sms.ADDRESS} = ? AND ${Telephony.Sms.DATE} < ?",
            arrayOf(sender, startAtMillis.toString()),
            "${Telephony.Sms._ID} DESC",
        )
        val idBefore = cursor?.use { if (it.moveToFirst()) it.getLong(0) else -1L } ?: -1L
        prefs.saveCursor(sender, idBefore)
    }

    suspend fun finishImport(sender: String) {
        val newCursor = prefs.getCursor(sender)
        prefs.pruneDismissedIds(sender, newCursor)
    }

    private fun getMessageTimestamp(id: Long): Long? {
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms.DATE),
            "${Telephony.Sms._ID} = ?",
            arrayOf(id.toString()),
            null,
        ) ?: return null
        return cursor.use {
            if (it.moveToFirst()) it.getLong(0) else null
        }
    }

    fun loadSenders(): List<String> {
        val projection = arrayOf(Telephony.Sms.ADDRESS)
        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC",
        ) ?: return emptyList()

        // Deduplicate by exact trimmed address — case is preserved so "Equity Bank"
        // and "EQUITY BANK" stay separate (they're distinct ADDRESS values in the provider).
        // Phone numbers still deduplicate because the same digits appear identically.
        val seen = LinkedHashSet<String>()
        cursor.use {
            val col = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            while (it.moveToNext()) {
                val addr = it.getString(col)?.trim() ?: continue
                if (addr.isNotBlank()) seen.add(addr)
            }
        }
        return seen.toList()
    }

    fun loadMessagesForUpload(sender: String, afterId: Long, startAtMillis: Long): List<DeviceSmsMessage> =
        loadMessages(sender, afterId, startAtMillis)

    private fun loadMessages(sender: String, afterId: Long, startAtMillis: Long): List<DeviceSmsMessage> {
        val projection = arrayOf(Telephony.Sms._ID, Telephony.Sms.BODY, Telephony.Sms.DATE)

        val selectionParts = mutableListOf("${Telephony.Sms.ADDRESS} = ?")
        val selectionArgs = mutableListOf(sender)

        if (afterId > -1L) {
            selectionParts.add("${Telephony.Sms._ID} > ?")
            selectionArgs.add(afterId.toString())
        }
        if (startAtMillis > -1L) {
            selectionParts.add("${Telephony.Sms.DATE} >= ?")
            selectionArgs.add(startAtMillis.toString())
        }

        val cursor = context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            projection,
            selectionParts.joinToString(" AND "),
            selectionArgs.toTypedArray(),
            "${Telephony.Sms._ID} ASC",
        ) ?: return emptyList()

        val result = mutableListOf<DeviceSmsMessage>()
        cursor.use {
            val idCol = it.getColumnIndexOrThrow(Telephony.Sms._ID)
            val bodyCol = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateCol = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (it.moveToNext()) {
                result.add(
                    DeviceSmsMessage(
                        id = it.getLong(idCol),
                        body = it.getString(bodyCol) ?: "",
                        timestampMillis = it.getLong(dateCol),
                    )
                )
            }
        }
        return result
    }

    suspend fun importSender(
        sender: String,
        token: String,
        onProgress: suspend (batchDone: Int, batchTotal: Int) -> Unit,
    ): SmsImportResult = lockFor(sender).withLock {
        runCatching { SmsInboxSync(context).uploadAndReconcile(token) }
        val messages = loadNewMessages(sender)

        if (messages.isEmpty()) return SmsImportResult(found = 0)

        val accountId = prefs.getDefaultAccountId(sender)
        val batches = messages.chunked(BATCH_SIZE)
        var totalCreated = 0
        var totalDuplicates = 0
        var totalIgnored = 0
        var totalFailed = 0

        try {
            for ((index, batch) in batches.withIndex()) {
                val response = api.importBulk(
                    authorization = "Bearer $token",
                    request = SmsBulkRequest(
                        messages = batch.map { SmsBulkMessage(it.body, it.timestampMillis) },
                        accountId = accountId,
                        timestamp = batch.last().timestampMillis,
                    ),
                )
                totalCreated += response.summary.created
                totalDuplicates += response.summary.duplicates
                totalIgnored += response.summary.ignored
                totalFailed += response.summary.failed

                // A failed item must stay retryable; idempotency protects successful items on retry.
                if (response.summary.failed > 0) error("Some messages failed to sync. Retry to finish.")
                prefs.saveCursor(sender, batch.maxOf { it.id })
                onProgress(index + 1, batches.size)
            }
        } catch (e: Exception) {
            Monitoring.captureException(
                e,
                "sms_import",
                mapOf(
                    "batchCount" to batches.size,
                    "created" to totalCreated,
                    "duplicates" to totalDuplicates,
                    "ignored" to totalIgnored,
                    "failed" to totalFailed,
                ),
            )
            return SmsImportResult(
                found = messages.size,
                batchCount = batches.size,
                created = totalCreated,
                duplicates = totalDuplicates,
                ignored = totalIgnored,
                failed = totalFailed,
                error = e.message ?: "Network error",
            )
        }

        return SmsImportResult(
            found = messages.size,
            batchCount = batches.size,
            created = totalCreated,
            duplicates = totalDuplicates,
            ignored = totalIgnored,
            failed = totalFailed,
        )
    }
}
