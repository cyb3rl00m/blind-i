package io.github.cyb3rl00m.blindi.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.cyb3rl00m.blindi.R
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.PlannedFeature
import io.github.cyb3rl00m.blindi.core.ui.PlannedFeatureScreen
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.feature.dashboard.DashboardRoute
import io.github.cyb3rl00m.blindi.feature.security.SecurityRoute
import io.github.cyb3rl00m.blindi.feature.settings.SettingsRoute

enum class TopLevelDestination(val route: String, val label: String, @param:DrawableRes val icon: Int) {
    HOME("home", "Home", R.drawable.ic_nav_home),
    PRIVACY("privacy", "Privacy", R.drawable.ic_nav_privacy),
    APPS("apps", "Apps", R.drawable.ic_nav_apps),
    SECURITY("security", "Security", R.drawable.ic_nav_security),
    SETTINGS("settings", "Settings", R.drawable.ic_nav_settings),
}

private val privacyPlanned = listOf(
    PlannedFeature("Permission audit", 2, "Apps with access to location, camera, microphone, contacts, SMS and more."),
    PlannedFeature("Tracker detection", 5, "Known advertising and analytics SDKs inside installed apps, with the evidence."),
    PlannedFeature("Private DNS guidance", 5, "Compare AdGuard, Mullvad, NextDNS and Quad9 and set one up."),
    PlannedFeature("Local DNS filtering", 5, "Optional on-device VPN that blocks tracker domains. Only with your consent."),
    PlannedFeature("Privacy profiles", 9, "Balanced, Strict and Maximum Privacy, previewed before anything changes."),
)

private val appsPlanned = listOf(
    PlannedFeature("App inventory", 2, "Installed apps, system components and Google packages."),
    PlannedFeature("Shizuku control center", 3, "Connect Shizuku for optional privileged actions."),
    PlannedFeature("De-Google center", 4, "Disable or restore packages with risk ratings and a change history."),
    PlannedFeature("Open-source alternatives", 6, "Verified replacements from F-Droid, installed only with your confirmation."),
    PlannedFeature("Minimalist mode", 7, "Distraction-free setup and an optional minimalist launcher."),
)

@Composable
fun BlindiApp() {
    val navController = rememberNavController()
    Scaffold(
        containerColor = BlindiColors.Background,
        bottomBar = { BlindiBottomBar(navController) },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.HOME.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(TopLevelDestination.HOME.route) {
                Screen("home") {
                    DashboardRoute(onOpenSecurity = { navController.navigateTopLevel(TopLevelDestination.SECURITY) })
                }
            }
            composable(TopLevelDestination.PRIVACY.route) {
                Screen("privacy") {
                    PlannedFeatureScreen(
                        title = "Privacy",
                        intro = "Tracker defense, DNS protection and permission control.",
                        features = privacyPlanned,
                    )
                }
            }
            composable(TopLevelDestination.APPS.route) {
                Screen("apps") {
                    PlannedFeatureScreen(
                        title = "Apps",
                        intro = "Reduce Google dependence and replace apps with open-source alternatives.",
                        features = appsPlanned,
                    )
                }
            }
            composable(TopLevelDestination.SECURITY.route) { Screen("security") { SecurityRoute() } }
            composable(TopLevelDestination.SETTINGS.route) { Screen("settings") { SettingsRoute() } }
        }
    }
}

@Composable
private fun Screen(tag: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().testTag("screen_$tag")) { content() }
}

@Composable
private fun BlindiBottomBar(navController: NavHostController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = backStackEntry?.destination
    Column {
        BlindiDivider()
        NavigationBar(containerColor = BlindiColors.Background, tonalElevation = 0.dp) {
            TopLevelDestination.entries.forEach { destination ->
                NavigationBarItem(
                    selected = current?.hierarchy?.any { it.route == destination.route } == true,
                    onClick = { navController.navigateTopLevel(destination) },
                    icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                    label = { Text(destination.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = BlindiColors.TextPrimary,
                        selectedTextColor = BlindiColors.TextPrimary,
                        indicatorColor = BlindiColors.SurfaceElevated,
                        unselectedIconColor = BlindiColors.TextSecondary,
                        unselectedTextColor = BlindiColors.TextSecondary,
                    ),
                    modifier = Modifier.testTag("nav_${destination.route}"),
                )
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
