package com.example.bajeti.ui.screens

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.SettingsOptionsResponse
import com.example.bajeti.data.UpdateSharedSettingsRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val options: SettingsOptionsResponse = SettingsOptionsResponse(
        currency = listOf("USD", "EUR", "GBP", "TZS", "KES", "NGN", "ZAR", "INR"),
        dateFormat = listOf("short", "medium", "long"),
        firstDayOfWeek = listOf("sunday", "monday"),
        smsTransactionDateSource = listOf("message", "received_at"),
    ),
    val selectedCurrency: String = "USD",
    val isSaving: Boolean = false,
    val error: String? = null,
)

class OnboardingViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("bajeti_settings", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        fetchOptions()
    }

    fun selectCurrency(currency: String) {
        _uiState.value = _uiState.value.copy(selectedCurrency = currency)
    }

    fun completeOnboarding(openSmsImport: Boolean, onDone: (Boolean) -> Unit) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true, error = null)
            try {
                val token = getJwtToken() ?: error("Not authenticated")
                val settings = ApiClient.summaryApi.updateSettings(
                    "Bearer $token",
                    UpdateSharedSettingsRequest(currency = state.selectedCurrency),
                )
                prefs.edit()
                    .putString("currency", settings.currency)
                    .putString("date_format", settings.dateFormat)
                    .putString("first_day_of_week", settings.firstDayOfWeek)
                    .putString("sms_transaction_date_source", settings.smsTransactionDateSource)
                    .putBoolean("onboarding_done", true)
                    .apply()
                _uiState.value = _uiState.value.copy(isSaving = false)
                onDone(openSmsImport)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    error = e.message ?: "Could not save settings",
                )
            }
        }
    }

    private fun fetchOptions() {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: return@launch
                val response = ApiClient.summaryApi.getSettingsOptions("Bearer $token")
                val settings = ApiClient.summaryApi.getSettings("Bearer $token")
                _uiState.value = _uiState.value.copy(
                    options = response.copy(
                        currency = response.currency.ifEmpty { listOf("USD") },
                        dateFormat = response.dateFormat.ifEmpty { listOf("medium") },
                        firstDayOfWeek = response.firstDayOfWeek.ifEmpty { listOf("monday") },
                        smsTransactionDateSource = response.smsTransactionDateSource.ifEmpty {
                            listOf("message", "received_at")
                        },
                    ),
                    selectedCurrency = settings.currency,
                )
            } catch (_: Exception) {
                // keep fallback defaults on failure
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
