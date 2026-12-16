package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.InvalidInputException
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests of the size and the text of a watermark.
 *
 * @author Java Universe
 */
class WatermarkLayoutTest {

    private val a4Width = 595f
    private val a4Height = 842f

    /** Width of a text of 12 characters in Helvetica Bold, per point of font size. */
    private val widthPerPoint = 12 * 0.6f

    @Test
    fun aTextThatFitsKeepsTheRequestedSize() {
        assertEquals(50f, WatermarkLayout.fitFontSize(50f, 4f, a4Width, a4Height, 0), 0.001f)
    }

    @Test
    fun aLongTextIsShrunkToFitTheWidth() {
        val size = WatermarkLayout.fitFontSize(150f, widthPerPoint, a4Width, a4Height, 0)

        assertTrue("shrunk, was $size", size < 150f)
        assertEquals(a4Width * 0.8f, widthPerPoint * size, 0.5f)
    }

    @Test
    fun aRotatedTextStaysInsideThePageOnBothAxes() {
        for (angle in listOf(30, 45, 60, 90, 135)) {
            val size = WatermarkLayout.fitFontSize(150f, widthPerPoint, a4Width, a4Height, angle)
            val radians = Math.toRadians(angle.toDouble())
            val textWidth = widthPerPoint * size
            val textHeight = 0.7f * size
            val boxWidth = textWidth * abs(cos(radians)) + textHeight * abs(sin(radians))
            val boxHeight = textWidth * abs(sin(radians)) + textHeight * abs(cos(radians))

            assertTrue("width at $angle°: $boxWidth", boxWidth <= a4Width * 0.8f + 0.5f)
            assertTrue("height at $angle°: $boxHeight", boxHeight <= a4Height * 0.8f + 0.5f)
        }
    }

    @Test
    fun theSizeNeverGoesBelowTheMinimum() {
        val size = WatermarkLayout.fitFontSize(150f, 500f, a4Width, a4Height, 0)

        assertEquals(WatermarkLayout.MIN_FONT_SIZE, size, 0.001f)
    }

    @Test
    fun aRequestedSizeBelowTheMinimumIsNotRaised() {
        assertEquals(6f, WatermarkLayout.fitFontSize(6f, 500f, a4Width, a4Height, 0), 0.001f)
    }

    @Test
    fun accentsAndWinAnsiPunctuationAreKept() {
        assertEquals("Año “CONFIDENCIAL” – 2º €", WatermarkLayout.toWinAnsi("Año “CONFIDENCIAL” – 2º €"))
    }

    @Test
    fun lineBreaksAndTabsBecomeASingleSpace() {
        assertEquals("A B C", WatermarkLayout.toWinAnsi("  A\n\tB   C \n"))
    }

    @Test
    fun accentsHelveticaLacksAreDecomposed() {
        assertEquals("Maori y México", WatermarkLayout.toWinAnsi("Māori y México"))
    }

    @Test
    fun charactersThatCannotBeDrawnAreRejectedAndListed() {
        val error = assertThrows(InvalidInputException::class.java) { WatermarkLayout.toWinAnsi("ABC 中文 😀") }

        val message = error.message.orEmpty()
        assertTrue(message, "中" in message && "文" in message && "😀" in message)
    }

    @Test
    fun aBlankTextGivesAnEmptyResult() {
        assertEquals("", WatermarkLayout.toWinAnsi("  \n "))
    }
}
