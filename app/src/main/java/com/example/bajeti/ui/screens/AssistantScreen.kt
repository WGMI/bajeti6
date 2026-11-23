package com.example.bajeti.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bajeti.data.AssistantQueryResponse
import com.example.bajeti.data.Transaction
import com.example.bajeti.data.displayCategoryName
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.DividerColor
import com.example.bajeti.ui.theme.ExpenseRed
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TealSurface
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    viewModel: AssistantViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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
                Text("Ask Bajeti", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Ask about spending, income, dates, accounts, and categories.", fontSize = 13.sp, color = TextSecondary)
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = uiState.question,
                    onValueChange = viewModel::setQuestion,
                    label = { Text("Question") },
                    placeholder = { Text("How much did I spend on food this month?") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { viewModel.ask() }),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = TealPrimary,
                        unfocusedIndicatorColor = DividerColor,
                        focusedContainerColor = SurfaceWhite,
                        unfocusedContainerColor = SurfaceWhite,
                        cursorColor = TealPrimary,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = viewModel::ask,
                    enabled = uiState.question.isNotBlank() && !uiState.isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SurfaceWhite, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Ask", modifier = Modifier.padding(start = 8.dp))
                    }
                }
                uiState.error?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, color = ExpenseRed, fontSize = 12.sp)
                }
            }
        }

        uiState.answer?.let { AssistantAnswerCard(it) }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun AssistantAnswerCard(answer: AssistantQueryResponse) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(answer.answer, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text("${answer.count} matching transactions", fontSize = 12.sp, color = TextSecondary)

            if (answer.insights.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                answer.insights.forEach { insight ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TealSurface, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text(insight.title, fontSize = 12.sp, color = TextSecondary)
                        Text(insight.value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Text(insight.detail, fontSize = 12.sp, color = TextSecondary)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            if (answer.categoryBreakdown.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Breakdown", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                answer.categoryBreakdown.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(item.categoryName, fontSize = 13.sp, color = TextPrimary)
                            Text("${item.count} transactions", fontSize = 11.sp, color = TextSecondary)
                        }
                        Text(formatNumber(item.amount), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                    }
                    HorizontalDivider(color = DividerColor)
                }
            }

            if (answer.transactions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Recent matches", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                answer.transactions.forEach { transaction ->
                    AssistantTransactionRow(transaction)
                    HorizontalDivider(color = DividerColor)
                }
            }
        }
    }
}

@Composable
private fun AssistantTransactionRow(transaction: Transaction) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                transaction.notes?.takeIf { it.isNotBlank() }
                    ?: transaction.smsCounterparty?.takeIf { it.isNotBlank() }
                    ?: transaction.displayCategoryName
                    ?: "Transaction",
                fontSize = 13.sp,
                color = TextPrimary,
            )
            Text(transaction.date, fontSize = 11.sp, color = TextSecondary)
        }
        Text(formatNumber(transaction.amount), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
    }
}

private fun formatNumber(value: Double): String = try {
    NumberFormat.getNumberInstance(Locale.US).format(value)
} catch (_: Exception) {
    value.toString()
}
