package com.example.bajeti.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bajeti.data.SmsImportResult
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.DividerColor
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TealSurface
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import com.example.bajeti.ui.theme.TextTertiary

@Composable
fun SmsImportScreen(
    onSenderClick: (String) -> Unit = {},
    viewModel: SmsViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val totalWaitingMessages = uiState.watchedSenders.sumOf {
        uiState.waitingMessageCounts[it] ?: 0
    }
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onPermissionResult(granted) }

    // Check permission immediately on first composition
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionResult(granted)
    }

    // Re-check permission on every resume (handles return from system settings)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.READ_SMS
                ) == PackageManager.PERMISSION_GRANTED
                viewModel.onPermissionResult(granted)
                viewModel.refreshSyncCursors()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (uiState.showSenderPicker) {
        SenderPickerDialog(
            available = uiState.allSenders.filter { it !in uiState.watchedSenders },
            onSelect = viewModel::onSenderSelected,
            onDismiss = viewModel::dismissSenderPicker,
        )
    }

    when (val setup = uiState.accountSetup) {
        is AccountSetupState.Creating -> CreateAccountDialog(
            state = setup,
            onNameChange = viewModel::updateAccountSetupName,
            onSave = viewModel::confirmCreateAccount,
            onUseExisting = viewModel::switchToPickExisting,
            onDismiss = viewModel::dismissAccountSetup,
        )
        is AccountSetupState.PickingExisting -> PickExistingAccountDialog(
            state = setup,
            onPickAccount = viewModel::confirmPickExistingAccount,
            onBack = viewModel::switchToCreateNew,
            onDismiss = viewModel::dismissAccountSetup,
        )
        AccountSetupState.Hidden -> Unit
    }

    uiState.lastResult?.let { result ->
        ImportResultDialog(
            sender = uiState.lastResultSender ?: "",
            result = result,
            onDismiss = viewModel::dismissResult,
        )
    }

    if (uiState.isCheckingPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppBackground),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                color = TealPrimary,
                strokeWidth = 3.dp,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceWhite)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("SMS Import", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(
                        when {
                            !uiState.hasPermission -> "Connect SMS to find transactions"
                            uiState.watchedSenders.isEmpty() -> "Choose senders to watch"
                            else -> "$totalWaitingMessages message${if (totalWaitingMessages == 1) "" else "s"} waiting"
                        },
                        fontSize = 12.sp,
                        color = TextSecondary,
                    )
                }
                if (uiState.hasPermission) {
                    TextButton(
                        onClick = viewModel::showSenderPicker,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", color = TealPrimary, fontSize = 14.sp)
                    }
                }
            }
        }

        item {
            Text(
                "Messages from watched senders upload automatically so you can review and sync them from your laptop. Syncing saves the transactions.",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                fontSize = 12.sp, color = TextSecondary,
            )
        }
        when {
            !uiState.hasPermission -> item {
                PermissionCard(
                    onGrant = { permissionLauncher.launch(Manifest.permission.READ_SMS) },
                    modifier = Modifier.padding(16.dp),
                )
            }

            uiState.watchedSenders.isEmpty() -> item {
                EmptyState(
                    onAdd = viewModel::showSenderPicker,
                    modifier = Modifier.padding(16.dp),
                )
            }

            else -> {
                item {
                    val isBulkImporting = uiState.importingFor.isNotEmpty()
                    if (isBulkImporting) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = TealPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Importing all senders…",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary,
                            )
                        }
                    } else {
                        ImportPreviewCard(
                            senderCount = uiState.watchedSenders.size,
                            waitingCount = totalWaitingMessages,
                            onImport = viewModel::importAllSenders,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
                item {
                    Text(
                        "WATCHED SENDERS",
                        fontSize = 11.sp,
                        color = TextTertiary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                    )
                }
                items(uiState.watchedSenders.toList(), key = { it }) { sender ->
                    SenderCard(
                        sender = sender,
                        isSynced = (uiState.syncCursors[sender] ?: -1L) > -1L,
                        waitingMessageCount = uiState.waitingMessageCounts[sender] ?: 0,
                        isImporting = sender in uiState.importingFor,
                        progressText = uiState.importProgress[sender],
                        onClick = { onSenderClick(sender) },
                        onImport = { viewModel.importAll(sender) },
                        importEnabled = uiState.importingFor.isEmpty() || sender in uiState.importingFor,
                        onRemove = { viewModel.removeSender(sender) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(TealSurface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("Connect SMS import", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                "Grant access once, then choose the exact senders Bajeti should watch. Financial messages are encrypted in transit and at rest.",
                fontSize = 13.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SetupBullet("You stay in control of which senders are imported")
                SetupBullet("Duplicates are ignored automatically")
                SetupBullet("Non-transaction messages are skipped")
            }
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onGrant,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
            ) {
                Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("Grant SMS Access", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(TealSurface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Sms, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("Add your first SMS sender", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                "Choose senders like your bank or mobile money provider. Bajeti will only import from the senders you add.",
                fontSize = 13.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SetupBullet("Select a sender")
                SetupBullet("Connect it to an account")
                SetupBullet("Preview how many messages are waiting")
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add SMS Sender", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ImportPreviewCard(
    senderCount: Int,
    waitingCount: Int,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Ready to import", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "$senderCount sender${if (senderCount == 1) "" else "s"} selected · $waitingCount message${if (waitingCount == 1) "" else "s"} waiting",
                fontSize = 12.sp,
                color = TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PreviewStat("New", waitingCount.toString(), Modifier.weight(1f))
                PreviewStat("Duplicates", "Skipped", Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Bajeti will parse each message, create transactions it understands, and leave unclear messages out.",
                fontSize = 12.sp,
                color = TextSecondary,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onImport,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
            ) {
                Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("Import All Senders", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PreviewStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(AppBackground, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, fontSize = 11.sp, color = TextSecondary)
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
    }
}

@Composable
private fun SetupBullet(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(TealPrimary, CircleShape)
        )
        Spacer(Modifier.width(9.dp))
        Text(text, fontSize = 12.sp, color = TextSecondary)
    }
}

@Composable
private fun SenderCard(
    sender: String,
    isSynced: Boolean,
    waitingMessageCount: Int,
    isImporting: Boolean,
    progressText: String?,
    onClick: () -> Unit,
    onImport: () -> Unit,
    onRemove: () -> Unit,
    importEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(TealSurface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(sender, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Text(
                        "$waitingMessageCount message${if (waitingMessageCount == 1) "" else "s"} waiting"
                            + if (isSynced) " · Previously synced" else " · Never synced",
                        fontSize = 11.sp,
                        color = TextSecondary,
                    )
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove sender", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            if (isImporting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = TealPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        progressText ?: "Importing…",
                        fontSize = 13.sp,
                        color = TextSecondary,
                    )
                }
            } else {
                Button(
                    onClick = onImport,
                    enabled = importEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 4.dp)
                        .height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text("Import All", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SenderPickerDialog(
    available: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, available) {
        if (query.isBlank()) available else available.filter { it.contains(query, ignoreCase = true) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        ) {
            Column(modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)) {
                Text(
                    "Add Sender",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Select an SMS sender to watch",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(12.dp))

                if (available.isNotEmpty()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        placeholder = { Text("Search senders…", fontSize = 13.sp, color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = TealPrimary,
                            unfocusedIndicatorColor = DividerColor,
                            focusedContainerColor = SurfaceWhite,
                            unfocusedContainerColor = SurfaceWhite,
                            cursorColor = TealPrimary,
                        ),
                    )
                    Spacer(Modifier.height(8.dp))
                }

                when {
                    available.isEmpty() -> Text(
                        "All available senders are already being watched.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    filtered.isEmpty() -> Text(
                        "No senders match \"$query\"",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    else -> LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filtered) { sender ->
                            HorizontalDivider(color = DividerColor)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(sender) }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(TealSurface, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(sender, fontSize = 14.sp, color = TextPrimary, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                HorizontalDivider(color = DividerColor)
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text("Cancel", color = TealPrimary)
                }
            }
        }
    }
}

@Composable
private fun ImportResultDialog(
    sender: String,
    result: SmsImportResult,
    onDismiss: () -> Unit,
) {
    val isError = result.error != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isError) "Import Error" else "Import Complete",
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column {
                Text(sender, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextSecondary)
                Spacer(Modifier.height(12.dp))
                if (isError) {
                    Text(result.error ?: "Unknown error", fontSize = 13.sp, color = TextPrimary)
                    if (result.created > 0 || result.duplicates > 0 || result.ignored > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Partial results before error:",
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        ResultRow("Created", result.created)
                        ResultRow("Duplicates", result.duplicates)
                        ResultRow("Ignored", result.ignored)
                    }
                } else {
                    ResultRow("Messages found", result.found)
                    ResultRow("Batches", result.batchCount)
                    Spacer(Modifier.height(6.dp))
                    ResultRow("Created", result.created)
                    ResultRow("Duplicates", result.duplicates)
                    ResultRow("Ignored", result.ignored)
                    if (result.failed > 0) ResultRow("Failed", result.failed)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK", color = TealPrimary, fontWeight = FontWeight.SemiBold)
            }
        },
        containerColor = SurfaceWhite,
    )
}

@Composable
private fun ResultRow(label: String, value: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 13.sp, color = TextSecondary)
        Text(value.toString(), fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CreateAccountDialog(
    state: AccountSetupState.Creating,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onUseExisting: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    "Set Up Account",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Transactions from ${state.sender} will be recorded to this account.",
                    fontSize = 12.sp,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Account name", fontSize = 12.sp) },
                    singleLine = true,
                    enabled = !state.isLoading,
                    shape = RoundedCornerShape(10.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = TealPrimary,
                        unfocusedIndicatorColor = DividerColor,
                        focusedContainerColor = SurfaceWhite,
                        unfocusedContainerColor = SurfaceWhite,
                        cursorColor = TealPrimary,
                    ),
                )
                if (state.error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(state.error, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss, enabled = !state.isLoading) {
                        Text("Cancel", color = TextSecondary, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = onUseExisting, enabled = !state.isLoading) {
                        Text("Use Existing", color = TealPrimary, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick = onSave,
                        enabled = !state.isLoading && state.name.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = SurfaceWhite,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text("Save", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickExistingAccountDialog(
    state: AccountSetupState.PickingExisting,
    onPickAccount: (String) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        ) {
            Column(modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)) {
                Text(
                    "Choose Account",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Select a default account for ${state.sender}.",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(12.dp))
                when {
                    state.isLoading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            color = TealPrimary,
                            strokeWidth = 3.dp,
                        )
                    }
                    state.error != null -> Text(
                        state.error,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                    state.accounts.isEmpty() -> Text(
                        "No accounts found. Create a new one instead.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                    else -> LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(state.accounts, key = { it.id }) { account ->
                            HorizontalDivider(color = DividerColor)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPickAccount(account.id) }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(TealSurface, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.Email,
                                        contentDescription = null,
                                        tint = TealPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(account.name, fontSize = 14.sp, color = TextPrimary)
                                    if (account.isDefault) {
                                        Text("Default", fontSize = 11.sp, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = DividerColor)
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TealPrimary,
                    )
                }
            }
        }
    }
}
