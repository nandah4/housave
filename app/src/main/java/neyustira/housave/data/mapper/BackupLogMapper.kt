package neyustira.housave.data.mapper

import neyustira.housave.core.database.entity.BackupLogEntity
import neyustira.housave.domain.model.BackupActionType
import neyustira.housave.domain.model.BackupLog
import neyustira.housave.domain.model.BackupProvider
import neyustira.housave.domain.model.BackupStatus

fun BackupLogEntity.toDomain(): BackupLog = BackupLog(
    id = id,
    provider = enumValueOrDefault(provider, BackupProvider.LOCAL_ZIP),
    actionType = enumValueOrDefault(actionType, BackupActionType.BACKUP),
    status = enumValueOrDefault(status, BackupStatus.FAILED),
    fileName = fileName,
    remoteFileId = remoteFileId,
    sizeBytes = sizeBytes,
    itemCount = itemCount,
    errorMessage = errorMessage,
    createdAt = createdAt
)

fun BackupLog.toEntity(): BackupLogEntity = BackupLogEntity(
    id = id,
    provider = provider.name,
    actionType = actionType.name,
    status = status.name,
    fileName = fileName,
    remoteFileId = remoteFileId,
    sizeBytes = sizeBytes,
    itemCount = itemCount,
    errorMessage = errorMessage,
    createdAt = createdAt
)
