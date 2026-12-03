package com.juniverse.gap.pdf

import android.graphics.Bitmap
import com.juniverse.gap.pdf.model.CompressionLevel
import com.juniverse.gap.pdf.model.CompressionResult
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.IdentityHashMap
import kotlin.math.max

/**
 * Compression by shrinking and recompressing the images of the PDF.
 * It improves the sbj-pdf version: it rescales, controls the JPEG quality, respects transparencies
 * and only replaces an image when the result is really smaller.
 *
 * @author Java Universe
 */
class PdfOptimizeService {

    /**
     * Compresses the PDF.
     *
     * @param input the PDF to compress
     * @param output the file the compressed PDF is written to
     * @param level how aggressive the compression is
     * @param password the password of the source, if any
     * @param onProgress receives the progress between 0 and 1
     * @return the sizes before and after
     */
    fun compress(
        input: File,
        output: File,
        level: CompressionLevel = CompressionLevel.MEDIUM,
        password: String = "",
        onProgress: (Float) -> Unit = {},
    ): CompressionResult {
        PdfFiles.open(input, password).use { doc ->
            val replacements = IdentityHashMap<COSBase, PDImageXObject?>()
            val total = doc.numberOfPages
            doc.pages.forEachIndexed { index, page ->
                val resources = page.resources
                if (resources != null) {
                    for (name in resources.xObjectNames.toList()) {
                        val xObject = resources.getXObject(name) as? PDImageXObject ?: continue
                        val replacement = replacements.getOrPut(xObject.cosObject) {
                            recompress(doc, xObject, level)
                        }
                        if (replacement != null) resources.put(name, replacement)
                    }
                }
                onProgress((index + 1f) / total)
            }
            doc.save(output)
        }

        // If optimizing did not help, return the original as is.
        if (output.length() >= input.length() && password.isEmpty()) {
            input.copyTo(output, overwrite = true)
        }
        return CompressionResult(input.length(), output.length())
    }

    /**
     * Recompresses one image as a smaller JPEG.
     *
     * @param doc the document that owns the image
     * @param image the image to recompress
     * @param level the compression level
     * @return the new image, or null if it cannot or should not be replaced
     */
    private fun recompress(doc: PDDocument, image: PDImageXObject, level: CompressionLevel): PDImageXObject? {
        // Masks and transparencies would be lost when converting to JPEG.
        if (image.isStencil || image.softMask != null || image.mask != null) return null

        val original = runCatching { image.image }.getOrNull() ?: return null
        var working = original
        val longSide = max(original.width, original.height)
        if (longSide > level.maxImageSide) {
            val ratio = level.maxImageSide.toFloat() / longSide
            working = Bitmap.createScaledBitmap(
                original,
                (original.width * ratio).toInt().coerceAtLeast(1),
                (original.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        }

        val candidate = JPEGFactory.createFromImage(doc, working, level.jpegQuality / 100f)
        if (working !== original) working.recycle()
        original.recycle()

        val originalSize = image.stream.length.toLong()
        val newSize = candidate.stream.length.toLong()
        return if (newSize < originalSize) candidate else null
    }

    /**
     * Encodes a bitmap as JPEG.
     *
     * @param bitmap the bitmap to encode
     * @param quality the JPEG quality (0-100)
     * @return the encoded bytes
     */
    @Suppress("unused")
    private fun toJpegBytes(bitmap: Bitmap, quality: Int): ByteArray =
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
}
