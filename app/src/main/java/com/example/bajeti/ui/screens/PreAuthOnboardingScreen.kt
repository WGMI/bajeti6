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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import com.example.bajeti.ui.theme.TextTertiary
import kotlinx.coroutines.launch

private data class ExplainerSlide(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val highlights: List<String>,
)

private val explainerSlides = listOf(
    ExplainerSlide(
        icon = Icons.Filled.Sms,
        title = "Track money automatically",
        body = "Bajeti can turn bank and mobile money SMS into organized transactions once you choose the senders to trust.",
        highlights = listOf("Import from selected SMS senders", "Skip duplicates", "Keep manual entry available"),
    ),
    ExplainerSlide(
        icon = Icons.Filled.BarChart,
        title = "Understand where it goes",
        body = "See your month, top categories, recent transactions, and spending patterns without building a spreadsheet first.",
        highlights = listOf("Monthly overview", "Category breakdowns", "Recent activity"),
    ),
    ExplainerSlide(
        icon = Icons.Filled.Lock,
        title = "Stay in control",
        body = "Set budgets, manage accounts, and keep financial details private with encrypted transaction storage.",
        highlights = listOf("Budgets and accounts", "Private encrypted data", "You control setup"),
    ),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PreAuthOnboardingScreen(
    onGetStarted: () -> Unit,
    onSignIn: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { explainerSlides.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == explainerSlides.lastIndex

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
        ) { page ->
            ExplainerSlidePage(explainerSlides[page])
        }

        PageDots(currentPage = pagerState.currentPage, pageCount = explainerSlides.size)
        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                if (isLastPage) {
                    onGetStarted()
                } else {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
        ) {
            Text(
                if (isLastPage) "Create Account" else "Next",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        TextButton(onClick = onSignIn) {
            Text("Already have an account? Sign in", fontSize = 14.sp, color = TextSecondary)
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun ExplainerSlidePage(slide: ExplainerSlide) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(TealPrimary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(slide.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text(
            slide.title,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            lineHeight = 32.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            slide.body,
            fontSize = 15.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
        )
        Spacer(Modifier.height(28.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                slide.highlights.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(item, fontSize = 14.sp, color = TextPrimary)
                    }
                }
            }
        }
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
