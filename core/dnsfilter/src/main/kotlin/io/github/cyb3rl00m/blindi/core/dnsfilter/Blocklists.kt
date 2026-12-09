package io.github.cyb3rl00m.blindi.core.dnsfilter

/** Blocks a domain and all of its subdomains, unless the domain or a parent is allowlisted. */
class DomainMatcher(private val blocked: Set<String>, private val allowed: Set<String>) {
    val size: Int get() = blocked.size

    fun isBlocked(name: String): Boolean {
        val domain = name.trimEnd('.').lowercase()
        if (suffixes(domain).any { it in allowed }) return false
        return suffixes(domain).any { it in blocked }
    }

    private fun suffixes(domain: String) = sequence {
        var d = domain
        while (true) {
            yield(d)
            val dot = d.indexOf('.')
            if (dot < 0) break
            d = d.substring(dot + 1)
        }
    }
}

object HostsParser {
    const val MAX_ENTRIES = 1_000_000
    private val domain = Regex("^(?=.{1,253}$)([a-z0-9_]([a-z0-9_-]{0,61}[a-z0-9_])?\\.)+[a-z]{2,63}$")
    private val ignored = setOf("localhost", "localhost.localdomain", "local", "broadcasthost", "ip6-localhost", "ip6-loopback", "0.0.0.0")

    fun isDomain(text: String) = domain.matches(text)

    /**
     * Accepts hosts-file lines ("0.0.0.0 example.com") and plain domain lists ("example.com").
     * Invalid lines are skipped, never trusted.
     */
    fun parse(lines: Sequence<String>): Set<String> {
        val out = HashSet<String>()
        for (raw in lines) {
            if (out.size >= MAX_ENTRIES) break
            val line = raw.substringBefore('#').trim().lowercase()
            if (line.isEmpty()) continue
            val parts = line.split(Regex("\\s+"))
            val candidates = if (parts.size >= 2 && (parts[0] == "0.0.0.0" || parts[0] == "127.0.0.1" || parts[0] == "::" || parts[0] == "::1")) {
                parts.drop(1)
            } else if (parts.size == 1) {
                listOf(parts[0].removePrefix("*.").removePrefix("||").removeSuffix("^"))
            } else {
                emptyList()
            }
            candidates.filter { it !in ignored && isDomain(it) }.forEach { out += it }
        }
        return out
    }
}

/**
 * Small built-in list of well-known advertising and analytics endpoints, matching the SDKs BLIND-I
 * detects. Domains that also serve sign-in or push notifications are deliberately left out.
 */
object BuiltinBlocklist {
    val domains: Set<String> = setOf(
        "doubleclick.net", "googleadservices.com", "googlesyndication.com", "google-analytics.com",
        "app-measurement.com", "adservice.google.com", "admob.com",
        "an.facebook.com",
        "appsflyer.com", "appsflyersdk.com", "adjust.com", "adjust.io",
        "applovin.com", "applvn.com", "unityads.unity3d.com", "ironsrc.com", "ironsrc.mobi", "supersonicads.com",
        "vungle.com", "chartboost.com", "inmobi.com", "mopub.com", "adcolony.com", "pangle.io", "mintegral.com", "rayjump.com",
        "api.mixpanel.com", "api.amplitude.com", "flurry.com", "appmetrica.yandex.net", "mc.yandex.ru",
        "tracking.miui.com", "data.mistat.xiaomi.com", "api.ad.xiaomi.com", "samsungads.com",
    )
}

/**
 * Free, encrypted public DNS services. Each works as Android Private DNS (DNS-over-TLS, [hostname])
 * and as BLIND-I's on-device upstream (DNS-over-HTTPS, [dohUrl]).
 * Mullvad's public DNS was removed: Mullvad discontinued it on 2 November 2026.
 */
data class DnsPreset(
    val id: String,
    val name: String,
    val hostname: String,
    val dohUrl: String,
    val blocks: String,
    val operator: String,
)

object DnsPresets {
    val ADGUARD = DnsPreset(
        "adguard", "AdGuard DNS", "dns.adguard-dns.com", "https://dns.adguard-dns.com/dns-query",
        "Blocks ads and trackers", "AdGuard Software Ltd, Cyprus",
    )
    val DNS4EU_NOADS = DnsPreset(
        "dns4eu_noads", "DNS4EU No Ads", "noads.joindns4.eu", "https://noads.joindns4.eu/dns-query",
        "Blocks ads and malicious sites", "EU-funded, run by Whalebone, Czech Republic",
    )
    val QUAD9 = DnsPreset(
        "quad9", "Quad9", "dns.quad9.net", "https://dns.quad9.net/dns-query",
        "Blocks malicious sites", "Quad9 Foundation, Switzerland (non-profit)",
    )
    val DNS4EU = DnsPreset(
        "dns4eu", "DNS4EU Protective", "protective.joindns4.eu", "https://protective.joindns4.eu/dns-query",
        "Blocks malicious sites", "EU-funded, run by Whalebone, Czech Republic",
    )
    val NEXTDNS = DnsPreset(
        "nextdns", "NextDNS", "dns.nextdns.io", "https://dns.nextdns.io",
        "No filtering unless you create a NextDNS profile", "NextDNS Inc., USA",
    )

    val all = listOf(ADGUARD, DNS4EU_NOADS, QUAD9, DNS4EU, NEXTDNS)
    val default = ADGUARD

    fun byId(id: String?): DnsPreset = all.firstOrNull { it.id == id } ?: default
}
