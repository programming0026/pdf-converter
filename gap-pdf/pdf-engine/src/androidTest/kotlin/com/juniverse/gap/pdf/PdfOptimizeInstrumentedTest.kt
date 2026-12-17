package com.juniverse.gap.pdf

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.juniverse.gap.pdf.model.CompressionLevel
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.newDir
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.photoBitmap
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.translucentPhoto
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import android.graphics.Bitmap
import android.graphics.Color
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests of the compression of the images of a PDF: photos, images with transparency, images inside forms and images
 * that cannot be recompressed.
 *
 * @author Java Universe
 */
@RunWith(AndroidJUnit4::class)
class PdfOptimizeInstrumentedTest {

    private val optimize = PdfOptimizeService()
    private val dir = newDir()

    /** Creates a one-page PDF with the bitmap stored losslessly, as scanners and screenshots do. */
    private fun pdfWithImage(bitmap: Bitmap): File {
        val file = File.createTempFile("image", ".pdf", dir)
        PDDocument().use { doc ->
            val page = PDPage()
            doc.addPage(page)
            val image = LosslessFactory.createFromImage(doc, bitmap)
            PDPageContentStream(doc, page).use { it.drawImage(image, 20f, 20f, 400f, 400f) }
            doc.save(file)
        }
        return file
    }

    /**
     * Reads the first image of the first page.
     *
     * @param file the PDF to read
     * @return the image
     */
    private fun firstImage(file: File): PDImageXObject =
        PDDocument.load(file).use { doc ->
            val resources = doc.getPage(0).resources
            resources.getXObject(resources.xObjectNames.first()) as PDImageXObject
        }

    /** Creates a one-page PDF that draws the bitmap inside a form, as design tools do. */
    private fun pdfWithImageInsideAForm(bitmap: Bitmap): File {
        val file = File.createTempFile("form", ".pdf", dir)
        PDDocument().use { doc ->
            val page = PDPage()
            doc.addPage(page)
            val form = PDFormXObject(doc)
            form.bBox = PDRectangle(0f, 0f, 400f, 400f)
            val resources = PDResources()
            val name = resources.add(LosslessFactory.createFromImage(doc, bitmap))
            form.resources = resources
            form.contentStream.createOutputStream().use {
                it.write("q 400 0 0 400 0 0 cm /${name.name} Do Q".toByteArray())
            }
            PDPageContentStream(doc, page).use { it.drawForm(form) }
            doc.save(file)
        }
        return file
    }

    /** Average difference, from 0 to 255, between the first page of two PDFs rendered the way a reader shows them. */
    private fun meanDifference(a: File, b: File): Double =
        PdfPageRenderer(a).use { first ->
            PdfPageRenderer(b).use { second ->
                val x = first.render(0, 72)
                val y = second.render(0, 72)
                assertEquals(x.width, y.width)
                assertEquals(x.height, y.height)
                val left = IntArray(x.width * x.height).also { x.getPixels(it, 0, x.width, 0, 0, x.width, x.height) }
                val right = IntArray(y.width * y.height).also { y.getPixels(it, 0, y.width, 0, 0, y.width, y.height) }
                var total = 0L
                for (i in left.indices) {
                    total += abs(Color.red(left[i]) - Color.red(right[i])) +
                        abs(Color.green(left[i]) - Color.green(right[i])) +
                        abs(Color.blue(left[i]) - Color.blue(right[i]))
                }
                total.toDouble() / (left.size * 3)
            }
        }

    /**
     * Checks that a photo stored losslessly becomes less than half its size.
     */
    @Test
    fun aLosslessPhotoBecomesMuchSmaller() {
        val source = pdfWithImage(photoBitmap(1500))
        val out = File(dir, "out.pdf")
        val result = optimize.compress(source, out, CompressionLevel.MEDIUM)
        assertTrue("${result.originalBytes} -> ${result.resultBytes}", result.resultBytes < result.originalBytes / 2)
        assertEquals(1, PDDocument.load(out).use { it.numberOfPages })
    }

    /**
     * Checks that a stronger compression level never gives a bigger file than a weaker one.
     */
    @Test
    fun aStrongerLevelNeverProducesABiggerFileThanAWeakerOne() {
        val source = pdfWithImage(photoBitmap(1500))
        val low = File(dir, "low.pdf")
        val high = File(dir, "high.pdf")
        val weak = optimize.compress(source, low, CompressionLevel.LOW)
        val strong = optimize.compress(source, high, CompressionLevel.HIGH)
        assertTrue("${strong.resultBytes} <= ${weak.resultBytes}", strong.resultBytes <= weak.resultBytes)
    }

