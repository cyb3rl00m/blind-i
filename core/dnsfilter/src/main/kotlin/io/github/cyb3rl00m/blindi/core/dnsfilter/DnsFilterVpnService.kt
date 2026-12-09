package io.github.cyb3rl00m.blindi.core.dnsfilter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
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

    /** Starts protection, or reloads provider and lists if it is already on. */
    fun start(context: Context) {
        ContextCompat.startForegroundService(context, Intent(context, DnsFilterVpnService::class.java).setAction(DnsFilterVpnService.ACTION_START))
    }

    fun stop(context: Context) {
        if (status.value.running) {
            ContextCompat.startForegroundService(context, Intent(context, DnsFilterVpnService::class.java).setAction(DnsFilterVpnService.ACTION_STOP))
        }
    }

    /** Applies new settings. One START both stops the old interface and opens the new one, so the two cannot race. */
    fun restart(context: Context) = start(context)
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
        // Foreground first: Android requires it after startForegroundService, and it keeps
        // battery managers on Xiaomi, OPPO, vivo and Samsung from killing protection.
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        if (intent?.action == ACTION_STOP) {
            shutdown()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        // START, or a restart by Android after it killed the process: (re)open with the current settings.
        if (tun != null) shutdown()
        startFilter()
        return START_STICKY
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Encrypted DNS", NotificationManager.IMPORTANCE_MIN))
        }
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        return builder
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Encrypted DNS is on")
            .setContentText("Only DNS lookups pass through BLIND-I.")
            .setOngoing(true)
            .build()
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
            Log.w(TAG, "establish failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
        Log.i(TAG, "VPN interface ${if (iface == null) "refused (no consent?)" else "open"}, provider ${info.preset.id}")
        if (iface == null) {
            DnsFilterMonitor.update { DnsFilterStatus(error = "Android did not allow the VPN. Grant VPN permission and try again.") }
            stopSelf()
            return
        }
        tun = iface
        DnsFilterMonitor.update { DnsFilterStatus(running = true, provider = info.preset.name, blocking = info.blockTrackers) }
        reader = Thread({ loop(iface, matcher, upstream) }, "blindi-dns").also { it.start() }
        // Tell the user right away if this network blocks the provider, instead of every site silently failing.
        forwarders.execute {
            val reachable = upstream.resolve(DnsPacket.query(PROBE_NAME)) != null
            Log.i(TAG, "provider reachable: $reachable")
            if (!reachable && tun === iface) {
                DnsFilterMonitor.update {
                    it.copy(error = "${info.preset.name} did not answer over HTTPS. This network may block it; pick another service or turn protection off.")
                }
            }
        }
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
            // A restart already opened a new interface; do not report the new one as stopped.
            if (tun == null || tun === iface) DnsFilterMonitor.update { DnsFilterStatus() }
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
        private const val PROBE_NAME = "example.com"
        private const val TAG = "BlindiDns"
        private const val CHANNEL = "encrypted_dns"
        private const val NOTIFICATION_ID = 3
    }
}
