package io.github.cyb3rl00m.blindi.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OperationHistoryRepositoryTest {

    private lateinit var db: BlindiDatabase
    private lateinit var repository: OperationHistoryRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BlindiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomOperationHistoryRepository(db.operationHistoryDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun emptyHistory_isEmpty() = runTest {
        assertTrue(repository.observe().first().isEmpty())
    }

    @Test
    fun recordedOperations_areReturnedNewestFirst_withAllFields() = runTest {
        repository.record(1_000, "com.example.one", "DISABLE", "SUCCESS", "first")
        repository.record(2_000, "com.example.two", "ENABLE", "FAILED", "second")

        val history = repository.observe().first()

        assertEquals(listOf("com.example.two", "com.example.one"), history.map { it.packageName })
        val newest = history.first()
        assertEquals(2_000L, newest.timestampEpochMillis)
        assertEquals("ENABLE", newest.action)
        assertEquals("FAILED", newest.outcome)
        assertEquals("second", newest.details)
    }
}
