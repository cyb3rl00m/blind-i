package io.github.cyb3rl00m.blindi.core.shizuku

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ShizukuModule {
    @Binds
    abstract fun bindGateway(impl: ShizukuManager): PrivilegedGateway
}
