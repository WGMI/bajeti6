package com.example.bajeti.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.DividerColor
import com.example.bajeti.ui.theme.ExpenseRed
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TealSurface
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import com.example.bajeti.ui.theme.TextTertiary

@Composable
fun MoreScreen(
    onNavigateToSettings: () -> Unit,
    onNavigateToAccounts: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToRules: () -> Unit,
    onNavigateToGroups: () -> Unit,
    onNavigateToAssistant: () -> Unit,
    viewModel: MoreViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var categoryManagerType by remember { mutableStateOf<String?>(null) }

    categoryManagerType?.let { type ->
        CategoryManagerDialog(
            type = type,
            categories = uiState.categories.filter { it.type == type },
            isSaving = uiState.isSavingCategory,
            onCreate = { name, t, onDone -> viewModel.createCategory(name, t, onDone) },
            onUpdate = { id, name, t, onDone -> viewModel.updateCategory(id, name, t, onDone) },
            onDelete = { id, onConflict, onDone -> viewModel.deleteCategory(id, onConflict, onDone) },
            onDeleteWithReassign = { id, rid, onDone -> viewModel.deleteCategoryWithReassign(id, rid, onDone) },
            onDeleteAndTransactions = { id, onDone -> viewModel.deleteCategoryAndTransactions(id, onDone) },
            onDismiss = { categoryManagerType = null },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceWhite)
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Text("More", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text("Settings, categories, and accounts.", fontSize = 13.sp, color = TextSecondary)
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "MANAGE",
            fontSize = 11.sp,
            color = TextTertiary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column {
                MoreMenuRow(
                    icon = Icons.Filled.QuestionAnswer,
                    title = "Ask Bajeti",
                    subtitle = "AI answers for your transactions",
                    onClick = onNavigateToAssistant,
                )
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                MoreMenuRow(
                    icon = Icons.Filled.Group,
                    title = "Groups",
                    subtitle = "Shared budgets and invites",
                    onClick = onNavigateToGroups,
                )
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                MoreMenuRow(
                    icon = Icons.Filled.Settings,
                    title = "Settings",
                    subtitle = "Currency, widget, permissions",
                    onClick = onNavigateToSettings,
                )
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                MoreMenuRow(
                    icon = Icons.Filled.AccountBalance,
                    title = "Accounts",
                    subtitle = "${uiState.accounts.size} accounts",
                    onClick = onNavigateToAccounts,
                )
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                MoreMenuRow(
                    icon = Icons.Filled.AccountBalance,
                    title = "Budgets",
                    subtitle = "Overall and category limits",
                    onClick = onNavigateToBudgets,
                )
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                MoreMenuRow(
                    icon = Icons.Filled.Sell,
                    title = "Rules",
                    subtitle = "${uiState.rulesCount} SMS category rules",
                    onClick = onNavigateToRules,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "CATEGORIES",
            fontSize = 11.sp,
            color = TextTertiary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column {
                CategoryTypeRow(
                    label = "Income",
                    count = uiState.categories.count { it.type == "income" },
                    dotColor = TealPrimary,
                    loading = uiState.categoriesLoading,
                    onClick = { categoryManagerType = "income" },
                )
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                CategoryTypeRow(
                    label = "Expense",
                    count = uiState.categories.count { it.type == "expense" },
                    dotColor = ExpenseRed,
                    loading = uiState.categoriesLoading,
                    onClick = { categoryManagerType = "expense" },
                )
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                CategoryTypeRow(
                    label = "Transfer",
                    count = uiState.categories.count { it.type == "transfer" },
                    dotColor = TextSecondary,
                    loading = uiState.categoriesLoading,
                    onClick = { categoryManagerType = "transfer" },
                )
            }
        }

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(TealSurface, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(subtitle, fontSize = 12.sp, color = TextSecondary)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}
