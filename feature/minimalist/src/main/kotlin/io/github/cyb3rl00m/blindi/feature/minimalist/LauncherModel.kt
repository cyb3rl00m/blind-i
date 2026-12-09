package io.github.cyb3rl00m.blindi.feature.minimalist

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

data class LaunchableApp(val label: String, val packageName: String, val activity: String) {
    val key: String get() = "$packageName/$activity"
}

/** Home-screen choices, stored in BLIND-I's private preferences only. */
class LauncherPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("minimal_launcher", Context.MODE_PRIVATE)

    var favorites: List<String>
        get() = prefs.getString(KEY_FAVORITES, null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
        set(value) = prefs.edit().putString(KEY_FAVORITES, value.joinToString("\n")).apply()

    var hidden: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty()
        set(value) = prefs.edit().putStringSet(KEY_HIDDEN, value).apply()

    companion object {
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_HIDDEN = "hidden"
        const val MAX_FAVORITES = 8
    }
}

/** Pure list logic so ordering and hiding are unit tested. */
object LauncherLists {
    fun favorites(all: List<LaunchableApp>, keys: List<String>): List<LaunchableApp> {
        val byKey = all.associateBy { it.key }
        return keys.mapNotNull(byKey::get)
    }

    fun visible(all: List<LaunchableApp>, hidden: Set<String>, query: String): List<LaunchableApp> {
        val q = query.trim().lowercase()
        return all.filter { it.key !in hidden }
            .filter { q.isEmpty() || it.label.lowercase().contains(q) }
            .sortedBy { it.label.lowercase() }
    }

    fun toggleFavorite(keys: List<String>, key: String): List<String> =
        if (key in keys) keys - key else (keys + key).take(LauncherPrefs.MAX_FAVORITES)
}

object MinimalistLauncher {
    private fun component(context: Context) = ComponentName(context, LauncherActivity::class.java)

    fun isEnabled(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    /** Enabling only makes BLIND-I Home available; Android's chooser decides the default. */
    fun setEnabled(context: Context, enabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            component(context),
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    fun launchableApps(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION") // The flags overload needs API 33; 0 flags behave the same.
        val activities = pm.queryIntentActivities(intent, 0)
        return activities.map {
            LaunchableApp(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.name)
        }.distinctBy { it.key }
    }

    fun launch(context: Context, app: LaunchableApp): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(app.packageName, app.activity))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )
        true
    } catch (e: Exception) {
        false
    }
}
