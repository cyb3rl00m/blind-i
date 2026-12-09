package io.github.cyb3rl00m.blindi.core.apps

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

@Module
@InstallIn(SingletonComponent::class)
abstract class AppsModule {

    @Binds
    abstract fun bindSource(impl: AndroidAppInventorySource): AppInventorySource

    @Binds
    abstract fun bindRepository(impl: DefaultAppInventoryRepository): AppInventoryRepository

    companion object {
        @Provides
        @AppsDispatcher
        fun provideDispatcher(): CoroutineDispatcher = Dispatchers.IO
    }
}
