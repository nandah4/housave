package neyustira.housave.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = LocationEntity::class,
            parentColumns = ["id"],
            childColumns = ["location_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["location_id", "deleted_at"], name = "idx_items_location_deleted"),
        Index(value = ["category_id"], name = "idx_items_category_id"),
        Index(value = ["is_pinned", "pinned_at"], name = "idx_items_pinned"),
        Index(value = ["expiry_date", "deleted_at"], name = "idx_items_expiry"),
        Index(value = ["external_barcode"], name = "idx_items_barcode"),
        Index(value = ["qr_code"], unique = true, name = "idx_items_qr_code")
    ]
)
data class ItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "location_id")
    val locationId: String,
    @ColumnInfo(name = "category_id")
    val categoryId: String? = null,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "description")
    val description: String? = null,
    // Denormalized from item_photos so list cards and the Home widget avoid extra joins.
    @ColumnInfo(name = "cover_photo_path")
    val coverPhotoPath: String? = null,
    @ColumnInfo(name = "quantity", defaultValue = "1")
    val quantity: Int = 1,
    @ColumnInfo(name = "min_quantity")
    val minQuantity: Int? = null,
    @ColumnInfo(name = "unit")
    val unit: String? = null,
    @ColumnInfo(name = "is_consumable", defaultValue = "0")
    val isConsumable: Boolean = false,
    @ColumnInfo(name = "is_pinned", defaultValue = "0")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "pinned_at")
    val pinnedAt: Long? = null,
    @ColumnInfo(name = "purchase_date")
    val purchaseDate: Long? = null,
    @ColumnInfo(name = "expiry_date")
    val expiryDate: Long? = null,
    // Reserved for v1.1 item QR labels and retail barcode lookup.
    @ColumnInfo(name = "qr_code")
    val qrCode: String? = null,
    @ColumnInfo(name = "external_barcode")
    val externalBarcode: String? = null,
    @ColumnInfo(name = "last_moved_at")
    val lastMovedAt: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null
)
