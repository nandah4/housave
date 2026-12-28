package neyustira.housave.data.mapper

import neyustira.housave.core.database.entity.ItemEntity
import neyustira.housave.core.database.entity.ItemPhotoEntity
import neyustira.housave.core.database.model.ItemWithDetailsTuple
import neyustira.housave.domain.model.Item
import neyustira.housave.domain.model.ItemPhoto
import neyustira.housave.domain.model.ItemWithDetails
import neyustira.housave.domain.model.PhotoType

fun ItemEntity.toDomain(): Item = Item(
    id = id,
    locationId = locationId,
    categoryId = categoryId,
    name = name,
    description = description,
    coverPhotoPath = coverPhotoPath,
    quantity = quantity,
    minQuantity = minQuantity,
    unit = unit,
    isConsumable = isConsumable,
    isPinned = isPinned,
    pinnedAt = pinnedAt,
    purchaseDate = purchaseDate,
    expiryDate = expiryDate,
    qrCode = qrCode,
    externalBarcode = externalBarcode,
    lastMovedAt = lastMovedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun Item.toEntity(): ItemEntity = ItemEntity(
    id = id,
    locationId = locationId,
    categoryId = categoryId,
    name = name,
    description = description,
    coverPhotoPath = coverPhotoPath,
    quantity = quantity,
    minQuantity = minQuantity,
    unit = unit,
    isConsumable = isConsumable,
    isPinned = isPinned,
    pinnedAt = pinnedAt,
    purchaseDate = purchaseDate,
    expiryDate = expiryDate,
    qrCode = qrCode,
    externalBarcode = externalBarcode,
    lastMovedAt = lastMovedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt
)

fun ItemPhotoEntity.toDomain(): ItemPhoto = ItemPhoto(
    id = id,
    itemId = itemId,
    filePath = filePath,
    photoType = enumValueOrDefault(photoType, PhotoType.ITEM),
    isPrimary = isPrimary,
    createdAt = createdAt
)

fun ItemPhoto.toEntity(): ItemPhotoEntity = ItemPhotoEntity(
    id = id,
    itemId = itemId,
    filePath = filePath,
    photoType = photoType.name,
    isPrimary = isPrimary,
    createdAt = createdAt
)

fun ItemWithDetailsTuple.toDomain(): ItemWithDetails = ItemWithDetails(
    item = item.toDomain(),
    locationName = locationName,
    locationFullPath = locationFullPath,
    locationPathIds = locationPathIds,
    locationColorHex = locationColorHex,
    locationIconName = locationIconName,
    categoryName = categoryName,
    categoryIconName = categoryIconName,
    categoryColorHex = categoryColorHex
)
