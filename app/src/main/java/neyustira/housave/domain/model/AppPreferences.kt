package neyustira.housave.domain.model

data class AppPreferences(
    val isOnboardingCompleted: Boolean = false,
    val lastBackupAt: Long? = null,
    val defaultReminderDays: Int = DEFAULT_REMINDER_DAYS
) {
    companion object {
        const val DEFAULT_REMINDER_DAYS = 7
    }
}
