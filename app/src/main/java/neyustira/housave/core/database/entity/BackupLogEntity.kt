package neyustira.housave.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "backup_logs")
data class BackupLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "provider")
    val provider: String,
    @ColumnInfo(name = "action_type")
    val actionType: String,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "remote_file_id")
    val remoteFileId: String? = null,
    @ColumnInfo(name = "size_bytes", defaultValue = "0")
    val sizeBytes: Long = 0,
    @ColumnInfo(name = "item_count", defaultValue = "0")
    val itemCount: Int = 0,
    @ColumnInfo(name = "error_message")
    val errorMessage: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
