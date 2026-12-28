package neyustira.housave.core.database

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import neyustira.housave.core.database.dao.BackupLogDao
import neyustira.housave.core.database.dao.CategoryDao
import neyustira.housave.core.database.dao.HistoryDao
import neyustira.housave.core.database.dao.ItemDao
import neyustira.housave.core.database.dao.ItemFtsDao
import neyustira.housave.core.database.dao.ItemPhotoDao
import neyustira.housave.core.database.dao.LocationDao
import neyustira.housave.core.database.dao.ReminderDao
import neyustira.housave.core.database.entity.BackupLogEntity
import neyustira.housave.core.database.entity.CategoryEntity
import neyustira.housave.core.database.entity.ItemEntity
import neyustira.housave.core.database.entity.ItemFtsEntity
import neyustira.housave.core.database.entity.ItemLocationHistoryEntity
import neyustira.housave.core.database.entity.ItemPhotoEntity
import neyustira.housave.core.database.entity.ItemReminderEntity
import neyustira.housave.core.database.entity.LocationEntity

@Database(
    entities = [
        LocationEntity::class,
        CategoryEntity::class,
        ItemEntity::class,
        ItemPhotoEntity::class,
        ItemLocationHistoryEntity::class,
        ItemReminderEntity::class,
        BackupLogEntity::class,
        ItemFtsEntity::class
    ],
    version = AppDatabase.DATABASE_VERSION,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun locationDao(): LocationDao
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao
    abstract fun itemPhotoDao(): ItemPhotoDao
    abstract fun historyDao(): HistoryDao
    abstract fun reminderDao(): ReminderDao
    abstract fun backupLogDao(): BackupLogDao
    abstract fun itemFtsDao(): ItemFtsDao

    class SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            val now = System.currentTimeMillis()
            db.beginTransaction()
            try {
                // Seed defaults synchronously inside onCreate so the first query
                // after install already sees built-in categories without a race condition.
                DefaultCategories.SEED.forEach { category ->
                    val values = ContentValues().apply {
                        put("id", category.id)
                        put("name", category.name)
                        put("icon_name", category.iconName)
                        put("color_hex", category.colorHex)
                        put("is_default", if (category.isDefault) 1 else 0)
                        put("sort_order", category.sortOrder)
                        put("created_at", now)
                        put("updated_at", now)
                    }
                    db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, values)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    companion object {
        const val DATABASE_NAME = "housave.db"
        const val DATABASE_VERSION = 1
    }
}
