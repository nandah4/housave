package neyustira.housave.core.media

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import neyustira.housave.core.common.AppResult
import neyustira.housave.domain.repository.MediaStorage
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class CameraCaptureTarget(
    val file: File,
    val contentUri: Uri
)

/**
 * Shared coordinator for capturing, picking, compressing to WebP, storing, and resolving
 * item photos under relative `media/items/{uuid}.webp` paths.
 */
@Singleton
class ItemMediaHelper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val imageCompressor: ImageCompressor,
    private val localFileManager: LocalFileManager,
    private val mediaStorage: MediaStorage
) {
    suspend fun saveItemPhoto(uri: Uri): AppResult<String> {
        return when (val compressed = imageCompressor.compressUriToBytes(uri)) {
            is AppResult.Success -> mediaStorage.saveItemImage(compressed.data)
            is AppResult.Error -> compressed
        }
    }

    suspend fun saveItemPhotoFromFile(file: File): AppResult<String> {
        return when (val compressed = imageCompressor.compressFileToBytes(file)) {
            is AppResult.Success -> mediaStorage.saveItemImage(compressed.data)
            is AppResult.Error -> compressed
        }
    }

    suspend fun deletePhoto(relativePath: String) {
        mediaStorage.deleteFile(relativePath)
    }

    suspend fun deletePhotos(relativePaths: Collection<String>) {
        if (relativePaths.isEmpty()) return
        mediaStorage.deleteFiles(relativePaths)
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

    fun createCameraCaptureTarget(): CameraCaptureTarget {
        val tempFile = localFileManager.createTempImageFile(prefix = "item_")
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, tempFile)
        return CameraCaptureTarget(file = tempFile, contentUri = contentUri)
    }

    fun deleteTempFile(file: File?) {
        if (file != null && file.exists()) {
            file.delete()
        }
    }
}
