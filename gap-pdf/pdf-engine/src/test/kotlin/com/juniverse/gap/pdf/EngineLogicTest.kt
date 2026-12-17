package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.InvalidInputException
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests of the engine logic that does not need Android.
 *
 * @author Java Universe
 */
class EngineLogicTest {

    /**
     * Checks that ranges and single pages, mixed and unordered, become a sorted list without repeats.
     */
    @Test
    fun pageSelectionParsesRangesAndSingles() {
        assertEquals(listOf(1, 2, 3, 5, 8, 9), PageSelection.parse("1-3, 5; 8-9, 2", 10))
    }

    /**
     * Checks that page zero, backwards ranges, ranges past the end, text and blank input are rejected.
     */
    @Test
    fun pageSelectionRejectsInvalidInput() {
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("0", 5) }
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("3-1", 5) }
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("2-9", 5) }
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("abc", 5) }
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("  ", 5) }
    }

    /**
     * Checks that only files that start with the `%PDF-` signature are accepted as PDF.
     */
    @Test
    fun validatePdfChecksTheSignature() {
        val pdf = File.createTempFile("valid", ".pdf").apply { writeText("%PDF-1.7"); deleteOnExit() }
        val fake = File.createTempFile("fake", ".pdf").apply { writeText("not a pdf"); deleteOnExit() }
        val empty = File.createTempFile("empty", ".pdf").apply { deleteOnExit() }
        PdfValidator.validatePdf(pdf)
        assertThrows(InvalidInputException::class.java) { PdfValidator.validatePdf(fake) }
        assertThrows(InvalidInputException::class.java) { PdfValidator.validatePdf(empty) }
    }

    /**
     * Checks that pages outside the document, an empty selection and a resolution out of range are rejected.
     */
    @Test
    fun validatePagesAndDpiRejectOutOfRangeValues() {
        PdfValidator.validatePages(listOf(1, 5), 5)
        assertThrows(InvalidInputException::class.java) { PdfValidator.validatePages(listOf(6), 5) }
        assertThrows(InvalidInputException::class.java) { PdfValidator.validatePages(emptyList(), 5) }
        PdfValidator.validateDpi(150)
        assertThrows(InvalidInputException::class.java) { PdfValidator.validateDpi(71) }
        assertThrows(InvalidInputException::class.java) { PdfValidator.validateDpi(601) }
    }
}
