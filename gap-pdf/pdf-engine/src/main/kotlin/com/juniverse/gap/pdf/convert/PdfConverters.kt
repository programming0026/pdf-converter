package com.juniverse.gap.pdf.convert

import com.juniverse.gap.pdf.model.ConversionOptions
import com.juniverse.gap.pdf.model.ExtractionResult
import com.juniverse.gap.pdf.model.OcrLanguage
import com.juniverse.gap.pdf.model.OcrMode
import com.juniverse.gap.pdf.text.DocumentStructurer
import com.juniverse.gap.pdf.text.DocxWriter
import com.juniverse.gap.pdf.text.MarkdownWriter
import java.io.File

/**
 * PDF → Markdown conversion.
 *
 * @author Java Universe
 */
class PdfToMarkdownConverter(private val extractor: PdfLineExtractor) {

    /**
     * Writes the `.md` file and returns which pages needed OCR.
     *
     * @param input the PDF to convert
     * @param output the Markdown file to create
     * @param options the conversion options
     * @param password the password of the PDF, if any
     * @param onProgress receives the progress between 0 and 1
     * @return the extraction result
     */
    fun convert(
        input: File,
        output: File,
        options: ConversionOptions,
        password: String = "",
        onProgress: (Float) -> Unit = {},
    ): ExtractionResult {
        val result = extractor.extract(input, options, password, onProgress)
        val blocks = DocumentStructurer.analyze(result.lines, options)
        output.writeText(MarkdownWriter.write(blocks), Charsets.UTF_8)
        return result
    }
}

/**
 * Native PDF → DOCX conversion (no server): same structure detection as Markdown.
 *
 * @author Java Universe
 */
class PdfToDocxConverter(private val extractor: PdfLineExtractor) {

    /**
     * Writes the `.docx` file and returns which pages needed OCR.
     *
     * @param input the PDF to convert
     * @param output the DOCX file to create
     * @param options the conversion options
     * @param password the password of the PDF, if any
     * @param onProgress receives the progress between 0 and 1
     * @return the extraction result
     */
    fun convert(
        input: File,
        output: File,
        options: ConversionOptions,
        password: String = "",
        onProgress: (Float) -> Unit = {},
    ): ExtractionResult {
        val result = extractor.extract(input, options, password, onProgress)
        val blocks = DocumentStructurer.analyze(result.lines, options)
        output.outputStream().buffered().use { DocxWriter.write(blocks, it) }
        return result
    }
}

/**
 * OCR to plain text (always OCR unless the user chooses `AUTO`).
 *
 * @author Java Universe
 */
class PdfOcrService(private val extractor: PdfLineExtractor) {

    /**
     * Writes the recognized text to a `.txt` file.
     *
     * @param input the PDF to read
     * @param output the text file to create
     * @param languages the OCR languages
     * @param mode when to apply OCR
     * @param password the password of the PDF, if any
     * @param onProgress receives the progress between 0 and 1
     * @return the extraction result
     */
    fun recognize(
        input: File,
        output: File,
        languages: List<OcrLanguage>,
        mode: OcrMode = OcrMode.ALWAYS,
        password: String = "",
        onProgress: (Float) -> Unit = {},
    ): ExtractionResult {
        val options = ConversionOptions(ocrMode = mode, ocrLanguages = languages, removePageNumbers = false)
        val result = extractor.extract(input, options, password, onProgress)
        val text = buildString {
            var page = result.lines.firstOrNull()?.pageNumber ?: 1
            for (line in result.lines) {
                if (line.pageNumber != page) {
                    append("\n\n")
                    page = line.pageNumber
                }
                append(line.text).append(if (line.paragraphEnd) "\n\n" else "\n")
            }
        }
        output.writeText(text.trim() + "\n", Charsets.UTF_8)
        return result
    }
}
