package com.example.bajeti.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bajeti.data.GroupSummary
import com.example.bajeti.data.displayLabel
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.DividerColor
import com.example.bajeti.ui.theme.ExpenseRed
import com.example.bajeti.ui.theme.IncomeGreen
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TealSurface
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import com.example.bajeti.ui.theme.TextTertiary

@Composable
fun GroupsScreen(
    onBack: () -> Unit,
    viewModel: GroupsViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var showInvite by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }

    if (showCreate) {
        CreateGroupDialog(
            isSaving = uiState.isSaving,
            onDismiss = { if (!uiState.isSaving) showCreate = false },
            onCreate = { name, currency, timezone ->
                viewModel.createGroup(name, currency, timezone) { if (it) showCreate = false }
            },
        )
    }
    if (showInvite) {
        InviteMemberDialog(
            isSaving = uiState.isSaving,
            onDismiss = { if (!uiState.isSaving) showInvite = false },
            onInvite = { email, role ->
                viewModel.invite(email, role) { if (it) showInvite = false }
            },
        )
    }
    if (showJoin) {
        JoinGroupDialog(
            isSaving = uiState.isSaving,
            onDismiss = { if (!uiState.isSaving) showJoin = false },
            onJoin = { token ->
                viewModel.acceptInvite(token) { if (it) showJoin = false }
            },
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TealPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Groups", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Shared budgets and household tracking.", fontSize = 13.sp, color = TextSecondary)
            }
            IconButton(onClick = { showCreate = true }) {
                Icon(Icons.Filled.Add, contentDescription = "New group", tint = TealPrimary)
            }
        }

        uiState.error?.let { Text(it, color = ExpenseRed, fontSize = 12.sp, modifier = Modifier.padding(20.dp, 10.dp)) }
        uiState.message?.let { Text(it, color = IncomeGreen, fontSize = 12.sp, modifier = Modifier.padding(20.dp, 10.dp)) }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column {
                ScopeRow(
                    title = "Personal budget",
                    subtitle = "Only your own transactions",
                    selected = uiState.selectedGroupId == null,
                    onClick = viewModel::selectPersonal,
                )
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                when {
                    uiState.isLoading -> Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = TealPrimary, strokeWidth = 2.dp)
                    }
                    uiState.groups.isEmpty() -> Text("No groups yet.", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
                    else -> uiState.groups.forEach { group ->
                        ScopeRow(
                            title = group.name,
                            subtitle = "${group.currency} • ${group.role} • ${group.memberCount} members",
                            selected = uiState.selectedGroupId == group.id,
                            onClick = { viewModel.selectGroup(group.id) },
                        )
                        HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { showJoin = true },
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Join", modifier = Modifier.padding(start = 8.dp))
            }
            Button(
                onClick = { showInvite = true },
                enabled = uiState.selectedGroupId != null,
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Mail, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Invite", modifier = Modifier.padding(start = 8.dp))
            }
        }

        uiState.selectedDetail?.let { detail ->
            Text(
                "MEMBERS",
                fontSize = 11.sp,
                color = TextTertiary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column {
                    detail.members.forEach { member ->
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.displayLabel, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(member.role, color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                        HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun ScopeRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(subtitle, fontSize = 12.sp, color = TextSecondary)
        }
        if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun CreateGroupDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("KES") }
    var timezone by remember { mutableStateOf("Africa/Nairobi") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New group", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GroupTextField(name, { name = it }, "Group name", KeyboardCapitalization.Words)
                GroupTextField(currency, { currency = it.uppercase().take(3) }, "Currency", KeyboardCapitalization.Characters)
                GroupTextField(timezone, { timezone = it }, "Timezone", KeyboardCapitalization.None)
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name, currency, timezone) }, enabled = !isSaving && name.isNotBlank() && currency.length == 3) {
                if (isSaving) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TealPrimary, strokeWidth = 2.dp) else Text("Create", color = TealPrimary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel", color = TextSecondary) } },
        containerColor = SurfaceWhite,
    )
}

@Composable
private fun InviteMemberDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onInvite: (String, String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("viewer") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invite member", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GroupTextField(email, { email = it }, "Email", KeyboardCapitalization.None, KeyboardType.Email)
                GroupTextField(role, { role = it.lowercase() }, "Role", KeyboardCapitalization.None)
            }
        },
        confirmButton = {
            TextButton(onClick = { onInvite(email, role) }, enabled = !isSaving && email.isNotBlank()) {
                if (isSaving) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TealPrimary, strokeWidth = 2.dp) else Text("Invite", color = TealPrimary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel", color = TextSecondary) } },
        containerColor = SurfaceWhite,
    )
}

@Composable
private fun JoinGroupDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit,
) {
    var token by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join group", fontWeight = FontWeight.SemiBold) },
        text = { GroupTextField(token, { token = it }, "Invite link or token", KeyboardCapitalization.None) },
        confirmButton = {
            TextButton(onClick = { onJoin(token) }, enabled = !isSaving && token.isNotBlank()) {
                if (isSaving) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TealPrimary, strokeWidth = 2.dp) else Text("Join", color = TealPrimary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel", color = TextSecondary) } },
        containerColor = SurfaceWhite,
    )
}

@Composable
private fun GroupTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    capitalization: KeyboardCapitalization,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = ImeAction.Next,
        ),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = TealPrimary,
            unfocusedIndicatorColor = DividerColor,
            focusedContainerColor = SurfaceWhite,
            unfocusedContainerColor = SurfaceWhite,
            cursorColor = TealPrimary,
        ),
    )
}
