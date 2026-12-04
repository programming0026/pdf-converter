package com.juniverse.pdf.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link FileToolsUtil}.
 *
 * @author Java Universe
 */
class FileToolsUtilTest {

    @Test
    void getExtensionReplacesTheExtensionOrAppendsIt() {
        assertEquals("doc_split.zip", FileToolsUtil.getExtension("doc.pdf", "_split.zip"));
        assertEquals("doc_split.zip", FileToolsUtil.getExtension("doc", "_split.zip"));
        assertEquals("unnamed.md", FileToolsUtil.getExtension("", ".md"));
        assertEquals("unnamed.md", FileToolsUtil.getExtension(null, ".md"));
    }

    @Test
    void attachmentKeepsAPlainNameAsIs() {
        assertEquals("attachment; filename=\"doc_split.zip\"", FileToolsUtil.attachment("doc.pdf", "_split.zip"));
    }

    @Test
    void attachmentFallsBackToAGenericNameWhenThereIsNone() {
        assertEquals("attachment; filename=\"unnamed_split.zip\"", FileToolsUtil.attachment(null, "_split.zip"));
        assertEquals("attachment; filename=\"unnamed_split.zip\"", FileToolsUtil.attachment("  ", "_split.zip"));
    }

    @Test
    void attachmentDropsFoldersFromTheName() {
        assertEquals("attachment; filename=\"secret_split.zip\"",
                FileToolsUtil.attachment("../../etc/secret.pdf", "_split.zip"));
        assertEquals("attachment; filename=\"secret_split.zip\"",
                FileToolsUtil.attachment("C:\\Users\\me\\secret.pdf", "_split.zip"));
    }

    @Test
    void attachmentDoesNotTakeADotOfAFolderAsTheExtension() {
        assertEquals("attachment; filename=\"passwd_split.zip\"",
                FileToolsUtil.attachment("../../etc/passwd", "_split.zip"));
        assertEquals("attachment; filename=\"unnamed_split.zip\"", FileToolsUtil.attachment("../", "_split.zip"));
    }

    @Test
    void attachmentReplacesQuotesAndControlCharacters() {
        String header = FileToolsUtil.attachment("a\"b\r\nSet-Cookie: x=1.pdf", "_split.zip");

        assertFalse(header.contains("\r") || header.contains("\n"), header);
        assertEquals("attachment; filename=\"a_b__Set-Cookie: x=1_split.zip\"", header);
        assertEquals(1, header.chars().filter(c -> c == '"').count() / 2, "the name is a single quoted value");
    }

    @Test
    void attachmentEncodesNonAsciiNames() {
        String header = FileToolsUtil.attachment("reporte año.pdf", "_split.zip");

        assertTrue(header.contains("filename*=UTF-8''reporte%20a%C3%B1o_split.zip"), header);
    }
}
