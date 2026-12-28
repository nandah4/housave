package neyustira.housave.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Downscales and compresses camera/gallery photos to WebP while preserving EXIF orientation.
 * Keeping photos at <= 1080px keeps local ZIP backups compact and scrolling smooth.
 */
@Singleton
class ImageCompressor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) {
    suspend fun compressUriToBytes(
        uri: Uri,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        quality: Int = DEFAULT_WEBP_QUALITY
    ): AppResult<ByteArray> = withContext(dispatchers.io) {
        runCatchingCancellable {
            compressInternal(
                openStream = {
                    context.contentResolver.openInputStream(uri)
                        ?: error("Unable to open image stream for URI")
                },
                maxDimensionPx = maxDimensionPx,
                quality = quality
            )
        }.also { result ->
            if (result is AppResult.Error) {
                logger.e(TAG, "Failed to compress image from URI", result.throwable)
            }
        }
    }

    suspend fun compressFileToBytes(
        file: File,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        quality: Int = DEFAULT_WEBP_QUALITY
    ): AppResult<ByteArray> = withContext(dispatchers.io) {
        runCatchingCancellable {
            compressInternal(
                openStream = { FileInputStream(file) },
                maxDimensionPx = maxDimensionPx,
                quality = quality
            )
        }.also { result ->
            if (result is AppResult.Error) {
                logger.e(TAG, "Failed to compress image file=${file.name}", result.throwable)
            }
        }
    }

    suspend fun compressUriToFile(
        uri: Uri,
        destinationFile: File,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        quality: Int = DEFAULT_WEBP_QUALITY
    ): AppResult<File> = withContext(dispatchers.io) {
        runCatchingCancellable {
            val bytes = compressInternal(
                openStream = {
                    context.contentResolver.openInputStream(uri)
                        ?: error("Unable to open image stream for URI")
                },
                maxDimensionPx = maxDimensionPx,
                quality = quality
            )
            destinationFile.parentFile?.mkdirs()
            FileOutputStream(destinationFile).use { output ->
                output.write(bytes)
                output.flush()
            }
            destinationFile
        }.also { result ->
            if (result is AppResult.Error) {
                logger.e(TAG, "Failed to write compressed image to ${destinationFile.name}", result.throwable)
            }
        }
    }

    private fun compressInternal(
        openStream: () -> InputStream,
        maxDimensionPx: Int,
        quality: Int
    ): ByteArray {
        val orientation = readExifOrientation(openStream)

        // Pass 1: decode bounds only so large camera images don't exhaust app memory.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream().use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "Image bounds could not be decoded"
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        }
        val sampledBitmap = openStream().use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("Failed to decode bitmap")

        var workingBitmap: Bitmap = sampledBitmap
        try {
            val orientedBitmap = applyExifOrientation(workingBitmap, orientation)
            if (orientedBitmap !== workingBitmap) {
                workingBitmap.recycle()
                workingBitmap = orientedBitmap
            }

            val scaledBitmap = scaleDownIfNeeded(workingBitmap, maxDimensionPx)
            if (scaledBitmap !== workingBitmap) {
                workingBitmap.recycle()
                workingBitmap = scaledBitmap
            }

            val outputStream = ByteArrayOutputStream()
            val format = webpCompressFormat()
            val compressed = workingBitmap.compress(format, quality.coerceIn(1, 100), outputStream)
            check(compressed) { "Bitmap WebP compression returned false" }
            val result = outputStream.toByteArray()
            logger.d(
                TAG,
                "Compressed image to ${workingBitmap.width}x${workingBitmap.height}, bytes=${result.size}"
            )
            return result
        } finally {
            workingBitmap.recycle()
        }
    }

    private fun readExifOrientation(openStream: () -> InputStream): Int {
        return try {
            openStream().use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        } catch (_: Exception) {
            // Some gallery providers (e.g. PNG/WebP screenshots) have no EXIF block.
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
        var inSampleSize = 1
        val longestSide = max(width, height)
        if (longestSide > maxDimensionPx) {
            var halfLongest = longestSide / 2
            while (halfLongest / inSampleSize >= maxDimensionPx) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.preScale(-1f, 1f)
                matrix.postRotate(270f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.preScale(-1f, 1f)
                matrix.postRotate(90f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val longestSide = max(bitmap.width, bitmap.height)
        if (longestSide <= maxDimensionPx) {
            return bitmap
        }
        val ratio = maxDimensionPx.toFloat() / longestSide.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    @Suppress("DEPRECATION")
    private fun webpCompressFormat(): Bitmap.CompressFormat {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }

    companion object {
        const val DEFAULT_MAX_DIMENSION_PX = 1080
        const val DEFAULT_WEBP_QUALITY = 82
        private const val TAG = "[ImageCompressor]"
    }
}
