package com.juniverse.gap.pdf.model

/**
 * A line of text with the minimum information needed to infer the document structure.
 *
 * @property text the text of the line
 * @property fontSize the average font size in points
 * @property bold whether most of the characters are bold
 * @property pageNumber the page the line belongs to (1-based)
 * @property paragraphEnd whether the line ends a paragraph
 *
 * @author Java Universe
 */
data class TextLine(
    val text: String,
    val fontSize: Float,
    val bold: Boolean,
    val pageNumber: Int,
    val paragraphEnd: Boolean = false,
) {
    /**
     * Tells whether the line has no visible text.
     *
     * @return true if the text is empty or only whitespace
     */
    fun isBlank() = text.isBlank()
}

/**
 * When to apply OCR to a page.
 *
 * @author Java Universe
 */
enum class OcrMode { AUTO, ALWAYS, NEVER }

/**
 * Options of a PDF to Markdown/DOCX conversion.
 *
 * @property pageSeparators whether to mark the page changes
 * @property removePageNumbers whether to drop lines that contain only a page number
 * @property ocrMode when to apply OCR
 * @property ocrLanguages the languages used by the OCR
 *
 * @author Java Universe
 */
data class ConversionOptions(
    val pageSeparators: Boolean = false,
    val removePageNumbers: Boolean = true,
    val ocrMode: OcrMode = OcrMode.AUTO,
    val ocrLanguages: List<OcrLanguage> = OcrLanguage.DEFAULT,
)

/**
 * High-level blocks shared by the Markdown and DOCX exporters.
 *
 * @author Java Universe
 */
sealed interface Block {
    data class Heading(val level: Int, val text: String) : Block
    data class Paragraph(val text: String) : Block
    data class Bullet(val text: String) : Block
    data class Numbered(val number: Int, val text: String) : Block
    data object PageBreak : Block
}

/**
 * Result of extracting the lines of a PDF.
 *
 * @property lines the extracted lines, in reading order
 * @property pageCount the number of pages of the PDF
 * @property ocrPages the pages (1-based) that were processed with OCR
 *
 * @author Java Universe
 */
data class ExtractionResult(
    val lines: List<TextLine>,
    val pageCount: Int,
    val ocrPages: List<Int>,
)

/**
 * How aggressively the images of a PDF are recompressed.
 *
 * @property maxImageSide the longest side, in pixels, an image may keep
 * @property jpegQuality the JPEG quality used when recompressing (0-100)
 *
 * @author Java Universe
 */
enum class CompressionLevel(val maxImageSide: Int, val jpegQuality: Int) {
    LOW(2400, 85),
    MEDIUM(1600, 70),
    HIGH(1100, 50),
}

/**
 * How an image is placed on a PDF page.
 *
 * @author Java Universe
 */
enum class ImagePageMode { A4, ORIGINAL_SIZE }

/**
 * Format of the images exported from a PDF.
 *
 * @property extension the file extension without the dot
 *
 * @author Java Universe
 */
enum class ImageFormat(val extension: String) { JPEG("jpg"), PNG("png") }

/**
 * Options of a text watermark.
 *
 * @property text the text to write
 * @property angle the angle of the text in degrees
 * @property opacity the opacity between 0 and 1
 * @property fontSize the font size in points
 *
 * @author Java Universe
 */
data class WatermarkOptions(
    val text: String,
    val angle: Int = 45,
    val opacity: Float = 0.3f,
    val fontSize: Float = 50f,
)

/**
 * Permissions granted to the user of a protected PDF.
 *
 * @property allowPrint whether printing is allowed
 * @property allowCopy whether copying the content is allowed
 * @property allowModify whether modifying the document is allowed
 *
 * @author Java Universe
 */
data class PdfPermissions(
    val allowPrint: Boolean = true,
    val allowCopy: Boolean = true,
    val allowModify: Boolean = true,
)

/**
 * Size of a PDF before and after being compressed.
 *
 * @property originalBytes the size of the original file
 * @property resultBytes the size of the compressed file
 *
 * @author Java Universe
 */
data class CompressionResult(val originalBytes: Long, val resultBytes: Long) {
    val savedBytes get() = (originalBytes - resultBytes).coerceAtLeast(0)
}

/**
 * Generic failure of the PDF engine.
 *
 * @author Java Universe
 */
class PdfEngineException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Thrown when an input is not valid (file, page range, parameter...).
 *
 * @author Java Universe
 */
class InvalidInputException(message: String) : IllegalArgumentException(message)

/**
 * Thrown when the PDF needs a password (or the given one is wrong).
 *
 * @author Java Universe
 */
class PasswordRequiredException(message: String = "El PDF está protegido con contraseña") : Exception(message)
