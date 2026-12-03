package com.juniverse.gap.pdf.text

import com.juniverse.gap.pdf.model.TextLine
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.util.Locale

/**
 * Collects lines with their average font size and boldness to infer headings.
 *
 * @author Java Universe
 */
class LineCollectingStripper : PDFTextStripper() {
    val lines = mutableListOf<TextLine>()
    private val current = StringBuilder()
    private var fontSizeSum = 0f
    private var charCount = 0
    private var boldCount = 0

    init {
        sortByPosition = true
        suppressDuplicateOverlappingText = true
    }

    /**
     * Accumulates the text of the current line and the font statistics of its characters.
     *
     * @param text the text fragment
     * @param textPositions the position and font data of each character
     */
    override fun writeString(text: String, textPositions: List<TextPosition>) {
        current.append(text)
        for (position in textPositions) {
            fontSizeSum += position.fontSizeInPt
            charCount++
            if (isBold(position.font)) boldCount++
        }
    }

    /** Appends a space between two words. */
    override fun writeWordSeparator() {
        current.append(' ')
    }

    /** Closes the current line. */
    override fun writeLineSeparator() = flushLine()

    /** Closes the current line and marks it as the end of a paragraph. */
    override fun writeParagraphEnd() {
        flushLine()
        if (lines.isNotEmpty()) lines[lines.lastIndex] = lines.last().copy(paragraphEnd = true)
    }

    /** Closes the last line of the page. */
    override fun writePageEnd() = flushLine()

    /** Closes the current line and adds it to the list if it has content. */
    private fun flushLine() {
        val text = current.toString().trim()
        if (text.isNotEmpty() && charCount > 0) {
            lines += TextLine(text, fontSizeSum / charCount, boldCount * 2 > charCount, currentPageNo)
        }
        current.setLength(0)
        fontSizeSum = 0f
        charCount = 0
        boldCount = 0
    }

    /**
     * Heuristic: many fonts include "Bold", "Black" or "Heavy" in their name.
     *
     * @param font the font to check
     * @return true if the font looks bold
     */
    private fun isBold(font: PDFont?): Boolean {
        val name = font?.name?.lowercase(Locale.ROOT) ?: return false
        if ("bold" in name || "black" in name || "heavy" in name) return true
        return font.fontDescriptor?.isForceBold == true
    }
}
