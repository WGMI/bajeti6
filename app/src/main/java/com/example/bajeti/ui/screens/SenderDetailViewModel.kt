package com.example.bajeti.ui.screens

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.Account
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.createTransactionOnce
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.data.canSaveTransferPreview
import com.example.bajeti.data.CreateTransactionRequest
import com.example.bajeti.data.initialTransferFromId
import com.example.bajeti.data.initialTransferFromName
import com.example.bajeti.data.initialTransferToId
import com.example.bajeti.data.initialTransferToName
import com.example.bajeti.data.resolveTransactionAccountFields
import com.example.bajeti.data.DeviceSmsMessage
import com.example.bajeti.data.PreviewTransaction
import com.example.bajeti.data.SmsCategory
import com.example.bajeti.data.SmsImportResult
import com.example.bajeti.data.SmsPreferences
import com.example.bajeti.data.SmsPreviewRequest
import com.example.bajeti.data.SmsRepository
import com.example.bajeti.data.smsDataStore
import com.example.bajeti.widget.enqueueWidgetRefresh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "BajetiSmsDebug"

sealed interface PreviewState {
    object Idle : PreviewState
    data class Loading(val messageId: Long) : PreviewState
    data class Ignored(val reason: String) : PreviewState
    data class Ready(
        val messageId: Long,
        val preview: PreviewTransaction,
        val editedAmount: String,
        val editedDate: String,
        val editedNotes: String,
        val editedCategoryId: String?,
        val editedCharges: String,
        val editedFromAccountId: String? = null,
        val editedFromAccountName: String? = null,
        val editedToAccountId: String? = null,
        val editedToAccountName: String? = null,
        val needsCategory: Boolean,
        val isSaving: Boolean = false,
        val smsIdempotencyKey: String? = null,
        val accountReference: String? = null,
    ) : PreviewState
    object Saved : PreviewState
    data class Duplicate(val message: String) : PreviewState
    data class Error(val message: String) : PreviewState
}

data class SenderDetailUiState(
    val sender: String = "",
    val messages: List<DeviceSmsMessage> = emptyList(),
    val isLoading: Boolean = true,
    val categories: List<SmsCategory> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val previewState: PreviewState = PreviewState.Idle,
    val isImporting: Boolean = false,
    val importProgress: String? = null,
    val importResult: SmsImportResult? = null,
    val startDateMillis: Long = -1L,
    val lastImportedMillis: Long = -1L,
)

