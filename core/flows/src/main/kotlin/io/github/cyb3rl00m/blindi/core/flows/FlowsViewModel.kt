package io.github.cyb3rl00m.blindi.core.flows

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.apps.AppInventoryRepository
import io.github.cyb3rl00m.blindi.core.apps.InventoryState
import io.github.cyb3rl00m.blindi.core.apps.ItemResult
import io.github.cyb3rl00m.blindi.core.apps.Outcome
import io.github.cyb3rl00m.blindi.core.apps.PackageAction
import io.github.cyb3rl00m.blindi.core.apps.PackageOperations
import io.github.cyb3rl00m.blindi.core.apps.PlanItem
import io.github.cyb3rl00m.blindi.core.apps.PrivacyProfile
import io.github.cyb3rl00m.blindi.core.apps.ProfileApplier
import io.github.cyb3rl00m.blindi.core.apps.ProfilePlan
import io.github.cyb3rl00m.blindi.core.apps.ProfilePlanner
import io.github.cyb3rl00m.blindi.core.apps.TrackingItem
import io.github.cyb3rl00m.blindi.core.device.AuditState
import io.github.cyb3rl00m.blindi.core.device.DeviceAuditRepository
import io.github.cyb3rl00m.blindi.core.dnsfilter.BlocklistInfo
import io.github.cyb3rl00m.blindi.core.dnsfilter.DnsFilterMonitor
import io.github.cyb3rl00m.blindi.core.dnsfilter.DnsFilterStatus
import io.github.cyb3rl00m.blindi.core.dnsfilter.DnsPreset
import io.github.cyb3rl00m.blindi.core.dnsfilter.SecureDns
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import io.github.cyb3rl00m.blindi.core.shizuku.ShizukuStatus
import io.github.cyb3rl00m.blindi.core.vault.PassphrasePolicy
import io.github.cyb3rl00m.blindi.core.vault.VaultSessionHolder
import io.github.cyb3rl00m.blindi.core.vault.VaultStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Setup choices that must survive restarts. Private preferences only. */
class SetupPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("setup", Context.MODE_PRIVATE)

    var done: Boolean
        get() = prefs.getBoolean(KEY_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_DONE, value).apply()

    var profile: PrivacyProfile?
        get() = PrivacyProfile.entries.firstOrNull { it.name == prefs.getString(KEY_PROFILE, null) }
        set(value) = prefs.edit().putString(KEY_PROFILE, value?.name).apply()

    companion object {
        const val FILE = "setup"
        const val KEY_DONE = "done"
        private const val KEY_PROFILE = "profile"
    }
}

/** Shared state and actions for the setup wizard and the tab screens. */
@HiltViewModel
class FlowsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val gateway: PrivilegedGateway,
    private val apps: AppInventoryRepository,
    private val device: DeviceAuditRepository,
    private val operations: PackageOperations,
    private val applier: ProfileApplier,
    val secureDns: SecureDns,
    val installer: FDroidInstaller,
    private val vaultStore: VaultStore,
    private val vaultHolder: VaultSessionHolder,
) : ViewModel() {
    val shizuku: StateFlow<ShizukuStatus> = gateway.status
    val inventory: StateFlow<InventoryState> = apps.state
    val audit: StateFlow<AuditState> = device.state
    val dnsInfo: StateFlow<BlocklistInfo> = secureDns.store.info
    val dnsStatus: StateFlow<DnsFilterStatus> = DnsFilterMonitor.status
    val install: StateFlow<InstallState> = installer.state
    val prefs = SetupPrefs(context)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _results = MutableStateFlow<List<ItemResult>>(emptyList())
    val results: StateFlow<List<ItemResult>> = _results.asStateFlow()

    val shizukuReady: Boolean get() = gateway.status.value is ShizukuStatus.Ready

    init {
        gateway.refreshStatus()
        if (apps.state.value.inventory == null && !apps.state.value.scanning) viewModelScope.launch { apps.refresh() }
        if (device.state.value.audit == null && !device.state.value.scanning) viewModelScope.launch { device.refresh() }
    }

    fun refresh() {
        gateway.refreshStatus()
        viewModelScope.launch { apps.refresh() }
    }

    fun requestShizuku() = gateway.requestPermission()

    fun clearMessage() {
        _message.value = null
    }

    private fun work(block: suspend () -> String?) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _message.value = try {
                block()
            } catch (e: Exception) {
                "Failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                _busy.value = false
            }
        }
    }

    fun installFDroid() {
        viewModelScope.launch { installer.install() }
    }

    /** Removes a preinstalled app for the current user (data kept, restorable). */
    fun removeSystemApp(packageName: String) = work { operations.perform(packageName, PackageAction.UNINSTALL_USER).message }

    fun disableTracking(items: List<TrackingItem>) = work {
        val outcomes = items.map { operations.perform(it.packageName, PackageAction.DISABLE, expert = it.expert) }
        val ok = outcomes.count { it.outcome == Outcome.SUCCESS }
        val failed = outcomes.filter { it.outcome != Outcome.SUCCESS }
        "Disabled $ok of ${items.size}." + if (failed.isEmpty()) "" else " " + failed.joinToString(" ") { it.message }
    }

    fun applyDns(preset: DnsPreset, blockTrackers: Boolean) = work {
        val result = secureDns.apply(preset, blockTrackers, shizukuReady)
        device.refresh()
        result.message
    }

    fun stopDns() = secureDns.stopOnDevice()

    fun plan(profile: PrivacyProfile): ProfilePlan? = apps.state.value.inventory?.let {
        ProfilePlanner.plan(profile, it, device.state.value.audit, shizukuReady, Build.VERSION.SDK_INT)
    }

    fun applyProfile(profile: PrivacyProfile, items: List<PlanItem>) = work {
        prefs.profile = profile
        _results.value = emptyList()
        val results = applier.apply(items) { r -> _results.value = _results.value + r }
        device.refresh()
        "${profile.title}: ${results.count { it.outcome == Outcome.SUCCESS }} of ${results.size} changes applied."
    }

    fun chooseProfile(profile: PrivacyProfile) {
        prefs.profile = profile
    }

    val vaultExists: Boolean get() = vaultStore.exists()

    fun createVault(passphrase: String, confirm: String) {
        PassphrasePolicy.problem(passphrase, confirm)?.let { _message.value = it; return }
        work {
            val session = withContext(Dispatchers.Default) { vaultStore.create(passphrase.toCharArray()) }
            session.close() // Setup only creates the vault; it opens again from the Vault tab.
            vaultHolder.lock()
            "Vault created. Open it from the Vault tab."
        }
    }
}
