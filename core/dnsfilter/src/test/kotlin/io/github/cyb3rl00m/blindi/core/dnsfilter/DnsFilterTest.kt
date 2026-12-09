package io.github.cyb3rl00m.blindi.core.dnsfilter

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsFilterTest {

    /** DNS query for [name], type A, recursion desired. */
    private fun dnsQuery(name: String, id: Int = 0x1234): ByteArray {
        val q = java.io.ByteArrayOutputStream()
        listOf(id shr 8, id, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0).forEach { q.write(it and 0xFF) }
        name.split('.').forEach { label -> q.write(label.length); q.write(label.toByteArray()) }
        listOf(0, 0, 1, 0, 1).forEach { q.write(it) }
        return q.toByteArray()
    }

    private fun ipUdp(dns: ByteArray, dstPort: Int = 53): ByteArray {
        val p = ByteArray(28 + dns.size)
        p[0] = 0x45
        p[2] = (p.size shr 8).toByte(); p[3] = p.size.toByte()
        p[9] = 17
        byteArrayOf(10, 111, 222.toByte(), 1).copyInto(p, 12)
        byteArrayOf(10, 111, 222.toByte(), 2).copyInto(p, 16)
        p[20] = 0xC3.toByte(); p[21] = 0x50 // source port 50000
        p[22] = (dstPort shr 8).toByte(); p[23] = dstPort.toByte()
        p[24] = ((8 + dns.size) shr 8).toByte(); p[25] = (8 + dns.size).toByte()
        dns.copyInto(p, 28)
        return p
    }

    @Test
    fun parse_readsQueryNameAndPorts() {
        val packet = ipUdp(dnsQuery("Ads.Example.com"))
        val q = DnsPacket.parse(packet, packet.size)!!
        assertEquals("ads.example.com", q.name)
        assertEquals(50000, q.sourcePort)
        assertEquals(53, q.destinationPort)
    }

    @Test
    fun parse_rejectsNonDnsAndTruncatedPackets() {
        val packet = ipUdp(dnsQuery("example.com"), dstPort = 443)
        assertNull(DnsPacket.parse(packet, packet.size))
        val ok = ipUdp(dnsQuery("example.com"))
        assertNull(DnsPacket.parse(ok, 30))
        assertNull(DnsPacket.parse(ByteArray(100), 100))
    }

    @Test
    fun malformedNames_areNotParsed() {
        val dns = dnsQuery("example.com")
        dns[12] = 0xC0.toByte() // compression pointer in question
        assertNull(DnsPacket.questionName(dns))
        val long = dnsQuery("example.com").copyOf(14).also { it[12] = 63 } // label runs past the end
        assertNull(DnsPacket.questionName(long))
    }

    @Test
    fun blockedAnswer_isNxdomainWithSameIdAndQuestion() {
        val query = dnsQuery("tracker.example.com", id = 0xBEEF)
        val answer = DnsPacket.blockedAnswer(query)!!
        assertEquals(0xBE.toByte(), answer[0]); assertEquals(0xEF.toByte(), answer[1])
        assertTrue(answer[2].toInt() and 0x80 != 0) // response
        assertEquals(3, answer[3].toInt() and 0x0F) // NXDOMAIN
        assertEquals("tracker.example.com", DnsPacket.questionName(answer))
    }

    @Test
    fun response_swapsAddressesAndHasValidIpChecksum() {
        val packet = ipUdp(dnsQuery("example.com"))
        val q = DnsPacket.parse(packet, packet.size)!!
        val reply = DnsPacket.response(q, byteArrayOf(1, 2, 3))
        assertArrayEquals(q.destinationIp, reply.copyOfRange(12, 16))
        assertArrayEquals(q.sourceIp, reply.copyOfRange(16, 20))
        assertEquals(0, DnsPacket.checksum(reply, 0, 20)) // checksum over a valid header is 0
        assertEquals(50000, ((reply[22].toInt() and 0xFF) shl 8) or (reply[23].toInt() and 0xFF))
    }

    @Test
    fun matcher_blocksSubdomains_andAllowlistWins() {
        val m = DomainMatcher(setOf("doubleclick.net", "tracking.miui.com"), setOf("safe.doubleclick.net"))
        assertTrue(m.isBlocked("ad.doubleclick.net"))
        assertTrue(m.isBlocked("DOUBLECLICK.NET."))
        assertFalse(m.isBlocked("safe.doubleclick.net"))
        assertFalse(m.isBlocked("notdoubleclick.net"))
        assertFalse(m.isBlocked("miui.com"))
    }

    @Test
    fun hostsParser_acceptsCommonFormats_andSkipsJunk() {
        val parsed = HostsParser.parse(
            sequenceOf(
                "# comment", "127.0.0.1 localhost", "0.0.0.0 ads.example.com # inline", "0.0.0.0 a.example.org b.example.org",
                "plain.example.net", "||adblock.example.io^", "*.wild.example.com", "not a domain line here", "0.0.0.0 bad_domain!",
                "",
            ),
        )
        assertEquals(
            setOf("ads.example.com", "a.example.org", "b.example.org", "plain.example.net", "adblock.example.io", "wild.example.com"),
            parsed,
        )
    }

    @Test
    fun builtinList_isValid() {
        assertTrue(BuiltinBlocklist.domains.all { HostsParser.isDomain(it) })
    }

    @Test
    fun probeQuery_parsesBackToTheSameName() {
        val q = DnsPacket.query("example.com", id = 0x1234)
        assertEquals("example.com", DnsPacket.questionName(q))
        assertEquals(0x1234, DnsPacket.id(q))
        assertEquals(12 + 13 + 4, q.size)
    }
}
