package com.example.bajeti.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.Account
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.CreateAccountRequest
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.data.SmsImportResult
import com.example.bajeti.data.SmsPreferences
import com.example.bajeti.data.SmsRepository
import com.example.bajeti.data.smsDataStore
import com.example.bajeti.widget.enqueueWidgetRefresh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AccountSetupState {
    object Hidden : AccountSetupState
    data class Creating(
        val sender: String,
        val name: String,
        val isLoading: Boolean = false,
        val error: String? = null,
    ) : AccountSetupState
    data class PickingExisting(
        val sender: String,
        val pendingName: String,
        val accounts: List<Account> = emptyList(),
        val isLoading: Boolean = false,
        val error: String? = null,
    ) : AccountSetupState
}

data class SmsUiState(
    val isCheckingPermission: Boolean = true,
    val hasPermission: Boolean = false,
    val allSenders: List<String> = emptyList(),
    val watchedSenders: Set<String> = emptySet(),
    val syncCursors: Map<String, Long> = emptyMap(),
    val waitingMessageCounts: Map<String, Int> = emptyMap(),
    val importingFor: Set<String> = emptySet(),
    val importProgress: Map<String, String> = emptyMap(),
    val lastResult: SmsImportResult? = null,
    val lastResultSender: String? = null,
    val showSenderPicker: Boolean = false,
    val accountSetup: AccountSetupState = AccountSetupState.Hidden,
)

class SmsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = SmsPreferences(application.smsDataStore)
    private val repo = SmsRepository(application, prefs, ApiClient.smsApi)

    private val _uiState = MutableStateFlow(SmsUiState())
    val uiState: StateFlow<SmsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.watchedSendersFlow.collect { senders ->
                val cursors = buildMap {
                    senders.forEach { sender -> put(sender, prefs.getCursor(sender)) }
                }
                _uiState.update { it.copy(watchedSenders = senders, syncCursors = cursors) }
                if (_uiState.value.hasPermission) {
                    refreshWaitingMessageCounts(senders)
                    com.example.bajeti.data.scheduleSmsInbox(getApplication())
                }
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted, isCheckingPermission = false) }
        if (granted) {
            com.example.bajeti.data.scheduleSmsInbox(getApplication())
            refreshSenders()
            refreshWaitingMessageCounts()
        }
    }

    fun refreshSyncCursors() {
        viewModelScope.launch {
            getJwtToken()?.let { token -> runCatching { com.example.bajeti.data.SmsInboxSync(getApplication()).uploadAndReconcile(token) } }
            val senders = _uiState.value.watchedSenders
            if (senders.isEmpty()) return@launch
            val cursors = buildMap {
                senders.forEach { sender -> put(sender, prefs.getCursor(sender)) }
            }
            _uiState.update { it.copy(syncCursors = cursors) }
            refreshWaitingMessageCounts(senders)
        }
    }

    private fun refreshWaitingMessageCounts(
        senders: Set<String> = _uiState.value.watchedSenders,
    ) {
        if (!_uiState.value.hasPermission) return
        viewModelScope.launch {
            val counts = buildMap {
                senders.forEach { sender ->
                    put(sender, runCatching { repo.loadNewMessages(sender).size }.getOrDefault(0))
                }
            }
            _uiState.update { state ->
                state.copy(
                    waitingMessageCounts = state.waitingMessageCounts
                        .filterKeys { it in state.watchedSenders }
                        .plus(counts.filterKeys { it in state.watchedSenders })
                )
            }
        }
    }

    private fun refreshSenders() {
        viewModelScope.launch {
            _uiState.update { it.copy(allSenders = repo.loadSenders()) }
        }
    }

    fun showSenderPicker() {
        refreshSenders()
        _uiState.update { it.copy(showSenderPicker = true) }
    }

    fun dismissSenderPicker() {
        _uiState.update { it.copy(showSenderPicker = false) }
    }

    fun onSenderSelected(sender: String) {
        _uiState.update {
            it.copy(
                showSenderPicker = false,
                accountSetup = AccountSetupState.Creating(sender = sender, name = sender),
            )
        }
    }

    fun updateAccountSetupName(name: String) {
        val current = _uiState.value.accountSetup as? AccountSetupState.Creating ?: return
        _uiState.update { it.copy(accountSetup = current.copy(name = name)) }
    }

    fun confirmCreateAccount() {
        val creating = _uiState.value.accountSetup as? AccountSetupState.Creating ?: return
        val name = creating.name.trim()
        if (name.isEmpty()) return
        _uiState.update { it.copy(accountSetup = creating.copy(name = name, isLoading = true, error = null)) }
        viewModelScope.launch {
            val token = getJwtToken()
            if (token == null) {
                _uiState.update { state ->
                    (state.accountSetup as? AccountSetupState.Creating)?.let { c ->
                        state.copy(accountSetup = c.copy(isLoading = false, error = "Not signed in"))
                    } ?: state
                }
                return@launch
            }
            try {
                val account = ApiClient.summaryApi.createAccount("Bearer $token", CreateAccountRequest(name))
                prefs.addSender(creating.sender)
                prefs.saveDefaultAccountId(creating.sender, account.id)
                _uiState.update { it.copy(accountSetup = AccountSetupState.Hidden) }
            } catch (e: Exception) {
                _uiState.update { state ->
                    (state.accountSetup as? AccountSetupState.Creating)?.let { c ->
                        state.copy(accountSetup = c.copy(isLoading = false, error = e.apiErrorMessage("Failed to create account")))
                    } ?: state
                }
            }
        }
    }

    fun switchToPickExisting() {
        val creating = _uiState.value.accountSetup as? AccountSetupState.Creating ?: return
        _uiState.update {
            it.copy(
                accountSetup = AccountSetupState.PickingExisting(
                    sender = creating.sender,
                    pendingName = creating.name,
                    isLoading = true,
                )
            )
        }
        viewModelScope.launch {
            val token = getJwtToken()
            if (token == null) {
                _uiState.update { state ->
                    (state.accountSetup as? AccountSetupState.PickingExisting)?.let { p ->
                        state.copy(accountSetup = p.copy(isLoading = false, error = "Not signed in"))
                    } ?: state
                }
                return@launch
            }
            try {
                val accounts = ApiClient.summaryApi.getAccounts("Bearer $token")
                _uiState.update { state ->
                    (state.accountSetup as? AccountSetupState.PickingExisting)?.let { p ->
                        state.copy(accountSetup = p.copy(accounts = accounts, isLoading = false))
                    } ?: state
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    (state.accountSetup as? AccountSetupState.PickingExisting)?.let { p ->
                        state.copy(accountSetup = p.copy(isLoading = false, error = e.apiErrorMessage("Failed to load accounts")))
                    } ?: state
                }
            }
        }
    }

    fun switchToCreateNew() {
        val picking = _uiState.value.accountSetup as? AccountSetupState.PickingExisting ?: return
        _uiState.update {
            it.copy(
                accountSetup = AccountSetupState.Creating(
                    sender = picking.sender,
                    name = picking.pendingName,
                )
            )
        }
    }

    fun confirmPickExistingAccount(accountId: String) {
        val picking = _uiState.value.accountSetup as? AccountSetupState.PickingExisting ?: return
        viewModelScope.launch {
            prefs.addSender(picking.sender)
            prefs.saveDefaultAccountId(picking.sender, accountId)
            _uiState.update { it.copy(accountSetup = AccountSetupState.Hidden) }
        }
    }

    fun dismissAccountSetup() {
        _uiState.update { it.copy(accountSetup = AccountSetupState.Hidden) }
    }

    fun removeSender(sender: String) {
        viewModelScope.launch {
            prefs.removeSender(sender)
        }
    }

    fun importAll(sender: String) {
        if (sender in _uiState.value.importingFor) return
        viewModelScope.launch {
            val token = getJwtToken() ?: run {
                _uiState.update {
                    it.copy(
                        lastResult = SmsImportResult(error = "Not signed in"),
                        lastResultSender = sender,
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(importingFor = it.importingFor + sender) }

            val result = repo.importSender(sender, token) { done, total ->
                _uiState.update { state ->
                    state.copy(importProgress = state.importProgress + (sender to "Batch $done / $total"))
                }
            }

            if (result.error == null) repo.finishImport(sender)
            if (result.created > 0) enqueueWidgetRefresh(getApplication())
            val newCursor = prefs.getCursor(sender)
            val waitingCount = runCatching { repo.loadNewMessages(sender).size }.getOrDefault(0)
            _uiState.update { state ->
                state.copy(
                    importingFor = state.importingFor - sender,
                    importProgress = state.importProgress - sender,
                    syncCursors = state.syncCursors + (sender to newCursor),
                    waitingMessageCounts = state.waitingMessageCounts + (sender to waitingCount),
                    lastResult = result,
                    lastResultSender = sender,
                )
            }
        }
    }

    fun importAllSenders() {
        val senders = _uiState.value.watchedSenders.toList().sorted()
        if (senders.isEmpty() || _uiState.value.importingFor.isNotEmpty()) return
        viewModelScope.launch {
            val token = getJwtToken() ?: run {
                _uiState.update {
                    it.copy(
                        lastResult = SmsImportResult(error = "Not signed in"),
                        lastResultSender = "All senders",
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(importingFor = senders.toSet()) }

            var aggregated = SmsImportResult()
            val updatedCursors = _uiState.value.syncCursors.toMutableMap()
            for (sender in senders) {
                val result = repo.importSender(sender, token) { done, total ->
                    _uiState.update { state ->
                        state.copy(importProgress = state.importProgress + (sender to "Batch $done / $total"))
                    }
                }
                if (result.error == null) repo.finishImport(sender)
                aggregated = aggregated + result
                updatedCursors[sender] = prefs.getCursor(sender)
            }
            if (aggregated.created > 0) enqueueWidgetRefresh(getApplication())

            val updatedWaitingCounts = buildMap {
                senders.forEach { sender ->
                    put(sender, runCatching { repo.loadNewMessages(sender).size }.getOrDefault(0))
                }
            }
            _uiState.update { state ->
                state.copy(
                    importingFor = emptySet(),
                    importProgress = emptyMap(),
                    syncCursors = updatedCursors,
                    waitingMessageCounts = state.waitingMessageCounts + updatedWaitingCounts,
                    lastResult = aggregated,
                    lastResultSender = "All senders",
                )
            }
        }
    }

    private operator fun SmsImportResult.plus(other: SmsImportResult): SmsImportResult {
        val errors = listOfNotNull(error, other.error).distinct()
        return SmsImportResult(
            found = found + other.found,
            batchCount = batchCount + other.batchCount,
            created = created + other.created,
            duplicates = duplicates + other.duplicates,
            ignored = ignored + other.ignored,
            failed = failed + other.failed,
            error = when {
                errors.isEmpty() -> null
                errors.size == 1 -> errors.single()
                else -> errors.joinToString("; ")
            },
        )
    }

    fun dismissResult() {
        _uiState.update { it.copy(lastResult = null, lastResultSender = null) }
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
