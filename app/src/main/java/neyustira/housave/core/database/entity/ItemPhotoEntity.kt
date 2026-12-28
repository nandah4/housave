package neyustira.housave.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "item_photos",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["item_id"], name = "idx_item_photos_item_id")
    ]
)
data class ItemPhotoEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "item_id")
    val itemId: String,
    @ColumnInfo(name = "file_path")
    val filePath: String,
    @ColumnInfo(name = "photo_type", defaultValue = "'ITEM'")
    val photoType: String = "ITEM",
    @ColumnInfo(name = "is_primary", defaultValue = "0")
    val isPrimary: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
