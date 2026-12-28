package neyustira.housave.domain.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.domain.model.AppPreferences
import neyustira.housave.domain.model.PendingRestoreHousekeeping

interface PreferencesRepository {
    val preferencesFlow: Flow<AppPreferences>
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setLastBackupAt(timestampMs: Long?)
    suspend fun setDefaultReminderDays(days: Int)
    suspend fun getPendingRestoreHousekeeping(): PendingRestoreHousekeeping?
    suspend fun setPendingRestoreHousekeeping(info: PendingRestoreHousekeeping?)
}
