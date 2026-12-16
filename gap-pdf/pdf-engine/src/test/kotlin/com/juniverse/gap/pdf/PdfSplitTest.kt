package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.utils.PdfTestUtil.pageCount
import com.juniverse.gap.pdf.utils.PdfTestUtil.pdfWithStrokes
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Tests of the division of a PDF, with pages of very different weight (see [com.juniverse.gap.pdf.utils.PdfTestUtil]).
 *
 * @author Java Universe
 */
class PdfSplitTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val edit = PdfEditService()

    private fun pdf(vararg strokes: Int): File = pdfWithStrokes(folder.root, *strokes)

    private fun pagesOf(file: File): Int = pageCount(file)

    @Test
    fun splitByPagesCreatesTheExpectedPartsInOrder() {
        val parts = edit.splitByPages(pdf(10, 10, 10, 10, 10, 10, 10), folder.newFolder(), "doc", 3)

        assertEquals(listOf("doc_parte_1.pdf", "doc_parte_2.pdf", "doc_parte_3.pdf"), parts.map { it.name })
        assertEquals(listOf(3, 3, 1), parts.map { pagesOf(it) })
    }

    @Test
    fun splitByPagesPadsThePartNumbersWhenThereAreTenOrMore() {
        val parts = edit.splitByPages(pdf(*IntArray(10) { 5 }), folder.newFolder(), "doc", 1)

        assertEquals("doc_parte_01.pdf", parts.first().name)
        assertEquals("doc_parte_10.pdf", parts.last().name)
    }

    @Test
    fun splitByPagesRejectsLessThanOnePagePerFile() {
        assertThrows(InvalidInputException::class.java) {
            edit.splitByPages(pdf(5), folder.newFolder(), "doc", 0)
        }
    }

    @Test
    fun splitByMaxSizeKeepsEveryPartWithinTheLimitEvenWhenPagesWeighDifferently() {
        // 4 heavy pages followed by 16 light ones: the average size suggests 2 parts, but the first one
        // would hold all the heavy pages.
        val source = pdf(*IntArray(20) { if (it < 4) 3000 else 5 })
        val limit = source.length() * 5 / 12

        val parts = edit.splitByMaxSize(source, folder.newFolder(), "doc", limit)

        assertTrue("every part must fit: ${parts.map { it.length() }} <= $limit", parts.all { it.length() <= limit })
        assertEquals(20, parts.sumOf { pagesOf(it) })
        assertTrue(parts.size > 2)
    }

    @Test
    fun splitByMaxSizeDeliversTheOriginalWhenItAlreadyFits() {
        val source = pdf(10, 10, 10)

        val parts = edit.splitByMaxSize(source, folder.newFolder(), "doc", source.length() + 1)

        assertEquals(listOf("doc_parte_1.pdf"), parts.map { it.name })
        assertArrayEquals(source.readBytes(), parts.single().readBytes())
    }

    @Test
    fun splitByMaxSizeKeepsAPageBiggerThanTheLimitOnItsOwn() {
        val parts = edit.splitByMaxSize(pdf(2000, 2000, 2000), folder.newFolder(), "doc", 1)

        assertEquals(listOf(1, 1, 1), parts.map { pagesOf(it) })
    }

    @Test
    fun splitByMaxSizeNamesThePartsWithoutLeavingTemporaryFiles() {
        val dir = folder.newFolder()
        edit.splitByMaxSize(pdf(*IntArray(12) { 400 }), dir, "doc", 1)

        val names = dir.list()!!.sorted()
        assertEquals(12, names.size)
        assertTrue(names.all { it.endsWith(".pdf") })
        assertEquals("doc_parte_01.pdf", names.first())
    }

    @Test
    fun splitByMaxSizeRejectsANonPositiveLimit() {
        assertThrows(InvalidInputException::class.java) {
            edit.splitByMaxSize(pdf(5), folder.newFolder(), "doc", 0)
        }
    }
}
