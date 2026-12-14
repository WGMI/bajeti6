package com.example.bajeti.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.Constraints
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.TimeUnit

data class InboxUploadMessage(val localId: Long, val sender: String, val message: String, val timestamp: Long, val accountId: String?)
data class InboxUploadRequest(val deviceId: String, val messages: List<InboxUploadMessage>)
data class InboxReceipt(val localId: Long, val id: String, val status: String)
data class InboxUploadResponse(val receipts: List<InboxReceipt> = emptyList())
data class InboxMessageState(val id: String, val status: String)
data class InboxStateResponse(val messages: List<InboxMessageState> = emptyList(), val cursor: String? = null)
data class PendingSmsSummary(
    val savedBalance: Double = 0.0,
    val income: Double = 0.0,
    val expenses: Double = 0.0,
    val balance: Double = 0.0,
    val count: Int = 0,
    val needsReview: Int = 0,
    val lastUploadedAt: String? = null,
)
data class InboxSummaryResponse(val summary: PendingSmsSummary)
data class InboxActionRequest(val ids: List<String>, val action: String)
data class InboxActionResponse(val results: List<InboxActionResult> = emptyList())
data class InboxActionResult(val id: String, val status: String, val error: String? = null)

/** Upload cursors are separate from import cursors and scoped to the signed-in user. */
class SmsInboxSync(private val context: Context) {
    companion object { private val mutex = Mutex() }
    private val local = context.getSharedPreferences("bajeti_sms_inbox", Context.MODE_PRIVATE)
    private val gson = Gson()

    private fun mappings(userId: String, sender: String): Map<String, String> {
        val type = object : TypeToken<Map<String, String>>() {}.type
        return gson.fromJson<Map<String, String>>(local.getString("map_${userId}_$sender", "{}"), type) ?: emptyMap()
    }

    suspend fun handledIds(sender: String): Set<Long> {
        val userId = Clerk.userFlow.first()?.id ?: return emptySet()
        return local.getStringSet("handled_${userId}_$sender", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    private fun serverStates(userId: String): MutableMap<String, String> {
        val type = object : TypeToken<Map<String, String>>() {}.type
        return gson.fromJson<Map<String, String>>(local.getString("states_$userId", "{}"), type)?.toMutableMap() ?: mutableMapOf()
    }

    /**
     * Uploads new messages from watched senders and mirrors the server's inbox statuses.
     * Returns true when anything changed, so callers can skip refreshing the widget otherwise.
     * A run with nothing new makes no network calls, apart from an hourly heartbeat and reconcile.
     */
    suspend fun uploadAndReconcile(token: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) return@withLock false
            val userId = Clerk.userFlow.first()?.id ?: return@withLock false
            val prefs = SmsPreferences(context.smsDataStore)
            val repo = SmsRepository(context, prefs, ApiClient.smsApi)
            val senders = prefs.watchedSendersFlow.first()
            val deviceId = local.getString("device_id", null) ?: UUID.randomUUID().toString().also { local.edit().putString("device_id", it).commit() }
            val now = System.currentTimeMillis()
            var uploaded = false
            for (sender in senders) {
                val cursorKey = "upload_${userId}_$sender"
                val start = prefs.getStartDate(sender)
                val startKey = "start_${userId}_$sender"
                // Changing the scan date must also rescan the upload window; server dedupes retries.
                val afterId = if (local.getLong(startKey, Long.MIN_VALUE) == start) local.getLong(cursorKey, -1L) else -1L
                val messages = repo.loadMessagesForUpload(sender, maxOf(afterId, prefs.getCursor(sender)), start)
                val dismissed = prefs.getDismissedIds(sender)
                val map = mappings(userId, sender).toMutableMap()
                for (batch in messages.chunked(100)) {
                    val uploadBatch = batch.filter { it.id !in dismissed }
                    val response = ApiClient.smsApi.uploadInbox("Bearer $token", InboxUploadRequest(deviceId, uploadBatch.map {
                        InboxUploadMessage(it.id, sender, it.body, it.timestampMillis, prefs.getDefaultAccountId(sender))
                    }))
                    if (response.receipts.size != uploadBatch.size) error("Incomplete upload acknowledgement")
                    for (receipt in response.receipts) map[receipt.localId.toString()] = receipt.id
                    local.edit().putString("map_${userId}_$sender", gson.toJson(map))
                        .putLong(cursorKey, batch.maxOf { it.id }).putLong(startKey, start).commit()
                    uploaded = true
                }
            }
            val heartbeatKey = "heartbeat_$userId"
            if (uploaded) {
                local.edit().putLong(heartbeatKey, now).commit()
            } else if (now - local.getLong(heartbeatKey, 0L) >= HEARTBEAT_INTERVAL_MS) {
                // Hourly heartbeat reports that an idle phone is still connected.
                ApiClient.smsApi.uploadInbox("Bearer $token", InboxUploadRequest(deviceId, emptyList()))
                local.edit().putLong(heartbeatKey, now).commit()
            }

            val states = serverStates(userId)
            val needsDismissal = senders.any { sender ->
                val dismissed = prefs.getDismissedIds(sender)
                mappings(userId, sender).any { (id, inboxId) -> id.toLongOrNull() in dismissed && states[inboxId] != "dismissed" && states[inboxId] != "synced" }
            }
            val reconciledKey = "reconciled_$userId"
            val stateCursorKey = "state_cursor_$userId"
            if (!uploaded && !needsDismissal && states.isNotEmpty() && now - local.getLong(reconciledKey, 0L) < RECONCILE_INTERVAL_MS) {
                return@withLock false
            }
            // Only rows changed since the last reconcile; older servers ignore `since` and send everything.
            val response = ApiClient.smsApi.inboxState("Bearer $token", local.getString(stateCursorKey, null))
            var changed = uploaded || response.messages.any { states[it.id] != it.status }
            for (state in response.messages) states[state.id] = state.status
            for (sender in senders) {
                // Propagate local dismissals (including successful individual saves) to the inbox.
                val dismissed = prefs.getDismissedIds(sender)
                val pendingDismissals = mappings(userId, sender).filter { (id, inboxId) -> id.toLongOrNull() in dismissed && states[inboxId] == "pending" }.values.toList()
                for (batch in pendingDismissals.chunked(100)) {
                    val results = ApiClient.smsApi.inboxAction("Bearer $token", InboxActionRequest(batch, "dismiss")).results
                    for (result in results) if (result.status == "dismissed") states[result.id] = "dismissed"
                    changed = true
                }
                val handled = mappings(userId, sender).filterValues { states[it] in setOf("synced", "dismissed") }.keys
                local.edit().putStringSet("handled_${userId}_$sender", handled).commit()
            }
            local.edit()
                .putString("states_$userId", gson.toJson(states))
                .putString(stateCursorKey, response.cursor ?: local.getString(stateCursorKey, null))
                .putLong(reconciledKey, now)
                .commit()
            changed
        }
    }
}

