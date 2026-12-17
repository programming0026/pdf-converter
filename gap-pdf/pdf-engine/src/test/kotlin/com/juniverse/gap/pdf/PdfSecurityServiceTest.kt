package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.model.PasswordRequiredException
import com.juniverse.gap.pdf.model.PdfPermissions
import com.juniverse.gap.pdf.utils.PdfTestUtil.pageCount
import com.juniverse.gap.pdf.utils.PdfTestUtil.pdfWithPageWidths
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Tests of the password protection and removal.
 *
 * @author Java Universe
 */
class PdfSecurityServiceTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val security = PdfSecurityService()

    /**
     * Creates a plain two-page PDF.
     *
     * @return the PDF
     */
    private fun pdf(): File = pdfWithPageWidths(folder.root, 300f, 310f)

    /**
     * Creates the path of a new output file in the temporary folder.
     *
     * @return a file that does not exist yet
     */
    private fun output(): File = File(folder.root, "out-${System.nanoTime()}.pdf")

    /**
     * Creates a copy of a PDF protected with a password.
     *
     * @param password the password that opens the copy
     * @return the protected PDF
     */
    private fun protectedPdf(password: String = "secret"): File =
        output().also { security.protect(pdf(), it, password) }

    /**
     * Checks that a PDF without a password is not reported as protected.
     */
    @Test
    fun aPlainPdfIsNotProtected() {
        assertFalse(security.isProtected(pdf()))
    }

    /**
     * Checks that a protected PDF opens only with the right password.
     */
    @Test
    fun protectingNeedsThePasswordToOpenTheDocument() {
        val locked = protectedPdf()

        assertTrue(security.isProtected(locked))
        assertThrows(PasswordRequiredException::class.java) { PdfFiles.open(locked).close() }
        assertThrows(PasswordRequiredException::class.java) { PdfFiles.open(locked, "wrong").close() }
        PdfFiles.open(locked, "secret").use { assertEquals(2, it.numberOfPages) }
    }

    /**
     * Checks that a blank password is rejected.
     */
    @Test
    fun protectRejectsABlankPassword() {
        assertThrows(InvalidInputException::class.java) { security.protect(pdf(), output(), "   ") }
    }

    /**
     * Checks that the printing, copying and modifying permissions chosen by the user are applied.
     */
    @Test
    fun protectAppliesThePermissionsChosenByTheUser() {
        val out = output()

        security.protect(pdf(), out, "secret", PdfPermissions(allowPrint = false, allowCopy = false, allowModify = false))

        PDDocument.load(out, "secret").use { doc ->
            val access = doc.currentAccessPermission
            assertFalse(access.canPrint())
            assertFalse(access.canExtractContent())
            assertFalse(access.canModify())
        }
    }

    /**
     * Checks that unlocking writes a copy that opens without a password and keeps its pages.
     */
    @Test
    fun unlockWritesACopyThatOpensWithoutPassword() {
        val unlocked = output()

        security.unlock(protectedPdf(), unlocked, "secret")

        assertFalse(security.isProtected(unlocked))
        assertEquals(2, pageCount(unlocked))
    }

    /**
     * Checks that unlocking with a wrong password fails.
     */
    @Test
    fun unlockWithAWrongPasswordFails() {
        assertThrows(PasswordRequiredException::class.java) {
            security.unlock(protectedPdf(), output(), "wrong")
        }
    }

    /**
     * Checks that asking whether a file that is not a PDF is protected is rejected.
     */
    @Test
    fun isProtectedRejectsFilesThatAreNotPdf() {
        val notPdf = folder.newFile("note.pdf").apply { writeText("hello") }

        assertThrows(InvalidInputException::class.java) { security.isProtected(notPdf) }
    }
}
