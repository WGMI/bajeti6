package com.example.bajeti.ui.navigation

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.auth.AppAuthState
import com.example.bajeti.auth.AuthScreenState
import com.example.bajeti.auth.AuthViewModel
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.CreateTransactionRequest
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.ui.screens.AccountsScreen
import com.example.bajeti.ui.screens.AssistantScreen
import com.example.bajeti.ui.screens.BudgetsScreen
import com.example.bajeti.ui.screens.EmailVerificationScreen
import com.example.bajeti.ui.screens.GroupsScreen
import com.example.bajeti.ui.screens.LoginScreen
import com.example.bajeti.ui.screens.SignUpScreen
import com.example.bajeti.ui.screens.OnboardingScreen
import com.example.bajeti.ui.screens.OverviewScreen
import com.example.bajeti.ui.screens.OverviewViewModel
import com.example.bajeti.ui.screens.PreAuthOnboardingScreen
import com.example.bajeti.ui.screens.RulesScreen
import com.example.bajeti.ui.screens.SenderDetailScreen
import com.example.bajeti.ui.screens.MoreScreen
import com.example.bajeti.ui.screens.SettingsScreen
import com.example.bajeti.ui.screens.SmsImportScreen
import com.example.bajeti.ui.screens.TransactionFormDialog
import com.example.bajeti.ui.screens.TrendsScreen
import com.example.bajeti.ui.screens.VoiceTransactionSheet
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.widget.enqueueWidgetRefresh
import com.example.bajeti.widget.WidgetRefreshWorker
import kotlinx.coroutines.launch

private sealed class NavRoute(val route: String) {
    object Login : NavRoute("login")
    object Main : NavRoute("main")
}

private sealed class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    object Overview : BottomTab("overview", "Overview", Icons.Filled.Dashboard)
    object Transactions : BottomTab("trends", "Transactions", Icons.Filled.ReceiptLong)
    object Voice : BottomTab("voice", "Voice", Icons.Filled.Mic)
    object SmsImport : BottomTab("sms_import", "SMS Import", Icons.Filled.Sms)
    object More : BottomTab("more", "More", Icons.Filled.MoreHoriz)
}

private val bottomTabs = listOf(
    BottomTab.Overview,
    BottomTab.Transactions,
    BottomTab.Voice,
    BottomTab.SmsImport,
    BottomTab.More,
)

private const val BUDGETS_CHANGED = "budgets_changed"

@Composable
fun AppNavigation(authViewModel: AuthViewModel = viewModel()) {
    val authState by authViewModel.appAuthState.collectAsStateWithLifecycle()
    val appContext = LocalContext.current.applicationContext

    LaunchedEffect(authState) {
        if (authState != AppAuthState.Loading) {
            WorkManager.getInstance(appContext).enqueue(
                OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build(),
            )
        }
    }

    when (authState) {
        AppAuthState.Loading -> {
             Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TealPrimary)
            }
        }
        AppAuthState.SignedOut -> {
            val context = LocalContext.current
            val prefs = remember {
                context.getSharedPreferences("bajeti_settings", Context.MODE_PRIVATE)
            }
            var preAuthOnboardingDone by remember {
                mutableStateOf(prefs.getBoolean("pre_auth_onboarding_done", false))
            }
            val authScreen by authViewModel.authScreen.collectAsStateWithLifecycle()
            if (!preAuthOnboardingDone && authScreen != AuthScreenState.VerifyEmail) {
                PreAuthOnboardingScreen(
                    onGetStarted = {
                        prefs.edit().putBoolean("pre_auth_onboarding_done", true).apply()
                        preAuthOnboardingDone = true
                        authViewModel.navigateToSignUp()
                    },
                    onSignIn = {
                        prefs.edit().putBoolean("pre_auth_onboarding_done", true).apply()
                        preAuthOnboardingDone = true
                        authViewModel.navigateToLogin()
                    },
                )
            } else {
                when (authScreen) {
                    AuthScreenState.Login -> LoginScreen(viewModel = authViewModel)
                    AuthScreenState.SignUp -> SignUpScreen(viewModel = authViewModel)
                    AuthScreenState.VerifyEmail -> EmailVerificationScreen(viewModel = authViewModel)
                }
            }
        }
        AppAuthState.SignedIn -> {
            val context = LocalContext.current
            var onboardingDone by remember {
                mutableStateOf(
                    context.getSharedPreferences("bajeti_settings", Context.MODE_PRIVATE)
                        .getBoolean("onboarding_done", false)
                )
            }
            var openSmsImportAfterOnboarding by remember { mutableStateOf(false) }
            if (onboardingDone) {
                MainScreen(
                    startDestination = if (openSmsImportAfterOnboarding) {
                        BottomTab.SmsImport.route
                    } else {
                        BottomTab.Overview.route
                    }
                )
            } else {
                OnboardingScreen(
                    onComplete = { openSmsImport ->
                        openSmsImportAfterOnboarding = openSmsImport
                        onboardingDone = true
                    }
                )
            }
        }
    }
}

