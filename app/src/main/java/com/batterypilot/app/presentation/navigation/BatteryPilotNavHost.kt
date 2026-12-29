package com.batterypilot.app.presentation.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.presentation.charging.ChargingScreen
import com.batterypilot.app.presentation.components.LocalAnimationsActive
import com.batterypilot.app.presentation.dashboard.DashboardScreen
import com.batterypilot.app.presentation.diagnosis.DiagnosisScreen
import com.batterypilot.app.presentation.health.HealthScreen
import com.batterypilot.app.presentation.onboarding.OnboardingScreen
import com.batterypilot.app.presentation.settings.SettingsScreen
import com.batterypilot.app.presentation.statistics.StatisticsScreen

sealed class Screen(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector? = null
) {
    data object Onboarding : Screen("onboarding", R.string.app_name)
    data object Home : Screen("home", R.string.nav_home, Icons.Outlined.Home)
    data object Health : Screen("health", R.string.nav_health, Icons.Outlined.FavoriteBorder)
    data object Charging : Screen("charging", R.string.nav_charging, Icons.Outlined.BatteryChargingFull)
    data object Statistics : Screen("statistics", R.string.nav_statistics, Icons.Outlined.Analytics)
    data object Settings : Screen("settings", R.string.nav_settings, Icons.Outlined.Settings)
    data object Diagnosis : Screen("diagnosis", R.string.nav_diagnosis)
}

private val bottomTabs = listOf(
    Screen.Home,
    Screen.Health,
    Screen.Charging,
    Screen.Statistics,
    Screen.Settings
)

@Composable
fun BatteryPilotRoot(
    container: AppContainer,
    showOnboarding: Boolean
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val animationsActive = LocalAnimationsActive.current

    Scaffold(
        bottomBar = {
            if (bottomTabs.any { it.route == currentRoute }) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { tab.icon?.let { Icon(it, contentDescription = null) } },
                            label = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (showOnboarding) Screen.Onboarding.route else Screen.Home.route,
            enterTransition = { if (animationsActive) fadeIn(tween(240)) else EnterTransition.None },
            exitTransition = { if (animationsActive) fadeOut(tween(200)) else ExitTransition.None },
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Onboarding.route) {
                OnboardingScreen(
                    container = container,
                    onFinish = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.Home.route) {
                DashboardScreen(
                    container = container,
                    onNavigateToHealth = { navController.navigate(Screen.Health.route) },
                    onNavigateToCharging = { navController.navigate(Screen.Charging.route) },
                    onNavigateToDiagnosis = { navController.navigate(Screen.Diagnosis.route) },
                    onNavigateToStatistics = { navController.navigate(Screen.Statistics.route) }
                )
            }
            composable(Screen.Health.route) { HealthScreen(container = container) }
            composable(Screen.Charging.route) { ChargingScreen(container = container) }
            composable(Screen.Statistics.route) { StatisticsScreen(container = container) }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    container = container,
                    onOpenOnboarding = { navController.navigate(Screen.Onboarding.route) }
                )
            }
            composable(Screen.Diagnosis.route) {
                DiagnosisScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
