package com.juniverse.gap.pdf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.juniverse.gap.pdf.model.PasswordRequiredException
import java.io.File
import java.io.IOException

/**
 * Entry point: initializes PdfBox-Android and centralizes the opening of documents.
 *
 * @author Java Universe
 */
object PdfFiles {

    @Volatile
    private var initialized = false

    /**
     * Initializes PdfBox-Android once.
     *
     * @param context any context; the application context is kept
     */
    fun init(context: Context) {
        if (!initialized) {
            PDFBoxResourceLoader.init(context.applicationContext)
            initialized = true
        }
    }

    /**
     * Opens a PDF using temporary files instead of RAM (large PDFs do not exhaust the heap).
     *
     * @param file the PDF to open
     * @param password the password, empty if the PDF is not protected
     * @return the opened document; the caller must close it
     * @throws InvalidInputException if the file is not a PDF
     * @throws PasswordRequiredException if the password is missing or wrong
     * @throws IOException if the file cannot be read
     */
    @Throws(IOException::class, PasswordRequiredException::class)
    fun open(file: File, password: String = ""): PDDocument {
        PdfValidator.validatePdf(file)
        return try {
            PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())
        } catch (e: InvalidPasswordException) {
            throw PasswordRequiredException()
        }
    }

    /**
     * Tells whether a PDF needs a password to be opened.
     *
     * @param file the PDF to check
     * @return true if it is protected
     * @throws InvalidInputException if the file is not a PDF
     */
    fun needsPassword(file: File): Boolean {
        PdfValidator.validatePdf(file)
        return try {
            PDDocument.load(file, "", MemoryUsageSetting.setupTempFileOnly()).close()
            false
        } catch (e: InvalidPasswordException) {
            true
        }
    }
}
