package com.vulnfollowup.mobile.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vulnfollowup.mobile.data.local.SessionManager
import com.vulnfollowup.mobile.data.repository.VulnRepository
import com.vulnfollowup.mobile.security.BiometricAuthManager
import com.vulnfollowup.mobile.ui.assistant.AiAssistantScreen
import com.vulnfollowup.mobile.ui.assistant.AiAssistantViewModel
import com.vulnfollowup.mobile.ui.components.FigmaBottomNavBar
import com.vulnfollowup.mobile.ui.components.MainTab
import com.vulnfollowup.mobile.ui.detail.VulnerabilityDetailScreen
import com.vulnfollowup.mobile.ui.detail.VulnerabilityDetailViewModel
import com.vulnfollowup.mobile.ui.home.HomeScreen
import com.vulnfollowup.mobile.ui.home.HomeViewModel
import com.vulnfollowup.mobile.ui.login.LoginScreen
import com.vulnfollowup.mobile.ui.login.LoginViewModel
import com.vulnfollowup.mobile.ui.messages.MessagesScreen
import com.vulnfollowup.mobile.ui.messages.MessagesViewModel
import com.vulnfollowup.mobile.ui.settings.SettingsScreen
import com.vulnfollowup.mobile.ui.settings.SettingsViewModel
import com.vulnfollowup.mobile.ui.theme.FigmaBackground
import com.vulnfollowup.mobile.ui.vulnerabilities.VulnerabilityListScreen
import com.vulnfollowup.mobile.ui.vulnerabilities.VulnerabilityListViewModel

private object Routes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val REPORTS = "reports"
    const val ASSISTANT = "assistant"
    const val MESSAGES = "messages"
    const val SETTINGS = "settings"
    const val VULN_DETAIL = "vulnerabilities/{vulnId}"
    fun detail(id: Int) = "vulnerabilities/$id"
}

@Composable
fun VulnNavGraph(
    sessionManager: SessionManager,
    repository: VulnRepository,
    biometricAuthManager: BiometricAuthManager,
    hostActivity: FragmentActivity?
) {
    val navController = rememberNavController()
    val session by sessionManager.sessionState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = currentRoute in setOf(
        Routes.HOME,
        Routes.REPORTS,
        Routes.ASSISTANT,
        Routes.MESSAGES,
        Routes.SETTINGS
    )

    val selectedTab: MainTab? = when (currentRoute) {
        Routes.HOME -> MainTab.HOME
        Routes.REPORTS -> MainTab.REPORTS
        Routes.ASSISTANT -> MainTab.ASSISTANT
        Routes.MESSAGES -> MainTab.MESSAGES
        else -> null // On Ajustes (05 / 08 / 09), all 4 tabs appear unselected per Figma
    }

    val navigateToTab: (MainTab) -> Unit = { tab ->
        val target = when (tab) {
            MainTab.HOME -> Routes.HOME
            MainTab.REPORTS -> Routes.REPORTS
            MainTab.ASSISTANT -> Routes.ASSISTANT
            MainTab.MESSAGES -> Routes.MESSAGES
        }
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val navigateToLogin: () -> Unit = {
        navController.navigate(Routes.LOGIN) {
            popUpTo(0) { inclusive = true }
        }
    }

    Scaffold(
        containerColor = FigmaBackground,
        bottomBar = {
            if (showBottomBar) {
                FigmaBottomNavBar(
                    selectedTab = selectedTab,
                    onTabSelected = navigateToTab
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (session != null) Routes.HOME else Routes.LOGIN
        ) {
            composable(Routes.LOGIN) {
                val vm: LoginViewModel = viewModel(
                    factory = LoginViewModel.factory(repository, biometricAuthManager)
                )
                LoginScreen(
                    viewModel = vm,
                    biometricAuthManager = biometricAuthManager,
                    hostActivity = hostActivity,
                    onLoginSuccess = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.HOME) {
                LaunchedEffect(session) {
                    if (session == null) navigateToLogin()
                }
                val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repository))
                HomeScreen(
                    session = session,
                    viewModel = vm,
                    onOpenSettings = {
                        navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                    },
                    onOpenReports = { navigateToTab(MainTab.REPORTS) },
                    onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                    contentPadding = innerPadding
                )
            }

            composable(Routes.REPORTS) {
                LaunchedEffect(session) {
                    if (session == null) navigateToLogin()
                }
                val vm: VulnerabilityListViewModel = viewModel(
                    factory = VulnerabilityListViewModel.factory(repository)
                )
                VulnerabilityListScreen(
                    session = session,
                    viewModel = vm,
                    onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                    contentPadding = innerPadding
                )
            }

            composable(Routes.ASSISTANT) {
                LaunchedEffect(session) {
                    if (session == null) navigateToLogin()
                }
                val vm: AiAssistantViewModel = viewModel(
                    factory = AiAssistantViewModel.factory(repository)
                )
                AiAssistantScreen(
                    session = session,
                    viewModel = vm,
                    contentPadding = innerPadding
                )
            }

            composable(Routes.MESSAGES) {
                LaunchedEffect(session) {
                    if (session == null) navigateToLogin()
                }
                val vm: MessagesViewModel = viewModel(factory = MessagesViewModel.factory())
                MessagesScreen(
                    session = session,
                    viewModel = vm,
                    onOpenVulnerability = { id -> navController.navigate(Routes.detail(id)) },
                    contentPadding = innerPadding
                )
            }

            composable(Routes.SETTINGS) {
                LaunchedEffect(session) {
                    if (session == null) navigateToLogin()
                }
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.factory(repository, biometricAuthManager)
                )
                SettingsScreen(
                    session = session,
                    viewModel = vm,
                    biometricAuthManager = biometricAuthManager,
                    hostActivity = hostActivity,
                    onOpenReports = { navigateToTab(MainTab.REPORTS) },
                    onLoggedOut = navigateToLogin,
                    contentPadding = innerPadding
                )
            }

            composable(
                route = Routes.VULN_DETAIL,
                arguments = listOf(navArgument("vulnId") { type = NavType.IntType })
            ) { backStack ->
                val vulnId = backStack.arguments?.getInt("vulnId") ?: return@composable
                val activeRole = session?.role ?: "VIEWER"
                val vm: VulnerabilityDetailViewModel = viewModel(
                    key = "detail_${vulnId}_$activeRole",
                    factory = VulnerabilityDetailViewModel.factory(
                        vulnerabilityId = vulnId,
                        userRole = activeRole,
                        repository = repository
                    )
                )
                VulnerabilityDetailScreen(
                    session = session,
                    viewModel = vm,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
