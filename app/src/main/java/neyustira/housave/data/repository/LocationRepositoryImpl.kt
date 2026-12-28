package neyustira.housave.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.database.dao.ItemDao
import neyustira.housave.core.database.dao.LocationDao
import neyustira.housave.core.database.dao.SqlLikeUtils
import neyustira.housave.data.mapper.toDomain
import neyustira.housave.data.mapper.toEntity
import neyustira.housave.domain.model.Location
import neyustira.housave.domain.repository.LocationRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationRepositoryImpl @Inject constructor(
    private val locationDao: LocationDao,
    private val itemDao: ItemDao,
    private val ftsSyncHelper: ItemFtsSyncHelper,
    private val dispatchers: DispatcherProvider
) : LocationRepository {

    override fun observeRootLocations(): Flow<List<Location>> =
        locationDao.observeRootLocations()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeChildLocations(parentId: String): Flow<List<Location>> =
        locationDao.observeChildLocations(parentId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeAllLocations(): Flow<List<Location>> =
        locationDao.observeAllLocations()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeLocationById(id: String): Flow<Location?> =
        locationDao.observeById(id)
            .map { it?.toDomain() }
            .flowOn(dispatchers.io)

    override suspend fun getLocationById(id: String): Location? = withContext(dispatchers.io) {
        locationDao.getById(id)?.toDomain()
    }

    override suspend fun getLocationByQrCode(qrCode: String): Location? =
        withContext(dispatchers.io) {
            locationDao.getByQrCode(qrCode)?.toDomain()
        }

    override suspend fun getDescendantsByPathPrefix(pathPrefix: String): List<Location> =
        withContext(dispatchers.io) {
            locationDao.getDescendantsByPathPrefix(
                pathPrefix = pathPrefix,
                childPrefixPattern = SqlLikeUtils.childPathLikePattern(pathPrefix)
            ).map { it.toDomain() }
        }

    override suspend fun getLocationPhotoPathsInTree(pathPrefix: String): List<String> =
        withContext(dispatchers.io) {
            locationDao.getLocationPhotoPathsInTree(
                pathPrefix = pathPrefix,
                childPrefixPattern = SqlLikeUtils.childPathLikePattern(pathPrefix)
            )
        }

    override suspend fun searchLocations(query: String): List<Location> =
        withContext(dispatchers.io) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext emptyList()
            locationDao.searchLocations(SqlLikeUtils.containsLikePattern(trimmed))
                .map { it.toDomain() }
        }

    override suspend fun upsertLocation(location: Location) {
        withContext(dispatchers.io) {
            locationDao.upsert(location.toEntity())
            val affectedItemIds = itemDao.getItemIdsInLocationTree(
                pathPrefix = location.pathIds,
                childPrefixPattern = SqlLikeUtils.childPathLikePattern(location.pathIds)
            )
            ftsSyncHelper.syncItems(affectedItemIds)
        }
    }

    override suspend fun upsertLocations(locations: List<Location>) {
        if (locations.isEmpty()) return
        withContext(dispatchers.io) {
            locationDao.upsertAll(locations.map { it.toEntity() })
            // Query affected items only for subtree roots in this batch to avoid
            // scanning nested descendants repeatedly.
            val batchIds = locations.mapTo(mutableSetOf()) { it.id }
            val subtreeRoots = locations.filter { it.parentId == null || it.parentId !in batchIds }
            val affectedItemIds = subtreeRoots.flatMap { loc ->
                itemDao.getItemIdsInLocationTree(
                    pathPrefix = loc.pathIds,
                    childPrefixPattern = SqlLikeUtils.childPathLikePattern(loc.pathIds)
                )
            }
            ftsSyncHelper.syncItems(affectedItemIds)
        }
    }

    override suspend fun countActiveLocations(): Int = withContext(dispatchers.io) {
        locationDao.countActiveLocations()
    }

    override suspend fun countChildLocations(parentId: String): Int = withContext(dispatchers.io) {
        locationDao.countChildren(parentId)
    }

    override suspend fun countDescendantsByPathPrefix(pathPrefix: String): Int =
        withContext(dispatchers.io) {
            locationDao.countDescendantsByPathPrefix(
                childPrefixPattern = SqlLikeUtils.childPathLikePattern(pathPrefix)
            )
        }

    override suspend fun hardDeleteLocation(id: String) {
        withContext(dispatchers.io) {
            val existing = locationDao.getById(id)
            val affectedItemIds = if (existing != null) {
                itemDao.getItemIdsInLocationTree(
                    pathPrefix = existing.pathIds,
                    childPrefixPattern = SqlLikeUtils.childPathLikePattern(existing.pathIds)
                )
            } else {
                emptyList()
            }
            locationDao.hardDeleteById(id)
            ftsSyncHelper.removeItems(affectedItemIds)
        }
    }

    override suspend fun hardDeleteByPathPrefix(pathPrefix: String) {
        withContext(dispatchers.io) {
            val pattern = SqlLikeUtils.childPathLikePattern(pathPrefix)
            val affectedItemIds = itemDao.getItemIdsInLocationTree(pathPrefix, pattern)
            locationDao.hardDeleteByPathPrefix(pathPrefix, pattern)
            ftsSyncHelper.removeItems(affectedItemIds)
        }
    }
}
