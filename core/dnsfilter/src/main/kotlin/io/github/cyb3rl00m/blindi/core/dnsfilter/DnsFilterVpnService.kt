package io.github.cyb3rl00m.blindi.core.dnsfilter

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class DnsFilterStatus(
    val running: Boolean = false,
    val queries: Long = 0,
    val blocked: Long = 0,
    /** Most recent blocked names, kept in memory only and cleared when filtering stops. */
    val recentBlocked: List<String> = emptyList(),
    val error: String? = null,
    /** Name of the encrypted DNS service answering allowed lookups. */
    val provider: String? = null,
    val blocking: Boolean = false,
)

/** Live status shared between the service and the UI. Nothing here is written to disk. */
object DnsFilterMonitor {
    private val _status = MutableStateFlow(DnsFilterStatus())
    val status: StateFlow<DnsFilterStatus> = _status.asStateFlow()

    internal fun update(block: (DnsFilterStatus) -> DnsFilterStatus) = _status.update(block)

    fun start(context: Context) {
        context.startService(Intent(context, DnsFilterVpnService::class.java).setAction(DnsFilterVpnService.ACTION_START))
    }

    fun stop(context: Context) {
        context.startService(Intent(context, DnsFilterVpnService::class.java).setAction(DnsFilterVpnService.ACTION_STOP))
    }

    /** Applies new settings: the service reloads lists and provider on start. */
    fun restart(context: Context) {
        if (status.value.running) stop(context)
        start(context)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DnsFilterEntryPoint {
    fun blocklists(): BlocklistStore
}

/**
 * On-device encrypted DNS with optional blocking. The VPN routes only a virtual DNS server address,
 * so ordinary traffic never enters it. Blocked names get NXDOMAIN; other queries are sent to the
 * chosen provider over DNS-over-HTTPS (HTTP/2, TLS). BLIND-I's own process is excluded from the VPN
 * so its HTTPS connections use the normal network. Nothing is logged to disk.
 */
class DnsFilterVpnService : VpnService() {

    @Volatile private var tun: ParcelFileDescriptor? = null
    private var reader: Thread? = null
    private val forwarders = Executors.newFixedThreadPool(4)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdown()
            stopSelf()
            return START_NOT_STICKY
        }
        if (tun == null) startFilter()
        return START_STICKY
    }

    private fun startFilter() {
        val store = EntryPointAccessors.fromApplication(applicationContext, DnsFilterEntryPoint::class.java).blocklists()
        val matcher = store.matcher()
        val info = store.info.value
        val upstream = DohClient(info.preset.dohUrl)
        val iface = try {
            Builder()
                .setSession("BLIND-I encrypted DNS")
                .addDisallowedApplication(packageName)
                .addAddress(VIRTUAL_CLIENT, 32)
                .addDnsServer(VIRTUAL_DNS)
                .addRoute(VIRTUAL_DNS, 32)
                .setBlocking(true)
                .establish()
        } catch (e: Exception) {
            null
        }
        if (iface == null) {
            DnsFilterMonitor.update { DnsFilterStatus(error = "Android did not allow the VPN. Grant VPN permission and try again.") }
            stopSelf()
            return
        }
        tun = iface
        DnsFilterMonitor.update { DnsFilterStatus(running = true, provider = info.preset.name, blocking = info.blockTrackers) }
        reader = Thread({ loop(iface, matcher, upstream) }, "blindi-dns").also { it.start() }
    }

    private fun loop(iface: ParcelFileDescriptor, matcher: DomainMatcher, upstream: DohClient) {
        val input = FileInputStream(iface.fileDescriptor)
        val output = FileOutputStream(iface.fileDescriptor)
        val buffer = ByteArray(32_767)
        try {
            while (!Thread.currentThread().isInterrupted) {
                val length = input.read(buffer)
                if (length <= 0) continue
                val query = DnsPacket.parse(buffer, length) ?: continue
                val name = query.name
                if (name != null && matcher.isBlocked(name)) {
                    DnsFilterMonitor.update { it.copy(queries = it.queries + 1, blocked = it.blocked + 1, recentBlocked = (listOf(name) + it.recentBlocked).take(RECENT)) }
                    DnsPacket.blockedAnswer(query.dns)?.let { write(output, DnsPacket.response(query, it)) }
                } else {
                    DnsFilterMonitor.update { it.copy(queries = it.queries + 1) }
                    forwarders.execute { forward(output, query, upstream) }
                }
            }
        } catch (e: IOException) {
            // Interface closed: filtering stopped.
        } finally {
            DnsFilterMonitor.update { DnsFilterStatus() }
        }
    }

    private fun forward(output: FileOutputStream, query: DnsQueryPacket, upstream: DohClient) {
        // On failure answer SERVFAIL so the app fails fast; it never falls back to unencrypted DNS.
        val answer = upstream.resolve(query.dns) ?: DnsPacket.errorAnswer(query.dns, rcode = 2) ?: return
        write(output, DnsPacket.response(query, answer))
    }

    private fun write(output: FileOutputStream, packet: ByteArray) {
        synchronized(output) {
            try {
                output.write(packet)
            } catch (e: IOException) {
                // Interface closed.
            }
        }
    }

    private fun shutdown() {
        reader?.interrupt()
        reader = null
        try {
            tun?.close()
        } catch (e: IOException) {
            // Already closed.
        }
        tun = null
        DnsFilterMonitor.update { DnsFilterStatus() }
    }

    override fun onRevoke() {
        // Another VPN took over or the user revoked permission in system settings.
        shutdown()
        stopSelf()
    }

    override fun onDestroy() {
        shutdown()
        forwarders.shutdownNow()
        forwarders.awaitTermination(1, TimeUnit.SECONDS)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "io.github.cyb3rl00m.blindi.dns.START"
        const val ACTION_STOP = "io.github.cyb3rl00m.blindi.dns.STOP"
        private const val VIRTUAL_CLIENT = "10.111.222.1"
        private const val VIRTUAL_DNS = "10.111.222.2"
        private const val RECENT = 50
    }
}
