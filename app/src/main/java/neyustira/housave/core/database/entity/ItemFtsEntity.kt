package neyustira.housave.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4

/**
 * Standalone FTS4 index synced explicitly by repositories whenever items,
 * locations, or categories change. This lets global search match joined fields
 * (location breadcrumb and category name) in a single fast FTS lookup.
 */
@Fts4(notIndexed = ["item_id"])
@Entity(tableName = "items_fts")
data class ItemFtsEntity(
    @ColumnInfo(name = "item_id")
    val itemId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "location_path")
    val locationPath: String,
    @ColumnInfo(name = "category_name")
    val categoryName: String
)
