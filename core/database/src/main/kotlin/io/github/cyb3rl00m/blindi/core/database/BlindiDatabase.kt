package io.github.cyb3rl00m.blindi.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "operation_history")
data class OperationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampEpochMillis: Long,
    val packageName: String,
    val action: String,
    val outcome: String,
    val details: String,
)

@Dao
interface OperationHistoryDao {
    @Query("SELECT * FROM operation_history ORDER BY timestampEpochMillis DESC, id DESC")
    fun observeAll(): Flow<List<OperationRecordEntity>>

    @Insert
    suspend fun insert(record: OperationRecordEntity): Long
}

@Database(entities = [OperationRecordEntity::class], version = 1, exportSchema = true)
abstract class BlindiDatabase : RoomDatabase() {
    abstract fun operationHistoryDao(): OperationHistoryDao

    companion object {
        const val NAME = "blindi.db"
    }
}
