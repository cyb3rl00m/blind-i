package io.github.cyb3rl00m.blindi.core.device

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
abstract class DeviceModule {

    @Binds
    abstract fun bindSnapshotSource(impl: AndroidSecuritySnapshotSource): SecuritySnapshotSource

    @Binds
    abstract fun bindAuditRepository(impl: DefaultDeviceAuditRepository): DeviceAuditRepository

    @Binds
    abstract fun bindAppSelfInspector(impl: AndroidAppSelfInspector): AppSelfInspector

    companion object {
        @Provides
        fun provideClock(): Clock = Clock.systemDefaultZone()

        @Provides
        @IoDispatcher
        fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
    }
}
