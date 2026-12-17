package com.juniverse.gap.pdf.model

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
