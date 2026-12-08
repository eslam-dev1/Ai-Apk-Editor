package com.example.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LogScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.viewmodel.ApkEditorViewModel
import com.example.viewmodel.HomeViewModel

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Workspace : Screen("workspace?apkPath={apkPath}") {
        const val ARG_APK_PATH = "apkPath"
        fun createRoute(apkPath: String): String {
            return "workspace?apkPath=${Uri.encode(apkPath)}"
        }
    }
    data object Logs : Screen("logs")
}

@Composable
fun AppNavGraph(
    editorViewModel: ApkEditorViewModel
) {
    val navController = rememberNavController()
    val homeViewModel: HomeViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = Screen.Home.route
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                viewModel = homeViewModel,
                onNavigateToWorkspace = { apkPath ->
                    navController.navigate(Screen.Workspace.createRoute(apkPath))
                },
                onNavigateToLogs = {
                    navController.navigate(Screen.Logs.route)
                }
            )
        }

        composable(
            route = Screen.Workspace.route,
            arguments = listOf(
                navArgument(Screen.Workspace.ARG_APK_PATH) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val encodedPath = backStackEntry.arguments?.getString(Screen.Workspace.ARG_APK_PATH).orEmpty()
            val apkPath = Uri.decode(encodedPath)

            LaunchedEffect(apkPath) {
                if (apkPath.isNotBlank()) {
                    editorViewModel.loadApkFromPath(apkPath)
                }
            }

            WorkspaceScreen(
                viewModel = editorViewModel,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Logs.route) {
            LogScreen(
                standalone = true,
                onBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
