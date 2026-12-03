package com.juniverse.gap.pdf.text

import com.juniverse.gap.pdf.model.Block
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Minimal `.docx` (OOXML) writer without dependencies: Normal and Heading 1-4 styles,
 * indented lists and page breaks. It is enough for Word, LibreOffice and Google Docs.
 *
 * @author Java Universe
 */
object DocxWriter {

    /**
     * Writes the blocks as a `.docx` file.
     *
     * @param blocks the blocks to write
     * @param output the stream the file is written to
     */
    fun write(blocks: List<Block>, output: OutputStream) {
        ZipOutputStream(output).use { zip ->
            zip.entry("[Content_Types].xml", CONTENT_TYPES)
            zip.entry("_rels/.rels", ROOT_RELS)
            zip.entry("word/_rels/document.xml.rels", DOCUMENT_RELS)
            zip.entry("word/styles.xml", STYLES)
            zip.entry("word/document.xml", document(blocks))
        }
    }

    /**
     * Builds the `word/document.xml` content.
     *
     * @param blocks the blocks to write
     * @return the XML of the document
     */
    internal fun document(blocks: List<Block>): String {
        val body = StringBuilder()
        for (block in blocks) {
            when (block) {
                is Block.Heading -> body.paragraph(block.text, style = "Heading${block.level.coerceIn(1, 4)}")
                is Block.Paragraph -> body.paragraph(block.text)
                is Block.Bullet -> body.paragraph("•\t${block.text}", style = "ListItem")
                is Block.Numbered -> body.paragraph("${block.number}.\t${block.text}", style = "ListItem")
                Block.PageBreak -> body.append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
            }
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="$W_NS"><w:body>$body<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>"""
    }

    /**
     * Appends a paragraph, turning tabs into Word tab runs.
     *
     * @param text the text of the paragraph
     * @param style the paragraph style, or null for the default one
     */
    private fun StringBuilder.paragraph(text: String, style: String? = null) {
        append("<w:p>")
        if (style != null) append("""<w:pPr><w:pStyle w:val="$style"/></w:pPr>""")
        text.split('\t').forEachIndexed { index, part ->
            if (index > 0) append("<w:r><w:tab/></w:r>")
            if (part.isNotEmpty()) append("""<w:r><w:t xml:space="preserve">${escape(part)}</w:t></w:r>""")
        }
        append("</w:p>")
    }

    /**
     * Escapes XML and removes the control characters that make the document invalid.
     *
     * @param text the text to escape
     * @return the safe text
     */
    internal fun escape(text: String): String {
        val sb = StringBuilder(text.length)
        text.forEach { ch ->
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch.code < 0x20 && ch != '\n' -> Unit
                ch.code in 0xFFFE..0xFFFF -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Adds a text entry to the ZIP file.
     *
     * @param name the path of the entry
     * @param content the text of the entry
     */
    private fun ZipOutputStream.entry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/></Types>"""

    private const val ROOT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>"""

    private const val DOCUMENT_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>"""

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="$W_NS">
<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:cs="Calibri"/><w:sz w:val="22"/><w:lang w:val="es-ES"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="160" w:line="259" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults>
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
<w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="360" w:after="120"/><w:outlineLvl w:val="0"/></w:pPr><w:rPr><w:b/><w:sz w:val="40"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="280" w:after="100"/><w:outlineLvl w:val="1"/></w:pPr><w:rPr><w:b/><w:sz w:val="32"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="240" w:after="80"/><w:outlineLvl w:val="2"/></w:pPr><w:rPr><w:b/><w:sz w:val="28"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading4"><w:name w:val="heading 4"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="200" w:after="60"/><w:outlineLvl w:val="3"/></w:pPr><w:rPr><w:b/><w:sz w:val="24"/></w:rPr></w:style>
<w:style w:type="paragraph" w:customStyle="1" w:styleId="ListItem"><w:name w:val="List Item"/><w:basedOn w:val="Normal"/><w:pPr><w:tabs><w:tab w:val="left" w:pos="720"/></w:tabs><w:spacing w:after="60"/><w:ind w:left="720" w:hanging="360"/></w:pPr></w:style>
</w:styles>"""
}
