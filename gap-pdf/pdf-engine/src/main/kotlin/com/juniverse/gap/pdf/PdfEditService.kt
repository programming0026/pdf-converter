package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.WatermarkOptions
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Page organization and editing (logic ported from `PdfEditServiceImpl` in sbj-pdf).
 *
 * @author Java Universe
 */
class PdfEditService {

    private companion object {
        /** Extension of a part whose final name is not known yet. */
        const val PART_SUFFIX = ".part"
    }

    /**
     * Rotates the given pages; when `pages` is null the whole document is rotated.
     *
     * @param input the source PDF
     * @param output the file the result is written to
     * @param angle the rotation in degrees, a multiple of 90
     * @param pages the pages to rotate (1-based), or null for all
     * @param password the password of the source, if any
     * @throws InvalidInputException if the angle is not a multiple of 90
     */
    fun rotate(input: File, output: File, angle: Int, pages: Set<Int>? = null, password: String = "") {
        PdfValidator.ensure(angle % 90 == 0) { "El ángulo debe ser múltiplo de 90°" }
        PdfFiles.open(input, password).use { doc ->
            doc.pages.forEachIndexed { index, page ->
                if (pages == null || (index + 1) in pages) {
                    page.rotation = Math.floorMod(page.rotation + angle, 360)
                }
            }
            doc.save(output)
        }
    }

    /**
     * Creates a new PDF with only the given pages, in the given order.
     *
     * @param input the source PDF
     * @param output the file the new PDF is written to
     * @param pages the pages to extract (1-based)
     * @param password the password of the source, if any
     * @throws InvalidInputException if the page list is empty or outside the document
     */
    fun extractPages(input: File, output: File, pages: List<Int>, password: String = "") {
        PdfFiles.open(input, password).use { source ->
            PdfValidator.validatePages(pages, source.numberOfPages)
            PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { target ->
                pages.forEach { target.importPage(source.getPage(it - 1)) }
                target.save(output)
            }
        }
    }

    /**
     * Merges several PDFs into one.
     *
     * @param inputs the PDFs to merge, in order
     * @param output the file the merged PDF is written to
     * @throws InvalidInputException if fewer than two PDFs are given
     */
    fun merge(inputs: List<File>, output: File) {
        PdfValidator.ensure(inputs.size >= 2) { "Selecciona al menos dos PDF" }
        val merger = PDFMergerUtility()
        inputs.forEach { merger.addSource(it) }
        merger.destinationFileName = output.absolutePath
        merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
    }

    /**
     * Splits the PDF into files of `pagesPerFile` pages. Each part is built, saved and closed before the next
     * one, so only one part is in memory at a time, however big the document is.
     *
     * @param input the PDF to split
     * @param outputDir the folder the parts are written to
     * @param baseName the prefix of the part names
     * @param pagesPerFile the pages of each part, at least 1
     * @param password the password of the source, if any
     * @return the created files, in order
     * @throws InvalidInputException if `pagesPerFile` is less than 1
     */
    fun splitByPages(
        input: File,
        outputDir: File,
        baseName: String,
        pagesPerFile: Int,
        password: String = "",
    ): List<File> {
        PdfValidator.ensure(pagesPerFile >= 1) { "Debe haber al menos una página por archivo" }
        outputDir.mkdirs()
        PdfFiles.open(input, password).use { source ->
            val totalPages = source.numberOfPages
            val parts = ceil(totalPages.toDouble() / pagesPerFile).toInt()
            val digits = parts.toString().length
            return (0 until parts).map { part ->
                val first = part * pagesPerFile
                val file = File(outputDir, partName(baseName, part + 1, digits))
                writePart(source, first, min(pagesPerFile, totalPages - first), file)
                file
            }
        }
    }

