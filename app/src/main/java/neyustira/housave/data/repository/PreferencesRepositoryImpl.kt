package neyustira.housave.data.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.core.datastore.AppPreferencesDataStore
import neyustira.housave.domain.model.AppPreferences
import neyustira.housave.domain.model.PendingRestoreHousekeeping
import neyustira.housave.domain.repository.PreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    private val dataStore: AppPreferencesDataStore
) : PreferencesRepository {

    override val preferencesFlow: Flow<AppPreferences> = dataStore.preferencesFlow

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.setOnboardingCompleted(completed)
    }

    override suspend fun setLastBackupAt(timestampMs: Long?) {
        dataStore.setLastBackupAt(timestampMs)
    }

    override suspend fun setDefaultReminderDays(days: Int) {
        dataStore.setDefaultReminderDays(days)
    }

    override suspend fun getPendingRestoreHousekeeping(): PendingRestoreHousekeeping? {
        return dataStore.getPendingRestoreHousekeeping()
    }

    override suspend fun setPendingRestoreHousekeeping(info: PendingRestoreHousekeeping?) {
        dataStore.setPendingRestoreHousekeeping(info)
    }
}