    /**
     * Checks that the longest side of a large image is reduced to the limit of the level.
     */
    @Test
    fun theLongestSideOfALargeImageIsReduced() {
        val source = pdfWithImage(photoBitmap(2400))
        val out = File(dir, "out.pdf")
        optimize.compress(source, out, CompressionLevel.HIGH)
        val image = firstImage(out)
        assertTrue("side ${image.width}", maxOf(image.width, image.height) <= CompressionLevel.HIGH.maxImageSide)
    }

    /**
     * Checks that images with transparency get smaller and keep their soft mask untouched.
     */
    @Test
    fun imagesWithTransparencyAreShrunkAndKeepTheirMask() {
        val source = pdfWithImage(translucentPhoto(1200))
        val out = File(dir, "out.pdf")
        val result = optimize.compress(source, out, CompressionLevel.MEDIUM)
        val image = firstImage(out)
        assertNotNull("the soft mask must survive", image.softMask)
        assertEquals("the mask is not touched", 1200, image.softMask.width)
        assertEquals("jpg", image.suffix)
        assertTrue("${result.originalBytes} -> ${result.resultBytes}", result.resultBytes < result.originalBytes / 2)
    }

    /**
     * Checks that a translucent image looks almost the same after the compression.
     */
    @Test
    fun aTranslucentImageLooksTheSameAfterTheCompression() {
        val source = pdfWithImage(translucentPhoto(1200))
        val out = File(dir, "out.pdf")
        optimize.compress(source, out, CompressionLevel.HIGH)
        val difference = meanDifference(source, out)
        assertTrue("average difference per channel: $difference", difference < 8.0)
    }

    /**
     * Checks that a photo with an opaque soft mask is also made smaller.
     */
    @Test
    fun aPhotoWithAnOpaqueSoftMaskIsShrunkToo() {
        val source = pdfWithImage(photoBitmap(1500, withAlphaChannel = true))
        val out = File(dir, "out.pdf")
        val result = optimize.compress(source, out, CompressionLevel.MEDIUM)
        assertNotNull(firstImage(out).softMask)
        assertTrue("${result.originalBytes} -> ${result.resultBytes}", result.resultBytes < result.originalBytes / 2)
    }

    /**
     * Checks that images drawn inside forms are compressed too.
     */
    @Test
    fun imagesInsideFormsAreCompressedToo() {
        val source = pdfWithImageInsideAForm(photoBitmap(1500))
        val out = File(dir, "out.pdf")
        val result = optimize.compress(source, out, CompressionLevel.MEDIUM)
        assertTrue("${result.originalBytes} -> ${result.resultBytes}", result.resultBytes < result.originalBytes / 2)
        PDDocument.load(out).use { doc ->
            val form = doc.getPage(0).resources.let { it.getXObject(it.xObjectNames.first()) } as PDFormXObject
            val inner = form.resources.let { it.getXObject(it.xObjectNames.first()) } as PDImageXObject
            assertEquals("jpg", inner.suffix)
        }
    }

    /**
     * Checks that images with a color-key mask are left as they were.
     */
    @Test
    fun imagesWithAColorKeyMaskAreLeftUntouched() {
        val file = File.createTempFile("colorkey", ".pdf", dir)
        PDDocument().use { doc ->
            val page = PDPage()
            doc.addPage(page)
            val image = LosslessFactory.createFromImage(doc, photoBitmap(1000))
            image.cosObject.setItem(COSName.MASK, COSArray().apply { repeat(6) { add(COSInteger.get(0L)) } })
            PDPageContentStream(doc, page).use { it.drawImage(image, 20f, 20f, 400f, 400f) }
            doc.save(file)
        }
        val out = File(dir, "out.pdf")
        optimize.compress(file, out, CompressionLevel.HIGH)
        assertEquals("png-like, not recompressed", "png", firstImage(out).suffix)
    }

    /**
     * Checks that a document that cannot be improved is never returned bigger than the original.
     */
    @Test
    fun aDocumentThatCannotBeImprovedIsReturnedAsItWas() {
        val tiny = pdfWithImage(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) })
        val out = File(dir, "out.pdf")
        val result = optimize.compress(tiny, out, CompressionLevel.LOW)
        assertTrue(result.resultBytes <= result.originalBytes)
    }

    /**
     * Checks that the last reported progress is one.
     */
    @Test
    fun theProgressReachesOne() {
        val progress = mutableListOf<Float>()
        optimize.compress(pdfWithImage(photoBitmap(300)), File(dir, "out.pdf")) { progress += it }
        assertEquals(1f, progress.last(), 0.001f)
    }
}
