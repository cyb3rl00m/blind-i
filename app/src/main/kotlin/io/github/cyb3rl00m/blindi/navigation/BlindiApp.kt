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
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.cyb3rl00m.blindi.R
import io.github.cyb3rl00m.blindi.core.ui.BlindiDivider
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiColors
import androidx.compose.material3.TextButton
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.cyb3rl00m.blindi.core.apps.AlternativeCatalog
import io.github.cyb3rl00m.blindi.feature.apps.AlternativeDetailRoute
import io.github.cyb3rl00m.blindi.feature.apps.AlternativesRoute
import io.github.cyb3rl00m.blindi.feature.apps.AppDetailRoute
import io.github.cyb3rl00m.blindi.feature.apps.AppsViewModel
import io.github.cyb3rl00m.blindi.feature.minimalist.MinimalistRoute
import io.github.cyb3rl00m.blindi.feature.apps.AppListRoute
import io.github.cyb3rl00m.blindi.feature.apps.AppsHubEntry
import io.github.cyb3rl00m.blindi.feature.apps.AppsHubScreen
import io.github.cyb3rl00m.blindi.feature.apps.DeGoogleRoute
import io.github.cyb3rl00m.blindi.feature.apps.ShizukuRoute
import io.github.cyb3rl00m.blindi.feature.dashboard.DashboardRoute
import io.github.cyb3rl00m.blindi.feature.dashboard.ReportRoute
import io.github.cyb3rl00m.blindi.feature.privacy.DnsFilterRoute
import io.github.cyb3rl00m.blindi.feature.privacy.PermissionAuditRoute
import io.github.cyb3rl00m.blindi.feature.privacy.PrivateDnsRoute
import io.github.cyb3rl00m.blindi.feature.privacy.ProfilesRoute
import io.github.cyb3rl00m.blindi.feature.privacy.PrivacyHubEntry
import io.github.cyb3rl00m.blindi.feature.privacy.PrivacyHubScreen
import io.github.cyb3rl00m.blindi.feature.privacy.TrackersRoute
import io.github.cyb3rl00m.blindi.feature.security.SecurityRoute
import io.github.cyb3rl00m.blindi.feature.settings.SettingsRoute
import io.github.cyb3rl00m.blindi.feature.vault.VaultRoute

enum class TopLevelDestination(val route: String, val label: String, @param:DrawableRes val icon: Int) {
    HOME("home", "Home", R.drawable.ic_nav_home),
    PRIVACY("privacy", "Privacy", R.drawable.ic_nav_privacy),
    APPS("apps", "Apps", R.drawable.ic_nav_apps),
    SECURITY("security", "Security", R.drawable.ic_nav_security),
    SETTINGS("settings", "Settings", R.drawable.ic_nav_settings),
}

/** Sub-screen routes. A route's first segment is its tab. */
object Routes {
    const val REPORT = "home/report"
    const val PERMISSIONS = "privacy/permissions"
    const val TRACKERS = "privacy/trackers"
    const val PRIVATE_DNS = "privacy/dns"
    const val DNS_FILTER = "privacy/filter"
    const val PROFILES = "privacy/profiles"
    const val APP_LIST = "apps/list?filter={filter}"
    const val APP_DETAIL = "apps/detail/{pkg}"
    const val DEGOOGLE = "apps/degoogle"
    const val SHIZUKU = "apps/shizuku"
    const val ALTERNATIVES = "apps/alternatives"
    const val ALTERNATIVE = "apps/alternative/{pkg}?vs={vs}"
    const val MINIMALIST = "apps/minimalist"
    const val VAULT = "security/vault"

    fun alternative(pkg: String, vs: String? = null) = if (vs == null) "apps/alternative/$pkg" else "apps/alternative/$pkg?vs=$vs"

    fun appList(filter: String? = null) = if (filter == null) "apps/list" else "apps/list?filter=$filter"
    fun appDetail(pkg: String) = "apps/detail/$pkg"
}

