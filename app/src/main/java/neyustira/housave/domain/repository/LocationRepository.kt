package neyustira.housave.domain.repository

import kotlinx.coroutines.flow.Flow
import neyustira.housave.domain.model.Location

interface LocationRepository {
    fun observeRootLocations(): Flow<List<Location>>
    fun observeChildLocations(parentId: String): Flow<List<Location>>
    fun observeAllLocations(): Flow<List<Location>>
    fun observeLocationById(id: String): Flow<Location?>
    suspend fun getLocationById(id: String): Location?
    suspend fun getLocationByQrCode(qrCode: String): Location?
    suspend fun getDescendantsByPathPrefix(pathPrefix: String): List<Location>
    suspend fun getLocationPhotoPathsInTree(pathPrefix: String): List<String>
    suspend fun searchLocations(query: String): List<Location>
    suspend fun upsertLocation(location: Location)
    suspend fun upsertLocations(locations: List<Location>)
    suspend fun countActiveLocations(): Int
    suspend fun countChildLocations(parentId: String): Int
    suspend fun countDescendantsByPathPrefix(pathPrefix: String): Int
    suspend fun hardDeleteLocation(id: String)
    suspend fun hardDeleteByPathPrefix(pathPrefix: String)
}
