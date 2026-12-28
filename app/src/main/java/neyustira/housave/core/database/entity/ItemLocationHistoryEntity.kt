package neyustira.housave.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "item_location_histories",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.CASCADE
        ),
        // SET_NULL preserves move history snapshots for surviving items even when
        // an older location is permanently deleted.
        ForeignKey(
            entity = LocationEntity::class,
            parentColumns = ["id"],
            childColumns = ["from_location_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = LocationEntity::class,
            parentColumns = ["id"],
            childColumns = ["to_location_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["item_id"], name = "idx_history_item_id"),
        Index(value = ["from_location_id"], name = "idx_history_from_location"),
        Index(value = ["to_location_id"], name = "idx_history_to_location")
    ]
)
data class ItemLocationHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "item_id")
    val itemId: String,
    @ColumnInfo(name = "from_location_id")
    val fromLocationId: String? = null,
    @ColumnInfo(name = "to_location_id")
    val toLocationId: String? = null,
    @ColumnInfo(name = "from_location_snapshot")
    val fromLocationSnapshot: String? = null,
    @ColumnInfo(name = "to_location_snapshot")
    val toLocationSnapshot: String,
    @ColumnInfo(name = "move_note")
    val moveNote: String? = null,
    @ColumnInfo(name = "moved_at")
    val movedAt: Long
)
