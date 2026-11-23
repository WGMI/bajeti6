package com.example.bajeti.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.AssistantQueryRequest
import com.example.bajeti.data.AssistantQueryResponse
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.monitoring.Monitoring
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AssistantUiState(
    val question: String = "",
    val answer: AssistantQueryResponse? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)

class AssistantViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    fun setQuestion(question: String) {
        _uiState.value = _uiState.value.copy(question = question, error = null)
    }

    fun ask() {
        val question = _uiState.value.question.trim()
        if (question.isBlank() || _uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val token = getJwtToken() ?: error("Not signed in")
                val response = ApiClient.summaryApi.queryAssistant(
                    "Bearer $token",
                    AssistantQueryRequest(question),
                )
                _uiState.value = _uiState.value.copy(answer = response, isLoading = false)
            } catch (e: Exception) {
                Monitoring.captureException(e, "assistant_query")
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.apiErrorMessage("Assistant could not answer that yet"),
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
}
