package io.github.cyb3rl00m.blindi.core.dnsfilter

/** A DNS query read from the VPN interface: an IPv4/UDP packet to port 53. */
class DnsQueryPacket(
    val sourceIp: ByteArray,
    val destinationIp: ByteArray,
    val sourcePort: Int,
    val destinationPort: Int,
    val dns: ByteArray,
    /** Lower-case query name, or null if the question could not be parsed. */
    val name: String?,
)

/** Minimal, bounds-checked IPv4/UDP/DNS handling. Everything read from the interface is untrusted. */
object DnsPacket {
    private const val UDP = 17
    private const val DNS_PORT = 53
    private const val DNS_HEADER = 12
    private const val MAX_NAME = 253

    private fun u16(b: ByteArray, at: Int) = ((b[at].toInt() and 0xFF) shl 8) or (b[at + 1].toInt() and 0xFF)

    private fun put16(b: ByteArray, at: Int, value: Int) {
        b[at] = (value shr 8).toByte()
        b[at + 1] = value.toByte()
    }

    fun parse(buffer: ByteArray, length: Int): DnsQueryPacket? {
        if (length < 20 + 8 + DNS_HEADER || length > buffer.size) return null
        if ((buffer[0].toInt() shr 4) and 0xF != 4) return null
        val ihl = (buffer[0].toInt() and 0xF) * 4
        if (ihl < 20 || length < ihl + 8 + DNS_HEADER) return null
        if (buffer[9].toInt() and 0xFF != UDP) return null
        val destinationPort = u16(buffer, ihl + 2)
        if (destinationPort != DNS_PORT) return null
        val udpLength = u16(buffer, ihl + 4)
        val dnsLength = minOf(udpLength - 8, length - ihl - 8)
        if (dnsLength < DNS_HEADER) return null
        val dns = buffer.copyOfRange(ihl + 8, ihl + 8 + dnsLength)
        return DnsQueryPacket(
            sourceIp = buffer.copyOfRange(12, 16),
            destinationIp = buffer.copyOfRange(16, 20),
            sourcePort = u16(buffer, ihl),
            destinationPort = destinationPort,
            dns = dns,
            name = questionName(dns),
        )
    }

    /** End offset of the first question (name + type + class), or -1. */
    private fun questionEnd(dns: ByteArray): Int {
        if (dns.size < DNS_HEADER || u16(dns, 4) < 1) return -1
        var i = DNS_HEADER
        var total = 0
        while (i < dns.size) {
            val len = dns[i].toInt() and 0xFF
            if (len == 0) return if (i + 5 <= dns.size) i + 5 else -1
            if (len and 0xC0 != 0) return -1 // compression is not used in questions
            total += len + 1
            if (total > MAX_NAME + 1) return -1
            i += len + 1
        }
        return -1
    }

    fun questionName(dns: ByteArray): String? {
        if (questionEnd(dns) < 0) return null
        val labels = mutableListOf<String>()
        var i = DNS_HEADER
        while (true) {
            val len = dns[i].toInt() and 0xFF
            if (len == 0) break
            val label = String(dns, i + 1, len, Charsets.US_ASCII)
            if (label.any { it.code < 0x21 || it.code > 0x7E }) return null
            labels += label.lowercase()
            i += len + 1
        }
        return labels.joinToString(".").ifEmpty { null }
    }

    /** NXDOMAIN answer for a blocked query, or null if the query is malformed. */
    fun blockedAnswer(query: ByteArray): ByteArray? {
        val end = questionEnd(query)
        if (end < 0) return null
        val response = query.copyOf(end)
        response[2] = (0x80 or (query[2].toInt() and 0x79)).toByte() // QR=1, keep opcode and RD
        response[3] = (0x80 or 3).toByte() // RA=1, RCODE=3 (NXDOMAIN)
        put16(response, 4, 1)
        for (k in 6 until DNS_HEADER) response[k] = 0
        return response
    }

    /** Error answer (for example SERVFAIL = 2) so apps fail fast instead of waiting for a timeout. */
    fun errorAnswer(query: ByteArray, rcode: Int): ByteArray? =
        blockedAnswer(query)?.also { it[3] = (0x80 or (rcode and 0x0F)).toByte() }

    /** A standard recursive query for the A record of [name]. */
    fun query(name: String, id: Int = 0): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        out.write(byteArrayOf((id shr 8).toByte(), id.toByte(), 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0))
        for (label in name.trimEnd('.').split('.')) {
            require(label.length in 1..63) { "Invalid name" }
            out.write(label.length)
            out.write(label.toByteArray(Charsets.US_ASCII))
        }
        out.write(byteArrayOf(0, 0, 1, 0, 1))
        return out.toByteArray()
    }

    /** Copy of [dns] with its 16-bit message ID replaced. RFC 8484 recommends ID 0 for DoH requests. */
    fun withId(dns: ByteArray, id: Int): ByteArray = dns.copyOf().also {
        if (it.size >= 2) {
            it[0] = (id shr 8).toByte()
            it[1] = id.toByte()
        }
    }

    fun id(dns: ByteArray): Int = if (dns.size < 2) 0 else u16(dns, 0)

    /** Wraps a DNS payload in IPv4/UDP addressed back to the querying app. */
    fun response(query: DnsQueryPacket, dns: ByteArray): ByteArray {
        val packet = ByteArray(20 + 8 + dns.size)
        packet[0] = 0x45
        put16(packet, 2, packet.size)
        packet[8] = 64 // TTL
        packet[9] = UDP.toByte()
        query.destinationIp.copyInto(packet, 12)
        query.sourceIp.copyInto(packet, 16)
        put16(packet, 10, checksum(packet, 0, 20))
        put16(packet, 20, query.destinationPort)
        put16(packet, 22, query.sourcePort)
        put16(packet, 24, 8 + dns.size)
        // UDP checksum 0 = not computed, which IPv4 permits.
        dns.copyInto(packet, 28)
        return packet
    }

    fun checksum(b: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        while (i < offset + length - 1) {
            sum += u16(b, i)
            i += 2
        }
        if (length % 2 == 1) sum += (b[offset + length - 1].toInt() and 0xFF) shl 8
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv().toInt() and 0xFFFF
    }
}
