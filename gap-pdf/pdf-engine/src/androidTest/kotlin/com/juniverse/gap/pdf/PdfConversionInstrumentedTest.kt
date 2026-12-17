package com.juniverse.gap.pdf

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.juniverse.gap.pdf.model.ImageFormat
import com.juniverse.gap.pdf.model.ImagePageMode
import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.newDir
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.photoImage
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.savePng
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.textImage
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.textPdf
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests of the conversion between images and PDF, which need Android bitmaps and the native PDF renderer.
 *
 * @author Java Universe
 */
@RunWith(AndroidJUnit4::class)
class PdfConversionInstrumentedTest {

    private val conversion = PdfConversionService()
    private val dir = newDir()

    /**
     * Creates the path of a new output PDF.
     *
     * @return a file that does not exist yet
     */
    private fun output() = File(dir, "out-${System.nanoTime()}.pdf")

    /**
     * Checks that each image gets its own A4 page, in the orientation of the image, and that progress is reported.
     */
    @Test
    fun imagesToPdfCreatesOneA4PageForEachImageUsingTheOrientationOfTheImage() {
        val landscape = textImage(dir, "WIDE", 400, 200)
        val portrait = textImage(dir, "TALL", 200, 400)
        val out = output()
        val progress = mutableListOf<Float>()

        conversion.imagesToPdf(listOf(landscape, portrait), out) { progress += it }

        PDDocument.load(out).use { doc ->
            assertEquals(2, doc.numberOfPages)
            assertTrue(doc.getPage(0).mediaBox.width > doc.getPage(0).mediaBox.height)
            assertTrue(doc.getPage(1).mediaBox.width < doc.getPage(1).mediaBox.height)
        }
        assertEquals(listOf(0.5f, 1f), progress)
    }

    /**
     * Checks that the original-size mode makes the page as big as the image.
     */
    @Test
    fun imagesToPdfCanKeepTheOriginalSizeOfTheImage() {
        val out = output()

        conversion.imagesToPdf(listOf(textImage(dir, "SIZE", 640, 320)), out, ImagePageMode.ORIGINAL_SIZE)

        PDDocument.load(out).use { doc ->
            assertEquals(640f, doc.getPage(0).mediaBox.width, 0.5f)
            assertEquals(320f, doc.getPage(0).mediaBox.height, 0.5f)
        }
    }

    /**
     * Checks that an empty list and files that are not images are rejected.
     */
    @Test
    fun imagesToPdfRejectsAnEmptyListAndFilesThatAreNotImages() {
        val notImage = File(dir, "note.png").apply { writeText("hello") }

        assertThrows(InvalidInputException::class.java) { conversion.imagesToPdf(emptyList(), output()) }
        assertThrows(InvalidInputException::class.java) { conversion.imagesToPdf(listOf(notImage), output()) }
    }

    /**
     * Checks that an image with transparency is flattened over white and converted without failing.
     */
    @Test
    fun imagesToPdfFlattensTransparencyOverWhite() {
        val transparent = savePng(dir, android.graphics.Bitmap.createBitmap(50, 50, android.graphics.Bitmap.Config.ARGB_8888))
        val out = output()

        conversion.imagesToPdf(listOf(transparent), out)

        assertEquals(1, PDDocument.load(out).use { it.numberOfPages })
    }

    /**
     * Checks that each page becomes a numbered image with the size of the page.
     */
    @Test
    fun pdfToImagesCreatesOneNumberedFileForEachPage() {
        val source = textPdf(dir, "one", "two", "three")

        val images = conversion.pdfToImages(source, File(dir, "pages"), "doc", 72)

        assertEquals(listOf("doc_1.jpg", "doc_2.jpg", "doc_3.jpg"), images.map { it.name })
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(images[0].absolutePath, bounds)
        assertEquals(595.0, bounds.outWidth.toDouble(), 1.0)
        assertEquals(842.0, bounds.outHeight.toDouble(), 1.0)
    }

    /**
     * Checks that page numbers are zero-padded for ten pages or more and that the PNG format is supported.
     */
    @Test
    fun pdfToImagesPadsThePageNumbersAndSupportsPng() {
        val source = textPdf(dir, *Array(10) { "page ${it + 1}" })

        val images = conversion.pdfToImages(source, File(dir, "pages"), "doc", 72, ImageFormat.PNG)

        assertEquals("doc_01.png", images.first().name)
        assertEquals("doc_10.png", images.last().name)
    }

    /**
     * Checks that the progress is reported once per page.
     */
    @Test
    fun pdfToImagesReportsTheProgressOfEachPage() {
        val progress = mutableListOf<Float>()

        conversion.pdfToImages(textPdf(dir, "a", "b"), File(dir, "pages"), "doc", 72) { progress += it }

        assertEquals(listOf(0.5f, 1f), progress)
    }

    /**
     * Checks that a resolution below 72 or above 600 DPI is rejected.
     */
    @Test
    fun pdfToImagesRejectsResolutionsOutsideTheSupportedRange() {
        val source = textPdf(dir, "a")

        assertThrows(InvalidInputException::class.java) { conversion.pdfToImages(source, File(dir, "p"), "d", 71) }
        assertThrows(InvalidInputException::class.java) { conversion.pdfToImages(source, File(dir, "p"), "d", 601) }
    }

    /**
     * Checks that the renderer reduces the resolution of a page that would exceed the pixel limit.
     */
    @Test
    fun theRendererShrinksPagesThatWouldNeedTooMuchMemory() {
        val source = textPdf(dir, "a")

        PdfPageRenderer(source).use { renderer ->
            val bitmap = renderer.render(0, 600, maxPixels = 1_000_000)

            assertTrue("${bitmap.width}x${bitmap.height}", bitmap.width.toLong() * bitmap.height <= 1_010_000)
            bitmap.recycle()
        }
    }

    /**
     * Checks that a photo converted to PDF and back to an image produces a non-empty image.
     */
    @Test
    fun aPhotoSurvivesTheRoundTripThroughPdf() {
        val pdf = output()
        conversion.imagesToPdf(listOf(photoImage(dir, 300)), pdf)

        val images = conversion.pdfToImages(pdf, File(dir, "pages"), "photo", 72)

        assertEquals(1, images.size)
        assertTrue(images.single().length() > 0)
    }
}
