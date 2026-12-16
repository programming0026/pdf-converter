package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.InvalidInputException
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The text and the size of a watermark: what is needed to draw it centered and inside the page, without depending
 * on a font, so it can be tested without Android (equivalent to the watermark placement of sbj-pdf).
 *
 * @author Java Universe
 */
object WatermarkLayout {

    /** Smallest size the text is shrunk to; below it the text would not be readable. */
    const val MIN_FONT_SIZE = 8f

    /** Share of the page the rotated text may take up, so it never touches the edges. */
    private const val FILL_RATIO = 0.8f

    /** Height of the capital letters of Helvetica as a share of the font size. */
    private const val CAP_HEIGHT_RATIO = 0.7f

    /** Characters of the WinAnsi encoding between 128 and 159, which Helvetica can draw. */
    private val WIN_ANSI_EXTRAS = "€‚ƒ„…†‡ˆ‰Š‹ŒŽ‘’“”•–—˜™š›œžŸ".toSet()

    /**
     * Shrinks the font size when the text, rotated, would not fit inside the page.
     *
     * @param requested the size chosen by the user
     * @param widthPerPoint the width of the text for a font size of 1 point
     * @param pageWidth the width of the page in points
     * @param pageHeight the height of the page in points
     * @param angle the rotation of the text in degrees
     * @return the requested size, or the biggest size that fits (never less than [MIN_FONT_SIZE])
     */
    fun fitFontSize(requested: Float, widthPerPoint: Float, pageWidth: Float, pageHeight: Float, angle: Int): Float {
        val radians = Math.toRadians(angle.toDouble())
        val cosine = abs(cos(radians)).toFloat()
        val sine = abs(sin(radians)).toFloat()
        // Space taken by the rotated text on each axis for a font size of 1 point.
        val extentX = widthPerPoint * cosine + CAP_HEIGHT_RATIO * sine
        val extentY = widthPerPoint * sine + CAP_HEIGHT_RATIO * cosine
        val fitX = if (extentX > 0f) pageWidth * FILL_RATIO / extentX else Float.MAX_VALUE
        val fitY = if (extentY > 0f) pageHeight * FILL_RATIO / extentY else Float.MAX_VALUE
        return min(requested, min(fitX, fitY)).coerceAtLeast(min(requested, MIN_FONT_SIZE))
    }

    /**
     * Prepares the text for Helvetica, which only draws WinAnsi characters: line breaks and tabs become spaces,
     * accents that Helvetica lacks are decomposed (`ā` becomes `a`).
     *
     * @param text the text typed by the user
     * @return the text that can be drawn, trimmed
     * @throws InvalidInputException if some characters cannot be drawn, listing them
     */
    fun toWinAnsi(text: String): String {
        val kept = StringBuilder()
        val unsupported = linkedSetOf<String>()
        text.trim().codePoints().forEach { codePoint ->
            val char = String(Character.toChars(codePoint))
            when {
                Character.isWhitespace(codePoint) -> if (!kept.endsWith(" ")) kept.append(' ')
                codePoint in 32..126 || codePoint in 160..255 || (codePoint <= 0xFFFF && codePoint.toChar() in WIN_ANSI_EXTRAS) ->
                    kept.append(char)
                else -> {
                    val base = Normalizer.normalize(char, Normalizer.Form.NFD).filter { it.code in 32..126 }
                    if (base.isEmpty()) unsupported += char else kept.append(base)
                }
            }
        }
        PdfValidator.ensure(unsupported.isEmpty()) {
            "La marca de agua tiene caracteres que no se pueden dibujar: ${unsupported.joinToString(" ")}"
        }
        return kept.toString()
    }
}
