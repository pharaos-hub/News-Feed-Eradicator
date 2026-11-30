package com.feederadicator.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.feederadicator.feature.home.HomeScreen
import com.feederadicator.feature.onboarding.OnboardingScreen
import com.feederadicator.feature.onboarding.OnboardingViewModel
import com.feederadicator.feature.settings.SettingsScreen
import com.feederadicator.feature.stats.StatsScreen

/** Type-safe navigation destinations. */
sealed class Destination(val route: String) {
    data object Onboarding : Destination("onboarding")
    data object Home       : Destination("home")
    data object Settings   : Destination("settings")
    data object Stats      : Destination("stats")
}

/**
 * Top-level Compose navigation graph for Feed Eradicator.
 *
 * Start destination: [Destination.Onboarding] — the ViewModel checks if onboarding is already
 * complete and automatically navigates to [Destination.Home] if permissions are granted.
 */
@Composable
fun AppNavGraph() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Destination.Onboarding.route,
    ) {

        composable(Destination.Onboarding.route) {
            val vm: OnboardingViewModel = hiltViewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()

            // Auto-advance if already onboarded (e.g. app restarted after first setup)
            if (state.isOnboardingCompleted && state.isAccessibilityGranted) {
                navController.navigate(Destination.Home.route) {
                    popUpTo(Destination.Onboarding.route) { inclusive = true }
                }
            }

            OnboardingScreen(
                viewModel = vm,
                onCompleted = {
                    navController.navigate(Destination.Home.route) {
                        popUpTo(Destination.Onboarding.route) { inclusive = true }
                    }
                },
            )
        }

        composable(Destination.Home.route) {
            HomeScreen(
                onNavigateToSettings = { navController.navigate(Destination.Settings.route) },
                onNavigateToStats    = { navController.navigate(Destination.Stats.route) },
            )
        }

        composable(Destination.Settings.route) {
            SettingsScreen()
        }

        composable(Destination.Stats.route) {
            StatsScreen()
        }
    }
}
