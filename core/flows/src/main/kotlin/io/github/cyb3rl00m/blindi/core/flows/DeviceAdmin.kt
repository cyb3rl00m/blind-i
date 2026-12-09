package io.github.cyb3rl00m.blindi.core.flows

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Device admin without policies. While active, Android refuses to uninstall BLIND-I. */
class BlindiDeviceAdmin : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "BLIND-I can then be uninstalled, by you or by anyone holding this phone."

    companion object {
        fun component(context: Context) = ComponentName(context, BlindiDeviceAdmin::class.java)

        fun isActive(context: Context): Boolean =
            context.getSystemService(DevicePolicyManager::class.java)?.isAdminActive(component(context)) == true

        fun activationIntent(context: Context): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
            .putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Stops BLIND-I from being uninstalled. BLIND-I asks for no admin powers: it cannot lock, wipe or monitor this phone.",
            )

        fun deactivate(context: Context) {
            context.getSystemService(DevicePolicyManager::class.java)?.removeActiveAdmin(component(context))
        }
    }
}
