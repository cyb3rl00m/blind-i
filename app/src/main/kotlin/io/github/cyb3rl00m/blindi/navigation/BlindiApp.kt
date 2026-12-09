package io.github.cyb3rl00m.blindi.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.cyb3rl00m.blindi.R
import io.github.cyb3rl00m.blindi.core.apps.AlternativeCatalog
import io.github.cyb3rl00m.blindi.core.flows.BlindiLockPanel
import io.github.cyb3rl00m.blindi.core.flows.DeviceAdminPanel
import io.github.cyb3rl00m.blindi.core.flows.QuickStatusRow
import io.github.cyb3rl00m.blindi.core.flows.RestorePanel
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import io.github.cyb3rl00m.blindi.feature.apps.AlternativeDetailRoute
import io.github.cyb3rl00m.blindi.feature.apps.AlternativesRoute
import io.github.cyb3rl00m.blindi.feature.apps.AppDetailRoute
import io.github.cyb3rl00m.blindi.feature.apps.AppListRoute
import io.github.cyb3rl00m.blindi.feature.apps.AppsTabScreen
import io.github.cyb3rl00m.blindi.feature.apps.AppsViewModel
import io.github.cyb3rl00m.blindi.feature.apps.ShizukuRoute
import io.github.cyb3rl00m.blindi.feature.dashboard.DashboardRoute
import io.github.cyb3rl00m.blindi.feature.dashboard.ReportRoute
import io.github.cyb3rl00m.blindi.feature.minimalist.MinimalistRoute
import io.github.cyb3rl00m.blindi.feature.privacy.DnsFilterRoute
import io.github.cyb3rl00m.blindi.feature.privacy.PermissionAuditRoute
import io.github.cyb3rl00m.blindi.feature.privacy.PrivacyTabScreen
import io.github.cyb3rl00m.blindi.feature.privacy.PrivateDnsRoute
import io.github.cyb3rl00m.blindi.feature.privacy.ProfilesRoute
import io.github.cyb3rl00m.blindi.feature.privacy.TrackersRoute
import io.github.cyb3rl00m.blindi.feature.security.SecurityRoute
import io.github.cyb3rl00m.blindi.feature.settings.SettingsRoute
import io.github.cyb3rl00m.blindi.feature.vault.VaultRoute

enum class TopLevelDestination(val route: String, val label: String, @param:DrawableRes val icon: Int) {
    HOME("home", "Home", R.drawable.ic_nav_home),
    APPS("apps", "Apps", R.drawable.ic_nav_apps),
    PRIVACY("privacy", "Privacy", R.drawable.ic_nav_privacy),
    PERMISSIONS("permissions", "Permissions", R.drawable.ic_nav_permissions),
    VAULT("vault", "Vault", R.drawable.ic_nav_vault),
}

/** Sub-screen routes. A route's first segment is its tab. */
object Routes {
    const val REPORT = "home/report"
    const val SECURITY = "home/security"
    const val SETTINGS = "home/settings"
    const val TRACKERS = "privacy/trackers"
    const val PRIVATE_DNS = "privacy/dns"
    const val DNS_FILTER = "privacy/filter"
    const val PROFILES = "privacy/profiles"
    const val APP_LIST = "apps/list?filter={filter}"
    const val APP_DETAIL = "apps/detail/{pkg}"
    const val SHIZUKU = "apps/shizuku"
    const val ALTERNATIVES = "apps/alternatives"
    const val ALTERNATIVE = "apps/alternative/{pkg}?vs={vs}"
    const val MINIMALIST = "apps/minimalist"

    fun alternative(pkg: String, vs: String? = null) = if (vs == null) "apps/alternative/$pkg" else "apps/alternative/$pkg?vs=$vs"
    fun appList(filter: String? = null) = if (filter == null) "apps/list" else "apps/list?filter=$filter"
    fun appDetail(pkg: String) = "apps/detail/$pkg"
}

private const val MOTION_MS = 320
private val tabs = TopLevelDestination.entries.map { it.route }.toSet()

