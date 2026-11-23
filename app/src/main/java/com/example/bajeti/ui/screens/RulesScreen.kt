package com.example.bajeti.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bajeti.data.Account
import com.example.bajeti.data.CounterpartyMessage
import com.example.bajeti.data.CounterpartyRule
import com.example.bajeti.data.CounterpartySuggestion
import com.example.bajeti.data.SmsCategory
import com.example.bajeti.data.buildCounterpartyRuleKey
import com.example.bajeti.data.formatCounterpartyLabel
import com.example.bajeti.data.normalizeSmsCounterpartyKey
import com.example.bajeti.data.splitScopedCounterpartyKey
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.DividerColor
import com.example.bajeti.ui.theme.ExpenseRed
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TealSurface
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import com.example.bajeti.ui.theme.TextTertiary

private val SuccessGreen = Color(0xFF16A34A)
private val WarningAmber = Color(0xFFD97706)

@Composable
fun RulesScreen(
    onBack: () -> Unit,
    viewModel: RulesViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<RuleDraft?>(null) }
    var deleting by remember { mutableStateOf<CounterpartyRule?>(null) }
    var messagesFor by remember { mutableStateOf<CounterpartyRule?>(null) }
    var testFor by remember { mutableStateOf<CounterpartyRule?>(null) }

    deleting?.let { rule ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete rule?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "New SMS from ${formatCounterpartyLabel(rule.counterpartyKey)} will stop using this category. Past transactions will not change.",
                    fontSize = 14.sp,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRule(rule)
                    deleting = null
                }) {
                    Text("Delete", color = ExpenseRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancel", color = TextSecondary) }
            },
            containerColor = SurfaceWhite,
        )
    }

    draft?.let { current ->
        RuleEditDialog(
            draft = current,
            categories = uiState.categories,
            accounts = uiState.accounts,
            isSaving = uiState.saving,
            onDraftChange = { draft = it },
            onSave = {
                viewModel.saveRule(current) { ok ->
                    if (ok) draft = null
                }
            },
            onDismiss = { if (!uiState.saving) draft = null },
        )
    }

    messagesFor?.let { rule ->
        MessagesDialog(
            rule = rule,
            loading = uiState.loadingMessages,
            error = uiState.messageError,
            messages = uiState.messages,
            onDismiss = {
                messagesFor = null
                viewModel.clearMessages()
            },
        )
    }

    testFor?.let { rule ->
        RuleTestDialog(
            rule = rule,
            categories = uiState.categories,
            messages = uiState.messages,
            loadingMessages = uiState.loadingMessages,
            messageError = uiState.messageError,
            testing = uiState.testing,
            result = uiState.testResult,
            onRunTest = { sms ->
                val categoryName = uiState.categories.firstOrNull { it.id == rule.categoryId }?.name
                    ?: rule.categoryName
                viewModel.testRule(rule.counterpartyKey, rule.transactionType, categoryName, sms)
            },
            onDismiss = {
                testFor = null
                viewModel.clearMessages()
                viewModel.clearTestResult()
            },
        )
    }

    val normalizedQuery = query.trim().lowercase()
    val filteredRules = remember(uiState.rules, normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            uiState.rules
        } else {
            uiState.rules.filter { rule ->
                rule.counterpartyKey.lowercase().contains(normalizedQuery) ||
                    rule.categoryName.lowercase().contains(normalizedQuery) ||
                    rule.transactionType.lowercase().contains(normalizedQuery)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite)
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TealPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Rules", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Map SMS payees and payers to categories.", fontSize = 13.sp, color = TextSecondary)
            }
            IconButton(onClick = viewModel::refresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = TealPrimary)
            }
        }

        if (uiState.loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TealPrimary)
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                uiState.error?.let { error ->
                    Text(
                        error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        color = ExpenseRed,
                        fontSize = 13.sp,
                    )
                }
            }

            item {
                SectionLabel("SAVED RULES")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.weight(1f),
                                leadingIcon = {
                                    Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary)
                                },
                                placeholder = { Text("Search rules", fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = fieldColors(),
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    draft = RuleDraft(
                                        categoryId = uiState.categories.firstOrNull { it.type == "expense" }?.id.orEmpty(),
                                        transferToAccountId = uiState.accounts.firstOrNull { it.isDefault }?.id,
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        when {
                            filteredRules.isEmpty() -> {
                                Text(
                                    if (uiState.rules.isEmpty()) "No saved rules yet." else "No rules match your search.",
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                )
                            }
                            else -> filteredRules.forEachIndexed { index, rule ->
                                if (index > 0) HorizontalDivider(color = DividerColor)
                                RuleRow(
                                    rule = rule,
                                    accounts = uiState.accounts,
                                    deleting = uiState.deletingRuleId == rule.id,
                                    onEdit = { draft = rule.toDraft(uiState.accounts) },
                                    onMessages = {
                                        messagesFor = rule
                                        viewModel.loadMessages(rule.counterpartyKey, rule.transactionType)
                                    },
                                    onTest = {
                                        testFor = rule
                                        viewModel.loadMessages(rule.counterpartyKey, rule.transactionType)
                                    },
                                    onDelete = { deleting = rule },
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionLabel("SUGGESTED RULES")
                SuggestionsCard(
                    suggestions = uiState.suggestions,
                    categories = uiState.categories,
                    applyingKey = uiState.applyingSuggestionKey,
                    onApply = viewModel::applySuggestion,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        fontSize = 11.sp,
        color = TextTertiary,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
    )
}

@Composable
private fun RuleRow(
    rule: CounterpartyRule,
    accounts: List<Account>,
    deleting: Boolean,
    onEdit: () -> Unit,
    onMessages: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit,
) {
    val split = splitScopedCounterpartyKey(rule.counterpartyKey)
    Column(modifier = Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(TealSurface, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Sell, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(formatCounterpartyLabel(rule.counterpartyKey), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text(
                    "${typeLabel(rule.transactionType)} -> ${rule.categoryName}",
                    fontSize = 12.sp,
                    color = TextSecondary,
                )
                split.accountReference?.let {
                    Text("Account ref: $it", fontSize = 11.sp, color = TextTertiary)
                }
                if (rule.transactionType == "transfer") {
                    val account = accounts.firstOrNull { it.id == rule.transferToAccountId }
                    Text("Transfer to: ${rule.transferToAccountName ?: account?.name ?: "Wallet"}", fontSize = 11.sp, color = TextTertiary)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallActionButton("Messages", Icons.AutoMirrored.Filled.Message, onMessages)
            SmallActionButton("Test", Icons.Filled.Science, onTest)
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, enabled = !deleting, modifier = Modifier.size(36.dp)) {
                if (deleting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ExpenseRed, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = ExpenseRed.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SuggestionsCard(
    suggestions: List<CounterpartySuggestion>,
    categories: List<SmsCategory>,
    applyingKey: String?,
    onApply: (CounterpartySuggestion, String) -> Unit,
) {
    val choices = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(suggestions, categories) {
        suggestions.forEach { suggestion ->
            val key = "${suggestion.transactionType}:${suggestion.counterpartyKey}"
            if (choices[key].isNullOrBlank()) {
                choices[key] = categories.firstOrNull { it.type == suggestion.transactionType }?.id.orEmpty()
            }
        }
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (suggestions.isEmpty()) {
                Text("No recurring payees or payers need rules right now.", fontSize = 13.sp, color = TextSecondary)
            } else {
                suggestions.forEachIndexed { index, suggestion ->
                    val key = "${suggestion.transactionType}:${suggestion.counterpartyKey}"
                    val selectedCategory = choices[key].orEmpty()
                    if (index > 0) HorizontalDivider(color = DividerColor)
                    Column(modifier = Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(suggestion.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Text(
                            "${suggestion.count} times in recent SMS (${typeLabel(suggestion.transactionType)})",
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1f)) {
                                DropdownField(
                                    label = "Category",
                                    selected = categories.firstOrNull { it.id == selectedCategory }?.name ?: "Choose",
                                    options = categories.filter { it.type == suggestion.transactionType }.map { it.id to it.name },
                                    onSelect = { choices[key] = it },
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { onApply(suggestion, selectedCategory) },
                                enabled = selectedCategory.isNotBlank() && applyingKey == null,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                            ) {
                                if (applyingKey == suggestion.counterpartyKey) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text("Apply", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RuleEditDialog(
    draft: RuleDraft,
    categories: List<SmsCategory>,
    accounts: List<Account>,
    isSaving: Boolean,
    onDraftChange: (RuleDraft) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    error: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == null) "New rule" else "Edit rule", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Rules apply to future SMS imports and update matching past transactions.", fontSize = 12.sp, color = TextSecondary)
                if (error != null) Text(error, color = ExpenseRed, fontSize = 12.sp)
                OutlinedTextField(
                    value = draft.counterpartyKey,
                    onValueChange = { onDraftChange(draft.copy(counterpartyKey = it)) },
                    label = { Text("Payee / payer key") },
                    singleLine = true,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                TypeChips(
                    selected = draft.transactionType,
                    enabled = !isSaving,
                    onSelect = { type ->
                        val firstCategory = categories.firstOrNull { it.type == type }?.id.orEmpty()
                        onDraftChange(
                            draft.copy(
                                transactionType = type,
                                categoryId = firstCategory,
                                transferToAccountId = draft.transferToAccountId ?: accounts.firstOrNull { it.isDefault }?.id,
                            )
                        )
                    },
                )
                DropdownField(
                    label = "Scope",
                    selected = if (draft.scope == "account") "This account only" else "All counterparty transactions",
                    options = listOf("all" to "All counterparty transactions", "account" to "This account only"),
                    onSelect = { onDraftChange(draft.copy(scope = it)) },
                )
                if (draft.scope == "account") {
                    OutlinedTextField(
                        value = draft.accountReference,
                        onValueChange = { onDraftChange(draft.copy(accountReference = it)) },
                        label = { Text("Account reference") },
                        singleLine = true,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(10.dp),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                DropdownField(
                    label = "Category",
                    selected = categories.firstOrNull { it.id == draft.categoryId }?.name ?: "Choose category",
                    options = categories.filter { it.type == draft.transactionType }.map { it.id to it.name },
                    onSelect = { onDraftChange(draft.copy(categoryId = it)) },
                )
                if (draft.transactionType == "transfer") {
                    val fallbackId = accounts.firstOrNull { it.isDefault }?.id
                    val transferTo = draft.transferToAccountId ?: fallbackId
                    DropdownField(
                        label = "Transfer to account",
                        selected = accounts.firstOrNull { it.id == transferTo }?.name ?: "Wallet",
                        options = accounts.map { it.id to it.name },
                        onSelect = { onDraftChange(draft.copy(transferToAccountId = it)) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSave,
                enabled = !isSaving && draft.counterpartyKey.isNotBlank() && draft.categoryId.isNotBlank(),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TealPrimary, strokeWidth = 2.dp)
                } else {
                    Text("Save", color = TealPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel", color = TextSecondary) }
        },
        containerColor = SurfaceWhite,
    )
}

@Composable
private fun MessagesDialog(
    rule: CounterpartyRule,
    loading: Boolean,
    error: String?,
    messages: List<CounterpartyMessage>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sample SMS", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text("${formatCounterpartyLabel(rule.counterpartyKey)} - ${typeLabel(rule.transactionType)}", fontSize = 13.sp, color = TextSecondary)
                Spacer(Modifier.height(12.dp))
                MessageList(loading, error, messages)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = TealPrimary, fontWeight = FontWeight.SemiBold) }
        },
        containerColor = SurfaceWhite,
    )
}

@Composable
private fun RuleTestDialog(
    rule: CounterpartyRule,
    categories: List<SmsCategory>,
    messages: List<CounterpartyMessage>,
    loadingMessages: Boolean,
    messageError: String?,
    testing: Boolean,
    result: RuleTestResult?,
    onRunTest: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var smsDraft by remember(rule.id) { mutableStateOf("") }
    LaunchedEffect(messages) {
        if (smsDraft.isBlank() && messages.isNotEmpty()) smsDraft = messages.first().body
    }
    val categoryName = categories.firstOrNull { it.id == rule.categoryId }?.name ?: rule.categoryName

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Test rule", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "${formatCounterpartyLabel(rule.counterpartyKey)} -> $categoryName",
                    fontSize = 13.sp,
                    color = TextSecondary,
                )
                MessageList(loadingMessages, messageError, messages)
                OutlinedTextField(
                    value = smsDraft,
                    onValueChange = { smsDraft = it },
                    label = { Text("Test SMS") },
                    minLines = 4,
                    enabled = !testing,
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                result?.let { RuleTestResultCard(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onRunTest(smsDraft) }, enabled = !testing) {
                if (testing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TealPrimary, strokeWidth = 2.dp)
                } else {
                    Text("Run test", color = TealPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !testing) { Text("Close", color = TextSecondary) }
        },
        containerColor = SurfaceWhite,
    )
}

@Composable
private fun RuleTestResultCard(result: RuleTestResult) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (result.passed) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (result.passed) "PASS: SMS matches this rule" else "FAIL: SMS does not match this rule",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (result.passed) SuccessGreen else WarningAmber,
            )
            result.error?.let { Text(it, fontSize = 12.sp, color = ExpenseRed) }
            Text("Expected type: ${typeLabel(result.expectedType)}", fontSize = 12.sp, color = TextSecondary)
            Text("Parsed type: ${result.parsed?.type ?: "none"}", fontSize = 12.sp, color = TextSecondary)
            Text("Expected key: ${result.expectedKey}", fontSize = 12.sp, color = TextSecondary)
            Text("Parsed key: ${result.parsed?.counterpartyKey ?: "none"}", fontSize = 12.sp, color = TextSecondary)
            Text("Category: ${if (result.passed) result.categoryName else "No category (rule not matched)"}", fontSize = 12.sp, color = TextPrimary)
            Text("Amount: ${result.parsed?.amount ?: 0.0}", fontSize = 12.sp, color = TextPrimary)
            Text("Date: ${result.parsed?.date ?: "none"}", fontSize = 12.sp, color = TextPrimary)
        }
    }
}

@Composable
private fun MessageList(
    loading: Boolean,
    error: String?,
    messages: List<CounterpartyMessage>,
) {
    when {
        loading -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TealPrimary, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("Loading matching SMS...", fontSize = 12.sp, color = TextSecondary)
        }
        error != null -> Text(error, fontSize = 12.sp, color = ExpenseRed)
        messages.isEmpty() -> Text("No matching SMS found. You can type a sample below.", fontSize = 12.sp, color = TextSecondary)
        else -> messages.take(5).forEach { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = AppBackground),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("${message.amount} - ${message.date}", fontSize = 11.sp, color = TextTertiary)
                    Text(message.body, fontSize = 12.sp, color = TextPrimary)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SmallActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TypeChips(
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    Column {
        Text("Type", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("expense", "income", "transfer").forEach { type ->
                FilterChip(
                    selected = selected == type,
                    onClick = { if (enabled) onSelect(type) },
                    label = { Text(typeLabel(type), fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TealPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = AppBackground,
                        labelColor = TextSecondary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = enabled,
                        selected = selected == type,
                        borderColor = DividerColor,
                        selectedBorderColor = TealPrimary,
                    ),
                )
            }
        }
    }
}

@Composable
private fun DropdownField(
    label: String,
    selected: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = true }
                    .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(selected, modifier = Modifier.weight(1f), fontSize = 13.sp, color = TextPrimary)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = TextSecondary)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (value, text) ->
                    DropdownMenuItem(
                        text = { Text(text, fontSize = 13.sp) },
                        onClick = {
                            expanded = false
                            onSelect(value)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun fieldColors() = TextFieldDefaults.colors(
    focusedIndicatorColor = TealPrimary,
    unfocusedIndicatorColor = DividerColor,
    focusedContainerColor = SurfaceWhite,
    unfocusedContainerColor = SurfaceWhite,
    cursorColor = TealPrimary,
)

private fun CounterpartyRule.toDraft(accounts: List<Account>): RuleDraft {
    val split = splitScopedCounterpartyKey(counterpartyKey)
    return RuleDraft(
        id = id,
        counterpartyKey = split.baseKey,
        scope = if (split.accountReference == null) "all" else "account",
        accountReference = split.accountReference.orEmpty(),
        transactionType = transactionType,
        categoryId = categoryId,
        transferToAccountId = transferToAccountId ?: accounts.firstOrNull { it.isDefault }?.id,
    )
}

private fun typeLabel(type: String): String = when (type) {
    "income" -> "Income"
    "transfer" -> "Transfer"
    else -> "Expense"
}
