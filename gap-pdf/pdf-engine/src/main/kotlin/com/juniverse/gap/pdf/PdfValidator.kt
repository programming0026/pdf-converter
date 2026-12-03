package com.juniverse.gap.pdf

import android.graphics.BitmapFactory
import com.juniverse.gap.pdf.model.InvalidInputException
import java.io.File

/**
 * Input validations shared by the services of the engine (equivalent to `ValidatorUtil` in sbj-pdf).
 * Every failure is reported as an [InvalidInputException].
 *
 * @author Java Universe
 */
object PdfValidator {
    /** Signature every PDF file starts with. */
    private val PDF_SIGNATURE = "%PDF-".toByteArray(Charsets.US_ASCII)

    /** The PDF specification allows the signature anywhere in the first 1024 bytes. */
    private const val PDF_SIGNATURE_WINDOW = 1024

    /** Lowest resolution accepted when rendering pages. */
    const val MIN_DPI = 72

    /** Highest resolution accepted when rendering pages. */
    const val MAX_DPI = 600

    /**
     * Checks that a condition holds.
     *
     * @param condition the condition that must be true
     * @param message builds the error message when the condition is false
     * @throws InvalidInputException if the condition is false
     */
    inline fun ensure(condition: Boolean, message: () -> String) {
        if (!condition) throw InvalidInputException(message())
    }

    /**
     * Checks that a file is really a PDF by looking for the `%PDF-` signature in its first bytes,
     * instead of trusting the file name or the declared type.
     *
     * @param file the file to check
     * @throws InvalidInputException if the file is missing, empty or is not a PDF
     */
    fun validatePdf(file: File) {
        ensure(file.isFile && file.length() > 0) { "\"${file.name}\" está vacío o no existe" }
        val buffer = ByteArray(PDF_SIGNATURE_WINDOW)
        val read = file.inputStream().use { it.read(buffer) }
        val header = buffer.copyOf(read.coerceAtLeast(0))
        ensure(indexOf(header, PDF_SIGNATURE) >= 0) { "\"${file.name}\" no es un PDF válido" }
    }

    /**
     * Checks that a file is really an image by decoding only its bounds, instead of trusting
     * the file name or the declared type.
     *
     * @param file the file to check
     * @throws InvalidInputException if the file is missing, empty or is not a supported image
     */
    fun validateImageFile(file: File) {
        ensure(file.isFile && file.length() > 0) { "\"${file.name}\" está vacío o no existe" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        ensure(bounds.outWidth > 0 && bounds.outHeight > 0) { "\"${file.name}\" no es una imagen válida" }
    }

    /**
     * Checks that every selected page exists in the document.
     *
     * @param pages the selected pages (1-based)
     * @param totalPages the number of pages in the document
     * @throws InvalidInputException if no page is selected or any page is outside the document
     */
    fun validatePages(pages: List<Int>, totalPages: Int) {
        ensure(pages.isNotEmpty() && pages.all { it in 1..totalPages }) {
            "Rango de páginas no válido (el documento tiene $totalPages)"
        }
    }

    /**
     * Checks that a rendering resolution is inside the supported range.
     *
     * @param dpi the resolution in dots per inch
     * @throws InvalidInputException if the resolution is outside [MIN_DPI]..[MAX_DPI]
     */
    fun validateDpi(dpi: Int) {
        ensure(dpi in MIN_DPI..MAX_DPI) { "La resolución debe estar entre $MIN_DPI y $MAX_DPI DPI" }
    }

    /**
     * Finds the first occurrence of a byte sequence inside another one.
     *
     * @param data the bytes to search in
     * @param pattern the bytes to look for
     * @return the index of the first occurrence, or -1 if there is none
     */
    private fun indexOf(data: ByteArray, pattern: ByteArray): Int {
        for (i in 0..data.size - pattern.size) {
            if (pattern.indices.all { data[i + it] == pattern[it] }) return i
        }
        return -1
    }
}
