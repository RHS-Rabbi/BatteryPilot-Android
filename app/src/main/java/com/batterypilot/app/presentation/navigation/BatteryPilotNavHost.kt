package com.batterypilot.app.presentation.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.presentation.alerts.AlertsScreen
import com.batterypilot.app.presentation.charging.ChargingScreen
import com.batterypilot.app.presentation.components.LocalAnimationsActive
import com.batterypilot.app.presentation.dashboard.DashboardScreen
import com.batterypilot.app.presentation.diagnosis.DiagnosisScreen
import com.batterypilot.app.presentation.health.HealthScreen
import com.batterypilot.app.presentation.onboarding.OnboardingScreen
import com.batterypilot.app.presentation.overnight.OvernightTestScreen
import com.batterypilot.app.presentation.report.BatteryReportScreen
import com.batterypilot.app.presentation.settings.SettingsScreen
import com.batterypilot.app.presentation.statistics.StatisticsScreen
import com.batterypilot.app.presentation.temperature.TemperatureScreen
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.presentation.theme.LocalBpColors

sealed class Screen(
    val route: String,
    @StringRes val labelRes: Int
) {
    data object Onboarding : Screen("onboarding", R.string.app_name)
    data object OnboardingGuide : Screen("onboarding_guide", R.string.app_name)

    data object Home : Screen("home", R.string.nav_home)
    data object Health : Screen("health", R.string.nav_health)
    data object Charging : Screen("charging", R.string.nav_charging)
    data object Stats : Screen("statistics", R.string.nav_statistics)
    data object Settings : Screen("settings", R.string.nav_settings)

    data object Temperature : Screen("temperature", R.string.nav_temperature)
    data object Overnight : Screen("overnight", R.string.nav_overnight)
    data object Diagnosis : Screen("diagnosis", R.string.nav_diagnosis)
    data object Alerts : Screen("alerts", R.string.nav_alerts)
    data object Report : Screen("report", R.string.nav_report)
}

private val bottomTabs = listOf(
    Screen.Home,
    Screen.Health,
    Screen.Charging,
    Screen.Stats,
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
    val bpColors = LocalBpColors.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (bottomTabs.any { it.route == currentRoute }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val pillShape = RoundedCornerShape(BpDimens.BottomNavPillRadius)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = BpDimens.MinTouchTarget)
                                .clip(pillShape)
                                .background(if (selected) bpColors.navSelectedPill else Color.Transparent)
                                .clickable {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) bpColors.accentGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                    onBack = null,
                    onFinish = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.OnboardingGuide.route) {
                OnboardingScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onFinish = { navController.popBackStack() }
                )
            }
            composable(Screen.Home.route) {
                DashboardScreen(
                    container = container,
                    onNavigateToHealth = { navController.navigate(Screen.Health.route) },
                    onNavigateToCharging = { navController.navigate(Screen.Charging.route) },
                    onNavigateToTemperature = { navController.navigate(Screen.Temperature.route) },
                    onNavigateToOvernight = { navController.navigate(Screen.Overnight.route) },
                    onNavigateToDiagnosis = { navController.navigate(Screen.Diagnosis.route) },
                    onNavigateToStatistics = { navController.navigate(Screen.Stats.route) }
                )
            }
            composable(Screen.Health.route) {
                HealthScreen(container = container)
            }
            composable(Screen.Charging.route) {
                ChargingScreen(container = container)
            }
            composable(Screen.Stats.route) {
                StatisticsScreen(
                    container = container,
                    onNavigateToReport = { navController.navigate(Screen.Report.route) }
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    container = container,
                    onNavigateToAlerts = { navController.navigate(Screen.Alerts.route) },
                    onOpenOnboarding = { navController.navigate(Screen.OnboardingGuide.route) }
                )
            }
            composable(Screen.Temperature.route) {
                TemperatureScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Overnight.route) {
                OvernightTestScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Diagnosis.route) {
                DiagnosisScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Alerts.route) {
                AlertsScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Report.route) {
                BatteryReportScreen(
                    container = container,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
