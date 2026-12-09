package io.github.cyb3rl00m.blindi.core.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FDroidSignatureTest {
    @Test
    fun onlyFdroidPackageWithPinnedCertificatePasses() {
        val other = "not the f-droid certificate".toByteArray()
        assertFalse(FDroidSignature.matches("org.fdroid.fdroid", listOf(other)))
        assertFalse(FDroidSignature.matches("org.fdroid.fdroid", emptyList()))
        assertFalse(FDroidSignature.matches("com.evil.fdroid", listOf(other)))
        assertEquals(64, FDroidSignature.CERT_SHA256.length)
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            FDroidSignature.sha256("abc".toByteArray()),
        )
    }
}
