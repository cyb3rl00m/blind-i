package io.github.cyb3rl00m.blindi.core.database

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseModule {

    @Binds
    abstract fun bindOperationHistory(impl: RoomOperationHistoryRepository): OperationHistoryRepository

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): BlindiDatabase =
            Room.databaseBuilder(context, BlindiDatabase::class.java, BlindiDatabase.NAME).build()

        @Provides
        fun provideOperationHistoryDao(db: BlindiDatabase): OperationHistoryDao = db.operationHistoryDao()
    }
}
