package com.juniverse.gap.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.juniverse.gap.pdf.model.ImageFormat
import com.juniverse.gap.pdf.model.ImagePageMode
import com.juniverse.gap.pdf.model.InvalidInputException
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import androidx.core.graphics.createBitmap

/**
 * Images ↔ PDF (ported from `PdfConversionServiceImpl`, now with several images and EXIF).
 *
 * @author Java Universe
 */
class PdfConversionService {

    /**
     * Creates a PDF with one page per image, in the order received.
     *
     * @param images the images to convert
     * @param output the file the PDF is written to
     * @param mode how each image is placed on its page
     * @param onProgress receives the progress between 0 and 1
     * @throws InvalidInputException if there are no images or one is not a valid image
     */
    fun imagesToPdf(
        images: List<File>,
        output: File,
        mode: ImagePageMode = ImagePageMode.A4,
        onProgress: (Float) -> Unit = {},
    ) {
        PdfValidator.ensure(images.isNotEmpty()) { "Selecciona al menos una imagen" }
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            images.forEachIndexed { index, file ->
                PdfValidator.validateImageFile(file)
                val bitmap = decodeUpright(file)
                    ?: throw InvalidInputException("\"${file.name}\" no es una imagen válida")
                try {
                    addImagePage(doc, bitmap, mode)
                } finally {
                    bitmap.recycle()
                }
                onProgress((index + 1f) / images.size)
            }
            doc.save(output)
        }
    }

    /**
     * Adds a page with the image centered and scaled to fit.
     *
     * @param doc the document being built
     * @param bitmap the image to draw
     * @param mode how the page size is chosen
     */
    private fun addImagePage(doc: PDDocument, bitmap: Bitmap, mode: ImagePageMode) {
        val pageSize = when (mode) {
            ImagePageMode.ORIGINAL_SIZE -> PDRectangle(bitmap.width.toFloat(), bitmap.height.toFloat())
            ImagePageMode.A4 -> if (bitmap.width > bitmap.height) {
                PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
            } else {
                PDRectangle(PDRectangle.A4.width, PDRectangle.A4.height)
            }
        }
        val page = PDPage(pageSize)
        doc.addPage(page)
        val image = JPEGFactory.createFromImage(doc, bitmap, JPEG_QUALITY)
        val scale = min(pageSize.width / image.width, pageSize.height / image.height)
        val w = image.width * scale
        val h = image.height * scale
        PDPageContentStream(doc, page).use {
            it.drawImage(image, (pageSize.width - w) / 2f, (pageSize.height - h) / 2f, w, h)
        }
    }

    /**
     * Decodes the image shrinking huge ones, applies the EXIF orientation and flattens transparency over white.
     *
     * @param file the image file
     * @return the decoded bitmap, or null if it cannot be decoded
     */
    private fun decodeUpright(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_IMAGE_SIDE) sample *= 2
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }
        val flat = createBitmap(
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90 || orientation == ExifInterface.ORIENTATION_ROTATE_270) decoded.height else decoded.width,
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90 || orientation == ExifInterface.ORIENTATION_ROTATE_270) decoded.width else decoded.height,
        )
        val canvas = Canvas(flat)
        canvas.drawColor(Color.WHITE)
        val rect = android.graphics.RectF(0f, 0f, decoded.width.toFloat(), decoded.height.toFloat())
        matrix.mapRect(rect)
        matrix.postTranslate(-rect.left, -rect.top)
        canvas.drawBitmap(decoded, matrix, null)
        decoded.recycle()
        return flat
    }

    /**
     * Exports each page as an image.
     *
     * @param input the PDF to export
     * @param outputDir the folder the images are written to
     * @param baseName the prefix of the image names
     * @param dpi the resolution, between 72 and 600
     * @param format the image format
     * @param onProgress receives the progress between 0 and 1
     * @return the generated files, in page order
     * @throws InvalidInputException if the resolution is outside the supported range
     */
    fun pdfToImages(
        input: File,
        outputDir: File,
        baseName: String,
        dpi: Int,
        format: ImageFormat = ImageFormat.JPEG,
        onProgress: (Float) -> Unit = {},
    ): List<File> {
        PdfValidator.validateDpi(dpi)
        outputDir.mkdirs()
        PdfPageRenderer(input).use { renderer ->
            val digits = renderer.pageCount.toString().length
            return (0 until renderer.pageCount).map { index ->
                val bitmap = renderer.render(index, dpi)
                val file = File(outputDir, "${baseName}_${(index + 1).toString().padStart(digits, '0')}.${format.extension}")
                try {
                    FileOutputStream(file).use { out ->
                        when (format) {
                            ImageFormat.JPEG -> bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                            ImageFormat.PNG -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                    }
                } finally {
                    bitmap.recycle()
                }
                onProgress((index + 1f) / renderer.pageCount)
                file
            }
        }
    }

    private companion object {
        const val JPEG_QUALITY = 0.9f
        const val MAX_IMAGE_SIDE = 3000
    }
}
