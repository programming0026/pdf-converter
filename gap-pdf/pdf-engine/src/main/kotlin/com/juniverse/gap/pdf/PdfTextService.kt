package com.juniverse.gap.pdf

import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

/**
 * Text extraction from a PDF.
 *
 * @author Java Universe
 */
class PdfTextService {

    /**
     * Extracts the digital text of the whole document or of the given pages (1-based).
     *
     * @param input the PDF to read
     * @param pages the pages to read, or null for all
     * @param password the password of the PDF, if any
     * @return the extracted text
     * @throws InvalidInputException if the pages are outside the document
     */
    fun extractText(input: File, pages: List<Int>? = null, password: String = ""): String =
        PdfFiles.open(input, password).use { doc ->
            val selected = pages ?: (1..doc.numberOfPages).toList()
            PdfValidator.validatePages(selected, doc.numberOfPages)
            val stripper = PDFTextStripper()
            if (pages == null) {
                stripper.getText(doc).trim()
            } else {
                selected.joinToString("\n\n") { page ->
                    stripper.startPage = page
                    stripper.endPage = page
                    stripper.getText(doc).trim()
                }
            }
        }

    /**
     * Counts the pages of a PDF.
     *
     * @param input the PDF to read
     * @param password the password of the PDF, if any
     * @return the number of pages
     */
    fun pageCount(input: File, password: String = ""): Int =
        PdfFiles.open(input, password).use { it.numberOfPages }
}
