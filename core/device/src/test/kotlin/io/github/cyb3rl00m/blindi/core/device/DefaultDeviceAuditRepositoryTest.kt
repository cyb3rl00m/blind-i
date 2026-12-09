package io.github.cyb3rl00m.blindi.core.device

import io.github.cyb3rl00m.blindi.core.model.DeviceIdentity
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class DefaultDeviceAuditRepositoryTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC)
    private val snapshot = SecuritySnapshot(
        DeviceIdentity("Vendor", "Model", "16", 36), "2026-12-01", true, EncryptionState.ACTIVE_PER_USER,
        false, false, PrivateDnsState.Automatic, false,
    )

    @Test
    fun refresh_publishesAuditFromSource() = runTest {
        val repo = DefaultDeviceAuditRepository({ snapshot }, clock, StandardTestDispatcher(testScheduler))

        repo.refresh()

        val state = repo.state.value
        assertFalse(state.scanning)
        assertNull(state.error)
        val audit = requireNotNull(state.audit)
        assertEquals("Model", audit.device.model)
        assertEquals(clock.millis(), audit.scannedAtEpochMillis)
        assertEquals(8, audit.findings.size)
    }

    @Test
    fun refresh_failure_reportsErrorAndInventsNoData() = runTest {
        val repo = DefaultDeviceAuditRepository({ error("boom") }, clock, StandardTestDispatcher(testScheduler))

        repo.refresh()

        val state = repo.state.value
        assertFalse(state.scanning)
        assertNull(state.audit)
        assertNotNull(state.error)
    }

    @Test
    fun refresh_failureAfterSuccess_keepsLastRealAudit() = runTest {
        var fail = false
        val repo = DefaultDeviceAuditRepository(
            { if (fail) error("boom") else snapshot },
            clock,
            StandardTestDispatcher(testScheduler),
        )
        repo.refresh()
        fail = true

        repo.refresh()

        assertNotNull(repo.state.value.audit)
        assertNotNull(repo.state.value.error)
    }
}
