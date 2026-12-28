package neyustira.housave.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import neyustira.housave.core.database.AppDatabase
import neyustira.housave.core.database.RoomTransactionRunner
import neyustira.housave.core.database.dao.BackupLogDao
import neyustira.housave.core.database.dao.CategoryDao
import neyustira.housave.core.database.dao.HistoryDao
import neyustira.housave.core.database.dao.ItemDao
import neyustira.housave.core.database.dao.ItemFtsDao
import neyustira.housave.core.database.dao.ItemPhotoDao
import neyustira.housave.core.database.dao.LocationDao
import neyustira.housave.core.database.dao.ReminderDao
import neyustira.housave.domain.repository.TransactionRunner
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addCallback(AppDatabase.SeedCallback())
            .build()
    }

    @Provides
    fun provideLocationDao(database: AppDatabase): LocationDao = database.locationDao()

    @Provides
    fun provideCategoryDao(database: AppDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideItemDao(database: AppDatabase): ItemDao = database.itemDao()

    @Provides
    fun provideItemPhotoDao(database: AppDatabase): ItemPhotoDao = database.itemPhotoDao()

    @Provides
    fun provideHistoryDao(database: AppDatabase): HistoryDao = database.historyDao()

    @Provides
    fun provideReminderDao(database: AppDatabase): ReminderDao = database.reminderDao()

    @Provides
    fun provideBackupLogDao(database: AppDatabase): BackupLogDao = database.backupLogDao()

    @Provides
    fun provideItemFtsDao(database: AppDatabase): ItemFtsDao = database.itemFtsDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseBindingsModule {

    @Binds
    @Singleton
    abstract fun bindTransactionRunner(
        impl: RoomTransactionRunner
    ): TransactionRunner
}
