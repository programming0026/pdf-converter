package com.juniverse.gap.pdf.utils

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import java.io.File
import kotlin.random.Random

/**
 * Builds and reads the PDF files of the tests. The documents have no text, fonts or images, so they can be created
 * without Android: a page is told apart by its width, and its weight in bytes is the number of random strokes.
 *
 * @author Java Universe
 */
object PdfTestUtil {

    /** Height of every generated page. */
    private const val PAGE_HEIGHT = 700f

    /**
     * Creates a PDF whose pages have the given number of random strokes.
     *
     * @param dir the folder the file is created in
     * @param strokes the number of strokes of each page
     * @return the PDF file
     */
    fun pdfWithStrokes(dir: File, vararg strokes: Int): File {
        val file = File.createTempFile("test", ".pdf", dir)
        val random = Random(42)
        PDDocument().use { doc ->
            for (count in strokes) {
                val page = PDPage(PDRectangle(500f, PAGE_HEIGHT))
                doc.addPage(page)
                PDPageContentStream(doc, page).use { content ->
                    repeat(count) {
                        content.moveTo(random.nextFloat() * 500, random.nextFloat() * PAGE_HEIGHT)
                        content.lineTo(random.nextFloat() * 500, random.nextFloat() * PAGE_HEIGHT)
                        content.stroke()
                    }
                }
            }
            doc.save(file)
        }
        return file
    }

    /**
     * Creates a PDF with empty pages of the given widths, to tell the pages apart after an operation.
     *
     * @param dir the folder the file is created in
     * @param widths the width of each page
     * @return the PDF file
     */
    fun pdfWithPageWidths(dir: File, vararg widths: Float): File {
        val file = File.createTempFile("test", ".pdf", dir)
        PDDocument().use { doc ->
            widths.forEach { doc.addPage(PDPage(PDRectangle(it, PAGE_HEIGHT))) }
            doc.save(file)
        }
        return file
    }

    /**
     * Counts the pages of a PDF.
     *
     * @param file the PDF file
     * @return the number of pages
     */
    fun pageCount(file: File): Int = PDDocument.load(file).use { it.numberOfPages }

    /**
     * Reads the width of every page, which tells them apart in [pdfWithPageWidths].
     *
     * @param file the PDF file
     * @return the width of each page, in order
     */
    fun pageWidths(file: File): List<Float> =
        PDDocument.load(file).use { doc -> doc.pages.map { it.mediaBox.width } }

    /**
     * Reads the rotation of every page.
     *
     * @param file the PDF file
     * @return the rotation of each page in degrees, in order
     */
    fun rotations(file: File): List<Int> = PDDocument.load(file).use { doc -> doc.pages.map { it.rotation } }
}
