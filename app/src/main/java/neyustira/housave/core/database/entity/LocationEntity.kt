package neyustira.housave.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "locations",
    foreignKeys = [
        ForeignKey(
            entity = LocationEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["parent_id", "deleted_at"], name = "idx_locations_parent_id"),
        Index(value = ["path_ids"], name = "idx_locations_path_ids"),
        Index(value = ["qr_code"], unique = true, name = "idx_locations_qr_code")
    ]
)
data class LocationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "parent_id")
    val parentId: String? = null,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "location_type", defaultValue = "'SPOT'")
    val locationType: String = "SPOT",
    @ColumnInfo(name = "depth", defaultValue = "0")
    val depth: Int = 0,
    @ColumnInfo(name = "path_ids")
    val pathIds: String,
    @ColumnInfo(name = "full_path_name")
    val fullPathName: String,
    @ColumnInfo(name = "icon_name")
    val iconName: String? = null,
    @ColumnInfo(name = "color_hex")
    val colorHex: String? = null,
    @ColumnInfo(name = "photo_path")
    val photoPath: String? = null,
    @ColumnInfo(name = "qr_code")
    val qrCode: String? = null,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    // Reserved for the v2 interactive 2D room canvas so no destructive migration is needed later.
    @ColumnInfo(name = "canvas_x")
    val canvasX: Double? = null,
    @ColumnInfo(name = "canvas_y")
    val canvasY: Double? = null,
    @ColumnInfo(name = "canvas_w")
    val canvasW: Double? = null,
    @ColumnInfo(name = "canvas_h")
    val canvasH: Double? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null
)
