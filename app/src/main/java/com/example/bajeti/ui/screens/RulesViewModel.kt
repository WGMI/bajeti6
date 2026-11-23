package com.example.bajeti.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.Account
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.CounterpartyMessage
import com.example.bajeti.data.CounterpartyRule
import com.example.bajeti.data.CounterpartySuggestion
import com.example.bajeti.data.ParsedSms
import com.example.bajeti.data.SmsCategory
import com.example.bajeti.data.SmsPreviewRequest
import com.example.bajeti.data.UpsertCounterpartyRuleRequest
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.data.buildCounterpartyRuleKey
import com.example.bajeti.data.formatCounterpartyLabel
import com.example.bajeti.data.normalizeSmsCounterpartyKey
import com.example.bajeti.data.ruleMatchesParsedSms
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class RuleDraft(
    val id: String? = null,
    val counterpartyKey: String = "",
    val scope: String = "all",
    val accountReference: String = "",
    val transactionType: String = "expense",
    val categoryId: String = "",
    val transferToAccountId: String? = null,
)

data class RuleTestResult(
    val sms: String,
    val parsed: ParsedSms?,
    val expectedKey: String,
    val expectedType: String,
    val categoryName: String,
    val passed: Boolean,
    val error: String? = null,
)

data class RulesUiState(
    val rules: List<CounterpartyRule> = emptyList(),
    val suggestions: List<CounterpartySuggestion> = emptyList(),
    val categories: List<SmsCategory> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val messages: List<CounterpartyMessage> = emptyList(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val deletingRuleId: String? = null,
    val applyingSuggestionKey: String? = null,
    val loadingMessages: Boolean = false,
    val testing: Boolean = false,
    val error: String? = null,
    val messageError: String? = null,
    val testResult: RuleTestResult? = null,
)

class RulesViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(RulesUiState())
    val uiState: StateFlow<RulesUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val auth = authHeader()
                val categories = ApiClient.summaryApi.getCategories(auth)
                val accounts = ApiClient.summaryApi.getAccounts(auth)
                val rules = ApiClient.summaryApi.getCounterpartyRules(auth).rules
                val suggestions = ApiClient.summaryApi.getCounterpartySuggestions(auth).suggestions
                _uiState.update {
                    it.copy(
                        rules = rules,
                        suggestions = suggestions,
                        categories = categories.sortedWith(compareBy({ typeOrder(it.type) }, { it.name })),
                        accounts = accounts.sortedWith(compareByDescending<Account> { it.isDefault }.thenBy { it.name }),
                        loading = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = e.apiErrorMessage("Failed to load rules"),
                    )
                }
            }
        }
    }

    fun saveRule(draft: RuleDraft, onDone: (Boolean) -> Unit = {}) {
        val categoryId = draft.categoryId.takeIf { it.isNotBlank() }
        val baseKey = normalizeSmsCounterpartyKey(draft.counterpartyKey)
        if (baseKey.isBlank()) {
            _uiState.update { it.copy(error = "Enter a payee or payer key.") }
            onDone(false)
            return
        }
        if (draft.scope == "account" && draft.accountReference.trim().length < 3) {
            _uiState.update { it.copy(error = "Account reference must be at least 3 characters.") }
            onDone(false)
            return
        }
        if (categoryId == null) {
            _uiState.update { it.copy(error = "Choose a category.") }
            onDone(false)
            return
        }

        val ruleKey = buildCounterpartyRuleKey(
            counterpartyKey = baseKey,
            scope = draft.scope,
            accountReference = draft.accountReference,
        )
        val walletId = _uiState.value.accounts.firstOrNull { it.isDefault }?.id
        val transferToAccountId =
            if (draft.transactionType == "transfer" && draft.transferToAccountId != walletId) {
                draft.transferToAccountId
            } else {
                null
            }

        viewModelScope.launch {
            _uiState.update { it.copy(saving = true, error = null) }
            try {
                val request = UpsertCounterpartyRuleRequest(
                    counterpartyKey = ruleKey,
                    counterpartyLabel = formatCounterpartyLabel(ruleKey),
                    transactionType = draft.transactionType,
                    categoryId = categoryId,
                    transferToAccountId = if (draft.transactionType == "transfer") transferToAccountId else null,
                )
                val auth = authHeader()
                if (draft.id == null) {
                    ApiClient.summaryApi.createCounterpartyRule(auth, request)
                } else {
                    ApiClient.summaryApi.updateCounterpartyRule(auth, draft.id, request)
                }
                _uiState.update { it.copy(saving = false) }
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        saving = false,
                        error = e.apiErrorMessage("Failed to save rule"),
                    )
                }
                onDone(false)
            }
        }
    }

    fun deleteRule(rule: CounterpartyRule) {
        viewModelScope.launch {
            _uiState.update { it.copy(deletingRuleId = rule.id, error = null) }
            try {
                ApiClient.summaryApi.deleteCounterpartyRule(authHeader(), rule.id)
                _uiState.update {
                    it.copy(
                        deletingRuleId = null,
                        rules = it.rules.filterNot { existing -> existing.id == rule.id },
                    )
                }
                refresh()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        deletingRuleId = null,
                        error = e.apiErrorMessage("Failed to delete rule"),
                    )
                }
            }
        }
    }

    fun applySuggestion(suggestion: CounterpartySuggestion, categoryId: String) {
        if (categoryId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(applyingSuggestionKey = suggestion.counterpartyKey, error = null) }
            try {
                ApiClient.summaryApi.createCounterpartyRule(
                    authHeader(),
                    UpsertCounterpartyRuleRequest(
                        counterpartyKey = suggestion.counterpartyKey,
                        counterpartyLabel = suggestion.label,
                        transactionType = suggestion.transactionType,
                        categoryId = categoryId,
                    ),
                )
                _uiState.update { it.copy(applyingSuggestionKey = null) }
                refresh()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        applyingSuggestionKey = null,
                        error = e.apiErrorMessage("Failed to apply rule"),
                    )
                }
            }
        }
    }

    fun loadMessages(counterpartyKey: String, transactionType: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(loadingMessages = true, messageError = null, messages = emptyList())
            }
            try {
                val messages = ApiClient.summaryApi.getCounterpartyMessages(
                    authorization = authHeader(),
                    counterpartyKey = counterpartyKey,
                    transactionType = transactionType,
                ).messages
                _uiState.update {
                    it.copy(loadingMessages = false, messages = messages)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loadingMessages = false,
                        messageError = e.apiErrorMessage("Failed to load messages"),
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(messages = emptyList(), messageError = null) }
    }

    fun testRule(ruleKey: String, transactionType: String, categoryName: String, sms: String? = null) {
        val testSms = sms?.takeIf { it.isNotBlank() }
            ?: _uiState.value.messages.firstOrNull()?.body
            ?: buildSampleSms(formatCounterpartyLabel(ruleKey), transactionType)
        viewModelScope.launch {
            _uiState.update { it.copy(testing = true, testResult = null, error = null) }
            try {
                val response = ApiClient.smsApi.previewSms(
                    authorization = authHeader(),
                    request = SmsPreviewRequest(
                        message = testSms,
                        timestamp = System.currentTimeMillis(),
                    ),
                )
                val parsed = response.parsed
                val passed = ruleMatchesParsedSms(
                    ruleKey = ruleKey,
                    expectedType = transactionType,
                    parsedType = parsed?.type,
                    parsedCounterpartyKey = parsed?.counterpartyKey,
                    parsedAccountReference = parsed?.accountReference,
                )
                _uiState.update {
                    it.copy(
                        testing = false,
                        testResult = RuleTestResult(
                            sms = testSms,
                            parsed = parsed,
                            expectedKey = ruleKey,
                            expectedType = transactionType,
                            categoryName = categoryName,
                            passed = passed,
                        ),
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        testing = false,
                        testResult = RuleTestResult(
                            sms = testSms,
                            parsed = null,
                            expectedKey = ruleKey,
                            expectedType = transactionType,
                            categoryName = categoryName,
                            passed = false,
                            error = e.apiErrorMessage("Could not test rule"),
                        ),
                    )
                }
            }
        }
    }

    fun clearTestResult() {
        _uiState.update { it.copy(testResult = null) }
    }

    private suspend fun authHeader(): String {
        val token = getJwtToken()
            ?: throw IllegalStateException("Your session has expired. Please sign in again.")
        return "Bearer $token"
    }

    private suspend fun getJwtToken(): String? = try {
        when (val result = Clerk.auth.getToken()) {
            is ClerkResult.Success -> result.value
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    private fun typeOrder(type: String) = when (type) {
        "expense" -> 0
        "income" -> 1
        "transfer" -> 2
        else -> 3
    }
}

private fun buildSampleSms(counterpartyLabel: String, transactionType: String): String {
    val amount = buildSampleAmount(counterpartyLabel)
    val amountText = "KES ${"%,.0f".format(Locale.US, amount)}"
    val dateText = SimpleDateFormat("dd/MM/yy", Locale.US).format(Date())
    return when (transactionType) {
        "income" -> "Confirmed. You have received $amountText from $counterpartyLabel on $dateText."
        "transfer" -> "Confirmed. You have transferred $amountText to $counterpartyLabel on $dateText."
        else -> "Confirmed. You have paid $amountText to $counterpartyLabel on $dateText."
    }
}

private fun buildSampleAmount(seedText: String): Double {
    val seed = seedText.foldIndexed(0) { index, sum, char -> sum + char.code * (index + 1) }
    return abs(500 + (seed % 9500)).toDouble()
}
