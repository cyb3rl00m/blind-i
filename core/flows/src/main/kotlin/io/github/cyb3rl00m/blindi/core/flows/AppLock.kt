package io.github.cyb3rl00m.blindi.core.flows

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.ui.tryStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Fingerprint (or other strong biometric) through Android's own prompt. Android 9 and newer. */
object Biometric {
    fun available(context: Context): Boolean = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
            context.getSystemService(BiometricManager::class.java)
                ?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
        Build.VERSION.SDK_INT == Build.VERSION_CODES.Q ->
            @Suppress("DEPRECATION")
            context.getSystemService(BiometricManager::class.java)?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        Build.VERSION.SDK_INT == Build.VERSION_CODES.P -> context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        else -> false
    }

    fun prompt(context: Context, title: String, subtitle: String, onSuccess: () -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !available(context)) return
        val executor = context.mainExecutor
        val builder = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButton("Use PIN", executor) { _, _ -> }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        builder.build().authenticate(CancellationSignal(), executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()
        })
    }
}

/**
 * App Lock. Locked apps are suspended through Shizuku: Android will not start them, they cannot run in the
 * background, and their icon is greyed out. Locking also force-stops them, so nothing of the app stays in memory.
 * Opening one from BLIND-I after the PIN or fingerprint unsuspends it until the screen turns off.
 */
@Singleton
class AppLockManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    val store: LockStore,
    private val gateway: PrivilegedGateway,
) {
    /** Applies the new selection. Returns a summary, including any app Android refused to lock. */
    suspend fun setLocked(packages: Set<String>): String {
        val before = store.lockedApps
        val failed = mutableListOf<String>()
        for (pkg in packages - before) {
            gateway.forceStop(pkg)
            if (!gateway.setSuspended(pkg, true).success) failed += pkg
        }
        for (pkg in before - packages) gateway.setSuspended(pkg, false)
        store.lockedApps = packages - failed.toSet()
        store.openApps = store.openApps intersect store.lockedApps
        return "${store.lockedApps.size} apps locked." + if (failed.isEmpty()) "" else " Android refused: ${failed.joinToString()}."
    }

    /** Call only after the PIN or fingerprint was accepted. */
    suspend fun open(pkg: String): String? {
        if (pkg !in store.lockedApps) return "This app is not locked."
        val r = gateway.setSuspended(pkg, false)
        if (!r.success) return "Could not unlock: ${r.output}"
        store.openApps = store.openApps + pkg
        ContextCompat.startForegroundService(context, Intent(context, AppLockService::class.java))
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (launch == null || !context.tryStart(launch)) return "Unlocked, but Android has no screen to open for this app."
        return null
    }

    /** Stops and suspends every open locked app again. */
    suspend fun relockOpenApps() {
        for (pkg in store.openApps) {
            gateway.forceStop(pkg)
            if (gateway.setSuspended(pkg, true).success) store.openApps = store.openApps - pkg
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppLockEntryPoint {
    fun appLock(): AppLockManager
}

/** Runs only while a locked app is open. Relocks it when the screen turns off or from the notification. */
class AppLockService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val manager by lazy { EntryPointAccessors.fromApplication(applicationContext, AppLockEntryPoint::class.java).appLock() }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = relockAndStop()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        if (intent?.action == ACTION_LOCK_NOW || manager.store.openApps.isEmpty()) relockAndStop()
        return START_STICKY
    }

    private fun relockAndStop() {
        scope.launch {
            manager.relockOpenApps()
            if (manager.store.openApps.isEmpty()) stopSelf()
        }
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "App Lock", NotificationManager.IMPORTANCE_LOW))
        }
        val lockNow = PendingIntent.getService(
            this, 0, Intent(this, AppLockService::class.java).setAction(ACTION_LOCK_NOW),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        return builder
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("A locked app is open")
            .setContentText("It locks again when the screen turns off.")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Lock now", lockNow).build())
            .build()
    }

    override fun onDestroy() {
        unregisterReceiver(screenOff)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "app_lock"
        private const val NOTIFICATION_ID = 7
        const val ACTION_LOCK_NOW = "io.github.cyb3rl00m.blindi.applock.LOCK_NOW"
    }
}
