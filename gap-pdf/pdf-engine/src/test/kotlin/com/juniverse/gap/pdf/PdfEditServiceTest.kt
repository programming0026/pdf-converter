package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.utils.PdfTestUtil.pageCount
import com.juniverse.gap.pdf.utils.PdfTestUtil.pageWidths
import com.juniverse.gap.pdf.utils.PdfTestUtil.pdfWithPageWidths
import com.juniverse.gap.pdf.utils.PdfTestUtil.rotations
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Tests of the rotation, the extraction and the merge of PDFs. The pages are told apart by their width.
 *
 * @author Java Universe
 */
class PdfEditServiceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val edit = PdfEditService()

    private fun pdf(vararg widths: Float): File = pdfWithPageWidths(folder.root, *widths)

    private fun output(): File = File(folder.root, "out-${System.nanoTime()}.pdf")

    @Test
    fun rotateTurnsEveryPageWhenNoPagesAreGiven() {
        val out = output()

        edit.rotate(pdf(300f, 310f, 320f), out, 90)

        assertEquals(listOf(90, 90, 90), rotations(out))
    }

    @Test
    fun rotateOnlyTurnsTheSelectedPages() {
        val out = output()

        edit.rotate(pdf(300f, 310f, 320f), out, 180, pages = setOf(2))

        assertEquals(listOf(0, 180, 0), rotations(out))
    }

    @Test
    fun rotateAddsToTheRotationThePageAlreadyHas() {
        val first = output()
        val second = output()
        edit.rotate(pdf(300f, 310f), first, 90)

        edit.rotate(first, second, 270, pages = setOf(1))

        assertEquals(listOf(0, 90), rotations(second))
    }

    @Test
    fun rotateAcceptsNegativeAnglesAndKeepsTheResultBetween0And359() {
        val out = output()

        edit.rotate(pdf(300f), out, -90)

        assertEquals(listOf(270), rotations(out))
    }

    @Test
    fun rotateRejectsAnglesThatAreNotMultiplesOf90WithoutWritingAnything() {
        val out = output()

        assertThrows(InvalidInputException::class.java) { edit.rotate(pdf(300f), out, 45) }

        assertFalse(out.exists())
    }

    @Test
    fun rotateRejectsFilesThatAreNotPdf() {
        val notPdf = folder.newFile("note.pdf").apply { writeText("hello") }

        assertThrows(InvalidInputException::class.java) { edit.rotate(notPdf, output(), 90) }
    }

    @Test
    fun extractPagesKeepsTheRequestedPagesInTheRequestedOrder() {
        val out = output()

        edit.extractPages(pdf(300f, 310f, 320f, 330f), out, listOf(3, 1))

        assertEquals(listOf(320f, 300f), pageWidths(out))
    }

    @Test
    fun extractPagesRejectsAnEmptySelectionAndPagesOutsideTheDocument() {
        val source = pdf(300f, 310f)

        assertThrows(InvalidInputException::class.java) { edit.extractPages(source, output(), emptyList()) }
        assertThrows(InvalidInputException::class.java) { edit.extractPages(source, output(), listOf(3)) }
        assertThrows(InvalidInputException::class.java) { edit.extractPages(source, output(), listOf(0)) }
    }

    @Test
    fun mergeJoinsTheDocumentsInTheGivenOrder() {
        val out = output()

        edit.merge(listOf(pdf(300f, 310f), pdf(400f), pdf(500f, 510f)), out)

        assertEquals(listOf(300f, 310f, 400f, 500f, 510f), pageWidths(out))
    }

    @Test
    fun mergeNeedsAtLeastTwoDocuments() {
        assertThrows(InvalidInputException::class.java) { edit.merge(listOf(pdf(300f)), output()) }
        assertThrows(InvalidInputException::class.java) { edit.merge(emptyList(), output()) }
    }

    @Test
    fun mergeKeepsTheSourcesUntouched() {
        val a = pdf(300f)
        val b = pdf(400f, 410f)

        edit.merge(listOf(a, b), output())

        assertEquals(1, pageCount(a))
        assertEquals(2, pageCount(b))
    }
}
