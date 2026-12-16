package com.juniverse.gap.pdf

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.juniverse.gap.pdf.convert.PdfLineExtractor
import com.juniverse.gap.pdf.convert.PdfToMarkdownConverter
import com.juniverse.gap.pdf.model.ConversionOptions
import com.juniverse.gap.pdf.model.ImagePageMode
import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.model.OcrLanguage
import com.juniverse.gap.pdf.model.OcrMode
import com.juniverse.gap.pdf.ocr.OcrEngine
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.context
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.newDir
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.textImage
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.textPdf
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests of the extraction of text and of the OCR with Tesseract, on a page that only has the picture of a text.
 *
 * @author Java Universe
 */
@RunWith(AndroidJUnit4::class)
class PdfTextAndOcrInstrumentedTest {

    private val dir = newDir()
    private val text = PdfTextService()
    private val english = listOf(OcrLanguage.ENGLISH)

    /** A PDF page that holds the picture of a text, with no digital text at all. */
    private fun scannedPdf(content: String): File {
        val out = File(dir, "scan-${System.nanoTime()}.pdf")
        PdfConversionService().imagesToPdf(listOf(textImage(dir, content)), out, ImagePageMode.A4)
        return out
    }

    @Test
    fun extractTextReadsTheWholeDocumentOrTheSelectedPages() {
        val source = textPdf(dir, "Alpha page", "Beta page", "Gamma page")

        val all = text.extractText(source)
        val second = text.extractText(source, listOf(2))

        assertTrue("Alpha page" in all && "Gamma page" in all)
        assertEquals("Beta page", second)
    }

    @Test
    fun extractTextRejectsPagesOutsideTheDocument() {
        assertThrows(InvalidInputException::class.java) { text.extractText(textPdf(dir, "One"), listOf(2)) }
    }

    @Test
    fun theOcrReadsTheTextOfAScannedPage() {
        OcrEngine(context).use { ocr ->
            val converter = PdfToMarkdownConverter(PdfLineExtractor(ocr))
            val out = File(dir, "out.md")

            val result = converter.convert(
                scannedPdf("HELLO WORLD"), out, ConversionOptions(ocrMode = OcrMode.AUTO, ocrLanguages = english),
            )

            assertEquals(listOf(1), result.ocrPages)
            assertTrue(out.readText(), out.readText().uppercase().contains("HELLO"))
        }
    }

    @Test
    fun aPageWithDigitalTextDoesNotNeedOcr() {
        OcrEngine(context).use { ocr ->
            val converter = PdfToMarkdownConverter(PdfLineExtractor(ocr))
            val out = File(dir, "out.md")

            val result = converter.convert(
                textPdf(dir, "This page already has digital text"), out,
                ConversionOptions(ocrMode = OcrMode.AUTO, ocrLanguages = english),
            )

            assertTrue(result.ocrPages.isEmpty())
            assertTrue(out.readText(), "digital text" in out.readText())
        }
    }

    @Test
    fun neverSkipsTheOcrEvenOnAScannedPage() {
        OcrEngine(context).use { ocr ->
            val result = PdfToMarkdownConverter(PdfLineExtractor(ocr)).convert(
                scannedPdf("HELLO WORLD"), File(dir, "out.md"),
                ConversionOptions(ocrMode = OcrMode.NEVER, ocrLanguages = english),
            )

            assertTrue(result.ocrPages.isEmpty())
        }
    }

    @Test
    fun alwaysRunsTheOcrOnEveryPage() {
        OcrEngine(context).use { ocr ->
            val result = PdfToMarkdownConverter(PdfLineExtractor(ocr)).convert(
                textPdf(dir, "Digital one", "Digital two"), File(dir, "out.md"),
                ConversionOptions(ocrMode = OcrMode.ALWAYS, ocrLanguages = english),
            )

            assertEquals(listOf(1, 2), result.ocrPages)
        }
    }

    @Test
    fun theProgressOfTheOcrReachesOne() {
        OcrEngine(context).use { ocr ->
            val progress = mutableListOf<Float>()

            PdfToMarkdownConverter(PdfLineExtractor(ocr)).convert(
                scannedPdf("HELLO"), File(dir, "out.md"),
                ConversionOptions(ocrMode = OcrMode.ALWAYS, ocrLanguages = english),
            ) { progress += it }

            assertEquals(1f, progress.last(), 0.001f)
        }
    }

    @Test
    fun theBundledLanguagesAreSpanishAndEnglish() {
        OcrEngine(context).use { assertEquals(setOf("eng", "spa"), it.availableLanguages().toSet()) }
    }
}
