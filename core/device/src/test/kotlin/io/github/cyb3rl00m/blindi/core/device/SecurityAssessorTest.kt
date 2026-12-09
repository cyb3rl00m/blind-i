package io.github.cyb3rl00m.blindi.core.device

import io.github.cyb3rl00m.blindi.core.model.Assessment
import io.github.cyb3rl00m.blindi.core.model.DeviceIdentity
import io.github.cyb3rl00m.blindi.core.model.Verification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SecurityAssessorTest {

    private val today = LocalDate.of(2026, 12, 9)

    @Test
    fun patchLevel_isGradedByAge() {
        assertEquals(Assessment.GOOD, SecurityAssessor.securityPatch("2026-11-01", today).assessment)
        assertEquals(Assessment.GOOD, SecurityAssessor.securityPatch("2026-09-05", today).assessment)
        assertEquals(Assessment.WARNING, SecurityAssessor.securityPatch("2026-06-01", today).assessment)
        assertEquals(Assessment.CRITICAL, SecurityAssessor.securityPatch("2025-10-01", today).assessment)
    }

    @Test
    fun patchLevel_futureDate_isTreatedAsCurrent() {
        val finding = SecurityAssessor.securityPatch("2027-01-01", today)
        assertEquals(Assessment.GOOD, finding.assessment)
        assertTrue(finding.value.contains("less than a month old"))
    }

    @Test
    fun patchLevel_missingOrUnparseable_isUnknownNotGood() {
        for (patch in listOf(null, "", "not-a-date")) {
            val finding = SecurityAssessor.securityPatch(patch, today)
            assertEquals(Verification.UNKNOWN, finding.verification)
            assertEquals(Assessment.INFO, finding.assessment)
        }
    }

    @Test
    fun screenLock_missing_isCritical() {
        assertEquals(Assessment.CRITICAL, SecurityAssessor.screenLock(false).assessment)
        assertEquals(Assessment.GOOD, SecurityAssessor.screenLock(true).assessment)
    }

    @Test
    fun encryption_defaultKey_isWarning_andInactive_isCritical() {
        assertEquals(Assessment.WARNING, SecurityAssessor.encryption(EncryptionState.ACTIVE_DEFAULT_KEY).assessment)
        assertEquals(Assessment.CRITICAL, SecurityAssessor.encryption(EncryptionState.INACTIVE).assessment)
        assertEquals(Assessment.GOOD, SecurityAssessor.encryption(EncryptionState.ACTIVE_PER_USER).assessment)
    }

    @Test
    fun privateDns_strictButNotValidated_isWarning() {
        val finding = SecurityAssessor.privateDns(PrivateDnsState.Strict("dns.quad9.net", active = false))
        assertEquals(Assessment.WARNING, finding.assessment)
        assertTrue(finding.value.contains("dns.quad9.net"))
        assertEquals(Assessment.GOOD, SecurityAssessor.privateDns(PrivateDnsState.Strict("dns.quad9.net", true)).assessment)
        assertEquals(Assessment.WARNING, SecurityAssessor.privateDns(PrivateDnsState.NotActive).assessment)
    }

    @Test
    fun unreadableValues_neverEarnAGoodAssessment() {
        val unreadable = SecuritySnapshot(
            identity = DeviceIdentity("Vendor", "Model", "16", 36),
            securityPatch = null,
            deviceSecure = null,
            encryption = EncryptionState.UNKNOWN,
            developerOptionsEnabled = null,
            usbDebuggingEnabled = null,
            privateDns = PrivateDnsState.Unknown,
            shizukuInstalled = null,
        )

        val findings = SecurityAssessor.assess(unreadable, today)

        assertEquals(8, findings.size)
        findings.filter { it.verification == Verification.UNKNOWN || it.verification == Verification.UNSUPPORTED }
            .forEach { assertEquals("${it.id} must stay INFO", Assessment.INFO, it.assessment) }
        assertTrue(findings.none { it.assessment == Assessment.GOOD })
    }

    @Test
    fun findingIds_areUnique() {
        val snapshot = SecuritySnapshot(
            DeviceIdentity("Vendor", "Model", "16", 36), "2026-12-01", true, EncryptionState.ACTIVE_PER_USER,
            false, false, PrivateDnsState.Automatic, false,
        )
        val ids = SecurityAssessor.assess(snapshot, today).map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }
}
