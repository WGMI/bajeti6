package com.example.bajeti.ui.screens

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.createTransactionOnce
import com.example.bajeti.data.BudgetPlan
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.data.CreateTransactionRequest
import com.example.bajeti.data.SummaryResponse
import com.example.bajeti.data.SmsCategory
import com.example.bajeti.data.Transaction
import com.example.bajeti.data.UpdateTransactionRequest
import com.example.bajeti.data.uploadTransactionAttachments
import com.example.bajeti.widget.enqueueWidgetRefresh
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Calendar

data class OverviewUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: SummaryResponse? = null,
    val transactions: List<Transaction> = emptyList(),
    val budgetPlans: List<BudgetPlan> = emptyList(),
    val categories: List<SmsCategory> = emptyList(),
    val currency: String = "USD",
    val pendingSms: com.example.bajeti.data.PendingSmsSummary? = null,
)

class OverviewViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("bajeti_settings", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        OverviewUiState(currency = prefs.getString("currency", "USD") ?: "USD")
    )
    val uiState: StateFlow<OverviewUiState> = _uiState.asStateFlow()
    private val currencyListener = SharedPreferences.OnSharedPreferenceChangeListener { settings, key ->
        if (key == "currency") {
            _uiState.update { it.copy(currency = settings.getString("currency", "USD") ?: "USD") }
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(currencyListener)
        fetchData()
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(currencyListener)
        super.onCleared()
    }

    fun refresh() = fetchData()

    fun createTransaction(request: CreateTransactionRequest, attachmentUris: List<Uri> = emptyList(), onDone: (success: Boolean, errorMessage: String?) -> Unit) {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: error("Not authenticated")
                val auth = "Bearer $token"
                val response = ApiClient.smsApi.createTransactionOnce(auth, request)
                if (response.status == "duplicate") {
                    onDone(false, response.message ?: "This transaction is already saved.")
                    return@launch
                }
                uploadTransactionAttachments(getApplication(), auth, response.id, attachmentUris)
                enqueueWidgetRefresh(getApplication())
                onDone(true, null)
                reloadAfterAction()
            } catch (e: Exception) {
                onDone(false, e.apiErrorMessage("Failed to create transaction"))
            }
        }
    }

    fun updateTransaction(id: String, request: UpdateTransactionRequest, attachmentUris: List<Uri> = emptyList(), onDone: (success: Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: error("Not authenticated")
                val auth = "Bearer $token"
                ApiClient.smsApi.updateTransaction(auth, id, request)
                uploadTransactionAttachments(getApplication(), auth, id, attachmentUris)
                onDone(true)
                reloadAfterAction()
            } catch (_: Exception) {
                onDone(false)
            }
        }
    }

    fun deleteTransaction(id: String, onDone: (success: Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: error("Not authenticated")
                ApiClient.smsApi.deleteTransaction("Bearer $token", id)
                onDone(true)
                reloadAfterAction()
            } catch (_: Exception) {
                onDone(false)
            }
        }
    }

    private suspend fun fetchPendingSms(token: String): com.example.bajeti.data.PendingSmsSummary? {
        if (ApiClient.selectedGroupId() != null) return null
        return try {
            com.example.bajeti.data.SmsInboxSync(getApplication()).uploadAndReconcile(token)
            ApiClient.smsApi.pendingSummary("Bearer $token", currentMonth()).summary
        } catch (_: Exception) { null }
    }

    private fun reloadAfterAction() {
        viewModelScope.launch {
            try {
                    val token = getJwtToken() ?: error("Not authenticated")
                    val auth = "Bearer $token"
                    val pendingSms = fetchPendingSms(token)
                    coroutineScope {
                        val settingsDeferred = async {
                            ApiClient.refreshSharedSettings(auth)
                        }
                        val summaryDeferred = async {
                            ApiClient.summaryApi.getSummary(
                                authorization = auth,
                                month = currentMonth(),
                                trendMonths = 6,
                            )
                        }
                        val txDeferred = async {
                            ApiClient.summaryApi.getTransactions(
                                authorization = auth,
                                limit = 20,
                                dateFrom = dateSevenDaysAgo(),
                                dateTo = today(),
                            )
                        }
                        val budgetsDeferred = async {
                            ApiClient.summaryApi.getBudgets(
                                authorization = auth,
                                month = currentMonth(),
                            )
                        }
                        val categoriesDeferred = async {
                            ApiClient.summaryApi.getCategories(auth)
                        }
                        val settings = settingsDeferred.await()
                        _uiState.value = _uiState.value.copy(
                            currency = settings.currency,
                                pendingSms = pendingSms,
                            summary = summaryDeferred.await(),
                            transactions = txDeferred.await().transactions,
                            budgetPlans = budgetsDeferred.await(),
                            categories = categoriesDeferred.await(),
                    )
                }
            } catch (_: Exception) {}
        }
    }

    private fun fetchData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                withTimeout(30_000L) {
                        val token = getJwtToken() ?: error("Not authenticated")
                        val auth = "Bearer $token"
                        val pendingSms = fetchPendingSms(token)
                        coroutineScope {
                            val settingsDeferred = async {
                                ApiClient.refreshSharedSettings(auth)
                            }
                            val summaryDeferred = async {
                                ApiClient.summaryApi.getSummary(
                                    authorization = auth,
                                    month = currentMonth(),
                                    trendMonths = 6,
                                )
                            }
                            val txDeferred = async {
                                ApiClient.summaryApi.getTransactions(
                                    authorization = auth,
                                    limit = 20,
                                    dateFrom = dateSevenDaysAgo(),
                                    dateTo = today(),
                                )
                            }
                            val budgetsDeferred = async {
                                ApiClient.summaryApi.getBudgets(
                                    authorization = auth,
                                    month = currentMonth(),
                                )
                            }
                            val categoriesDeferred = async {
                                ApiClient.summaryApi.getCategories(auth)
                            }
                            val settings = settingsDeferred.await()
                            val summary = summaryDeferred.await()
                            val txResponse = txDeferred.await()
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                error = null,
                                currency = settings.currency,
                                pendingSms = pendingSms,
                                summary = summary,
                                transactions = txResponse.transactions,
                                budgetPlans = budgetsDeferred.await(),
                            categories = categoriesDeferred.await(),
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = "Request timed out. Check your connection.")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message ?: "Failed to load data",
                )
            }
        }
    }

    private suspend fun getJwtToken(): String? = try {
        when (val result = Clerk.auth.getToken()) {
            is ClerkResult.Success -> result.value
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    private fun currentMonth(): String {
        val cal = Calendar.getInstance()
        return "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    private fun today(): String {
        val cal = Calendar.getInstance()
        return "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun dateSevenDaysAgo(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -7)
        return "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }
}
