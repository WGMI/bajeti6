package com.example.bajeti.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bajeti.data.Account
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.DividerColor
import com.example.bajeti.ui.theme.ExpenseRed
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

private val LogoutRed = androidx.compose.ui.graphics.Color(0xFFEF4444)

@Composable
fun AccountsScreen(
    onBack: () -> Unit,
    viewModel: MoreViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var editName by remember { mutableStateOf("") }
    var deletingAccount by remember { mutableStateOf<Account?>(null) }

    if (showCreate) {
        AccountNameDialog(
            title = "New Account",
            name = newName,
            hint = "Cannot be named Wallet",
            error = uiState.accountError,
            isSaving = uiState.isSavingAccount,
            onNameChange = { newName = it },
            onConfirm = {
                viewModel.createAccount(newName) { success ->
                    if (success) {
                        showCreate = false
                        newName = ""
                    }
                }
            },
            onDismiss = { showCreate = false; newName = ""; viewModel.clearAccountError() },
        )
    }

    editingAccount?.let { account ->
        AccountNameDialog(
            title = "Rename Account",
            name = editName,
            hint = if (account.isDefault) "Default Wallet cannot be renamed" else null,
            error = uiState.accountError,
            isSaving = uiState.isSavingAccount,
            enabled = !account.isDefault,
            onNameChange = { editName = it },
            onConfirm = {
                viewModel.updateAccount(account.id, editName) { success ->
                    if (success) editingAccount = null
                }
            },
            onDismiss = { editingAccount = null; viewModel.clearAccountError() },
        )
    }

    deletingAccount?.let { account ->
        AlertDialog(
            onDismissRequest = { if (!uiState.isSavingAccount) { deletingAccount = null; viewModel.clearAccountError() } },
            title = { Text("Delete account?", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text(
                        "\"${account.name}\" will be deleted. Its transactions move to Wallet.",
                        fontSize = 14.sp,
                        color = TextSecondary,
                    )
                    if (uiState.accountError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(uiState.accountError!!, fontSize = 12.sp, color = ExpenseRed)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.deleteAccount(account.id) { success -> if (success) deletingAccount = null } },
                    enabled = !uiState.isSavingAccount,
                ) {
                    if (uiState.isSavingAccount) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = LogoutRed, strokeWidth = 2.dp)
                    } else {
                        Text("Delete", color = LogoutRed, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!uiState.isSavingAccount) { deletingAccount = null; viewModel.clearAccountError() } },
                    enabled = !uiState.isSavingAccount,
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = SurfaceWhite,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TealPrimary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Accounts", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Balances update from your transactions.", fontSize = 13.sp, color = TextSecondary)
            }
            TextButton(onClick = { newName = ""; viewModel.clearAccountError(); showCreate = true }) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(18.dp))
                Text("New", color = TealPrimary, fontSize = 13.sp)
            }
        }

        if (uiState.accountError != null && !showCreate && editingAccount == null && deletingAccount == null) {
            Text(
                uiState.accountError!!,
                fontSize = 12.sp,
                color = ExpenseRed,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            when {
                uiState.accountsLoading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = TealPrimary, strokeWidth = 2.dp)
                    }
                }
                uiState.accounts.isEmpty() -> {
                    Text(
                        "No accounts yet.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp),
                    )
                }
                else -> {
                    LazyColumn(modifier = Modifier.heightIn(max = 600.dp)) {
                        items(uiState.accounts, key = { it.id }) { account ->
                            HorizontalDivider(color = DividerColor)
                            AccountRow(
                                account = account,
                                onEdit = {
                                    viewModel.clearAccountError()
                                    editingAccount = account
                                    editName = account.name
                                },
                                onDelete = {
                                    if (!account.isDefault) {
                                        viewModel.clearAccountError()
                                        deletingAccount = account
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun AccountRow(
    account: Account,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val balanceText = try {
        NumberFormat.getNumberInstance(Locale.US).format(account.balance)
    } catch (_: Exception) {
        account.balance.toString()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(account.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                if (account.isDefault) {
                    Spacer(Modifier.width(8.dp))
                    Text("default", fontSize = 11.sp, color = TextSecondary)
                }
            }
            Text(balanceText, fontSize = 12.sp, color = TextSecondary)
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = TextSecondary, modifier = Modifier.size(16.dp))
        }
        if (!account.isDefault) {
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = LogoutRed.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun AccountNameDialog(
    title: String,
    name: String,
    hint: String?,
    error: String? = null,
    isSaving: Boolean,
    enabled: Boolean = true,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                if (hint != null) {
                    Text(hint, fontSize = 12.sp, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Account name") },
                    singleLine = true,
                    enabled = enabled && !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = TealPrimary,
                        unfocusedIndicatorColor = DividerColor,
                        focusedContainerColor = SurfaceWhite,
                        unfocusedContainerColor = SurfaceWhite,
                        cursorColor = TealPrimary,
                    ),
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, fontSize = 12.sp, color = ExpenseRed)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = enabled && !isSaving && name.isNotBlank()) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TealPrimary, strokeWidth = 2.dp)
                } else {
                    Text("Save", color = TealPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isSaving) onDismiss() }) {
                Text("Cancel", color = TextSecondary)
            }
        },
        containerColor = SurfaceWhite,
    )
}
