package neyustira.housave.domain.repository

import neyustira.housave.core.common.AppResult

/**
 * Pure-Kotlin contract for internal media storage. Returned paths are always
 * relative to the app media directory (e.g. media/items/{uuid}.webp).
 */
interface MediaStorage {
    suspend fun saveItemImage(bytes: ByteArray): AppResult<String>
    suspend fun saveLocationImage(bytes: ByteArray): AppResult<String>
    suspend fun deleteFile(relativePath: String): Boolean
    suspend fun deleteFiles(relativePaths: Collection<String>)
    fun exists(relativePath: String): Boolean
    suspend fun clearTempCache()
}
