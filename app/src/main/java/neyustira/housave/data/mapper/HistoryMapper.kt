package neyustira.housave.data.mapper

import neyustira.housave.core.database.entity.ItemLocationHistoryEntity
import neyustira.housave.domain.model.LocationHistory

fun ItemLocationHistoryEntity.toDomain(): LocationHistory = LocationHistory(
    id = id,
    itemId = itemId,
    fromLocationId = fromLocationId,
    toLocationId = toLocationId,
    fromLocationSnapshot = fromLocationSnapshot,
    toLocationSnapshot = toLocationSnapshot,
    moveNote = moveNote,
    movedAt = movedAt
)

fun LocationHistory.toEntity(): ItemLocationHistoryEntity = ItemLocationHistoryEntity(
    id = id,
    itemId = itemId,
    fromLocationId = fromLocationId,
    toLocationId = toLocationId,
    fromLocationSnapshot = fromLocationSnapshot,
    toLocationSnapshot = toLocationSnapshot,
    moveNote = moveNote,
    movedAt = movedAt
)
