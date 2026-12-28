package neyustira.housave.domain.model

enum class PhotoType {
    ITEM,
    CONTEXT
}

data class ItemPhoto(
    val id: String,
    val itemId: String,
    val filePath: String,
    val photoType: PhotoType = PhotoType.ITEM,
    val isPrimary: Boolean = false,
    val createdAt: Long
)

/**
 * Core household item record. Media paths are always stored relative to the app's
 * media root (for example media/items/{uuid}.webp) so backup restores stay portable.
 */
data class Item(
    val id: String,
    val locationId: String,
    val categoryId: String? = null,
    val name: String,
    val description: String? = null,
    val coverPhotoPath: String? = null,
    val quantity: Int = 1,
    val minQuantity: Int? = null,
    val unit: String? = null,
    val isConsumable: Boolean = false,
    val isPinned: Boolean = false,
    val pinnedAt: Long? = null,
    val purchaseDate: Long? = null,
    val expiryDate: Long? = null,
    val qrCode: String? = null,
    val externalBarcode: String? = null,
    val lastMovedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

data class ItemWithDetails(
    val item: Item,
    val locationName: String,
    val locationFullPath: String,
    val locationPathIds: String,
    val locationColorHex: String? = null,
    val locationIconName: String? = null,
    val categoryName: String? = null,
    val categoryIconName: String? = null,
    val categoryColorHex: String? = null
)
