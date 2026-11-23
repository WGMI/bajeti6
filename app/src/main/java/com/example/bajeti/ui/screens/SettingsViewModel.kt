package com.example.bajeti.ui.screens

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.SettingsOptionsResponse
import com.example.bajeti.data.UpdateSharedSettingsRequest
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.data.smsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val options: SettingsOptionsResponse = SettingsOptionsResponse(
        currency = listOf("USD", "EUR", "GBP", "TZS", "KES", "NGN", "ZAR", "INR"),
        dateFormat = listOf("short", "medium", "long"),
        firstDayOfWeek = listOf("sunday", "monday"),
        smsTransactionDateSource = listOf("message", "received_at"),
    ),
    val selectedCurrency: String = "USD",
    val selectedDateFormat: String = "medium",
    val selectedFirstDayOfWeek: String = "monday",
    val selectedSmsTransactionDateSource: String = "received_at",
    val userName: String = "",
    val settingsError: String? = null,
    val isDeletingAccount: Boolean = false,
    val accountDeletionError: String? = null,
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("bajeti_settings", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            selectedCurrency = prefs.getString("currency", "USD") ?: "USD",
            selectedDateFormat = prefs.getString("date_format", "medium") ?: "medium",
            selectedFirstDayOfWeek = prefs.getString("first_day_of_week", "monday") ?: "monday",
            selectedSmsTransactionDateSource = prefs.getString("sms_transaction_date_source", "received_at") ?: "received_at",
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        fetchOptions()
        observeUser()
    }

    private fun observeUser() {
        viewModelScope.launch {
            Clerk.userFlow.collect { user ->
                val name = buildString {
                    user?.firstName?.let { append(it) }
                    user?.lastName?.let { if (isNotEmpty()) append(" "); append(it) }
                }.ifEmpty {
                    user?.emailAddresses?.firstOrNull()?.emailAddress ?: ""
                }
                _uiState.value = _uiState.value.copy(userName = name)
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            try { Clerk.auth.signOut() } catch (_: Exception) {}
        }
    }

    fun deleteAccount() {
        if (_uiState.value.isDeletingAccount) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isDeletingAccount = true,
                accountDeletionError = null,
            )
            try {
                val token = getJwtToken()
                    ?: throw IllegalStateException("Your session has expired. Please sign in again.")
                val response = ApiClient.summaryApi.deleteUserAccount("Bearer $token")
                if (!response.ok) {
                    throw IllegalStateException("Account deletion was not confirmed.")
                }

                getApplication<Application>()
                    .getSharedPreferences("bajeti_settings", Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
                getApplication<Application>()
                    .getSharedPreferences("bajeti_widget_settings", Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
                getApplication<Application>().smsDataStore.edit { it.clear() }

                try {
                    Clerk.auth.signOut()
                } catch (_: Exception) {
                    // Clerk deletes active sessions with the user. Local data is already cleared.
                }
                _uiState.value = _uiState.value.copy(isDeletingAccount = false)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isDeletingAccount = false,
                    accountDeletionError = e.apiErrorMessage(
                        "We could not delete your account. Please try again."
                    ),
                )
            }
        }
    }

    fun clearAccountDeletionError() {
        _uiState.value = _uiState.value.copy(accountDeletionError = null)
    }

    fun selectCurrency(currency: String) {
        updateSharedSettings(UpdateSharedSettingsRequest(currency = currency))
    }

    fun selectDateFormat(dateFormat: String) {
        updateSharedSettings(UpdateSharedSettingsRequest(dateFormat = dateFormat))
    }

    fun selectFirstDayOfWeek(firstDayOfWeek: String) {
        updateSharedSettings(UpdateSharedSettingsRequest(firstDayOfWeek = firstDayOfWeek))
    }

    fun selectSmsTransactionDateSource(source: String) {
        updateSharedSettings(UpdateSharedSettingsRequest(smsTransactionDateSource = source))
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun fetchOptions() {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: return@launch
                val response = ApiClient.summaryApi.getSettingsOptions("Bearer $token")
                _uiState.value = _uiState.value.copy(
                    options = response.copy(
                        currency = response.currency.ifEmpty { listOf("USD") },
                        dateFormat = response.dateFormat.ifEmpty { listOf("medium") },
                        firstDayOfWeek = response.firstDayOfWeek.ifEmpty { listOf("monday") },
                        smsTransactionDateSource = response.smsTransactionDateSource.ifEmpty {
                            listOf("message", "received_at")
                        },
                    )
                )
                val settings = ApiClient.summaryApi.getSettings("Bearer $token")
                cacheSharedSettings(
                    settings.currency,
                    settings.dateFormat,
                    settings.firstDayOfWeek,
                    settings.smsTransactionDateSource,
                )
                _uiState.value = _uiState.value.copy(
                    selectedCurrency = settings.currency,
                    selectedDateFormat = settings.dateFormat,
                    selectedFirstDayOfWeek = settings.firstDayOfWeek,
                    selectedSmsTransactionDateSource = settings.smsTransactionDateSource,
                    settingsError = null,
                )
            } catch (_: Exception) {}
        }
    }

    private fun updateSharedSettings(request: UpdateSharedSettingsRequest) {
        val previous = _uiState.value
        _uiState.value = previous.copy(
            selectedCurrency = request.currency ?: previous.selectedCurrency,
            selectedDateFormat = request.dateFormat ?: previous.selectedDateFormat,
            selectedFirstDayOfWeek = request.firstDayOfWeek ?: previous.selectedFirstDayOfWeek,
            selectedSmsTransactionDateSource = request.smsTransactionDateSource
                ?: previous.selectedSmsTransactionDateSource,
            settingsError = null,
        )
        cacheSharedSettings(
            _uiState.value.selectedCurrency,
            _uiState.value.selectedDateFormat,
            _uiState.value.selectedFirstDayOfWeek,
            _uiState.value.selectedSmsTransactionDateSource,
        )

        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: error("Not authenticated")
                val saved = ApiClient.summaryApi.updateSettings("Bearer $token", request)
                cacheSharedSettings(
                    saved.currency,
                    saved.dateFormat,
                    saved.firstDayOfWeek,
                    saved.smsTransactionDateSource,
                )
                _uiState.value = _uiState.value.copy(
                    selectedCurrency = saved.currency,
                    selectedDateFormat = saved.dateFormat,
                    selectedFirstDayOfWeek = saved.firstDayOfWeek,
                    selectedSmsTransactionDateSource = saved.smsTransactionDateSource,
                    settingsError = null,
                )
            } catch (e: Exception) {
                cacheSharedSettings(
                    previous.selectedCurrency,
                    previous.selectedDateFormat,
                    previous.selectedFirstDayOfWeek,
                    previous.selectedSmsTransactionDateSource,
                )
                _uiState.value = previous.copy(
                    settingsError = e.apiErrorMessage("Could not update settings"),
                )
            }
        }
    }

    private fun cacheSharedSettings(
        currency: String,
        dateFormat: String,
        firstDayOfWeek: String,
        smsTransactionDateSource: String,
    ) {
        prefs.edit()
            .putString("currency", currency)
            .putString("date_format", dateFormat)
            .putString("first_day_of_week", firstDayOfWeek)
            .putString("sms_transaction_date_source", smsTransactionDateSource)
            .apply()
    }

    private suspend fun getJwtToken(): String? = try {
        when (val result = Clerk.auth.getToken()) {
            is ClerkResult.Success -> result.value
            else -> null
        }
    } catch (_: Exception) { null }

}
