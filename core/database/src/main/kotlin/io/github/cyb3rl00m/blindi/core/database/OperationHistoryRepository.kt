package io.github.cyb3rl00m.blindi.core.database

import io.github.cyb3rl00m.blindi.core.model.OperationRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Record of every change BLIND-I makes to the device. Nothing writes to it until Phase 4. */
interface OperationHistoryRepository {
    fun observe(): Flow<List<OperationRecord>>

    suspend fun record(
        timestampEpochMillis: Long,
        packageName: String,
        action: String,
        outcome: String,
        details: String,
    ): Long
}

class RoomOperationHistoryRepository @Inject constructor(
    private val dao: OperationHistoryDao,
) : OperationHistoryRepository {

    override fun observe(): Flow<List<OperationRecord>> = dao.observeAll().map { rows ->
        rows.map { OperationRecord(it.id, it.timestampEpochMillis, it.packageName, it.action, it.outcome, it.details) }
    }

    override suspend fun record(
        timestampEpochMillis: Long,
        packageName: String,
        action: String,
        outcome: String,
        details: String,
    ): Long = dao.insert(OperationRecordEntity(0, timestampEpochMillis, packageName, action, outcome, details))
}
