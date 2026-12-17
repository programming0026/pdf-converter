package com.juniverse.gap.tools

import com.juniverse.gap.pdf.PdfConversionService
import com.juniverse.gap.pdf.PdfEditService
import com.juniverse.gap.pdf.PdfOptimizeService
import com.juniverse.gap.pdf.PdfSecurityService
import com.juniverse.gap.pdf.PdfTextService
import com.juniverse.gap.pdf.ZipService

/**
 * Container of the PDF engine services (replaces the Spring injection of sbj-pdf).
 *
 * @author Java Universe
 */
class PdfEngines {
    val edit by lazy { PdfEditService() }
    val conversion by lazy { PdfConversionService() }
    val text by lazy { PdfTextService() }
    val optimize by lazy { PdfOptimizeService() }
    val security by lazy { PdfSecurityService() }
    val zip by lazy { ZipService() }
}
