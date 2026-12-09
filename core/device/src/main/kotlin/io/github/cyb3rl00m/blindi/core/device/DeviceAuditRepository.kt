package io.github.cyb3rl00m.blindi.core.device

import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

data class AuditState(
    val audit: DeviceAudit? = null,
    val scanning: Boolean = false,
    val error: String? = null,
)

/** Single source of truth for the latest device scan, shared by every screen. */
interface DeviceAuditRepository {
    val state: StateFlow<AuditState>
    suspend fun refresh()
}

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Singleton
class DefaultDeviceAuditRepository @Inject constructor(
    private val source: SecuritySnapshotSource,
    private val clock: Clock,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : DeviceAuditRepository {

    private val _state = MutableStateFlow(AuditState())
    override val state: StateFlow<AuditState> = _state.asStateFlow()
    private val mutex = Mutex()

    override suspend fun refresh() {
        mutex.withLock {
            _state.update { it.copy(scanning = true, error = null) }
            try {
                val snapshot = withContext(io) { source.read() }
                val findings = SecurityAssessor.assess(snapshot, LocalDate.now(clock))
                _state.value = AuditState(audit = DeviceAudit(snapshot.identity, findings, clock.millis()))
            } catch (e: CancellationException) {
                _state.update { it.copy(scanning = false) }
                throw e
            } catch (e: Exception) {
                // Keep the previous audit, if any, and say plainly that this scan failed.
                _state.update { it.copy(scanning = false, error = "Scan failed (${e.javaClass.simpleName}).") }
            }
        }
    }
}
