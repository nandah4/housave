package neyustira.housave.core.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates crisp, distortion-free black-on-white QR code bitmaps for
 * Housave location labels (`HS-LOC-*`).
 */
@Singleton
class QrGenerator @Inject constructor() {

    fun generateQrBitmap(
        content: String,
        sizePx: Int = DEFAULT_SIZE_PX
    ): Bitmap {
        require(content.isNotBlank()) { "QR content cannot be blank" }
        val safeSize = sizePx.coerceAtLeast(MIN_SIZE_PX)
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to QUIET_ZONE_MODULES,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val bitMatrix = QRCodeWriter().encode(content.trim(), BarcodeFormat.QR_CODE, safeSize, safeSize, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                // Pure black on pure white maximizes camera contrast on matte thermal labels.
                pixels[rowOffset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    companion object {
        const val DEFAULT_SIZE_PX = 600
        private const val MIN_SIZE_PX = 128
        // ISO/IEC 18004 recommends a 4-module quiet zone so scanners reliably lock on matte labels.
        private const val QUIET_ZONE_MODULES = 4
    }
}