@Composable
private fun MainScreen(startDestination: String = BottomTab.Overview.route) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current.applicationContext
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var voiceDraftForEdit by remember { mutableStateOf<CreateTransactionRequest?>(null) }
    var isSavingVoiceDraft by remember { mutableStateOf(false) }
    var voiceDraftSaveError by remember { mutableStateOf<String?>(null) }

    if (showVoiceSheet) {
        VoiceTransactionSheet(
            onDismiss = { showVoiceSheet = false },
            onEdit = { draft ->
                showVoiceSheet = false
                voiceDraftForEdit = draft
                voiceDraftSaveError = null
            },
        )
    }

    voiceDraftForEdit?.let { draft ->
        TransactionFormDialog(
            initialRequest = draft,
            onCreate = { request, _ ->
                scope.launch {
                    isSavingVoiceDraft = true
                    voiceDraftSaveError = null
                    try {
                        val token = when (val result = Clerk.auth.getToken()) {
                            is ClerkResult.Success -> result.value
                            else -> null
                        } ?: kotlin.error("Not authenticated")
                        val response = ApiClient.smsApi.createTransaction("Bearer $token", request)
                        if (response.status == "duplicate") {
                            voiceDraftSaveError = response.message ?: "This transaction is already saved."
                        } else {
                            enqueueWidgetRefresh(context)
                            voiceDraftForEdit = null
                        }
                    } catch (e: Exception) {
                        voiceDraftSaveError = e.apiErrorMessage("Failed to save transaction")
                    } finally {
                        isSavingVoiceDraft = false
                    }
                }
            },
            onDismiss = {
                if (!isSavingVoiceDraft) {
                    voiceDraftForEdit = null
                    voiceDraftSaveError = null
                }
            },
            isSaving = isSavingVoiceDraft,
            saveError = voiceDraftSaveError,
        )
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = Color.White,
                    tonalElevation = 4.dp,
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected && tab != BottomTab.Voice,
                            onClick = {
                                if (tab == BottomTab.Voice) {
                                    showVoiceSheet = true
                                } else {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TealPrimary,
                                selectedTextColor = TealPrimary,
                                unselectedIconColor = Color(0xFF9CA3AF),
                                unselectedTextColor = Color(0xFF9CA3AF),
                                indicatorColor = Color.Transparent,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(BottomTab.Overview.route) { entry ->
                val overviewViewModel: OverviewViewModel = viewModel()
                val budgetsChanged by entry.savedStateHandle.getStateFlow(BUDGETS_CHANGED, false)
                    .collectAsStateWithLifecycle()
                LaunchedEffect(budgetsChanged) {
                    if (budgetsChanged) {
                        entry.savedStateHandle[BUDGETS_CHANGED] = false
                        overviewViewModel.refresh()
                    }
                }
                OverviewScreen(
                    onSeeAll = {
                        navController.navigate(BottomTab.Transactions.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToMore = {
                        navController.navigate(BottomTab.More.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToGroups = { navController.navigate("groups") },
                    onNavigateToBudgets = { navController.navigate("budgets") { launchSingleTop = true } },
                    viewModel = overviewViewModel,
                )
            }
            composable(BottomTab.SmsImport.route) {
                SmsImportScreen(
                    onSenderClick = { sender ->
                        navController.navigate("sms_sender/${Uri.encode(sender)}")
                    }
                )
            }
            composable(BottomTab.Transactions.route) {
                TrendsScreen(
                    onNavigateToMore = {
                        navController.navigate(BottomTab.More.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToGroups = { navController.navigate("groups") },
                )
            }
            composable(BottomTab.More.route) {
                MoreScreen(
                    onNavigateToSettings = { navController.navigate("settings") },
                    onNavigateToAccounts = { navController.navigate("accounts") },
                    onNavigateToBudgets = { navController.navigate("budgets") },
                    onNavigateToRules = { navController.navigate("rules") },
                    onNavigateToGroups = { navController.navigate("groups") },
                    onNavigateToAssistant = { navController.navigate("assistant") },
                )
            }
            composable("settings") {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            composable("accounts") {
                AccountsScreen(onBack = { navController.popBackStack() })
            }
            composable("budgets") {
                BudgetsScreen(
                    onBack = { navController.popBackStack() },
                    onBudgetsChanged = {
                        navController.previousBackStackEntry
                            ?.takeIf { it.destination.route == BottomTab.Overview.route }
                            ?.savedStateHandle?.set(BUDGETS_CHANGED, true)
                    },
                )
            }
            composable("rules") {
                RulesScreen(onBack = { navController.popBackStack() })
            }
            composable("groups") {
                GroupsScreen(onBack = { navController.popBackStack() })
            }
            composable("assistant") {
                AssistantScreen(onBack = { navController.popBackStack() })
            }
            composable("sms_sender/{sender}") { backStackEntry ->
                val sender = Uri.decode(backStackEntry.arguments?.getString("sender") ?: "")
                SenderDetailScreen(
                    sender = sender,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
