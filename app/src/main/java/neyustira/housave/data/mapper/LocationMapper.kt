package neyustira.housave.data.mapper

import neyustira.housave.core.database.entity.LocationEntity
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType

fun LocationEntity.toDomain(): Location = Location(
    id = id,
    parentId = parentId,
    name = name,
    locationType = enumValueOrDefault(locationType, LocationType.SPOT),
    depth = depth,
    pathIds = pathIds,
    fullPathName = fullPathName,
    iconName = iconName,
    colorHex = colorHex,
    photoPath = photoPath,
    qrCode = qrCode,
    notes = notes,
    canvasX = canvasX,
    canvasY = canvasY,
    canvasW = canvasW,
    canvasH = canvasH,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun Location.toEntity(): LocationEntity = LocationEntity(
    id = id,
    parentId = parentId,
    name = name,
    locationType = locationType.name,
    depth = depth,
    pathIds = pathIds,
    fullPathName = fullPathName,
    iconName = iconName,
    colorHex = colorHex,
    photoPath = photoPath,
    qrCode = qrCode,
    notes = notes,
    canvasX = canvasX,
    canvasY = canvasY,
    canvasW = canvasW,
    canvasH = canvasH,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

internal inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, fallback: T): T {
    if (raw.isNullOrBlank()) return fallback
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
}
