package com.juniverse.gap.pdf.text

import com.juniverse.gap.pdf.model.Block
import com.juniverse.gap.pdf.model.ConversionOptions
import com.juniverse.gap.pdf.model.TextLine
import kotlin.math.roundToInt

/**
 * Turns loose lines into blocks (headings, paragraphs, lists). Ported from `MarkdownRendererImpl`.
 *
 * @author Java Universe
 */
object DocumentStructurer {
    private val BULLET = Regex("^[•●▪◦‣∙·\\-*–]\\s+(.*)$")
    private val NUMBERED = Regex("^(\\d{1,3})[.)]\\s+(.*)$")
    private val PAGE_NUMBER = Regex(
        "^(p[aá]g(ina)?\\.?\\s*)?\\d{1,4}(\\s*(/|de)\\s*\\d{1,4})?$",
        RegexOption.IGNORE_CASE,
    )
    private const val MAX_HEADING_LENGTH = 120

    /**
     * Groups the lines into blocks.
     *
     * @param lines the text lines, in reading order
     * @param options the conversion options
     * @return the detected blocks
     */
    fun analyze(lines: List<TextLine>, options: ConversionOptions): List<Block> {
        val bodySize = detectBodyFontSize(lines)
        val blocks = mutableListOf<Block>()
        val paragraph = StringBuilder()
        var currentPage = lines.firstOrNull()?.pageNumber ?: 1

        fun flush() {
            if (paragraph.isNotEmpty()) {
                blocks += Block.Paragraph(paragraph.toString())
                paragraph.setLength(0)
            }
        }

        for (line in lines) {
            if (line.isBlank()) continue
            val text = line.text.trim()

            if (line.pageNumber != currentPage) {
                flush()
                if (options.pageSeparators) blocks += Block.PageBreak
                currentPage = line.pageNumber
            }
            if (options.removePageNumbers && PAGE_NUMBER.matches(text)) continue

            val level = headingLevel(line, bodySize)
            if (level > 0) {
                flush()
                blocks += Block.Heading(level, text)
                continue
            }
            val bullet = BULLET.matchEntire(text)
            if (bullet != null) {
                flush()
                blocks += Block.Bullet(bullet.groupValues[1])
                continue
            }
            val numbered = NUMBERED.matchEntire(text)
            if (numbered != null) {
                flush()
                blocks += Block.Numbered(numbered.groupValues[1].toInt(), numbered.groupValues[2])
                continue
            }

            appendToParagraph(paragraph, text)
            if (line.paragraphEnd) flush()
        }
        flush()
        return blocks
    }

    /**
     * Detects the body font size as the mode of the sizes (in half points) weighted by character count.
     *
     * @param lines the text lines
     * @return the body font size, or 12 if there are no lines
     */
    private fun detectBodyFontSize(lines: List<TextLine>): Float {
        val weights = HashMap<Int, Int>()
        lines.forEach { weights.merge((it.fontSize * 2).roundToInt(), it.text.length, Int::plus) }
        return weights.maxByOrNull { it.value }?.let { it.key / 2f } ?: 12f
    }

    /**
     * Decides whether a line looks like a heading.
     *
     * @param line the line to check
     * @param bodySize the body font size
     * @return 1 to 4 if it looks like a heading, or 0 for normal text
     */
    private fun headingLevel(line: TextLine, bodySize: Float): Int {
        val text = line.text
        if (text.length > MAX_HEADING_LENGTH || bodySize <= 0) return 0
        val ratio = line.fontSize / bodySize
        return when {
            ratio >= 1.6f -> 1
            ratio >= 1.35f -> 2
            ratio >= 1.15f -> 3
            line.bold && text.length <= 80 && !text.endsWith(".") && !text.endsWith(",") -> 4
            else -> 0
        }
    }

    /**
     * Joins a line to the current paragraph, repairing words split with a hyphen.
     *
     * @param paragraph the paragraph being built
     * @param text the line to append
     */
    private fun appendToParagraph(paragraph: StringBuilder, text: String) {
        if (paragraph.isEmpty()) {
            paragraph.append(text)
            return
        }
        val last = paragraph.length - 1
        val hyphenated = paragraph[last] == '-' && last > 0 &&
            paragraph[last - 1].isLetter() && text.first().isLowerCase()
        if (hyphenated) {
            paragraph.setLength(last)
            paragraph.append(text)
        } else {
            paragraph.append(' ').append(text)
        }
    }
}
