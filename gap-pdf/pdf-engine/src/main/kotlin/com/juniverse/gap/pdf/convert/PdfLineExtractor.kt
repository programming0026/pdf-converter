package com.juniverse.gap.pdf.convert

import com.juniverse.gap.pdf.PdfFiles
import com.juniverse.gap.pdf.PdfPageRenderer
import com.juniverse.gap.pdf.model.ConversionOptions
import com.juniverse.gap.pdf.model.ExtractionResult
import com.juniverse.gap.pdf.model.OcrMode
import com.juniverse.gap.pdf.model.PdfEngineException
import com.juniverse.gap.pdf.model.TextLine
import com.juniverse.gap.pdf.ocr.OcrEngine
import com.juniverse.gap.pdf.text.LineCollectingStripper
import java.io.File

/**
 * Extracts lines page by page: digital text and, if needed, OCR (logic of `PdfToMarkdownConverterImpl`).
 *
 * @property ocrEngine the OCR used for pages without enough digital text
 * @property ocrDpi the resolution used to render pages for the OCR
 * @property minTextChars in AUTO mode, a page with fewer characters than this is sent to OCR
 *
 * @author Java Universe
 */
class PdfLineExtractor(
    private val ocrEngine: OcrEngine,
    private val ocrDpi: Int = 300,
    private val minTextChars: Int = 20,
) {

    /**
     * Extracts the lines of every page.
     *
     * @param input the PDF to read
     * @param options the conversion options
     * @param password the password of the PDF, if any
     * @param onProgress receives the progress between 0 and 1
     * @return the lines, the page count and the pages that used OCR
     * @throws PdfEngineException if the PDF forbids extracting its content
     */
    fun extract(
        input: File,
        options: ConversionOptions,
        password: String = "",
        onProgress: (Float) -> Unit = {},
    ): ExtractionResult {
        val allLines = mutableListOf<TextLine>()
        val ocrPages = mutableListOf<Int>()

        PdfFiles.open(input, password).use { doc ->
            if (doc.isEncrypted && !doc.currentAccessPermission.canExtractContent()) {
                throw PdfEngineException("El PDF no permite extraer su contenido")
            }
            val pageCount = doc.numberOfPages
            var renderer: PdfPageRenderer? = null
            try {
                for (pageNumber in 1..pageCount) {
                    var lines = if (options.ocrMode == OcrMode.ALWAYS) emptyList() else digitalLines(doc, pageNumber)
                    if (needsOcr(lines, options.ocrMode)) {
                        val pageRenderer = renderer ?: PdfPageRenderer(input).also { renderer = it }
                        val bitmap = pageRenderer.render(pageNumber - 1, ocrDpi)
                        lines = try {
                            ocrEngine.recognize(bitmap, pageNumber, options.ocrLanguages, ocrDpi)
                        } finally {
                            bitmap.recycle()
                        }
                        ocrPages += pageNumber
                    }
                    allLines += lines
                    onProgress(pageNumber.toFloat() / pageCount)
                }
            } finally {
                renderer?.close()
            }
            return ExtractionResult(allLines, pageCount, ocrPages)
        }
    }

    /**
     * Extracts the digital text of a single page.
     *
     * @param doc the loaded PDF
     * @param pageNumber the page number (1-based)
     * @return the text lines of the page
     */
    private fun digitalLines(doc: com.tom_roush.pdfbox.pdmodel.PDDocument, pageNumber: Int): List<TextLine> {
        val stripper = LineCollectingStripper().apply {
            startPage = pageNumber
            endPage = pageNumber
        }
        stripper.getText(doc)
        return stripper.lines
    }

    /**
     * Decides whether a page must be processed with OCR.
     *
     * @param digital the digital lines of the page
     * @param mode the configured OCR mode
     * @return true if OCR must run
     */
    private fun needsOcr(digital: List<TextLine>, mode: OcrMode) = when (mode) {
        OcrMode.NEVER -> false
        OcrMode.ALWAYS -> true
        OcrMode.AUTO -> digital.sumOf { it.text.trim().length } < minTextChars
    }
}
