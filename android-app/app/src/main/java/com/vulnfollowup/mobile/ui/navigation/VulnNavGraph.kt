package com.vulnfollowup.mobile.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vulnfollowup.mobile.data.local.SessionManager
import com.vulnfollowup.mobile.data.repository.VulnRepository
import com.vulnfollowup.mobile.ui.detail.VulnerabilityDetailScreen
import com.vulnfollowup.mobile.ui.detail.VulnerabilityDetailViewModel
import com.vulnfollowup.mobile.ui.login.LoginScreen
import com.vulnfollowup.mobile.ui.login.LoginViewModel
import com.vulnfollowup.mobile.ui.vulnerabilities.VulnerabilityListScreen
import com.vulnfollowup.mobile.ui.vulnerabilities.VulnerabilityListViewModel

private object Routes {
    const val LOGIN = "login"
    const val VULN_LIST = "vulnerabilities"
    const val VULN_DETAIL = "vulnerabilities/{vulnId}"
    fun detail(id: Int) = "vulnerabilities/$id"
}

@Composable
fun VulnNavGraph(
    sessionManager: SessionManager,
    repository: VulnRepository
) {
    val navController = rememberNavController()
    val session by sessionManager.sessionState.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = if (session != null) Routes.VULN_LIST else Routes.LOGIN
    ) {
        composable(Routes.LOGIN) {
            val vm: LoginViewModel = viewModel(factory = LoginViewModel.factory(repository))
            LoginScreen(
                viewModel = vm,
                onLoginSuccess = {
                    navController.navigate(Routes.VULN_LIST) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.VULN_LIST) {
            LaunchedEffect(session) {
                if (session == null) {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }

            val vm: VulnerabilityListViewModel = viewModel(
                factory = VulnerabilityListViewModel.factory(repository)
            )
            VulnerabilityListScreen(
                session = session,
                viewModel = vm,
                onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Routes.VULN_DETAIL,
            arguments = listOf(navArgument("vulnId") { type = NavType.IntType })
        ) { backStackEntry ->
            val vulnId = backStackEntry.arguments?.getInt("vulnId") ?: return@composable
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
