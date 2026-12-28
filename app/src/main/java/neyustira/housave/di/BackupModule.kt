package neyustira.housave.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import neyustira.housave.data.backup.LocalZipBackupStrategy
import neyustira.housave.domain.repository.BackupStrategy
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupModule {

    @Binds
    @Singleton
    abstract fun bindLocalZipBackupStrategy(
        impl: LocalZipBackupStrategy
    ): BackupStrategy
}
