package com.juniverse.gap.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Android's native renderer (much faster than PdfBox's).
 * It needs an unencrypted PDF: use [PdfSecurityService.unlock] first if needed.
 *
 * @param file the PDF to render
 * @throws InvalidInputException if the file is not a PDF
 *
 * @author Java Universe
 */
class PdfPageRenderer(file: File) : Closeable {
    init {
        PdfValidator.validatePdf(file)
    }

    private val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(descriptor)

    val pageCount: Int get() = renderer.pageCount

    /**
     * Renders a page at `dpi`, limiting the total size so memory is not exhausted.
     *
     * @param pageIndex the page to render (0-based)
     * @param dpi the resolution in dots per inch
     * @param maxPixels the maximum number of pixels of the bitmap
     * @return the rendered page
     */
    fun render(pageIndex: Int, dpi: Int, maxPixels: Long = MAX_PIXELS): Bitmap {
        renderer.openPage(pageIndex).use { page ->
            var scale = dpi / 72f
            val pixels = page.width.toDouble() * scale * page.height * scale
            if (pixels > maxPixels) scale *= Math.sqrt(maxPixels / pixels).toFloat()
            val width = (page.width * scale).roundToInt().coerceAtLeast(1)
            val height = (page.height * scale).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        }
    }

    /**
     * Renders a page fitting its width to `targetWidth` pixels (for the viewer).
     *
     * @param pageIndex the page to render (0-based)
     * @param targetWidth the desired width in pixels
     * @return the rendered page
     */
    fun renderToWidth(pageIndex: Int, targetWidth: Int): Bitmap {
        renderer.openPage(pageIndex).use { page ->
            val width = min(targetWidth, MAX_SIDE)
            val height = (width.toFloat() * page.height / page.width).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        }
    }

    /** Releases the renderer and the file descriptor. */
    override fun close() {
        renderer.close()
        descriptor.close()
    }

    private companion object {
        const val MAX_PIXELS = 30_000_000L
        const val MAX_SIDE = 4096
    }
}
