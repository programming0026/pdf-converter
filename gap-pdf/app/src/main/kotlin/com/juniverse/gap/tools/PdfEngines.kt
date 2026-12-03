package com.juniverse.gap.tools

import android.content.Context
import com.juniverse.gap.pdf.PdfConversionService
import com.juniverse.gap.pdf.PdfEditService
import com.juniverse.gap.pdf.PdfOptimizeService
import com.juniverse.gap.pdf.PdfSecurityService
import com.juniverse.gap.pdf.PdfTextService
import com.juniverse.gap.pdf.ZipService
import com.juniverse.gap.pdf.convert.PdfLineExtractor
import com.juniverse.gap.pdf.convert.PdfOcrService
import com.juniverse.gap.pdf.convert.PdfToDocxConverter
import com.juniverse.gap.pdf.convert.PdfToMarkdownConverter
import com.juniverse.gap.pdf.ocr.OcrEngine

/**
 * Container of the PDF engine services (replaces the Spring injection of sbj-pdf).
 *
 * @param context any context; the application context is kept
 *
 * @author Java Universe
 */
class PdfEngines(context: Context) {
    val edit by lazy { PdfEditService() }
    val conversion by lazy { PdfConversionService() }
    val text by lazy { PdfTextService() }
    val optimize by lazy { PdfOptimizeService() }
    val security by lazy { PdfSecurityService() }
    val zip by lazy { ZipService() }

    val ocr by lazy { OcrEngine(context) }
    private val extractor by lazy { PdfLineExtractor(ocr) }
    val markdown by lazy { PdfToMarkdownConverter(extractor) }
    val docx by lazy { PdfToDocxConverter(extractor) }
    val ocrText by lazy { PdfOcrService(extractor) }
}
