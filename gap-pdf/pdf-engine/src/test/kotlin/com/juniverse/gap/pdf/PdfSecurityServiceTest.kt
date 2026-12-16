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

    private fun pdf(): File = pdfWithPageWidths(folder.root, 300f, 310f)

    private fun output(): File = File(folder.root, "out-${System.nanoTime()}.pdf")

    private fun protectedPdf(password: String = "secret"): File =
        output().also { security.protect(pdf(), it, password) }

    @Test
    fun aPlainPdfIsNotProtected() {
        assertFalse(security.isProtected(pdf()))
    }

    @Test
    fun protectingNeedsThePasswordToOpenTheDocument() {
        val locked = protectedPdf()

        assertTrue(security.isProtected(locked))
        assertThrows(PasswordRequiredException::class.java) { PdfFiles.open(locked).close() }
        assertThrows(PasswordRequiredException::class.java) { PdfFiles.open(locked, "wrong").close() }
        PdfFiles.open(locked, "secret").use { assertEquals(2, it.numberOfPages) }
    }

    @Test
    fun protectRejectsABlankPassword() {
        assertThrows(InvalidInputException::class.java) { security.protect(pdf(), output(), "   ") }
    }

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

    @Test
    fun unlockWritesACopyThatOpensWithoutPassword() {
        val unlocked = output()

        security.unlock(protectedPdf(), unlocked, "secret")

        assertFalse(security.isProtected(unlocked))
        assertEquals(2, pageCount(unlocked))
    }

    @Test
    fun unlockWithAWrongPasswordFails() {
        assertThrows(PasswordRequiredException::class.java) {
            security.unlock(protectedPdf(), output(), "wrong")
        }
    }

    @Test
    fun isProtectedRejectsFilesThatAreNotPdf() {
        val notPdf = folder.newFile("note.pdf").apply { writeText("hello") }

        assertThrows(InvalidInputException::class.java) { security.isProtected(notPdf) }
    }
}
