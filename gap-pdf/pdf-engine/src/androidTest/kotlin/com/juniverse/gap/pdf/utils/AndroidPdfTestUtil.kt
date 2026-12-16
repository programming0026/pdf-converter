package com.juniverse.gap.pdf.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.platform.app.InstrumentationRegistry
import com.juniverse.gap.pdf.PdfFiles
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

/**
 * Builds the files of the instrumented tests: PDFs with real text, images and a "scanned" page that only has the
 * picture of a text, so the OCR has something to recognize.
 *
 * @author Java Universe
 */
object AndroidPdfTestUtil {

    /** The context of the application under test; PdfBox is initialized with it. */
    val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext.also { PdfFiles.init(it) }

    /**
     * Creates an empty folder for the files of one test.
     *
     * @return the new folder, inside the cache of the app
     */
    fun newDir(): File = File(context.cacheDir, "test-${System.nanoTime()}").apply { mkdirs() }

    /**
     * Creates a PDF with a line of real text on each page.
     *
     * @param dir the folder the file is created in
     * @param pages the text of each page
     * @return the PDF file
     */
    fun textPdf(dir: File, vararg pages: String): File {
        val file = File.createTempFile("text", ".pdf", dir)
        PDDocument().use { doc ->
            for (text in pages) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { content ->
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA, 14f)
                    content.newLineAtOffset(72f, 700f)
                    content.showText(text)
                    content.endText()
                }
            }
            doc.save(file)
        }
        return file
    }

    /**
     * Draws a text, big and black on white, as a PNG file.
     *
     * @param dir the folder the file is created in
     * @param text the text to draw
     * @param width the width of the image
     * @param height the height of the image
     * @return the PNG file
     */
    fun textImage(dir: File, text: String, width: Int = 1200, height: Int = 300): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = height * 0.45f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            drawText(text, 40f, height * 0.65f, paint)
        }
        return savePng(dir, bitmap)
    }

    /**
     * Creates a PNG of random colors, which no compression can shrink losslessly but JPEG can shrink a lot when the
     * image is smooth, so it is smooth with a little noise, like a photo.
     *
     * @param dir the folder the file is created in
     * @param side the width and the height of the image
     * @return the PNG file
     */
    fun photoImage(dir: File, side: Int): File = savePng(dir, photoBitmap(side))

    /**
     * Creates a bitmap like a photo: smooth colors with a little noise.
     *
     * @param side the width and the height of the bitmap
     * @param withAlphaChannel whether the bitmap keeps its alpha channel (all opaque), which makes a PDF store it
     *        with a soft mask
     * @return the bitmap
     */
    fun photoBitmap(side: Int, withAlphaChannel: Boolean = false): Bitmap {
        val random = Random(7)
        val pixels = IntArray(side * side) { index ->
            val x = index % side
            val y = index / side
            val noise = random.nextInt(-12, 13)
            Color.rgb(
                ((x * 255 / side) + noise).coerceIn(0, 255),
                ((y * 255 / side) + noise).coerceIn(0, 255),
                (((x + y) * 255 / (2 * side)) + noise).coerceIn(0, 255),
            )
        }
        // Without alpha channel, a PDF stores the image without a soft mask.
        return Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888).apply { setHasAlpha(withAlphaChannel) }
    }

    /**
     * Creates a bitmap like a photo that fades from fully transparent on the left to opaque on the right.
     *
     * @param side the width and the height of the bitmap
     * @return the bitmap
     */
    fun translucentPhoto(side: Int): Bitmap {
        val photo = photoBitmap(side, withAlphaChannel = true)
        val pixels = IntArray(side * side)
        photo.getPixels(pixels, 0, side, 0, 0, side, side)
        for (index in pixels.indices) {
            val alpha = (index % side) * 255 / (side - 1)
            pixels[index] = Color.argb(alpha, Color.red(pixels[index]), Color.green(pixels[index]), Color.blue(pixels[index]))
        }
        return Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888)
    }

    /**
     * Saves a bitmap as a PNG file.
     *
     * @param dir the folder the file is created in
     * @param bitmap the bitmap to save
     * @return the PNG file
     */
    fun savePng(dir: File, bitmap: Bitmap): File {
        val file = File.createTempFile("image", ".png", dir)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }
}
