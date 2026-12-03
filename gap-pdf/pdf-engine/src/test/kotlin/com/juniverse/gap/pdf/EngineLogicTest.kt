package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.Block
import com.juniverse.gap.pdf.model.ConversionOptions
import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.model.OcrLanguage
import com.juniverse.gap.pdf.model.TextLine
import com.juniverse.gap.pdf.text.DocumentStructurer
import com.juniverse.gap.pdf.text.DocxWriter
import com.juniverse.gap.pdf.text.MarkdownWriter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests of the engine logic that does not need Android.
 *
 * @author Java Universe
 */
class EngineLogicTest {

    private fun line(text: String, size: Float = 12f, bold: Boolean = false, page: Int = 1, end: Boolean = false) =
        TextLine(text, size, bold, page, end)

    @Test
    fun pageSelectionParsesRangesAndSingles() {
        assertEquals(listOf(1, 2, 3, 5, 8, 9), PageSelection.parse("1-3, 5; 8-9, 2", 10))
    }

    @Test
    fun pageSelectionRejectsInvalidInput() {
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("0", 5) }
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("3-1", 5) }
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("2-9", 5) }
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("abc", 5) }
        assertThrows(IllegalArgumentException::class.java) { PageSelection.parse("  ", 5) }
    }

    @Test
    fun structurerDetectsHeadingsListsAndParagraphs() {
        val lines = listOf(
            line("Título principal", 24f),
            line("Este es un párrafo que se", 12f),
            line("parte en dos líneas.", 12f, end = true),
            line("• primer punto"),
            line("2. segundo"),
            line("3", page = 1),
        )
        val blocks = DocumentStructurer.analyze(lines, ConversionOptions())
        assertEquals(
            listOf(
                Block.Heading(1, "Título principal"),
                Block.Paragraph("Este es un párrafo que se parte en dos líneas."),
                Block.Bullet("primer punto"),
                Block.Numbered(2, "segundo"),
            ),
            blocks,
        )
    }

    @Test
    fun structurerRepairsHyphenationAndAddsPageSeparators() {
        val lines = listOf(
            line("conver-", end = false),
            line("sación completa.", end = true),
            line("Segunda página.", page = 2, end = true),
        )
        val blocks = DocumentStructurer.analyze(lines, ConversionOptions(pageSeparators = true))
        assertEquals(
            listOf(Block.Paragraph("conversación completa."), Block.PageBreak, Block.Paragraph("Segunda página.")),
            blocks,
        )
    }

    @Test
    fun markdownKeepsListsTogether() {
        val md = MarkdownWriter.write(
            listOf(Block.Heading(2, "Hola"), Block.Bullet("a"), Block.Bullet("b"), Block.Paragraph("fin")),
        )
        assertEquals("## Hola\n\n- a\n- b\n\nfin\n", md)
    }

    @Test
    fun docxIsAZipWithEscapedContent() {
        val out = ByteArrayOutputStream()
        DocxWriter.write(listOf(Block.Heading(1, "A & B <c>"), Block.Bullet("x\u0001y")), out)
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entries[it.name] = zip.readBytes().decodeToString() }
        }
        assertTrue(entries.keys.containsAll(listOf("[Content_Types].xml", "word/document.xml", "word/styles.xml")))
        val doc = entries.getValue("word/document.xml")
        assertTrue(doc.contains("A &amp; B &lt;c&gt;"))
        assertTrue(doc.contains("xy"))
        assertTrue(doc.contains("Heading1"))
    }

    @Test
    fun ocrLanguageJoinsAndParsesTesseractCodes() {
        assertEquals("spa+eng", OcrLanguage.toTesseractCode(listOf(OcrLanguage.SPANISH, OcrLanguage.ENGLISH)))
        assertEquals("eng", OcrLanguage.toTesseractCode(listOf(OcrLanguage.ENGLISH, OcrLanguage.ENGLISH)))
        assertEquals("spa+eng", OcrLanguage.toTesseractCode(emptyList()))
        assertEquals(listOf(OcrLanguage.ENGLISH, OcrLanguage.SPANISH), OcrLanguage.fromTesseractCode("eng+spa"))
        assertThrows(InvalidInputException::class.java) { OcrLanguage.fromTesseractCode("fra") }
    }

    @Test
    fun validatePdfChecksTheSignature() {
        val pdf = File.createTempFile("valid", ".pdf").apply { writeText("%PDF-1.7"); deleteOnExit() }
        val fake = File.createTempFile("fake", ".pdf").apply { writeText("not a pdf"); deleteOnExit() }
        val empty = File.createTempFile("empty", ".pdf").apply { deleteOnExit() }
        PdfValidator.validatePdf(pdf)
        assertThrows(InvalidInputException::class.java) { PdfValidator.validatePdf(fake) }
        assertThrows(InvalidInputException::class.java) { PdfValidator.validatePdf(empty) }
    }

    @Test
    fun validatePagesAndDpiRejectOutOfRangeValues() {
        PdfValidator.validatePages(listOf(1, 5), 5)
        assertThrows(InvalidInputException::class.java) { PdfValidator.validatePages(listOf(6), 5) }
        assertThrows(InvalidInputException::class.java) { PdfValidator.validatePages(emptyList(), 5) }
        PdfValidator.validateDpi(150)
        assertThrows(InvalidInputException::class.java) { PdfValidator.validateDpi(71) }
        assertThrows(InvalidInputException::class.java) { PdfValidator.validateDpi(601) }
    }
}
