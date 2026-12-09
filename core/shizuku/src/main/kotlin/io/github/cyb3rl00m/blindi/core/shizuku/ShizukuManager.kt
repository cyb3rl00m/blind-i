package io.github.cyb3rl00m.blindi.core.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ShizukuStatus {
    data object NotInstalled : ShizukuStatus
    data object NotRunning : ShizukuStatus
    data object Outdated : ShizukuStatus
    data object PermissionRequired : ShizukuStatus

    /** The user chose "deny" in Shizuku's dialog. Asking again is not allowed; it must be granted in the Shizuku app. */
    data object PermissionDenied : ShizukuStatus
    data class Ready(val uid: Int, val version: Int) : ShizukuStatus {
        val identity: String get() = if (uid == 0) "root" else if (uid == 2000) "shell (ADB)" else "uid $uid"
    }
}

data class OperationResult(val success: Boolean, val output: String)

/** The only entry point features use for privileged actions. */
interface PrivilegedGateway {
    val status: StateFlow<ShizukuStatus>
    fun refreshStatus()
    fun requestPermission()
    suspend fun disable(packageName: String): OperationResult
    suspend fun enable(packageName: String): OperationResult
    suspend fun uninstallForUser(packageName: String): OperationResult
    suspend fun restore(packageName: String): OperationResult
    suspend fun revoke(packageName: String, permission: String): OperationResult
    suspend fun setPrivateDns(mode: PrivilegedCommands.PrivateDnsMode, hostname: String?): OperationResult
    suspend fun setSuspended(packageName: String, suspended: Boolean): OperationResult
    suspend fun forceStop(packageName: String): OperationResult
}

@Singleton
class ShizukuManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PrivilegedGateway {

    private val _status = MutableStateFlow<ShizukuStatus>(ShizukuStatus.NotRunning)
    override val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val bindMutex = Mutex()
    @Volatile private var service: IPrivilegedService? = null
    private var pendingBind: CompletableDeferred<IPrivilegedService?>? = null

    private val userId: Int = android.os.Process.myUid() / PER_USER_RANGE

    private val serviceArgs = Shizuku.UserServiceArgs(ComponentName(context.packageName, PrivilegedService::class.java.name))
        .daemon(false)
        .processNameSuffix("privileged")
        .debuggable(false)
        .version(SERVICE_VERSION)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val bound = binder?.takeIf { it.pingBinder() }?.let { IPrivilegedService.Stub.asInterface(it) }
            service = bound
            pendingBind?.complete(bound)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
        }
    }

    init {
        Shizuku.addBinderReceivedListenerSticky { refreshStatus() }
        Shizuku.addBinderDeadListener {
            service = null
            refreshStatus()
        }
        Shizuku.addRequestPermissionResultListener { _, _ -> refreshStatus() }
        refreshStatus()
    }

    override fun refreshStatus() {
        _status.value = try {
            when {
                !isInstalled() && !Shizuku.pingBinder() -> ShizukuStatus.NotInstalled
                !Shizuku.pingBinder() -> ShizukuStatus.NotRunning
                Shizuku.isPreV11() -> ShizukuStatus.Outdated
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                    ShizukuStatus.Ready(Shizuku.getUid(), Shizuku.getVersion())
                Shizuku.shouldShowRequestPermissionRationale() -> ShizukuStatus.PermissionDenied
                else -> ShizukuStatus.PermissionRequired
            }
        } catch (e: RuntimeException) {
            ShizukuStatus.NotRunning
        }
    }

    /** Called only from an explicit user tap, never automatically, so the user is not prompted repeatedly. */
    override fun requestPermission() {
        if (_status.value == ShizukuStatus.PermissionRequired) {
            runCatching { Shizuku.requestPermission(REQUEST_CODE) }
        }
    }

    override suspend fun disable(packageName: String) = call { it.disablePackage(packageName, userId) }
    override suspend fun enable(packageName: String) = call { it.enablePackage(packageName, userId) }
    override suspend fun uninstallForUser(packageName: String) = call { it.uninstallForUser(packageName, userId) }
    override suspend fun restore(packageName: String) = call { it.restorePackage(packageName, userId) }
    override suspend fun revoke(packageName: String, permission: String) = call { it.revokePermission(packageName, permission, userId) }
    override suspend fun setPrivateDns(mode: PrivilegedCommands.PrivateDnsMode, hostname: String?) =
        call { it.setPrivateDns(mode.name, hostname) }
    override suspend fun setSuspended(packageName: String, suspended: Boolean) = call { it.setSuspended(packageName, suspended, userId) }
    override suspend fun forceStop(packageName: String) = call { it.forceStop(packageName, userId) }

    private suspend fun call(block: (IPrivilegedService) -> Bundle): OperationResult = withContext(Dispatchers.IO) {
        refreshStatus()
        if (_status.value !is ShizukuStatus.Ready) return@withContext OperationResult(false, "Shizuku is not ready.")
        val bound = bind() ?: return@withContext OperationResult(false, "Could not start BLIND-I's Shizuku service.")
        try {
            val bundle = block(bound)
            val exit = bundle.getInt(PrivilegedService.KEY_EXIT, -1)
            val output = bundle.getString(PrivilegedService.KEY_OUTPUT).orEmpty()
            OperationResult(PrivilegedCommands.looksSuccessful(exit, output), output.ifBlank { "Exit code $exit" })
        } catch (e: Exception) {
            service = null
            OperationResult(false, "Connection to Shizuku lost (${e.javaClass.simpleName}).")
        }
    }

    private suspend fun bind(): IPrivilegedService? = bindMutex.withLock {
        service?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        val deferred = CompletableDeferred<IPrivilegedService?>()
        pendingBind = deferred
        try {
            Shizuku.bindUserService(serviceArgs, connection)
        } catch (e: RuntimeException) {
            return null
        }
        withTimeoutOrNull(BIND_TIMEOUT_MS) { deferred.await() }
    }

    private fun isInstalled(): Boolean = try {
        context.packageManager.getApplicationInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SETUP_GUIDE = "https://shizuku.rikka.app/guide/setup/"
        private const val REQUEST_CODE = 4401
        private const val SERVICE_VERSION = 2
        private const val PER_USER_RANGE = 100_000
        private const val BIND_TIMEOUT_MS = 10_000L
    }
}
