package com.juniverse.gap.pdf

import android.graphics.Bitmap
import com.juniverse.gap.pdf.model.CompressionLevel
import com.juniverse.gap.pdf.model.CompressionResult
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.math.max

/**
 * Compression by shrinking and recompressing the images of the PDF.
 * It improves the sbj-pdf version: it rescales, controls the JPEG quality, finds the images inside forms,
 * keeps the transparency of the images that have it and only replaces an image when the result is really smaller.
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
            val visited = Collections.newSetFromMap(IdentityHashMap<COSBase, Boolean>())
            val total = doc.numberOfPages
            doc.pages.forEachIndexed { index, page ->
                recompressResources(doc, page.resources, level, replacements, visited)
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
     * Recompresses the images of a set of resources, going into the forms (which have resources of their own).
     * An image used by several pages is processed only once.
     *
     * @param doc the document that owns the resources
     * @param resources the resources to process, or null
     * @param level the compression level
     * @param replacements the result for each image already processed (null when it was left as it is)
     * @param visited the resources already processed, so shared or recursive ones are not repeated
     */
    private fun recompressResources(
        doc: PDDocument,
        resources: PDResources?,
        level: CompressionLevel,
        replacements: IdentityHashMap<COSBase, PDImageXObject?>,
        visited: MutableSet<COSBase>,
    ) {
        if (resources == null || !visited.add(resources.cosObject)) return
        for (name in resources.xObjectNames.toList()) {
            when (val xObject = resources.getXObject(name)) {
                is PDImageXObject -> {
                    val key = xObject.cosObject
                    val replacement = if (replacements.containsKey(key)) {
                        replacements[key]
                    } else {
                        recompress(doc, xObject, level).also { replacements[key] = it }
                    }
                    if (replacement != null) resources.put(name, replacement)
                }
                is PDFormXObject -> recompressResources(doc, xObject.resources, level, replacements, visited)
            }
        }
    }

    /**
     * Recompresses one image as a smaller JPEG. An image that cannot be read is left as it is, so one bad image
     * does not make the whole compression fail.
     *
     * @param doc the document that owns the image
     * @param image the image to recompress
     * @param level the compression level
     * @return the new image, or null if it cannot or should not be replaced
     */
    private fun recompress(doc: PDDocument, image: PDImageXObject, level: CompressionLevel): PDImageXObject? {
        // A stencil has no color to recompress, and a color key mask depends on exact colors, which JPEG changes.
        if (image.isStencil || image.cosObject.getDictionaryObject(COSName.MASK) is COSArray) return null
        return runCatching { shrink(doc, image, level) }.getOrNull()
    }

    /**
     * Builds the JPEG version of an image, scaled down to the limit of the level. The transparency (soft mask or
     * explicit mask) is not touched: the new image points to the same mask, which a viewer scales to fit.
     *
     * @param doc the document that owns the image
     * @param image the image to recompress
     * @param level the compression level
     * @return the new image, or null if it is not smaller than the original
     */
    private fun shrink(doc: PDDocument, image: PDImageXObject, level: CompressionLevel): PDImageXObject? {
        // A huge image is decoded already reduced, never to less than the final size, so it needs less memory.
        val subsampling = max(1, max(image.width, image.height) / level.maxImageSide)
        val original = (if (subsampling > 1) image.getImage(null, subsampling) else image.image) ?: return null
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

        if (candidate.stream.length.toLong() >= image.stream.length.toLong()) return null
        for (key in listOf(COSName.SMASK, COSName.MASK)) {
            image.cosObject.getItem(key)?.let { candidate.cosObject.setItem(key, it) }
        }
        return candidate
    }
}
