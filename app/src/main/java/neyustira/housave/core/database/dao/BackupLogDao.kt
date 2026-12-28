package neyustira.housave.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import neyustira.housave.core.database.entity.BackupLogEntity

@Dao
interface BackupLogDao {

    @Query("SELECT * FROM backup_logs ORDER BY created_at DESC")
    fun observeAll(): Flow<List<BackupLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: BackupLogEntity)

    @Update
    suspend fun update(log: BackupLogEntity)
}
