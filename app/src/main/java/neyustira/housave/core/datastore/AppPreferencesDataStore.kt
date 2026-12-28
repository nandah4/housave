package neyustira.housave.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.AppPreferences
import neyustira.housave.domain.model.PendingRestoreHousekeeping
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.housavePreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "housave_prefs"
)

@Singleton
class AppPreferencesDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val logger: AppLogger
) {
    private object Keys {
        val IS_ONBOARDING_COMPLETED = booleanPreferencesKey("is_onboarding_completed")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val DEFAULT_REMINDER_DAYS = intPreferencesKey("default_reminder_days")
        val PENDING_RESTORE_FLAG = booleanPreferencesKey("pending_restore_rebuild_fts_and_reschedule")
        val PENDING_RESTORE_FILE_NAME = stringPreferencesKey("pending_restore_file_name")
        val PENDING_RESTORE_SIZE_BYTES = longPreferencesKey("pending_restore_size_bytes")
        val PENDING_RESTORE_ITEM_COUNT = intPreferencesKey("pending_restore_item_count")
        val PENDING_RESTORE_AT = longPreferencesKey("pending_restore_at")
    }

    val preferencesFlow: Flow<AppPreferences> = context.housavePreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                logger.w(TAG, "Failed reading preferences; falling back to defaults", exception)
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppPreferences(
                isOnboardingCompleted = prefs[Keys.IS_ONBOARDING_COMPLETED] ?: false,
                lastBackupAt = prefs[Keys.LAST_BACKUP_AT],
                defaultReminderDays = prefs[Keys.DEFAULT_REMINDER_DAYS]
                    ?: AppPreferences.DEFAULT_REMINDER_DAYS
            )
        }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.housavePreferencesDataStore.edit { prefs ->
            prefs[Keys.IS_ONBOARDING_COMPLETED] = completed
        }
        logger.i(TAG, "Updated is_onboarding_completed=$completed")
    }

    suspend fun setLastBackupAt(timestampMs: Long?) {
        context.housavePreferencesDataStore.edit { prefs ->
            if (timestampMs == null) {
                prefs.remove(Keys.LAST_BACKUP_AT)
            } else {
                prefs[Keys.LAST_BACKUP_AT] = timestampMs
            }
        }
        logger.d(TAG, "Updated last_backup_at=${timestampMs != null}")
    }

    suspend fun setDefaultReminderDays(days: Int) {
        val safeDays = days.coerceAtLeast(0)
        context.housavePreferencesDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_REMINDER_DAYS] = safeDays
        }
        logger.i(TAG, "Updated default_reminder_days=$safeDays")
    }

    suspend fun getPendingRestoreHousekeeping(): PendingRestoreHousekeeping? {
        val prefs = context.housavePreferencesDataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    logger.w(TAG, "Failed reading pending restore state", exception)
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .first()
        if (prefs[Keys.PENDING_RESTORE_FLAG] != true) return null
        return PendingRestoreHousekeeping(
            fileName = prefs[Keys.PENDING_RESTORE_FILE_NAME] ?: DEFAULT_RESTORE_FILE_NAME,
            sizeBytes = prefs[Keys.PENDING_RESTORE_SIZE_BYTES] ?: 0L,
            itemCount = prefs[Keys.PENDING_RESTORE_ITEM_COUNT] ?: 0,
            restoredAt = prefs[Keys.PENDING_RESTORE_AT] ?: System.currentTimeMillis()
        )
    }

    suspend fun setPendingRestoreHousekeeping(info: PendingRestoreHousekeeping?) {
        context.housavePreferencesDataStore.edit { prefs ->
            if (info == null) {
                prefs.remove(Keys.PENDING_RESTORE_FLAG)
                prefs.remove(Keys.PENDING_RESTORE_FILE_NAME)
                prefs.remove(Keys.PENDING_RESTORE_SIZE_BYTES)
                prefs.remove(Keys.PENDING_RESTORE_ITEM_COUNT)
                prefs.remove(Keys.PENDING_RESTORE_AT)
            } else {
                prefs[Keys.PENDING_RESTORE_FLAG] = true
                prefs[Keys.PENDING_RESTORE_FILE_NAME] = info.fileName
                prefs[Keys.PENDING_RESTORE_SIZE_BYTES] = info.sizeBytes
                prefs[Keys.PENDING_RESTORE_ITEM_COUNT] = info.itemCount
                prefs[Keys.PENDING_RESTORE_AT] = info.restoredAt
            }
        }
        logger.i(TAG, "Updated pending_restore_flag=${info != null}")
    }

    private companion object {
        const val TAG = "[AppPreferences]"
        const val DEFAULT_RESTORE_FILE_NAME = "housave-backup.zip"
    }
}
