package neyustira.housave.domain.model

enum class ReminderType {
    EXPIRY,
    WARRANTY,
    TAX_RENEWAL,
    CUSTOM
}

data class ItemReminder(
    val id: String,
    val itemId: String,
    val reminderType: ReminderType = ReminderType.EXPIRY,
    val triggerAt: Long,
    val daysBefore: Int = 7,
    val workRequestId: String? = null,
    val isEnabled: Boolean = true,
    val isTriggered: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)
