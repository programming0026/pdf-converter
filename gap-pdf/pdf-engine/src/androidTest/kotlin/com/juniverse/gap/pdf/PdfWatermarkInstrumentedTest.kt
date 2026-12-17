package com.juniverse.gap.pdf

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.model.WatermarkOptions
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.newDir
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.textPdf
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests of the watermark drawn with the real font: it must be on every page, centered and inside the page.
 *
 * @author Java Universe
 */
@RunWith(AndroidJUnit4::class)
class PdfWatermarkInstrumentedTest {

    private val edit = PdfEditService()
    private val text = PdfTextService()
    private val dir = newDir()

    /** Collects where every glyph of the page starts. */
    private class GlyphPositions : PDFTextStripper() {
        val xs = mutableListOf<Float>()
        val ys = mutableListOf<Float>()

        /**
         * Records where each glyph starts, then continues with the normal extraction.
         *
         * @param text the position of the glyph
         */
        override fun processTextPosition(text: TextPosition) {
            xs += text.textMatrix.translateX
            ys += text.textMatrix.translateY
            super.processTextPosition(text)
        }
    }

    /**
     * Applies a watermark to a PDF.
     *
     * @param source the PDF to mark
     * @param options the watermark options
     * @return the marked PDF
     */
    private fun watermarked(source: File, options: WatermarkOptions): File =
        File(dir, "out-${System.nanoTime()}.pdf").also { edit.watermark(source, it, options) }

    /**
     * Checks that the watermark is on every page and the original text is kept.
     */
    @Test
    fun theWatermarkIsOnEveryPageAndTheOriginalTextIsKept() {
        val out = watermarked(textPdf(dir, "First page", "Second page"), WatermarkOptions("CONFIDENCIAL"))

        assertEquals(2, text.pageCount(out))
        for (page in 1..2) {
            // The rotated text is split into pieces by the extractor, so the line breaks are ignored.
            val content = text.extractText(out, listOf(page)).replace(Regex("\\s"), "")
            assertTrue(content, "CONFIDENCIAL" in content)
        }
        assertTrue("First page" in text.extractText(out, listOf(1)))
        assertTrue("Second page" in text.extractText(out, listOf(2)))
    }

    /**
     * Checks that the glyphs of a long watermark stay inside the page at several angles.
     */
    @Test
    fun aLongTextAtAnyAngleStaysInsideThePage() {
        val long = "DOCUMENTO CONFIDENCIAL - NO DISTRIBUIR"
        for (angle in listOf(0, 45, 90)) {
            val out = watermarked(textPdf(dir, "Page"), WatermarkOptions(long, angle = angle, fontSize = 150f))

            PDDocument.load(out).use { doc ->
                val stripper = GlyphPositions()
                stripper.getText(doc)
                val page = doc.getPage(0).mediaBox
                assertTrue(stripper.xs.isNotEmpty())
                assertTrue("x at $angle°: ${stripper.xs.minOrNull()}..${stripper.xs.maxOrNull()}",
                    stripper.xs.all { it in 0f..page.width })
                assertTrue("y at $angle°: ${stripper.ys.minOrNull()}..${stripper.ys.maxOrNull()}",
                    stripper.ys.all { it in 0f..page.height })
            }
        }
    }

    /**
     * Checks that accents and curly quotes are drawn without failing.
     */
    @Test
    fun accentsAndCurlyQuotesAreDrawn() {
        val out = watermarked(textPdf(dir, "Page"), WatermarkOptions("“Año” – €"))

        assertEquals(1, text.pageCount(out))
    }

    /**
     * Checks that characters that cannot be drawn are rejected and no file is written.
     */
    @Test
    fun charactersThatCannotBeDrawnAreRejectedAndNothingIsWritten() {
        val out = File(dir, "never.pdf")

        assertThrows(InvalidInputException::class.java) {
            edit.watermark(textPdf(dir, "Page"), out, WatermarkOptions("ABC 中文"))
        }

        assertTrue(!out.exists())
    }

    /**
     * Checks that a blank watermark text is rejected.
     */
    @Test
    fun aBlankTextIsRejected() {
        assertThrows(InvalidInputException::class.java) {
            edit.watermark(textPdf(dir, "Page"), File(dir, "never.pdf"), WatermarkOptions("   "))
        }
    }
}
