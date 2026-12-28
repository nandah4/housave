package neyustira.housave.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import neyustira.housave.core.database.entity.LocationEntity

@Dao
interface LocationDao {

    @Query("SELECT * FROM locations WHERE parent_id IS NULL AND deleted_at IS NULL ORDER BY name ASC")
    fun observeRootLocations(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE parent_id = :parentId AND deleted_at IS NULL ORDER BY name ASC")
    fun observeChildLocations(parentId: String): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE deleted_at IS NULL ORDER BY depth ASC, full_path_name ASC")
    fun observeAllLocations(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE id = :id AND deleted_at IS NULL LIMIT 1")
    fun observeById(id: String): Flow<LocationEntity?>

    @Query("SELECT * FROM locations WHERE id = :id AND deleted_at IS NULL LIMIT 1")
    suspend fun getById(id: String): LocationEntity?

    @Query("SELECT * FROM locations WHERE qr_code = :qrCode AND deleted_at IS NULL LIMIT 1")
    suspend fun getByQrCode(qrCode: String): LocationEntity?

    @Query(
        """
        SELECT * FROM locations
        WHERE (path_ids = :pathPrefix OR path_ids LIKE :childPrefixPattern ESCAPE '\')
          AND deleted_at IS NULL
        ORDER BY depth ASC, full_path_name ASC
        """
    )
    suspend fun getDescendantsByPathPrefix(
        pathPrefix: String,
        childPrefixPattern: String
    ): List<LocationEntity>

    @Query(
        """
        SELECT photo_path FROM locations
        WHERE photo_path IS NOT NULL
          AND photo_path != ''
          AND (path_ids = :pathPrefix OR path_ids LIKE :childPrefixPattern ESCAPE '\')
        """
    )
    suspend fun getLocationPhotoPathsInTree(
        pathPrefix: String,
        childPrefixPattern: String
    ): List<String>

    @Query(
        """
        SELECT * FROM locations
        WHERE deleted_at IS NULL
          AND (name LIKE :pattern ESCAPE '\' OR full_path_name LIKE :pattern ESCAPE '\')
        ORDER BY depth ASC, full_path_name ASC
        """
    )
    suspend fun searchLocations(pattern: String): List<LocationEntity>

    // Use @Upsert instead of REPLACE so SQLite updates in place without firing
    // ON DELETE CASCADE on child locations and items.
    @Upsert
    suspend fun upsert(location: LocationEntity)

    @Upsert
    suspend fun upsertAll(locations: List<LocationEntity>)

    @Query("SELECT COUNT(*) FROM locations WHERE deleted_at IS NULL")
    suspend fun countActiveLocations(): Int

    @Query("SELECT COUNT(*) FROM locations WHERE parent_id = :parentId AND deleted_at IS NULL")
    suspend fun countChildren(parentId: String): Int

    @Query("SELECT COUNT(*) FROM locations WHERE path_ids LIKE :childPrefixPattern ESCAPE '\\' AND deleted_at IS NULL")
    suspend fun countDescendantsByPathPrefix(childPrefixPattern: String): Int

    @Query("DELETE FROM locations WHERE id = :id")
    suspend fun hardDeleteById(id: String)

    @Query("DELETE FROM locations WHERE path_ids = :pathPrefix OR path_ids LIKE :childPrefixPattern ESCAPE '\\'")
    suspend fun hardDeleteByPathPrefix(
        pathPrefix: String,
        childPrefixPattern: String
    )
}
