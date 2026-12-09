package io.github.cyb3rl00m.blindi.core.dnsfilter

import android.content.Context
import android.content.Intent
import android.net.VpnService
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.database.OperationHistoryRepository
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedCommands.PrivateDnsMode
import io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedGateway
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

enum class SecureDnsMode(val label: String) {
    /** Android's own Private DNS (DNS-over-TLS) set through Shizuku. No VPN slot used. */
    PRIVATE_DNS("Android Private DNS"),

    /** BLIND-I's on-device service: DNS-over-HTTPS plus optional tracker blocking. Works without Shizuku. */
    ON_DEVICE("BLIND-I on-device protection"),
}

data class SecureDnsResult(val ok: Boolean, val message: String)

/** One-tap encrypted DNS. Chooses the strongest method this phone allows right now. */
@Singleton
class SecureDns @Inject constructor(
    @param:ApplicationContext private val context: Context,
    val store: BlocklistStore,
    private val gateway: PrivilegedGateway,
    private val history: OperationHistoryRepository,
    private val clock: Clock,
) {
    /**
     * Blocking needs the on-device service. Without Shizuku, Android does not let apps change Private DNS,
     * so the on-device service is also the only option then.
     */
    fun modeFor(blockTrackers: Boolean, shizukuReady: Boolean): SecureDnsMode =
        if (blockTrackers || !shizukuReady) SecureDnsMode.ON_DEVICE else SecureDnsMode.PRIVATE_DNS

    /** Android's VPN consent screen, or null if BLIND-I already has consent. Launch it before [apply] for ON_DEVICE. */
    fun vpnConsentIntent(): Intent? = VpnService.prepare(context)

    suspend fun apply(preset: DnsPreset, blockTrackers: Boolean, shizukuReady: Boolean): SecureDnsResult {
        store.setPreset(preset)
        store.setBlockTrackers(blockTrackers)
        return when (modeFor(blockTrackers, shizukuReady)) {
            SecureDnsMode.PRIVATE_DNS -> {
                if (DnsFilterMonitor.status.value.running) DnsFilterMonitor.stop(context)
                val r = gateway.setPrivateDns(PrivateDnsMode.HOSTNAME, preset.hostname)
                record(if (r.success) "SUCCESS" else "FAILED", "Private DNS · ${preset.hostname}\n${r.output.take(300)}")
                if (r.success) SecureDnsResult(true, "${preset.name} is now Android's Private DNS for every network.")
                else SecureDnsResult(false, "Android refused the change: ${r.output}")
            }
            SecureDnsMode.ON_DEVICE -> {
                if (vpnConsentIntent() != null) return SecureDnsResult(false, "Allow the VPN request to turn on protection.")
                // A Private DNS hostname would bypass the on-device service, so switch Android to Automatic when possible.
                if (shizukuReady) {
                    val r = gateway.setPrivateDns(PrivateDnsMode.AUTOMATIC, null)
                    record(if (r.success) "SUCCESS" else "FAILED", "Private DNS · automatic (on-device protection active)")
                }
                DnsFilterMonitor.restart(context)
                SecureDnsResult(
                    true,
                    "Encrypted DNS through ${preset.name} is on" + if (blockTrackers) ", with tracker blocking." else ".",
                )
            }
        }
    }

    fun stopOnDevice() = DnsFilterMonitor.stop(context)

    private suspend fun record(outcome: String, details: String) {
        history.record(clock.millis(), "android.settings", "PRIVATE_DNS", outcome, "$details\nTo undo: Privacy → Secure DNS.")
    }
}
