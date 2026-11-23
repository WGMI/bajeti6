package com.example.bajeti.ui.screens

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel

/** Opens the shared rule editor without replacing the parent transaction draft. */
@Composable
internal fun TransactionRuleButton(
    type: String,
    categoryId: String?,
    counterparty: String? = null,
    accountReference: String? = null,
    transferToAccountId: String? = null,
    enabled: Boolean = true,
) {
    var draft by remember { mutableStateOf<RuleDraft?>(null) }
    TextButton(onClick = {
        draft = RuleDraft(
            counterpartyKey = counterparty.orEmpty(), transactionType = type,
            categoryId = categoryId.orEmpty(), accountReference = accountReference.orEmpty(),
            scope = if (accountReference.isNullOrBlank()) "all" else "account",
            transferToAccountId = transferToAccountId,
        )
    }, enabled = enabled) { Text("New rule") }
    draft?.let { current ->
        val rules: RulesViewModel = viewModel()
        val state by rules.uiState.collectAsState()
        RuleEditDialog(
            draft = current, categories = state.categories, accounts = state.accounts,
            isSaving = state.saving, onDraftChange = { draft = it },
            onSave = { rules.saveRule(current) { if (it) draft = null } },
            onDismiss = { draft = null }, error = state.error,
        )
    }
}
