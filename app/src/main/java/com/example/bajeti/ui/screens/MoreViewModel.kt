package com.example.bajeti.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.Account
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.data.CreateAccountRequest
import com.example.bajeti.data.CreateCategoryRequest
import com.example.bajeti.data.DeleteCategoryConflictResponse
import com.example.bajeti.data.DeleteCategoryRequest
import com.example.bajeti.data.SmsCategory
import com.example.bajeti.data.UpdateAccountRequest
import com.example.bajeti.data.UpdateCategoryRequest
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class MoreUiState(
    val categories: List<SmsCategory> = emptyList(),
    val categoriesLoading: Boolean = true,
    val isSavingCategory: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val accountsLoading: Boolean = true,
    val isSavingAccount: Boolean = false,
    val accountError: String? = null,
    val rulesCount: Int = 0,
)

class MoreViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MoreUiState())
    val uiState: StateFlow<MoreUiState> = _uiState.asStateFlow()

    init {
        loadCategories()
        loadAccounts()
        loadRulesCount()
    }

    fun loadCategories() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(categoriesLoading = true)
            try {
                val token = getJwtToken() ?: return@launch
                val cats = ApiClient.summaryApi.getCategories("Bearer $token")
                _uiState.value = _uiState.value.copy(categories = cats, categoriesLoading = false)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(categoriesLoading = false)
            }
        }
    }

    fun loadAccounts() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(accountsLoading = true, accountError = null)
            try {
                val token = getJwtToken() ?: return@launch
                val accounts = ApiClient.summaryApi.getAccounts("Bearer $token")
                _uiState.value = _uiState.value.copy(accounts = accounts, accountsLoading = false)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    accountsLoading = false,
                    accountError = e.apiErrorMessage("Failed to load accounts"),
                )
            }
        }
    }

    private fun loadRulesCount() {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: return@launch
                val rules = ApiClient.summaryApi.getCounterpartyRules("Bearer $token").rules
                _uiState.value = _uiState.value.copy(rulesCount = rules.size)
            } catch (_: Exception) {
            }
        }
    }

    fun createCategory(name: String, type: String, onDone: (SmsCategory?) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingCategory = true)
            try {
                val token = getJwtToken() ?: run { onDone(null); return@launch }
                val cat = ApiClient.summaryApi.createCategory(
                    "Bearer $token",
                    CreateCategoryRequest(name = name.trim(), type = type),
                )
                _uiState.value = _uiState.value.copy(
                    categories = (_uiState.value.categories + cat)
                        .sortedWith(compareBy({ typeOrder(it.type) }, { it.name })),
                    isSavingCategory = false,
                )
                onDone(cat)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isSavingCategory = false)
                onDone(null)
            }
        }
    }

    fun updateCategory(id: String, name: String, type: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingCategory = true)
            try {
                val token = getJwtToken() ?: run { onDone(false); return@launch }
                val updated = ApiClient.summaryApi.updateCategory(
                    "Bearer $token",
                    id,
                    UpdateCategoryRequest(name = name.trim(), type = type),
                )
                _uiState.value = _uiState.value.copy(
                    categories = _uiState.value.categories
                        .map { if (it.id == id) updated else it }
                        .sortedWith(compareBy({ typeOrder(it.type) }, { it.name })),
                    isSavingCategory = false,
                )
                onDone(true)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isSavingCategory = false)
                onDone(false)
            }
        }
    }

    fun deleteCategory(
        id: String,
        onConflict: (transactionCount: Int) -> Unit,
        onDone: (success: Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: run { onDone(false); return@launch }
                ApiClient.summaryApi.deleteCategory("Bearer $token", id, DeleteCategoryRequest())
                _uiState.value = _uiState.value.copy(
                    categories = _uiState.value.categories.filter { it.id != id },
                )
                onDone(true)
            } catch (e: HttpException) {
                if (e.code() == 409) {
                    val count = try {
                        val body = e.response()?.errorBody()?.string() ?: ""
                        Gson().fromJson(body, DeleteCategoryConflictResponse::class.java)
                            .transactionCount ?: 0
                    } catch (_: Exception) { 0 }
                    onConflict(count)
                } else {
                    onDone(false)
                }
            } catch (_: Exception) {
                onDone(false)
            }
        }
    }

    fun deleteCategoryWithReassign(id: String, reassignToId: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: run { onDone(false); return@launch }
                ApiClient.summaryApi.deleteCategory(
                    "Bearer $token", id,
                    DeleteCategoryRequest(reassignToCategoryId = reassignToId),
                )
                _uiState.value = _uiState.value.copy(
                    categories = _uiState.value.categories.filter { it.id != id },
                )
                onDone(true)
            } catch (_: Exception) { onDone(false) }
        }
    }

    fun deleteCategoryAndTransactions(id: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: run { onDone(false); return@launch }
                ApiClient.summaryApi.deleteCategory(
                    "Bearer $token", id,
                    DeleteCategoryRequest(deleteTransactions = true),
                )
                _uiState.value = _uiState.value.copy(
                    categories = _uiState.value.categories.filter { it.id != id },
                )
                onDone(true)
            } catch (_: Exception) { onDone(false) }
        }
    }

    fun createAccount(name: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingAccount = true, accountError = null)
            try {
                val token = getJwtToken() ?: run { onDone(false); return@launch }
                val account = ApiClient.summaryApi.createAccount(
                    "Bearer $token",
                    CreateAccountRequest(name = name.trim()),
                )
                _uiState.value = _uiState.value.copy(
                    accounts = (_uiState.value.accounts + account)
                        .sortedWith(compareByDescending<Account> { it.isDefault }.thenBy { it.name }),
                    isSavingAccount = false,
                )
                onDone(true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSavingAccount = false,
                    accountError = e.apiErrorMessage("Failed to create account"),
                )
                onDone(false)
            }
        }
    }

    fun updateAccount(id: String, name: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingAccount = true, accountError = null)
            try {
                val token = getJwtToken() ?: run { onDone(false); return@launch }
                val updated = ApiClient.summaryApi.updateAccount(
                    "Bearer $token",
                    id,
                    UpdateAccountRequest(name = name.trim()),
                )
                _uiState.value = _uiState.value.copy(
                    accounts = _uiState.value.accounts.map { if (it.id == id) updated else it },
                    isSavingAccount = false,
                )
                onDone(true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSavingAccount = false,
                    accountError = e.apiErrorMessage("Failed to rename account"),
                )
                onDone(false)
            }
        }
    }

    fun deleteAccount(id: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingAccount = true, accountError = null)
            try {
                val token = getJwtToken() ?: run { onDone(false); return@launch }
                ApiClient.summaryApi.deleteAccount("Bearer $token", id)
                _uiState.value = _uiState.value.copy(
                    accounts = _uiState.value.accounts.filter { it.id != id },
                    isSavingAccount = false,
                )
                onDone(true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSavingAccount = false,
                    accountError = e.apiErrorMessage("Failed to delete account"),
                )
                onDone(false)
            }
        }
    }

    fun clearAccountError() {
        _uiState.value = _uiState.value.copy(accountError = null)
    }

    private suspend fun getJwtToken(): String? = try {
        when (val result = Clerk.auth.getToken()) {
            is ClerkResult.Success -> result.value
            else -> null
        }
    } catch (_: Exception) { null }

    private fun typeOrder(type: String) = when (type) {
        "expense" -> 0
        "income" -> 1
        "transfer" -> 2
        else -> 3
    }
}