@Composable
fun BlindiApp() {
    val nav = rememberNavController()
    val openApp: (String) -> Unit = { nav.navigate(Routes.appDetail(it)) }
    val back: () -> Unit = { nav.popBackStack() }

    Scaffold(containerColor = BlindiColors.Background, bottomBar = { BlindiBottomBar(nav) }) { padding ->
        NavHost(navController = nav, startDestination = TopLevelDestination.HOME.route, modifier = Modifier.padding(padding)) {
            composable(TopLevelDestination.HOME.route) {
                Screen("home") {
                    DashboardRoute(
                        onOpenSecurity = { nav.navigateTopLevel(TopLevelDestination.SECURITY) },
                        onOpenReport = { nav.navigate(Routes.REPORT) },
                        onOpenApps = { nav.navigate(Routes.appList()) },
                        onOpenPermissions = { nav.navigate(Routes.PERMISSIONS) },
                        onOpenTrackers = { nav.navigate(Routes.TRACKERS) },
                    )
                }
            }
            composable(Routes.REPORT) { ReportRoute(onBack = back) }

            composable(TopLevelDestination.PRIVACY.route) {
                Screen("privacy") {
                    PrivacyHubScreen(
                        listOf(
                            PrivacyHubEntry("Privacy profiles", "Balanced, Strict or Maximum Privacy, previewed for this phone") {
                                nav.navigate(Routes.PROFILES)
                            },
                            PrivacyHubEntry("Permission audit", "Apps with location, camera, microphone, SMS and more") {
                                nav.navigate(Routes.PERMISSIONS)
                            },
                            PrivacyHubEntry("Trackers", "Advertising and analytics SDKs inside your apps") {
                                nav.navigate(Routes.TRACKERS)
                            },
                            PrivacyHubEntry("Private DNS", "Encrypted DNS with AdGuard, Mullvad, NextDNS or Quad9") {
                                nav.navigate(Routes.PRIVATE_DNS)
                            },
                            PrivacyHubEntry("DNS filtering", "Block tracker domains for every app, on this device") {
                                nav.navigate(Routes.DNS_FILTER)
                            },
                        ),
                    )
                }
            }
            composable(Routes.PERMISSIONS) { PermissionAuditRoute(onBack = back, onOpenApp = openApp) }
            composable(Routes.TRACKERS) { TrackersRoute(onBack = back, onOpenApp = openApp) }
            composable(Routes.PRIVATE_DNS) { PrivateDnsRoute(onBack = back) }
            composable(Routes.DNS_FILTER) { DnsFilterRoute(onBack = back) }
            composable(Routes.PROFILES) {
                ProfilesRoute(
                    onBack = back,
                    onOpenDnsFilter = { nav.navigate(Routes.DNS_FILTER) },
                    onOpenAlternative = { nav.navigate(Routes.alternative(it)) },
                    onOpenShizuku = { nav.navigate(Routes.SHIZUKU) },
                )
            }

            composable(TopLevelDestination.APPS.route) {
                Screen("apps") {
                    AppsHubScreen(
                        onOpenList = { nav.navigate(Routes.appList()) },
                        entries = listOf(
                            AppsHubEntry("De-Google center", "Google and manufacturer apps, rated for this device") {
                                nav.navigate(Routes.DEGOOGLE)
                            },
                            AppsHubEntry("Open-source alternatives", "Replacements for proprietary apps, installed via F-Droid") {
                                nav.navigate(Routes.ALTERNATIVES)
                            },
                            AppsHubEntry("Minimalist mode", "Text-only home screen, greyscale and fewer interruptions") {
                                nav.navigate(Routes.MINIMALIST)
                            },
                            AppsHubEntry("Shizuku", "Optional: enables disabling apps and other system changes") {
                                nav.navigate(Routes.SHIZUKU)
                            },
                            AppsHubEntry("Safe to disable", "Preinstalled apps BLIND-I rates as safe candidates on this device") {
                                nav.navigate(Routes.appList("SAFE"))
                            },
                            AppsHubEntry("Google apps", "Every package in Google's namespace") { nav.navigate(Routes.appList("GOOGLE")) },
                        ),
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
                    onOpenShizuku = { nav.navigate(Routes.SHIZUKU) },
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
            composable(Routes.DEGOOGLE) {
                DeGoogleRoute(onBack = back, onOpenApp = openApp, onOpenShizuku = { nav.navigate(Routes.SHIZUKU) })
            }
            composable(Routes.SHIZUKU) { ShizukuRoute(onBack = back) }

            composable(TopLevelDestination.SECURITY.route) {
                Screen("security") { SecurityRoute(onOpenVault = { nav.navigate(Routes.VAULT) }) }
            }
            composable(Routes.VAULT) { VaultRoute(onBack = back) }
            composable(TopLevelDestination.SETTINGS.route) { Screen("settings") { SettingsRoute() } }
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
