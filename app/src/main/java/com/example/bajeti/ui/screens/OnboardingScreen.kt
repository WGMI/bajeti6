package com.example.bajeti.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealSurface
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import com.example.bajeti.ui.theme.TextTertiary
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onComplete: (openSmsImport: Boolean) -> Unit,
    viewModel: OnboardingViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (it) {
                0 -> PreferencesPage(
                    selectedCurrency = uiState.selectedCurrency,
                    currencyOptions = uiState.options.currency,
                    error = uiState.error,
                    onSelectCurrency = viewModel::selectCurrency,
                )
                1 -> SmsSetupPage()
            }
        }

        PageDots(currentPage = pagerState.currentPage, pageCount = 2)

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                if (isLastPage) {
                    viewModel.completeOnboarding(openSmsImport = true, onDone = onComplete)
                } else {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            },
            enabled = !uiState.isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
        ) {
            if (uiState.isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(
                    if (isLastPage) "Set Up SMS Import" else "Next",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (isLastPage) {
            TextButton(
                onClick = {
                    viewModel.completeOnboarding(openSmsImport = false, onDone = onComplete)
                },
                enabled = !uiState.isSaving,
            ) {
                Text("Skip for now", fontSize = 14.sp, color = TextSecondary)
            }
        } else {
            Spacer(Modifier.height(48.dp))
        }

        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun PreferencesPage(
    selectedCurrency: String,
    currencyOptions: List<String>,
    error: String?,
    onSelectCurrency: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(TealSurface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("Set up Bajeti", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(
            "Choose your home currency so every budget, transaction, and insight feels familiar from day one.",
            fontSize = 14.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 21.sp,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Your Preferences", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text("You can change these anytime in Settings.", fontSize = 12.sp, color = TextSecondary)
                Spacer(Modifier.height(20.dp))
                PreferenceDropdown(
                    label = "Currency",
                    selected = selectedCurrency,
                    options = currencyOptions,
                    onSelect = onSelectCurrency,
                )
                error?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, fontSize = 12.sp, color = Color(0xFFEF4444))
                }
            }
        }
    }
}

@Composable
private fun SmsSetupPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(TealSurface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Sms, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Connect SMS import",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Next, choose the bank or mobile money senders Bajeti should watch and connect each sender to an account.",
            fontSize = 14.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 21.sp,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SetupStep("1", "Grant SMS access")
                SetupStep("2", "Add trusted senders")
                SetupStep("3", "Preview and import transactions")
            }
        }
    }
}

@Composable
private fun SetupStep(number: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(TealPrimary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Text(label, fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PageDots(currentPage: Int, pageCount: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(pageCount) { index ->
            Box(
                modifier = Modifier
                    .size(width = if (currentPage == index) 22.dp else 8.dp, height = 8.dp)
                    .background(
                        if (currentPage == index) TealPrimary else TextTertiary.copy(alpha = 0.35f),
                        CircleShape,
                    )
            )
        }
    }
}
