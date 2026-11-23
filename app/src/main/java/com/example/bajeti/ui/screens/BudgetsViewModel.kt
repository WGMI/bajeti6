package com.example.bajeti.ui.screens

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.BudgetPlan
import com.example.bajeti.data.SmsCategory
import com.example.bajeti.data.UpsertBudgetPlanRequest
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.data.currentMonthKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BudgetsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val month: String = currentMonthKey(),
    val budgets: List<BudgetPlan> = emptyList(),
    val categories: List<SmsCategory> = emptyList(),
    val savingKey: String? = null,
    val currency: String = "USD",
)

class BudgetsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("bajeti_settings", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(
        BudgetsUiState(currency = prefs.getString("currency", "USD") ?: "USD"),
    )
    val uiState: StateFlow<BudgetsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun setMonth(month: String) {
        if (!Regex("""\d{4}-\d{2}""").matches(month)) {
            _uiState.value = _uiState.value.copy(month = month)
            return
        }
        _uiState.value = _uiState.value.copy(month = month)
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val token = getJwtToken() ?: error("Not authenticated")
                val auth = "Bearer $token"
                coroutineScope {
                    val budgetsDeferred = async {
                        ApiClient.summaryApi.getBudgets(auth, _uiState.value.month)
                    }
                    val categoriesDeferred = async {
                        ApiClient.summaryApi.getCategories(auth)
                    }
                    val currencyDeferred = async {
                        try {
                            ApiClient.refreshSharedSettings(auth).currency
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            prefs.getString("currency", null) ?: _uiState.value.currency
                        }
                    }
                    val budgets = budgetsDeferred.await()
                    val categories = categoriesDeferred.await()
                    val currency = currencyDeferred.await()
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        budgets = budgets,
                        categories = categories,
                        currency = currency,
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.apiErrorMessage("Failed to load budgets"),
                )
            }
        }
    }

    fun saveOverall(amount: Double, onDone: (Boolean) -> Unit) {
        saveBudget(
            key = "overall",
            request = UpsertBudgetPlanRequest(
                type = "overall",
                month = _uiState.value.month,
                amount = amount,
            ),
            onDone = onDone,
        )
    }

    fun saveCategory(categoryId: String, amount: Double, onDone: (Boolean) -> Unit) {
        saveBudget(
            key = "category:$categoryId",
            request = UpsertBudgetPlanRequest(
                type = "category",
                month = _uiState.value.month,
                amount = amount,
                categoryId = categoryId,
            ),
            onDone = onDone,
        )
    }

    private fun saveBudget(
        key: String,
        request: UpsertBudgetPlanRequest,
        onDone: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(savingKey = key, error = null)
            try {
                val token = getJwtToken() ?: error("Not authenticated")
                val saved = ApiClient.summaryApi.upsertBudget("Bearer $token", request)
                _uiState.value = _uiState.value.copy(
                    budgets = (_uiState.value.budgets.filter { it.id != saved.id } + saved)
                        .sortedWith(compareByDescending<BudgetPlan> { it.month }.thenBy { it.type }),
                    savingKey = null,
                )
                onDone(true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    savingKey = null,
                    error = e.apiErrorMessage("Failed to save budget"),
                )
                onDone(false)
            }
        }
    }

    fun deleteBudget(id: String, onDone: (Boolean) -> Unit) {
        val key = "remove:$id"
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(savingKey = key, error = null)
            try {
                val token = getJwtToken() ?: error("Not authenticated")
                ApiClient.summaryApi.deleteBudget("Bearer $token", id)
                _uiState.value = _uiState.value.copy(
                    budgets = _uiState.value.budgets.filter { it.id != id },
                    savingKey = null,
                )
                onDone(true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    savingKey = null,
                    error = e.apiErrorMessage("Failed to remove budget"),
                )
                onDone(false)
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
}
