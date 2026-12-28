package neyustira.housave.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import neyustira.housave.core.common.DefaultDispatcherProvider
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.core.logging.TimberAppLogger
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CoreModule {

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(
        impl: DefaultDispatcherProvider
    ): DispatcherProvider

    @Binds
    @Singleton
    abstract fun bindAppLogger(
        impl: TimberAppLogger
    ): AppLogger
}
