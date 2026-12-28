package neyustira.housave.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import neyustira.housave.core.media.LocalFileManager
import neyustira.housave.core.widget.GlanceWidgetRefresher
import neyustira.housave.core.worker.WorkManagerExpiryReminderScheduler
import neyustira.housave.core.worker.WorkManagerReminderWorkScheduler
import neyustira.housave.data.repository.BackupLogRepositoryImpl
import neyustira.housave.data.repository.CategoryRepositoryImpl
import neyustira.housave.data.repository.HistoryRepositoryImpl
import neyustira.housave.data.repository.ItemRepositoryImpl
import neyustira.housave.data.repository.LocationRepositoryImpl
import neyustira.housave.data.repository.PreferencesRepositoryImpl
import neyustira.housave.data.repository.ReminderRepositoryImpl
import neyustira.housave.domain.repository.BackupLogRepository
import neyustira.housave.domain.repository.CategoryRepository
import neyustira.housave.domain.repository.ExpiryReminderScheduler
import neyustira.housave.domain.repository.HistoryRepository
import neyustira.housave.domain.repository.ItemRepository
import neyustira.housave.domain.repository.LocationRepository
import neyustira.housave.domain.repository.MediaStorage
import neyustira.housave.domain.repository.PreferencesRepository
import neyustira.housave.domain.repository.ReminderRepository
import neyustira.housave.domain.repository.ReminderWorkScheduler
import neyustira.housave.domain.repository.WidgetRefresher
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindLocationRepository(
        impl: LocationRepositoryImpl
    ): LocationRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(
        impl: CategoryRepositoryImpl
    ): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindItemRepository(
        impl: ItemRepositoryImpl
    ): ItemRepository

    @Binds
    @Singleton
    abstract fun bindHistoryRepository(
        impl: HistoryRepositoryImpl
    ): HistoryRepository

    @Binds
    @Singleton
    abstract fun bindReminderRepository(
        impl: ReminderRepositoryImpl
    ): ReminderRepository

    @Binds
    @Singleton
    abstract fun bindBackupLogRepository(
        impl: BackupLogRepositoryImpl
    ): BackupLogRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(
        impl: PreferencesRepositoryImpl
    ): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindMediaStorage(
        impl: LocalFileManager
    ): MediaStorage

    @Binds
    @Singleton
    abstract fun bindExpiryReminderScheduler(
        impl: WorkManagerExpiryReminderScheduler
    ): ExpiryReminderScheduler

    @Binds
    @Singleton
    abstract fun bindReminderWorkScheduler(
        impl: WorkManagerReminderWorkScheduler
    ): ReminderWorkScheduler

    @Binds
    @Singleton
    abstract fun bindWidgetRefresher(
        impl: GlanceWidgetRefresher
    ): WidgetRefresher
}
