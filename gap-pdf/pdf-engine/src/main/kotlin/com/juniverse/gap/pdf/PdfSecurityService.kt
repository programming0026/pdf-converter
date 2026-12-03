package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.PdfPermissions
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File
import java.util.UUID

/**
 * PDF security: password protection and removal.
 *
 * @author Java Universe
 */
class PdfSecurityService {

    /**
     * Tells whether a PDF needs a password to be opened.
     *
     * @param input the PDF to check
     * @return true if it is protected
     */
    fun isProtected(input: File): Boolean = PdfFiles.needsPassword(input)

    /**
     * Encrypts with AES-128: `userPassword` to open it and an owner password for the permissions.
     *
     * @param input the source PDF
     * @param output the file the protected PDF is written to
     * @param userPassword the password needed to open the document
     * @param permissions what the user is allowed to do
     * @param ownerPassword the owner password, random by default
     * @throws InvalidInputException if the password is blank
     */
    fun protect(
        input: File,
        output: File,
        userPassword: String,
        permissions: PdfPermissions = PdfPermissions(),
        ownerPassword: String = UUID.randomUUID().toString(),
    ) {
        PdfValidator.ensure(userPassword.isNotBlank()) { "La contraseña no puede estar vacía" }
        PdfFiles.open(input).use { doc ->
            val access = AccessPermission().apply {
                setCanPrint(permissions.allowPrint)
                setCanExtractContent(permissions.allowCopy)
                setCanModify(permissions.allowModify)
            }
            val policy = StandardProtectionPolicy(ownerPassword, userPassword, access).apply {
                encryptionKeyLength = KEY_LENGTH
            }
            doc.protect(policy)
            doc.save(output)
        }
    }

    /**
     * Saves a copy without any kind of encryption.
     *
     * @param input the protected PDF
     * @param output the file the unprotected PDF is written to
     * @param password the current password
     * @throws PasswordRequiredException if the password is wrong
     */
    fun unlock(input: File, output: File, password: String) {
        PdfFiles.open(input, password).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            doc.save(output)
        }
    }

    private companion object {
        const val KEY_LENGTH = 128
    }
}