class SenderDetailViewModel(
    application: Application,
    private val sender: String,
) : AndroidViewModel(application) {

    private val prefs = SmsPreferences(application.smsDataStore)
    private val repo = SmsRepository(application, prefs, ApiClient.smsApi)

    private val _uiState = MutableStateFlow(SenderDetailUiState(sender = sender))
    val uiState: StateFlow<SenderDetailUiState> = _uiState.asStateFlow()

    init {
        loadCategories()
        loadAccounts()
    }

    fun refreshMessages() {
        viewModelScope.launch {
            getJwtToken()?.let { token -> runCatching { com.example.bajeti.data.SmsInboxSync(getApplication()).uploadAndReconcile(token) } }
            val startDate = prefs.getStartDate(sender)
            val lastImported = repo.getLastImportedTimestamp(sender)
            val messages = repo.loadNewMessages(sender)
            _uiState.update {
                it.copy(
                    messages = messages,
                    isLoading = false,
                    startDateMillis = startDate,
                    lastImportedMillis = lastImported,
                )
            }
        }
    }

    private fun loadCategories() {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: return@launch
                val categories = ApiClient.smsApi.getCategories("Bearer $token")
                _uiState.update { it.copy(categories = categories) }
            } catch (_: Exception) {}
        }
    }

    private fun loadAccounts() {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: return@launch
                val accounts = ApiClient.summaryApi.getAccounts("Bearer $token")
                _uiState.update { it.copy(accounts = accounts) }
            } catch (_: Exception) {}
        }
    }

    fun previewMessage(message: DeviceSmsMessage) {
        _uiState.update { it.copy(previewState = PreviewState.Loading(message.id)) }
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: run {
                    _uiState.update { it.copy(previewState = PreviewState.Error("Not signed in")) }
                    return@launch
                }
                val request = SmsPreviewRequest(
                    message = message.body,
                    timestamp = message.timestampMillis,
                )
                val response = ApiClient.smsApi.previewSms(
                    authorization = "Bearer $token",
                    request = request,
                )
                when (response.status) {
                    "ignored" -> _uiState.update {
                        it.copy(previewState = PreviewState.Ignored(
                            response.reason ?: "Message could not be parsed as a transaction"
                        ))
                    }
                    "ready", "needs_category" -> {
                        val preview = response.preview!!.let { parsedPreview ->
                            if (parsedPreview.smsMessage.isNullOrBlank()) {
                                parsedPreview.copy(smsMessage = message.body)
                            } else {
                                parsedPreview
                            }
                        }
                        val senderAccount = senderLinkedAccount()
                        _uiState.update {
                            it.copy(previewState = PreviewState.Ready(
                                messageId = message.id,
                                preview = preview,
                                accountReference = response.parsed?.accountReference,
                                editedAmount = preview.amount.toBigDecimal().stripTrailingZeros().toPlainString(),
                                editedDate = preview.date,
                                editedNotes = "",
                                editedCategoryId = preview.categoryId,
                                editedCharges = if (preview.type == "transfer") {
                                    ""
                                } else {
                                    preview.transactionCharges.let { charges ->
                                        if (charges % 1.0 == 0.0) charges.toLong().toString() else charges.toString()
                                    }
                                },
                                editedFromAccountId = if (preview.type == "transfer") {
                                    senderAccount?.id ?: preview.initialTransferFromId()
                                } else {
                                    null
                                },
                                editedFromAccountName = if (preview.type == "transfer") {
                                    senderAccount?.name ?: preview.initialTransferFromName()
                                } else {
                                    null
                                },
                                editedToAccountId = preview.initialTransferToId(),
                                editedToAccountName = preview.initialTransferToName(),
                                needsCategory = response.status == "needs_category",
                                smsIdempotencyKey = response.smsIdempotencyKey,
                            ))
                        }
                    }
                    else -> _uiState.update {
                        it.copy(previewState = PreviewState.Error("Unexpected response: ${response.status}"))
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(previewState = PreviewState.Error(e.apiErrorMessage("Preview failed")))
                }
            }
        }
    }

    fun updateAmount(value: String) {
        val current = _uiState.value.previewState as? PreviewState.Ready ?: return
        _uiState.update { it.copy(previewState = current.copy(editedAmount = value)) }
    }

    fun updateDate(value: String) {
        val current = _uiState.value.previewState as? PreviewState.Ready ?: return
        _uiState.update { it.copy(previewState = current.copy(editedDate = value)) }
    }

    fun updateNotes(value: String) {
        val current = _uiState.value.previewState as? PreviewState.Ready ?: return
        _uiState.update { it.copy(previewState = current.copy(editedNotes = value)) }
    }

    fun updateCategory(categoryId: String) {
        val current = _uiState.value.previewState as? PreviewState.Ready ?: return
        _uiState.update { it.copy(previewState = current.copy(editedCategoryId = categoryId)) }
    }

    fun updateTransactionType(type: String) {
        if (type !in setOf("income", "expense", "transfer")) return
        val current = _uiState.value.previewState as? PreviewState.Ready ?: return
        if (current.preview.type == type) return

        val categoriesForType = _uiState.value.categories.filter { it.type == type }
        val categoryId = current.editedCategoryId
            ?.takeIf { selected -> categoriesForType.any { it.id == selected } }
            ?: categoriesForType.firstOrNull { it.isDefault }?.id
            ?: categoriesForType.firstOrNull()?.id
        val fallbackTransferFromId = current.preview.initialTransferFromId()
            ?: current.preview.accountId
            ?: _uiState.value.accounts.firstOrNull { it.isDefault }?.id
        val fallbackTransferFromName = current.preview.initialTransferFromName()
            ?: current.preview.accountName
            ?: _uiState.value.accounts.firstOrNull { it.id == fallbackTransferFromId }?.name
        val editedCharges = if (type == "transfer") {
            ""
        } else {
            current.editedCharges.ifBlank {
                current.preview.transactionCharges.let { charges ->
                    if (charges % 1.0 == 0.0) charges.toLong().toString() else charges.toString()
                }
            }
        }

        _uiState.update {
            it.copy(
                previewState = current.copy(
                    preview = current.preview.copy(type = type),
                    editedCategoryId = categoryId,
                    editedCharges = editedCharges,
                    editedFromAccountId = if (type == "transfer") {
                        current.editedFromAccountId ?: fallbackTransferFromId
                    } else {
                        null
                    },
                    editedFromAccountName = if (type == "transfer") {
                        current.editedFromAccountName ?: fallbackTransferFromName
                    } else {
                        null
                    },
                    editedToAccountId = if (type == "transfer") {
                        current.editedToAccountId ?: current.preview.initialTransferToId()
                    } else {
                        null
                    },
                    editedToAccountName = if (type == "transfer") {
                        current.editedToAccountName ?: current.preview.initialTransferToName()
                    } else {
                        null
                    },
                    needsCategory = categoryId == null,
                ),
            )
        }
    }

    fun updateCharges(value: String) {
        val current = _uiState.value.previewState as? PreviewState.Ready ?: return
        _uiState.update { it.copy(previewState = current.copy(editedCharges = value)) }
    }

    fun updateFromAccount(accountId: String?, accountName: String?) {
        val current = _uiState.value.previewState as? PreviewState.Ready ?: return
        _uiState.update {
            it.copy(
                previewState = current.copy(
                    editedFromAccountId = accountId,
                    editedFromAccountName = accountName,
                ),
            )
        }
    }

    fun updateToAccount(accountId: String?, accountName: String?) {
        val current = _uiState.value.previewState as? PreviewState.Ready ?: return
        _uiState.update {
            it.copy(
                previewState = current.copy(
                    editedToAccountId = accountId,
                    editedToAccountName = accountName,
                ),
            )
        }
    }

    fun saveTransaction() {
        val ready = _uiState.value.previewState as? PreviewState.Ready ?: return
        val amount = ready.editedAmount.toDoubleOrNull() ?: return
        val categoryId = ready.editedCategoryId ?: return
        val charges = ready.editedCharges.toDoubleOrNull() ?: 0.0
        val idempotencyKey = ready.smsIdempotencyKey
        if (
            ready.preview.type == "transfer" &&
            !canSaveTransferPreview(
                fromAccountId = ready.editedFromAccountId,
                toAccountId = ready.editedToAccountId,
                preview = ready.preview,
            )
        ) {
            _uiState.update {
                it.copy(
                    previewState = PreviewState.Error(
                        "Choose two different accounts for the transfer before saving."
                    )
                )
            }
            return
        }

        Log.d(TAG, "save: smsId=${ready.messageId} key=$idempotencyKey keySource=${if (ready.smsIdempotencyKey != null) "server" else "fallback-local-id"}")

        _uiState.update { it.copy(previewState = ready.copy(isSaving = true)) }
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: run {
                    _uiState.update { it.copy(previewState = PreviewState.Error("Not signed in")) }
                    return@launch
                }
                val senderAccountId = prefs.getDefaultAccountId(sender)
                val accountFields = resolveTransactionAccountFields(
                    type = ready.preview.type,
                    accountId = ready.preview.accountId ?: senderAccountId,
                    fromAccountId = ready.editedFromAccountId
                        ?: ready.preview.fromAccountId
                        ?: senderAccountId,
                    toAccountId = ready.editedToAccountId ?: ready.preview.toAccountId,
                )
                val saved = ApiClient.smsApi.createTransactionOnce(
                    authorization = "Bearer $token",
                    request = CreateTransactionRequest(
                        amount = amount,
                        categoryId = categoryId,
                        date = ready.editedDate,
                        notes = ready.editedNotes,
                        smsMessage = ready.preview.smsMessage,
                        type = ready.preview.type,
                        idempotencyKey = idempotencyKey,
                        transactionCharges = if (ready.preview.type != "transfer") charges else null,
                        accountId = accountFields.accountId,
                        fromAccountId = accountFields.fromAccountId,
                        toAccountId = accountFields.toAccountId,
                    ),
                )
                Log.d(TAG, "save response: transactionId=${saved.id} status=${saved.status}")
                prefs.addDismissedId(sender, ready.messageId)
                val filteredMessages = { state: SenderDetailUiState ->
                    state.messages.filter { it.id != ready.messageId }
                }
                if (saved.status == "duplicate") {
                    val msg = saved.message ?: "Duplicate SMS ignored: this transaction is already saved."
                    _uiState.update { state ->
                        state.copy(
                            previewState = PreviewState.Duplicate(msg),
                            messages = filteredMessages(state),
                        )
                    }
                } else {
                    enqueueWidgetRefresh(getApplication())
                    _uiState.update { state ->
                        state.copy(
                            previewState = PreviewState.Saved,
                            messages = filteredMessages(state),
                        )
                    }
                }
            } catch (e: Exception) {
                val message = e.apiErrorMessage("Could not save transaction")
                Log.e(TAG, "save failed: $message", e)
                _uiState.update { it.copy(previewState = PreviewState.Error(message)) }
            }
        }
    }

    fun ignoreMessage(message: DeviceSmsMessage) {
        viewModelScope.launch {
            prefs.addDismissedId(sender, message.id)
            com.example.bajeti.data.scheduleSmsInbox(getApplication())
            _uiState.update { state ->
                state.copy(messages = state.messages.filter { it.id != message.id })
            }
        }
    }

    fun importAll() {
        if (_uiState.value.isImporting) return
        viewModelScope.launch {
            val token = getJwtToken() ?: run {
                _uiState.update { it.copy(importResult = SmsImportResult(error = "Not signed in")) }
                return@launch
            }
            _uiState.update { it.copy(isImporting = true) }
            val result = repo.importSender(sender, token) { done, total ->
                _uiState.update { it.copy(importProgress = "Batch $done / $total") }
            }
            if (result.error == null) repo.finishImport(sender)
            if (result.created > 0) enqueueWidgetRefresh(getApplication())
            val refreshed = repo.loadNewMessages(sender)
            val lastImported = repo.getLastImportedTimestamp(sender)
            _uiState.update {
                it.copy(
                    isImporting = false,
                    importProgress = null,
                    importResult = result,
                    messages = refreshed,
                    lastImportedMillis = lastImported,
                )
            }
        }
    }

    fun dismissImportResult() {
        _uiState.update { it.copy(importResult = null) }
    }

    fun setStartDate(millis: Long) {
        val endOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        if (millis > endOfToday) return

        viewModelScope.launch {
            prefs.saveStartDate(sender, millis)
            repo.rewindCursorForStartDate(sender, millis)
            _uiState.update { it.copy(startDateMillis = millis, isLoading = true) }
            val messages = repo.loadNewMessages(sender)
            val lastImported = repo.getLastImportedTimestamp(sender)
            Log.d(TAG, "setStartDate: sender=$sender startDate=$millis filteredCount=${messages.size}")
            _uiState.update {
                it.copy(
                    messages = messages,
                    isLoading = false,
                    lastImportedMillis = lastImported,
                )
            }
        }
    }

    fun clearStartDate() {
        viewModelScope.launch {
            prefs.clearStartDate(sender)
            _uiState.update { it.copy(startDateMillis = -1L, isLoading = true) }
            val messages = repo.loadNewMessages(sender)
            val lastImported = repo.getLastImportedTimestamp(sender)
            _uiState.update {
                it.copy(
                    messages = messages,
                    isLoading = false,
                    lastImportedMillis = lastImported,
                )
            }
        }
    }

    fun resetImportState() {
        if (_uiState.value.isImporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, previewState = PreviewState.Idle, importResult = null) }
            prefs.resetImportState(sender)
            val messages = repo.loadNewMessages(sender)
            _uiState.update {
                it.copy(
                    startDateMillis = -1L,
                    lastImportedMillis = -1L,
                    messages = messages,
                    isLoading = false,
                )
            }
        }
    }

    fun dismissPreview() {
        _uiState.update { it.copy(previewState = PreviewState.Idle) }
    }

    /** Account linked to this SMS sender in import settings. */
    private suspend fun senderLinkedAccount(): Account? {
        val id = prefs.getDefaultAccountId(sender) ?: return null
        return _uiState.value.accounts.find { it.id == id }
    }

    private suspend fun getJwtToken(): String? = try {
        when (val result = Clerk.auth.getToken()) {
            is ClerkResult.Success -> result.value
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

class SenderDetailViewModelFactory(
    private val application: Application,
    private val sender: String,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return SenderDetailViewModel(application, sender) as T
    }
}