/** Tabs cross-fade; sub-screens slide in from the right and back out to it. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch() =
    initialState.destination.route in tabs && targetState.destination.route in tabs

private val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (isTabSwitch()) fadeIn(tween(MOTION_MS))
    else slideInHorizontally(tween(MOTION_MS, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(MOTION_MS))
}
private val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (isTabSwitch()) fadeOut(tween(MOTION_MS / 2))
    else slideOutHorizontally(tween(MOTION_MS, easing = FastOutSlowInEasing)) { -it / 8 } + fadeOut(tween(MOTION_MS / 2))
}
private val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(tween(MOTION_MS, easing = FastOutSlowInEasing)) { -it / 8 } + fadeIn(tween(MOTION_MS))
}
private val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(tween(MOTION_MS, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(MOTION_MS / 2))
}

@Composable
fun BlindiApp(onRunSetup: () -> Unit) {
    val nav = rememberNavController()
    val openApp: (String) -> Unit = { nav.navigate(Routes.appDetail(it)) }
    val openShizuku: () -> Unit = { nav.navigate(Routes.SHIZUKU) }
    val back: () -> Unit = { nav.popBackStack() }

    Scaffold(containerColor = BlindiColors.Background, bottomBar = { BlindiBottomBar(nav) }) { padding ->
        NavHost(
            navController = nav,
            startDestination = TopLevelDestination.HOME.route,
            modifier = Modifier.padding(padding),
            enterTransition = enter,
            exitTransition = exit,
            popEnterTransition = popEnter,
            popExitTransition = popExit,
        ) {
            composable(TopLevelDestination.HOME.route) {
                Screen("home") {
                    DashboardRoute(
                        onOpenSecurity = { nav.navigate(Routes.SECURITY) },
                        onOpenReport = { nav.navigate(Routes.REPORT) },
                        onOpenApps = { nav.navigateTopLevel(TopLevelDestination.APPS) },
                        onOpenPermissions = { nav.navigateTopLevel(TopLevelDestination.PERMISSIONS) },
                        onOpenTrackers = { nav.navigate(Routes.TRACKERS) },
                        onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                        statusRow = {
                            QuickStatusRow(
                                onDns = { nav.navigateTopLevel(TopLevelDestination.PRIVACY) },
                                onShizuku = openShizuku,
                                onFDroid = { nav.navigateTopLevel(TopLevelDestination.APPS) },
                            )
                        },
                    )
                }
            }
            composable(Routes.REPORT) { ReportRoute(onBack = back) }
            composable(Routes.SECURITY) { SecurityRoute(onBack = back) }
            composable(Routes.SETTINGS) {
                SettingsRoute(onBack = back, onRunSetup = onRunSetup) {
                    BlindiLockPanel()
                    DeviceAdminPanel()
                    RestorePanel()
                }
            }

            composable(TopLevelDestination.APPS.route) {
                Screen("apps") {
                    AppsTabScreen(
                        onOpenApp = openApp,
                        onOpenShizuku = openShizuku,
                        onOpenCatalogue = { nav.navigate(Routes.ALTERNATIVES) },
                        onOpenMinimalist = { nav.navigate(Routes.MINIMALIST) },
                    )
                }
            }
            composable(
                Routes.APP_LIST,
                arguments = listOf(navArgument("filter") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                AppListRoute(entry.arguments?.getString("filter"), onBack = back, onOpenApp = openApp)
            }
            composable(Routes.APP_DETAIL) { entry ->
                AppDetailRoute(
                    entry.arguments?.getString("pkg").orEmpty(),
                    onBack = back,
                    onOpenShizuku = openShizuku,
                    extraActions = { app ->
                        AlternativeCatalog.replacementFor(app.packageName)?.alternatives?.forEach { alt ->
                            TextButton(onClick = { nav.navigate(Routes.alternative(alt, app.packageName)) }) {
                                Text("Open-source alternative: ${AlternativeCatalog.app(alt)?.name ?: alt}")
                            }
                        }
                    },
                )
            }
            composable(Routes.ALTERNATIVES) {
                AlternativesRoute(onBack = back, onOpenAlternative = { pkg, vs -> nav.navigate(Routes.alternative(pkg, vs)) })
            }
            composable(
                Routes.ALTERNATIVE,
                arguments = listOf(navArgument("vs") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                AlternativeDetailRoute(entry.arguments?.getString("pkg").orEmpty(), entry.arguments?.getString("vs"), onBack = back)
            }
            composable(Routes.MINIMALIST) {
                val inventory by hiltViewModel<AppsViewModel>().state.collectAsStateWithLifecycle()
                MinimalistRoute(inventory.inventory?.vendor, onBack = back, onOpenAlternative = { nav.navigate(Routes.alternative(it)) })
            }
            composable(Routes.SHIZUKU) { ShizukuRoute(onBack = back) }

            composable(TopLevelDestination.PRIVACY.route) {
                Screen("privacy") {
                    PrivacyTabScreen(
                        onOpenShizuku = openShizuku,
                        onOpenProfiles = { nav.navigate(Routes.PROFILES) },
                        onOpenTrackers = { nav.navigate(Routes.TRACKERS) },
                        onOpenPrivateDns = { nav.navigate(Routes.PRIVATE_DNS) },
                        onOpenBlocklists = { nav.navigate(Routes.DNS_FILTER) },
                        onOpenReport = { nav.navigate(Routes.REPORT) },
                    )
                }
            }
            composable(Routes.TRACKERS) { TrackersRoute(onBack = back, onOpenApp = openApp) }
            composable(Routes.PRIVATE_DNS) { PrivateDnsRoute(onBack = back) }
            composable(Routes.DNS_FILTER) { DnsFilterRoute(onBack = back) }
            composable(Routes.PROFILES) {
                ProfilesRoute(
                    onBack = back,
                    onOpenDnsFilter = { nav.navigate(Routes.DNS_FILTER) },
                    onOpenAlternative = { nav.navigate(Routes.alternative(it)) },
                    onOpenShizuku = openShizuku,
                )
            }

            composable(TopLevelDestination.PERMISSIONS.route) {
                Screen("permissions") { PermissionAuditRoute(onBack = null, onOpenApp = openApp) }
            }
            composable(TopLevelDestination.VAULT.route) {
                Screen("vault") { VaultRoute(onBack = null) }
            }
        }
    }
}

@Composable
private fun Screen(tag: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().testTag("screen_$tag")) { content() }
}

@Composable
private fun BlindiBottomBar(nav: NavHostController) {
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentTab = backStackEntry?.destination?.route?.substringBefore('/')
    Column {
        BlindiDivider()
        NavigationBar(containerColor = BlindiColors.Background, tonalElevation = 0.dp) {
            TopLevelDestination.entries.forEach { destination ->
                NavigationBarItem(
                    selected = currentTab == destination.route,
                    onClick = { nav.navigateTopLevel(destination) },
                    icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                    label = { Text(destination.label, maxLines = 1) },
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
