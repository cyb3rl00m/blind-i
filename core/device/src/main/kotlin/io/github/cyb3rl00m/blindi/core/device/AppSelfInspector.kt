package io.github.cyb3rl00m.blindi.core.device

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Facts about BLIND-I itself, read from the installed package so the Settings screen cannot overstate them. */
data class AppSelfInfo(
    val packageName: String,
    val versionName: String,
    val requestedPermissions: List<String>,
    val backupAllowed: Boolean,
) {
    val requestsInternet: Boolean get() = Manifest.permission.INTERNET in requestedPermissions
}

fun interface AppSelfInspector {
    fun inspect(): AppSelfInfo
}

class AndroidAppSelfInspector @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : AppSelfInspector {

    override fun inspect(): AppSelfInfo {
        val pm = context.packageManager
        val info: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
        return AppSelfInfo(
            packageName = context.packageName,
            versionName = info.versionName.orEmpty(),
            requestedPermissions = info.requestedPermissions?.toList().orEmpty(),
            backupAllowed = context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0,
        )
    }
}
