package neyustira.housave.core.qr

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import neyustira.housave.R
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.common.DispatcherProvider
import neyustira.housave.core.common.runCatchingCancellable
import neyustira.housave.core.logging.AppLogger
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlin.math.roundToInt

data class LabelRenderInput(
    val qrCode: String,
    val locationName: String,
    val breadcrumb: String,
    val itemNames: List<String>,
    val totalItemCount: Int
)

/**
 * Renders print-ready Housave location label bitmaps and handles real PNG export
 * to the device Gallery as well as PDF printing via Android [PrintManager].
 */
@Singleton
class LabelExporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val qrGenerator: QrGenerator,
    private val dispatchers: DispatcherProvider,
    private val logger: AppLogger
) {

    fun renderLabelBitmap(input: LabelRenderInput): Bitmap {
        val visibleItems = input.itemNames.take(MAX_VISIBLE_ITEMS)
        val remainingCount = (input.totalItemCount - visibleItems.size).coerceAtLeast(0)

        val width = LABEL_WIDTH_PX
        val padding = 64f
        val contentWidth = (width - padding * 2).roundToInt()

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(COLOR_PRIMARY)
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(COLOR_TEXT_PRIMARY)
            textSize = 48f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val breadcrumbPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(COLOR_TEXT_SECONDARY)
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(COLOR_PRIMARY)
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(COLOR_TEXT_PRIMARY)
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val morePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(COLOR_TEXT_SECONDARY)
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        }
        val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(COLOR_TEXT_SECONDARY)
            textSize = 26f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }

        val titleLayout = buildStaticLayout(input.locationName, titlePaint, contentWidth, Layout.Alignment.ALIGN_CENTER)
        val breadcrumbLayout = if (input.breadcrumb.isNotBlank() && input.breadcrumb != input.locationName) {
            buildStaticLayout(input.breadcrumb, breadcrumbPaint, contentWidth, Layout.Alignment.ALIGN_CENTER)
        } else {
            null
        }
        val itemLayouts = visibleItems.map { name ->
            buildStaticLayout("• $name", itemPaint, contentWidth, Layout.Alignment.ALIGN_NORMAL)
        }

        val qrSizePx = 560
        var totalHeight = 0f
        totalHeight += padding
        totalHeight += 42f // Brand header
        totalHeight += 28f
        totalHeight += qrSizePx.toFloat()
        totalHeight += 28f
        totalHeight += titleLayout.height.toFloat()
        if (breadcrumbLayout != null) {
            totalHeight += 10f
            totalHeight += breadcrumbLayout.height.toFloat()
        }
        if (visibleItems.isNotEmpty()) {
            totalHeight += 32f
            totalHeight += 2f // Divider
            totalHeight += 24f
            totalHeight += 34f // Section header
            totalHeight += 12f
            itemLayouts.forEach { totalHeight += it.height + 8f }
            if (remainingCount > 0) {
                totalHeight += 32f
            }
        }
        totalHeight += 36f
        totalHeight += 36f // Code footer
        totalHeight += padding

        val bitmap = Bitmap.createBitmap(width, totalHeight.roundToInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(COLOR_BORDER)
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val outerRect = RectF(16f, 16f, width - 16f, totalHeight - 16f)
        canvas.drawRoundRect(outerRect, 28f, 28f, borderPaint)

        var y = padding
        val centerX = width / 2f

        // Brand wordmark
        canvas.drawText(context.getString(R.string.app_name).uppercase(Locale.ROOT), centerX, y + 30f, brandPaint)
        y += 42f + 28f

        // Crisp QR matrix without bilinear filtering so printed modules stay razor sharp.
        val qrBitmap = qrGenerator.generateQrBitmap(input.qrCode, qrSizePx)
        val qrLeft = (width - qrBitmap.width) / 2f
        val qrPaint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(qrBitmap, qrLeft, y, qrPaint)
        qrBitmap.recycle()
        y += qrSizePx + 28f

        // Location name
        canvas.save()
        canvas.translate(padding, y)
        titleLayout.draw(canvas)
        canvas.restore()
        y += titleLayout.height

        // Breadcrumb
        if (breadcrumbLayout != null) {
            y += 10f
            canvas.save()
            canvas.translate(padding, y)
            breadcrumbLayout.draw(canvas)
            canvas.restore()
            y += breadcrumbLayout.height
        }

        // Optional compact contents list
        if (visibleItems.isNotEmpty()) {
            y += 32f
            val dividerPaint = Paint().apply {
                color = Color.parseColor(COLOR_DIVIDER)
                strokeWidth = 2f
            }
            canvas.drawLine(padding, y, width - padding, y, dividerPaint)
            y += 26f

            val headerText = context.getString(R.string.qr_label_contents_header, input.totalItemCount)
            canvas.drawText(headerText, padding, y + 24f, sectionPaint)
            y += 34f + 12f

            itemLayouts.forEach { layout ->
                canvas.save()
                canvas.translate(padding, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 8f
            }

            if (remainingCount > 0) {
                val moreText = context.getString(R.string.qr_label_more_items, remainingCount)
                canvas.drawText(moreText, padding, y + 24f, morePaint)
                y += 32f
            }
        }

        // Monospace QR code footer
        y += 36f
        canvas.drawText(input.qrCode, centerX, y + 24f, codePaint)

        return bitmap
    }

    suspend fun saveLabelPng(
        bitmap: Bitmap,
        displayName: String
    ): AppResult<String> = withContext(dispatchers.io) {
        val safeName = sanitizeFileName(displayName)
        val fileName = "${safeName}.png"

        runCatchingCancellable {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveWithMediaStore(bitmap, fileName)
            } else {
                saveLegacyExternalPictures(bitmap, fileName)
            }
        }.also { result ->
            when (result) {
                is AppResult.Success -> logger.i(
                    TAG,
                    "Saved QR label PNG width=${bitmap.width} height=${bitmap.height} api=${Build.VERSION.SDK_INT}"
                )
                is AppResult.Error -> logger.e(TAG, "Failed saving QR label PNG", result.throwable)
            }
        }
    }

    fun printLabelPdf(
        activity: Activity,
        labelBitmap: Bitmap,
        jobName: String
    ): AppResult<Unit> {
        return runCatchingCancellable {
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: throw IllegalStateException("PrintManager unavailable on this device")

            val safeJobName = jobName.trim().ifEmpty { "Housave QR Label" }
            val adapter = LabelPrintDocumentAdapter(
                context = activity.applicationContext,
                labelBitmap = labelBitmap,
                jobName = safeJobName
            )
            printManager.print(safeJobName, adapter, PrintAttributes.Builder().build())
            logger.i(TAG, "Launched print dialog for QR label")
        }.also { result ->
            if (result is AppResult.Error) {
                logger.e(TAG, "Failed launching print manager for QR label", result.throwable)
            }
        }
    }

    private fun saveWithMediaStore(bitmap: Bitmap, fileName: String): String {
        val resolver = context.contentResolver
        val relativeLocation = "${Environment.DIRECTORY_PICTURES}/$SUBDIRECTORY"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, relativeLocation)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Failed to create MediaStore entry for QR label")

        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw IOException("Bitmap compression returned false")
                }
            } ?: throw IOException("Could not open MediaStore output stream")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return "$relativeLocation/$fileName"
        } catch (throwable: Throwable) {
            // Remove the orphaned pending entry so failed saves never leave blank files in Gallery.
            resolver.delete(uri, null, null)
            throw throwable
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacyExternalPictures(bitmap: Bitmap, fileName: String): String {
        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val targetDir = File(picturesDir, SUBDIRECTORY)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw IOException("Could not create Pictures/$SUBDIRECTORY directory")
        }
        val outputFile = File(targetDir, fileName)
        FileOutputStream(outputFile).use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                throw IOException("Bitmap compression returned false")
            }
        }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(outputFile.absolutePath),
            arrayOf("image/png"),
            null
        )
        return "${Environment.DIRECTORY_PICTURES}/$SUBDIRECTORY/$fileName"
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_')
            .take(48)
        return if (cleaned.isNotEmpty()) "housave_$cleaned" else "housave_label_${System.currentTimeMillis()}"
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.15f)
            .build()
    }

    private class LabelPrintDocumentAdapter(
        private val context: Context,
        private val labelBitmap: Bitmap,
        private val jobName: String
    ) : PrintDocumentAdapter() {

        private var printAttributes: PrintAttributes? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback?,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback?.onLayoutCancelled()
                return
            }
            printAttributes = newAttributes
            val info = PrintDocumentInfo.Builder("$jobName.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback?.onLayoutFinished(info, newAttributes != oldAttributes)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor?,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback?
        ) {
            if (destination == null) {
                callback?.onWriteFailed("Missing print destination")
                return
            }
            val attrs = printAttributes ?: PrintAttributes.Builder().build()
            val document = PrintedPdfDocument(context, attrs)
            try {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }
                val pageInfo = PdfDocument.PageInfo.Builder(
                    document.pageWidth,
                    document.pageHeight,
                    1
                ).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas

                val margin = 36f
                val maxW = (canvas.width - margin * 2).coerceAtLeast(1f)
                val maxH = (canvas.height - margin * 2).coerceAtLeast(1f)
                val scale = min(maxW / labelBitmap.width.toFloat(), maxH / labelBitmap.height.toFloat())
                    .coerceAtMost(1f)
                val drawW = labelBitmap.width * scale
                val drawH = labelBitmap.height * scale
                val left = (canvas.width - drawW) / 2f
                val top = margin

                val targetRect = RectF(left, top, left + drawW, top + drawH)
                val paint = Paint().apply { isFilterBitmap = false }
                canvas.drawBitmap(labelBitmap, null, targetRect, paint)
                document.finishPage(page)

                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }

                FileOutputStream(destination.fileDescriptor).use { output ->
                    document.writeTo(output)
                }
                callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (throwable: Throwable) {
                callback?.onWriteFailed(throwable.message)
            } finally {
                document.close()
            }
        }
    }

    companion object {
        const val MAX_VISIBLE_ITEMS = 12
        private const val LABEL_WIDTH_PX = 900
        private const val SUBDIRECTORY = "Housave"
        private const val COLOR_PRIMARY = "#4E342E"
        private const val COLOR_TEXT_PRIMARY = "#1F1B1A"
        private const val COLOR_TEXT_SECONDARY = "#6E6663"
        private const val COLOR_BORDER = "#E6E2DE"
        private const val COLOR_DIVIDER = "#EFECE9"
        private const val TAG = "[LabelExporter]"
    }
}
