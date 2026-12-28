package neyustira.housave.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.AppPreferences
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

    private companion object {
        const val TAG = "[AppPreferences]"
    }
}
