package com.example.bajeti.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bajeti.data.BudgetPlan
import com.example.bajeti.data.SmsCategory
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.DividerColor
import com.example.bajeti.ui.theme.ExpenseRed
import com.example.bajeti.ui.theme.IncomeGreen
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary

@Composable
fun BudgetsScreen(
    onBack: () -> Unit,
    onBudgetsChanged: () -> Unit,
    viewModel: BudgetsViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var overallAmount by remember { mutableStateOf("") }
    var budgetedSearch by remember { mutableStateOf("") }
    var addSearch by remember { mutableStateOf("") }
    val categoryAmounts = remember { mutableStateMapOf<String, String>() }

    val expenseCategories = uiState.categories.filter { it.type == "expense" }
    val overallPlan = uiState.budgets.firstOrNull { it.type == "overall" && it.month == uiState.month }
    val plansByCategory = uiState.budgets
        .filter { it.type == "category" && it.month == uiState.month && it.categoryId != null }
        .associateBy { it.categoryId }
    val categoriesWithBudgets = expenseCategories.filter { plansByCategory[it.id] != null }
    val categoriesWithoutBudgets = expenseCategories.filter { plansByCategory[it.id] == null }
    val filteredBudgetedCategories = categoriesWithBudgets.filter {
        budgetedSearch.isBlank() || it.name.contains(budgetedSearch.trim(), ignoreCase = true)
    }
    val filteredAddCategories = categoriesWithoutBudgets.filter {
        addSearch.isBlank() || it.name.contains(addSearch.trim(), ignoreCase = true)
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TealPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Budgets", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Overall and category limits.", fontSize = 13.sp, color = TextSecondary)
            }
        }

        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TealPrimary)
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp),
        ) {
            item {
                if (uiState.error != null) {
                    Text(
                        uiState.error!!,
                        fontSize = 12.sp,
                        color = ExpenseRed,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Monthly budget", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = uiState.month,
                            onValueChange = viewModel::setMonth,
                            label = { Text("Month") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = budgetTextFieldColors(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = overallAmount,
                                onValueChange = { overallAmount = it },
                                label = { Text("Overall amount (${uiState.currency})") },
                                singleLine = true,
                                enabled = uiState.savingKey != "overall",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = budgetTextFieldColors(),
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val amount = overallAmount.toDoubleOrNull() ?: overallPlan?.amount ?: 0.0
                                    if (amount > 0.0) {
                                        viewModel.saveOverall(amount) { success ->
                                            if (success) {
                                                overallAmount = ""
                                                onBudgetsChanged()
                                            }
                                        }
                                    }
                                },
                                enabled = uiState.savingKey != "overall",
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                            ) {
                                if (uiState.savingKey == "overall") {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text("Save")
                                }
                            }
                        }
                        if (overallPlan != null) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(formatCurrency(overallPlan.amount, uiState.currency), fontSize = 13.sp, color = TextSecondary)
                                TextButton(
                                    enabled = uiState.savingKey != "remove:${overallPlan.id}",
                                    onClick = { viewModel.deleteBudget(overallPlan.id) { if (it) onBudgetsChanged() } },
                                ) {
                                    if (uiState.savingKey == "remove:${overallPlan.id}") {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = ExpenseRed, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.Delete, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(15.dp))
                                        Text("Remove", color = ExpenseRed, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Category budgets", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Text("${filteredBudgetedCategories.size} of ${categoriesWithBudgets.size} budgeted categories", fontSize = 12.sp, color = TextSecondary)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = budgetedSearch,
                            onValueChange = { budgetedSearch = it },
                            label = { Text("Search categories with budgets") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
                            trailingIcon = {
                                if (budgetedSearch.isNotBlank()) {
                                    IconButton(onClick = { budgetedSearch = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear", tint = TextSecondary)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = budgetTextFieldColors(),
                        )
                    }
                }
            }

            if (filteredBudgetedCategories.isEmpty()) {
                item {
                    Text(
                        if (categoriesWithBudgets.isEmpty()) "No categories have budgets yet." else "No budgeted categories match $budgetedSearch.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                items(filteredBudgetedCategories, key = { it.id }) { category ->
                    val plan = plansByCategory[category.id]
                    CategoryBudgetRow(
                        category = category,
                        plan = plan,
                        currency = uiState.currency,
                        amount = categoryAmounts[category.id].orEmpty(),
                        savingKey = uiState.savingKey,
                        onAmountChange = { categoryAmounts[category.id] = it },
                        onSave = {
                            val amount = categoryAmounts[category.id]?.toDoubleOrNull() ?: return@CategoryBudgetRow
                            if (amount > 0.0) {
                                viewModel.saveCategory(category.id, amount) { success ->
                                    if (success) {
                                        categoryAmounts[category.id] = ""
                                        onBudgetsChanged()
                                    }
                                }
                            }
                        },
                        onDelete = { id -> viewModel.deleteBudget(id) { if (it) onBudgetsChanged() } },
                    )
                }
            }

            item {
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Add category budget", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Text("${filteredAddCategories.size} of ${categoriesWithoutBudgets.size} categories without budgets", fontSize = 12.sp, color = TextSecondary)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = addSearch,
                            onValueChange = { addSearch = it },
                            label = { Text("Search categories to add") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
                            trailingIcon = {
                                if (addSearch.isNotBlank()) {
                                    IconButton(onClick = { addSearch = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear", tint = TextSecondary)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = budgetTextFieldColors(),
                        )
                    }
                }
            }

            if (filteredAddCategories.isEmpty()) {
                item {
                    Text(
                        when {
                            expenseCategories.isEmpty() -> "Create expense categories before setting budgets."
                            categoriesWithoutBudgets.isEmpty() -> "Every expense category has a budget."
                            else -> "No categories match $addSearch."
                        },
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                items(filteredAddCategories, key = { "add-${it.id}" }) { category ->
                    CategoryBudgetRow(
                        category = category,
                        plan = null,
                        currency = uiState.currency,
                        amount = categoryAmounts[category.id].orEmpty(),
                        savingKey = uiState.savingKey,
                        onAmountChange = { categoryAmounts[category.id] = it },
                        onSave = {
                            val amount = categoryAmounts[category.id]?.toDoubleOrNull() ?: return@CategoryBudgetRow
                            if (amount > 0.0) {
                                viewModel.saveCategory(category.id, amount) { success ->
                                    if (success) {
                                        categoryAmounts[category.id] = ""
                                        onBudgetsChanged()
                                    }
                                }
                            }
                        },
                        onDelete = { id -> viewModel.deleteBudget(id) { if (it) onBudgetsChanged() } },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryBudgetRow(
    category: SmsCategory,
    plan: BudgetPlan?,
    currency: String,
    amount: String,
    savingKey: String?,
    onAmountChange: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val saving = savingKey == "category:${category.id}"
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        shape = RoundedCornerShape(0.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(category.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(
                plan?.amount?.let { "${formatCurrency(it, currency)} budget" } ?: "No category budget set",
                fontSize = 12.sp,
                color = TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = onAmountChange,
                    label = { Text("Amount ($currency)") },
                    singleLine = true,
                    enabled = !saving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = budgetTextFieldColors(),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSave,
                    enabled = !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                ) {
                    if (saving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Save")
                    }
                }
                if (plan != null) {
                    IconButton(
                        enabled = savingKey != "remove:${plan.id}",
                        onClick = { onDelete(plan.id) },
                    ) {
                        if (savingKey == "remove:${plan.id}") {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ExpenseRed, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove budget", tint = ExpenseRed)
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = DividerColor)
    }
}

@Composable
private fun BudgetProgressBar(percent: Double, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { (percent / 100.0).coerceIn(0.0, 1.0).toFloat() },
        modifier = modifier.height(8.dp),
        color = when {
            percent >= 100.0 -> ExpenseRed
            percent >= 75.0 -> Color(0xFFF59E0B)
            else -> TealPrimary
        },
        trackColor = AppBackground,
    )
}

@Composable
private fun budgetTextFieldColors() = TextFieldDefaults.colors(
    focusedIndicatorColor = TealPrimary,
    unfocusedIndicatorColor = DividerColor,
    focusedContainerColor = SurfaceWhite,
    unfocusedContainerColor = SurfaceWhite,
    disabledContainerColor = SurfaceWhite,
    cursorColor = TealPrimary,
)
