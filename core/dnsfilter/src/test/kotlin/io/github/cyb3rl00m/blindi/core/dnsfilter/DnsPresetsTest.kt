package io.github.cyb3rl00m.blindi.core.dnsfilter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsPresetsTest {
    @Test
    fun presets_areEncryptedAndValid_andMullvadIsGone() {
        DnsPresets.all.forEach {
            assertTrue(it.dohUrl, it.dohUrl.startsWith("https://"))
            assertTrue(it.hostname, HostsParser.isDomain(it.hostname))
            assertTrue(!it.hostname.contains("mullvad"))
        }
        assertEquals(DnsPresets.all.size, DnsPresets.all.map { it.id }.toSet().size)
        assertEquals(DnsPresets.default, DnsPresets.byId("removed-provider"))
    }

    @Test
    fun dohIdIsZeroedAndRestored_andErrorAnswerCarriesRcode() {
        val query = byteArrayOf(0x12, 0x34, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 3, 'a'.code.toByte(), 'b'.code.toByte(), 'c'.code.toByte(), 0, 0, 1, 0, 1)
        assertEquals(0, DnsPacket.id(DnsPacket.withId(query, 0)))
        assertEquals(0x1234, DnsPacket.id(query))
        val servfail = DnsPacket.errorAnswer(query, 2)!!
        assertEquals(2, servfail[3].toInt() and 0x0F)
        assertEquals(0x1234, DnsPacket.id(servfail))
    }
}
