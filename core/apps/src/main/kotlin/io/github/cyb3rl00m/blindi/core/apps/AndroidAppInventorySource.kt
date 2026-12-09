package io.github.cyb3rl00m.blindi.core.apps

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.webkit.WebView
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Reads installed packages through PackageManager. Each package is read on its own so one
 * oversized or protected manifest cannot fail the whole scan.
 */
class AndroidAppInventorySource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : AppInventorySource {

    private val pm: PackageManager get() = context.packageManager

    override fun read(): RawInventory {
        val listFlags = PackageManager.GET_PERMISSIONS or PackageManager.MATCH_UNINSTALLED_PACKAGES or
            PackageManager.MATCH_DISABLED_COMPONENTS
        val packages = installedPackages(listFlags).mapNotNull { info -> runCatching { toRaw(info) }.getOrNull() }
        return RawInventory(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            ownPackage = context.packageName,
            packages = packages,
            roles = roles(),
            fullVisibility = Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
                context.checkSelfPermission(Manifest.permission.QUERY_ALL_PACKAGES) == PackageManager.PERMISSION_GRANTED,
        )
    }

    private fun toRaw(info: PackageInfo): RawPackage {
        val ai = info.applicationInfo ?: error("no application info")
        val requested = info.requestedPermissions.orEmpty()
        val flags = info.requestedPermissionsFlags ?: IntArray(requested.size)
        val details = runCatching { componentInfo(info.packageName) }.getOrNull()
        return RawPackage(
            packageName = info.packageName,
            label = runCatching { ai.loadLabel(pm).toString() }.getOrDefault(info.packageName),
            versionName = info.versionName,
            isSystem = ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
            enabled = ai.enabled,
            installedForUser = ai.flags and ApplicationInfo.FLAG_INSTALLED != 0,
            installer = installerOf(info.packageName),
            permissions = requested.mapIndexed { i, name ->
                name to (flags.getOrElse(i) { 0 } and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0)
            },
            components = details?.first,
            metaDataKeys = details?.second.orEmpty(),
        )
    }

    private fun componentInfo(packageName: String): Pair<List<String>, List<String>> {
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS or PackageManager.GET_META_DATA or PackageManager.MATCH_DISABLED_COMPONENTS or
            PackageManager.MATCH_UNINSTALLED_PACKAGES
        val info = packageInfo(packageName, flags)
        val components = buildList {
            info.activities?.forEach { add(it.name) }
            info.services?.forEach { add(it.name) }
            info.receivers?.forEach { add(it.name) }
            info.providers?.forEach { add(it.name) }
        }
        val meta = info.applicationInfo?.metaData?.keySet()?.toList().orEmpty()
        return components to meta
    }

    private fun installerOf(packageName: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(packageName)
        }
    }.getOrNull()

    private fun roles(): SystemRoles {
        val home = runCatching {
            pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.takeIf { it != "android" }
        }.getOrNull()
        return SystemRoles(
            launcher = home,
            dialer = runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull(),
            sms = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull(),
            inputMethod = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
            }.getOrNull(),
            webView = runCatching { WebView.getCurrentWebViewPackage()?.packageName }.getOrNull(),
            deviceAdmins = runCatching {
                context.getSystemService(DevicePolicyManager::class.java)?.activeAdmins?.map { it.packageName }?.toSet()
            }.getOrNull().orEmpty(),
        )
    }

    private fun installedPackages(flags: Int): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(flags)
        }

    private fun packageInfo(packageName: String, flags: Int): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, flags)
        }
}
