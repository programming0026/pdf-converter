package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.WatermarkOptions
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.multipdf.Splitter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.text.Normalizer
import kotlin.math.ceil

/**
 * Page organization and editing (logic ported from `PdfEditServiceImpl` in sbj-pdf).
 *
 * @author Java Universe
 */
class PdfEditService {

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
     * Splits the PDF into files of `pagesPerFile` pages.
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
        PdfFiles.open(input, password).use { doc ->
            val parts = Splitter().apply { setSplitAtPage(pagesPerFile) }.split(doc)
            val digits = parts.size.toString().length
            return parts.mapIndexed { i, part ->
                val file = File(outputDir, "${baseName}_parte_${(i + 1).toString().padStart(digits, '0')}.pdf")
                part.use { it.save(file) }
                file
            }
        }
    }

    /**
     * Splits the PDF trying to keep each file below `maxBytes`, estimating the pages per file from the total size.
     *
     * @param input the PDF to split
     * @param outputDir the folder the parts are written to
     * @param baseName the prefix of the part names
     * @param maxBytes the approximate maximum size of each part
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
        val totalPages = PdfFiles.open(input, password).use { it.numberOfPages }
        val documents = ceil(input.length().toDouble() / maxBytes).toInt().coerceIn(1, totalPages)
        val pagesPerFile = ceil(totalPages.toDouble() / documents).toInt()
        return splitByPages(input, outputDir, baseName, pagesPerFile, password)
    }

    /**
     * Stamps a centered, rotated text on every page (the original version fixed it at 300,400).
     *
     * @param input the source PDF
     * @param output the file the result is written to
     * @param options the text, angle, opacity and size of the watermark
     * @param password the password of the source, if any
     * @throws InvalidInputException if the text has nothing printable
     */
    fun watermark(input: File, output: File, options: WatermarkOptions, password: String = "") {
        val text = sanitizeForWinAnsi(options.text)
        PdfValidator.ensure(text.isNotBlank()) { "El texto de la marca de agua no es válido" }
        val font = PDType1Font.HELVETICA_BOLD

        PdfFiles.open(input, password).use { doc ->
            for (page in doc.pages) {
                val box = page.cropBox ?: page.mediaBox
                val textWidth = font.getStringWidth(text) / 1000f * options.fontSize
                val radians = Math.toRadians(options.angle.toDouble())
                val centerX = box.lowerLeftX + box.width / 2f
                val centerY = box.lowerLeftY + box.height / 2f
                val offsetX = -textWidth / 2f
                val offsetY = -options.fontSize / 3f

                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply {
                        nonStrokingAlphaConstant = options.opacity.coerceIn(0.05f, 1f)
                    })
                    cs.beginText()
                    cs.setFont(font, options.fontSize)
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

    /**
     * Helvetica only supports WinAnsi: exotic accents are decomposed and anything not representable is dropped.
     *
     * @param text the text to clean
     * @return the text with only printable WinAnsi characters
     */
    private fun sanitizeForWinAnsi(text: String): String {
        val kept = StringBuilder()
        for (ch in text.trim()) {
            if (ch.code in 32..126 || ch.code in 160..255) {
                kept.append(ch)
            } else {
                val base = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
                    .filter { it.code in 32..126 }
                kept.append(base)
            }
        }
        return kept.toString()
    }
}
