package com.juniverse.gap.pdf

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.newDir
import com.juniverse.gap.pdf.utils.AndroidPdfTestUtil.textPdf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests of the extraction of text.
 *
 * @author Java Universe
 */
@RunWith(AndroidJUnit4::class)
class PdfTextInstrumentedTest {

    private val dir = newDir()
    private val text = PdfTextService()

    /**
     * Checks that the text of the whole document, or only of the selected pages, is extracted.
     */
    @Test
    fun extractTextReadsTheWholeDocumentOrTheSelectedPages() {
        val source = textPdf(dir, "Alpha page", "Beta page", "Gamma page")
        val all = text.extractText(source)
        val second = text.extractText(source, listOf(2))
        assertTrue("Alpha page" in all && "Gamma page" in all)
        assertEquals("Beta page", second)
    }

    /**
     * Checks that extracting the text of a page outside the document is rejected.
     */
    @Test
    fun extractTextRejectsPagesOutsideTheDocument() {
        assertThrows(InvalidInputException::class.java) { text.extractText(textPdf(dir, "One"), listOf(2)) }
    }
}