    /**
     * Splits the PDF so that no file is bigger than `maxBytes`. The pages per file are first estimated from the
     * total size, then every part is measured and, if it is too big, rebuilt with half of the pages, so a
     * document whose pages weigh very differently is still kept within the limit. A single page that is bigger
     * than `maxBytes` cannot be divided further and is kept as a file of its own.
     * A document that already fits (and has no password) is delivered as it is, in a single file.
     *
     * @param input the PDF to split
     * @param outputDir the folder the parts are written to
     * @param baseName the prefix of the part names
     * @param maxBytes the maximum size of each part
     * @param password the password of the source, if any
     * @return the created files, in order
     * @throws InvalidInputException if `maxBytes` is not positive
     */
    fun splitByMaxSize(
        input: File,
        outputDir: File,
        baseName: String,
        maxBytes: Long,
        password: String = "",
    ): List<File> {
        PdfValidator.ensure(maxBytes > 0) { "El tamaño máximo debe ser positivo" }
        outputDir.mkdirs()
        if (password.isEmpty() && input.length() <= maxBytes) {
            val single = File(outputDir, partName(baseName, 1, 1))
            input.copyTo(single, overwrite = true)
            return listOf(single)
        }
        PdfFiles.open(input, password).use { source ->
            val totalPages = source.numberOfPages
            val estimatedParts = ceil(input.length().toDouble() / maxBytes).toInt().coerceIn(1, totalPages)
            val pagesPerFile = ceil(totalPages.toDouble() / estimatedParts).toInt()
            val parts = mutableListOf<File>()
            var first = 0
            while (first < totalPages) {
                var pages = min(pagesPerFile, totalPages - first)
                // The final name depends on how many parts there are, which is only known at the end.
                val file = File(outputDir, "${baseName}_parte_${parts.size + 1}$PART_SUFFIX")
                writePart(source, first, pages, file)
                while (file.length() > maxBytes && pages > 1) {
                    pages = max(1, pages / 2)
                    writePart(source, first, pages, file)
                }
                parts += file
                first += pages
            }
            val digits = parts.size.toString().length
            return parts.mapIndexed { index, file ->
                File(outputDir, partName(baseName, index + 1, digits)).also { file.renameTo(it) }
            }
        }
    }

    /**
     * Saves a range of pages of the source document as a new PDF.
     *
     * @param source the document the pages are taken from
     * @param first the index (0-based) of the first page
     * @param count the number of pages
     * @param file the file the part is written to; it is overwritten if it exists
     */
    private fun writePart(source: PDDocument, first: Int, count: Int, file: File) {
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { part ->
            for (index in first until first + count) part.importPage(source.getPage(index))
            part.save(file)
        }
    }

    /**
     * Builds the name of a part, with the number padded so the parts sort correctly.
     *
     * @param baseName the prefix of the part names
     * @param number the number of the part (1-based)
     * @param digits the number of digits to pad to
     * @return the file name
     */
    private fun partName(baseName: String, number: Int, digits: Int): String =
        "${baseName}_parte_${number.toString().padStart(digits, '0')}.pdf"

    /**
     * Stamps a centered, rotated text on every page (the original version fixed it at 300,400). A text that would
     * not fit inside the page once rotated is shrunk.
     *
     * @param input the source PDF
     * @param output the file the result is written to
     * @param options the text, angle, opacity and size of the watermark
     * @param password the password of the source, if any
     * @throws InvalidInputException if the text has nothing printable or has characters that cannot be drawn
     */
    fun watermark(input: File, output: File, options: WatermarkOptions, password: String = "") {
        val text = WatermarkLayout.toWinAnsi(options.text)
        PdfValidator.ensure(text.isNotBlank()) { "El texto de la marca de agua no es válido" }
        val font = PDType1Font.HELVETICA_BOLD

        PdfFiles.open(input, password).use { doc ->
            for (page in doc.pages) {
                val box = page.cropBox ?: page.mediaBox
                val widthPerPoint = font.getStringWidth(text) / 1000f
                // A long text is shrunk so that, once rotated, it stays inside the page.
                val fontSize = WatermarkLayout.fitFontSize(
                    options.fontSize, widthPerPoint, box.width, box.height, options.angle,
                )
                val textWidth = widthPerPoint * fontSize
                val radians = Math.toRadians(options.angle.toDouble())
                val centerX = box.lowerLeftX + box.width / 2f
                val centerY = box.lowerLeftY + box.height / 2f
                val offsetX = -textWidth / 2f
                val offsetY = -fontSize / 3f

                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply {
                        nonStrokingAlphaConstant = options.opacity.coerceIn(0.05f, 1f)
                    })
                    cs.beginText()
                    cs.setFont(font, fontSize)
                    cs.setNonStrokingColor(128, 128, 128)
                    val matrix = Matrix.getRotateInstance(radians, centerX, centerY)
                    matrix.translate(offsetX, offsetY)
                    cs.setTextMatrix(matrix)
                    cs.showText(text)
                    cs.endText()
                }
            }
            doc.save(output)
        }
    }
}
