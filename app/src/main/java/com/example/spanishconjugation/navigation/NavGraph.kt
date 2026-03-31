package com.example.spanishconjugation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.spanishconjugation.ui.home.HomeScreen
import com.example.spanishconjugation.ui.game.GameScreen
import com.example.spanishconjugation.ui.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val GAME = "game/{levelNum}"
    const val SETTINGS = "settings"
    fun game(levelNum: Int) = "game/$levelNum"
}

@Composable
fun AppNavGraph(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onLevelSelected = { levelNum ->
                    navController.navigate(Routes.game(levelNum))
                },
                onSettingsClick = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.GAME,
            arguments = listOf(navArgument("levelNum") { type = NavType.IntType })
        ) { backStackEntry ->
            val levelNum = backStackEntry.arguments?.getInt("levelNum") ?: 1
            GameScreen(
                levelNum = levelNum,
                onBackToHome = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            )
        }
    }
}
