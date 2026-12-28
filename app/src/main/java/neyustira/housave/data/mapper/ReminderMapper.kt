package neyustira.housave.data.mapper

import neyustira.housave.core.database.entity.ItemReminderEntity
import neyustira.housave.domain.model.ItemReminder
import neyustira.housave.domain.model.ReminderType

fun ItemReminderEntity.toDomain(): ItemReminder = ItemReminder(
    id = id,
    itemId = itemId,
    reminderType = enumValueOrDefault(reminderType, ReminderType.EXPIRY),
    triggerAt = triggerAt,
    daysBefore = daysBefore,
    workRequestId = workRequestId,
    isEnabled = isEnabled,
    isTriggered = isTriggered,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun ItemReminder.toEntity(): ItemReminderEntity = ItemReminderEntity(
    id = id,
    itemId = itemId,
    reminderType = reminderType.name,
    triggerAt = triggerAt,
    daysBefore = daysBefore,
    workRequestId = workRequestId,
    isEnabled = isEnabled,
    isTriggered = isTriggered,
    createdAt = createdAt,
    updatedAt = updatedAt
)
