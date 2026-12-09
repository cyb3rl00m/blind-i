package io.github.cyb3rl00m.blindi.core.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreAndPinTest {
    private val point = RestorePoint(
        1_700_000_000_000, "Before setup", "hostname:dns.quad9.net",
        listOf(
            PackageState("com.android.chrome", "Chrome", installed = true, enabled = true),
            PackageState("com.miui.analytics", "Analytics", installed = true, enabled = true),
            PackageState("org.example.gone", "Gone\tApp", installed = true, enabled = true),
            PackageState("com.facebook.appmanager", "FB", installed = false, enabled = true),
        ),
    )

    @Test
    fun roundTrip() {
        val decoded = RestoreFormat.decode(RestoreFormat.encode(point))
        assertNotNull(decoded)
        assertEquals(point.createdAt, decoded!!.createdAt)
        assertEquals("Gone App", decoded.packages[2].label)
        assertEquals(point.packages.map { it.pkg }, decoded.packages.map { it.pkg })
    }

    @Test
    fun decode_rejectsUntrustedInput() {
        assertNull(RestoreFormat.decode("not a restore point"))
        assertNull(RestoreFormat.decode("BLIND-I restore point v1\ncreated\t1\npkg\tbad;rm -rf\t1\t1"))
        assertNull(RestoreFormat.decode("BLIND-I restore point v1\ncreated\t1\ndns\thostname:evil host\npkg\tcom.a.b\t1\t1"))
    }

    @Test
    fun plan_onlyBringsBackWhatWasActive() {
        val now = mapOf(
            "com.android.chrome" to PackageState("com.android.chrome", "Chrome", installed = true, enabled = false),
            "com.miui.analytics" to PackageState("com.miui.analytics", "Analytics", installed = false, enabled = true),
            "com.facebook.appmanager" to PackageState("com.facebook.appmanager", "FB", installed = true, enabled = true),
        )
        val plan = RestoreFormat.plan(point, now, "automatic")
        assertEquals(listOf("com.android.chrome"), plan.enable.map { it.pkg })
        assertEquals(listOf("com.miui.analytics"), plan.reinstall.map { it.pkg })
        assertEquals(listOf("org.example.gone"), plan.missing.map { it.pkg })
        assertEquals("hostname:dns.quad9.net", plan.dns)
        assertTrue(RestoreFormat.plan(point.copy(packages = emptyList(), dns = "automatic"), now, "automatic").isEmpty)
    }

    @Test
    fun pinRules() {
        assertNull(PinHash.problem("2580", "2580"))
        assertEquals("Use 4 to 12 digits.", PinHash.problem("12a4", "12a4"))
        assertTrue(PinHash.problem("1234", "1234")!!.startsWith("Too easy"))
        assertTrue(PinHash.problem("0000", "0000")!!.startsWith("Too easy"))
        assertEquals("The PINs do not match.", PinHash.problem("2580", "2581"))
    }

    @Test
    fun pinHash_matchesOnlyTheSamePin() {
        val salt = ByteArray(16) { it.toByte() }
        val h = PinHash.hash("2580", salt, 1_000)
        assertTrue(PinHash.matches("2580", salt, 1_000, h))
        assertFalse(PinHash.matches("2581", salt, 1_000, h))
    }
}