private val HEARTBEAT_INTERVAL_MS = TimeUnit.HOURS.toMillis(1)
private val RECONCILE_INTERVAL_MS = TimeUnit.HOURS.toMillis(1)

class SmsInboxWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            val token = withTimeoutOrNull(20000) {
                Clerk.isInitialized.first { it }
                when (val result = Clerk.auth.getToken()) {
                    is ClerkResult.Success -> result.value
                    else -> null
                }
            } ?: return if (Clerk.userFlow.first() == null) Result.success() else Result.retry()
            if (SmsInboxSync(applicationContext).uploadAndReconcile(token)) {
                com.example.bajeti.widget.enqueueWidgetRefresh(applicationContext)
            }
            Result.success()
        } catch (_: Exception) { Result.retry() }
    }
}

private var inboxObserver: ContentObserver? = null

fun scheduleSmsInbox(context: Context) {
    if (inboxObserver == null && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) {
        val appContext = context.applicationContext
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            // Fires for every SMS database change (reads, OTPs, deletions); coalesce bursts into one run.
            override fun onChange(selfChange: Boolean) { enqueueSmsInboxUpload(appContext, OBSERVER_DEBOUNCE_SECONDS) }
        }
        try {
            appContext.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
            inboxObserver = observer
        } catch (_: SecurityException) { /* Retry registration after SMS permission is restored. */ }
    }
    val work = WorkManager.getInstance(context)
    val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    work.enqueueUniquePeriodicWork("sms_inbox_upload", ExistingPeriodicWorkPolicy.UPDATE,
        PeriodicWorkRequestBuilder<SmsInboxWorker>(30, TimeUnit.MINUTES).setConstraints(constraints).build())
    enqueueSmsInboxUpload(context)
}

private const val OBSERVER_DEBOUNCE_SECONDS = 20L

private fun enqueueSmsInboxUpload(context: Context, delaySeconds: Long = 0L) {
    val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    // REPLACE restarts the delay, so a burst of SMS database changes leads to a single upload.
    WorkManager.getInstance(context).enqueueUniqueWork("sms_inbox_upload_now", ExistingWorkPolicy.REPLACE,
        OneTimeWorkRequestBuilder<SmsInboxWorker>().setConstraints(constraints).setInitialDelay(delaySeconds, TimeUnit.SECONDS).build())
}
