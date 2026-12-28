package neyustira.housave.core.media

import android.net.Uri
import neyustira.housave.core.common.AppResult
import neyustira.housave.domain.repository.MediaStorage
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared coordinator for picking, compressing to WebP, storing, and resolving
 * location cover photos so AddEditLocationModal and LocationDetailScreen never
 * duplicate image pipeline code.
 */
@Singleton
class LocationMediaHelper @Inject constructor(
    private val imageCompressor: ImageCompressor,
    private val localFileManager: LocalFileManager,
    private val mediaStorage: MediaStorage
) {
    suspend fun saveLocationPhoto(uri: Uri): AppResult<String> {
        return when (val compressed = imageCompressor.compressUriToBytes(uri)) {
            is AppResult.Success -> mediaStorage.saveLocationImage(compressed.data)
            is AppResult.Error -> compressed
        }
    }

    suspend fun deletePhoto(relativePath: String) {
        mediaStorage.deleteFile(relativePath)
    }

    fun resolveFile(relativePath: String?): File? {
        if (relativePath.isNullOrBlank()) return null
        return try {
            val file = localFileManager.resolveFile(relativePath)
            file.takeIf { it.exists() }
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
