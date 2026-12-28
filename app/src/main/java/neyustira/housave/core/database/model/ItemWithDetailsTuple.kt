package neyustira.housave.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import neyustira.housave.core.database.entity.ItemEntity

/**
 * Joined projection returned by item list and detail queries so the UI receives
 * breadcrumb and category metadata without N+1 database lookups.
 */
data class ItemWithDetailsTuple(
    @Embedded val item: ItemEntity,
    @ColumnInfo(name = "location_name") val locationName: String,
    @ColumnInfo(name = "location_full_path") val locationFullPath: String,
    @ColumnInfo(name = "location_path_ids") val locationPathIds: String,
    @ColumnInfo(name = "location_color_hex") val locationColorHex: String?,
    @ColumnInfo(name = "location_icon_name") val locationIconName: String?,
    @ColumnInfo(name = "category_name") val categoryName: String?,
    @ColumnInfo(name = "category_icon_name") val categoryIconName: String?,
    @ColumnInfo(name = "category_color_hex") val categoryColorHex: String?
)
