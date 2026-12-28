package neyustira.housave.core.media

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.repository.MediaStorage
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages persisted WebP media files under internal app storage using relative paths
 * (`media/items/{uuid}.webp` and `media/locations/{uuid}.webp`) so ZIP backups stay
 * valid across devices and Android user profiles.
 */
@Singleton
class LocalFileManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) : MediaStorage {

    fun mediaRootDir(): File {
        return File(context.filesDir, MEDIA_DIR_NAME).apply { mkdirs() }
    }

    fun resolveFile(relativePath: String): File {
        val cleaned = relativePath.trimStart('/')
        require(cleaned.startsWith("$MEDIA_DIR_NAME/")) {
            "Media path must stay inside $MEDIA_DIR_NAME/"
        }
        val candidate = File(context.filesDir, cleaned)
        val rootCanonical = mediaRootDir().canonicalPath + File.separator
        val candidateCanonical = candidate.canonicalPath
        // Guard against path traversal (e.g. "../") when loading or restoring backup entries.
        require(candidateCanonical.startsWith(rootCanonical)) {
            "Invalid media path outside storage root"
        }
        return candidate
    }

    fun createTempImageFile(prefix: String = "capture_"): File {
        val tempDir = File(context.cacheDir, TEMP_MEDIA_DIR_NAME).apply { mkdirs() }
        return File(tempDir, "${prefix}${UUID.randomUUID()}.jpg")
    }

    override suspend fun saveItemImage(bytes: ByteArray): AppResult<String> {
        return saveImageBytes(SUBDIR_ITEMS, bytes)
    }

    override suspend fun saveLocationImage(bytes: ByteArray): AppResult<String> {
        return saveImageBytes(SUBDIR_LOCATIONS, bytes)
    }

    override suspend fun deleteFile(relativePath: String): Boolean = withContext(dispatchers.io) {
        if (relativePath.isBlank()) return@withContext false
        try {
            val file = resolveFile(relativePath)
            if (!file.exists()) return@withContext false
            val deleted = file.delete()
            if (!deleted) {
                logger.w(TAG, "Could not delete media file=$relativePath")
            }
            deleted
        } catch (exception: IllegalArgumentException) {
            logger.w(TAG, "Rejected unsafe media delete path", exception)
            false
        }
    }

    override suspend fun deleteFiles(relativePaths: Collection<String>) {
        withContext(dispatchers.io) {
            relativePaths.distinct().forEach { path ->
                deleteFile(path)
            }
        }
    }

    override fun exists(relativePath: String): Boolean {
        if (relativePath.isBlank()) return false
        return try {
            resolveFile(relativePath).exists()
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    override suspend fun clearTempCache() {
        withContext(dispatchers.io) {
            val tempDir = File(context.cacheDir, TEMP_MEDIA_DIR_NAME)
            if (tempDir.exists()) {
                tempDir.deleteRecursively()
                logger.d(TAG, "Cleared temporary camera cache")
            }
        }
    }

    private suspend fun saveImageBytes(
        subDir: String,
        bytes: ByteArray
    ): AppResult<String> = withContext(dispatchers.io) {
        runCatchingCancellable {
            val relativePath = "$MEDIA_DIR_NAME/$subDir/${UUID.randomUUID()}.webp"
            val targetFile = resolveFile(relativePath)
            targetFile.parentFile?.mkdirs()
            FileOutputStream(targetFile).use { output ->
                output.write(bytes)
                output.flush()
            }
            logger.d(TAG, "Saved media file=$relativePath bytes=${bytes.size}")
            relativePath
        }.also { result ->
            if (result is AppResult.Error) {
                logger.e(TAG, "Failed saving media into $subDir", result.throwable)
            }
        }
    }

    companion object {
        const val MEDIA_DIR_NAME = "media"
        const val SUBDIR_ITEMS = "items"
        const val SUBDIR_LOCATIONS = "locations"
        private const val TEMP_MEDIA_DIR_NAME = "camera_temp"
        private const val TAG = "[LocalFileManager]"
    }
}
