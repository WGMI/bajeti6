package com.example.bajeti.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.CreateGroupInviteRequest
import com.example.bajeti.data.CreateGroupRequest
import com.example.bajeti.data.GroupDetailResponse
import com.example.bajeti.data.GroupSummary
import com.example.bajeti.data.apiErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GroupsUiState(
    val groups: List<GroupSummary> = emptyList(),
    val selectedGroupId: String? = ApiClient.selectedGroupId(),
    val selectedDetail: GroupDetailResponse? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

class GroupsViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(GroupsUiState())
    val uiState: StateFlow<GroupsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val token = getJwtToken() ?: error("Not signed in")
                val groups = ApiClient.summaryApi.getGroups("Bearer $token").groups
                val selected = _uiState.value.selectedGroupId?.takeIf { id -> groups.any { it.id == id } }
                if (selected == null) ApiClient.setSelectedGroupId(null)
                _uiState.value = _uiState.value.copy(
                    groups = groups,
                    selectedGroupId = selected,
                    isLoading = false,
                )
                selected?.let { loadDetail(it) }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.apiErrorMessage("Failed to load groups"),
                )
            }
        }
    }

    fun selectPersonal() {
        ApiClient.setSelectedGroupId(null)
        _uiState.value = _uiState.value.copy(
            selectedGroupId = null,
            selectedDetail = null,
            message = "Using personal budget",
        )
    }

    fun selectGroup(groupId: String) {
        ApiClient.setSelectedGroupId(groupId)
        _uiState.value = _uiState.value.copy(selectedGroupId = groupId, message = "Group selected")
        loadDetail(groupId)
    }

    fun createGroup(name: String, currency: String, timezone: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, error = null, message = null)
            try {
                val token = getJwtToken() ?: error("Not signed in")
                val group = ApiClient.summaryApi.createGroup(
                    "Bearer $token",
                    CreateGroupRequest(
                        name = name.trim(),
                        currency = currency.trim().uppercase(),
                        timezone = timezone.trim(),
                    ),
                )
                ApiClient.setSelectedGroupId(group.id)
                _uiState.value = _uiState.value.copy(
                    groups = (listOf(group) + _uiState.value.groups).distinctBy { it.id },
                    selectedGroupId = group.id,
                    isSaving = false,
                    message = "Group created",
                )
                loadDetail(group.id)
                onDone(true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    error = e.apiErrorMessage("Failed to create group"),
                )
                onDone(false)
            }
        }
    }

    fun invite(email: String, role: String, onDone: (Boolean) -> Unit) {
        val groupId = _uiState.value.selectedGroupId ?: run {
            _uiState.value = _uiState.value.copy(error = "Select a group first")
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, error = null, message = null)
            try {
                val token = getJwtToken() ?: error("Not signed in")
                ApiClient.summaryApi.createGroupInvite(
                    "Bearer $token",
                    groupId,
                    CreateGroupInviteRequest(email = email.trim(), role = role),
                )
                _uiState.value = _uiState.value.copy(isSaving = false, message = "Invite created")
                loadDetail(groupId)
                onDone(true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    error = e.apiErrorMessage("Failed to invite member"),
                )
                onDone(false)
            }
        }
    }

    fun acceptInvite(rawTokenOrLink: String, onDone: (Boolean) -> Unit) {
        val tokenOrLink = rawTokenOrLink.trim()
        val token = tokenOrLink.substringAfterLast("/").substringBefore("?").takeIf { it.isNotBlank() }
        if (token == null) {
            _uiState.value = _uiState.value.copy(error = "Paste a valid invite link or token")
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, error = null, message = null)
            try {
                val authToken = getJwtToken() ?: error("Not signed in")
                val response = ApiClient.summaryApi.acceptGroupInvite("Bearer $authToken", token)
                val groupId = response.groupId
                if (response.ok && groupId != null) {
                    ApiClient.setSelectedGroupId(groupId)
                    _uiState.value = _uiState.value.copy(selectedGroupId = groupId, message = "Invite accepted")
                }
                _uiState.value = _uiState.value.copy(isSaving = false)
                load()
                onDone(response.ok)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    error = e.apiErrorMessage("Failed to accept invite"),
                )
                onDone(false)
            }
        }
    }

    private fun loadDetail(groupId: String) {
        viewModelScope.launch {
            try {
                val token = getJwtToken() ?: return@launch
                val detail = ApiClient.summaryApi.getGroupDetail("Bearer $token", groupId)
                _uiState.value = _uiState.value.copy(selectedDetail = detail)
            } catch (_: Exception) {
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
