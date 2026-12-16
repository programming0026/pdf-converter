package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.CompressionResult
import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.utils.PdfTestUtil.pageCount
import com.juniverse.gap.pdf.utils.PdfTestUtil.pdfWithPageWidths
import com.juniverse.gap.pdf.utils.PdfTestUtil.pdfWithStrokes
import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Tests of the small services: the page count of a PDF, the validation of the pages to read, the ZIP archives and the
 * compression of a PDF without images. Reading the text and compressing images need Android (fonts and bitmaps), so
 * they are not covered here.
 *
 * @author Java Universe
 */
class PdfMiscServicesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun output(): File = File(folder.root, "out-${System.nanoTime()}.bin")

    @Test
    fun pageCountReadsTheNumberOfPages() {
        assertEquals(3, PdfTextService().pageCount(pdfWithPageWidths(folder.root, 300f, 310f, 320f)))
    }

    @Test
    fun extractTextRejectsPagesOutsideTheDocument() {
        val source = pdfWithPageWidths(folder.root, 300f, 310f)

        assertThrows(InvalidInputException::class.java) { PdfTextService().extractText(source, listOf(3)) }
        assertThrows(InvalidInputException::class.java) { PdfTextService().extractText(source, emptyList()) }
    }

    @Test
    fun zipKeepsTheNamesAndTheContentOfEveryFile() {
        val a = folder.newFile("a.txt").apply { writeText("alpha") }
        val b = folder.newFile("b.txt").apply { writeText("beta") }
        val zip = output()

        ZipService().zip(listOf(a, b), zip)

        ZipFile(zip).use { archive ->
            assertEquals(listOf("a.txt", "b.txt"), archive.entries().toList().map { it.name })
            assertArrayEquals("alpha".toByteArray(), archive.getInputStream(archive.getEntry("a.txt")).readBytes())
            assertArrayEquals("beta".toByteArray(), archive.getInputStream(archive.getEntry("b.txt")).readBytes())
        }
    }

    @Test
    fun compressingADocumentWithoutImagesReturnsTheOriginalAndSavesNothing() {
        val source = pdfWithStrokes(folder.root, 50, 50)
        val out = output()
        val progress = mutableListOf<Float>()

        val result = PdfOptimizeService().compress(source, out) { progress += it }

        assertArrayEquals(source.readBytes(), out.readBytes())
        assertEquals(CompressionResult(source.length(), source.length()), result)
        assertEquals(0L, result.savedBytes)
        assertEquals(listOf(0.5f, 1f), progress)
        assertEquals(2, pageCount(out))
    }

    @Test
    fun compressRejectsFilesThatAreNotPdf() {
        val notPdf = folder.newFile("note.pdf").apply { writeText("hello") }

        assertThrows(InvalidInputException::class.java) { PdfOptimizeService().compress(notPdf, output()) }
    }

    @Test
    fun compressionResultNeverReportsNegativeSavings() {
        assertEquals(0L, CompressionResult(100, 150).savedBytes)
        assertEquals(40L, CompressionResult(100, 60).savedBytes)
        assertTrue(CompressionResult(100, 60).savedBytes > 0)
    }
}
