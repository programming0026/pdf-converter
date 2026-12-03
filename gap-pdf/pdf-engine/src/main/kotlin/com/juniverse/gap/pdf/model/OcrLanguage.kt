package com.juniverse.gap.pdf.model

/**
 * Languages supported by the OCR. Each one needs its `.traineddata` file in `assets/tessdata`.
 *
 * @property code the Tesseract code of the language
 * @author Java Universe
 */
enum class OcrLanguage(val code: String) {
    /** Spanish. */
    SPANISH("spa"),

    /** English. */
    ENGLISH("eng"),
    ;

    companion object {
        /** Languages used when none is chosen. */
        val DEFAULT: List<OcrLanguage> = listOf(SPANISH, ENGLISH)

        /**
         * Joins several languages into the format Tesseract expects, for example `spa+eng`.
         *
         * @param languages the languages; if empty, [DEFAULT] is used
         * @return the Tesseract language string
         */
        fun toTesseractCode(languages: List<OcrLanguage>): String =
            languages.ifEmpty { DEFAULT }.distinct().joinToString("+") { it.code }

        /**
         * Parses a Tesseract language string such as `spa+eng`.
         *
         * @param code the codes joined with `+`
         * @return the matching languages, in order
         * @throws InvalidInputException if a code is not supported
         */
        fun fromTesseractCode(code: String): List<OcrLanguage> =
            code.split('+').map { part ->
                entries.firstOrNull { it.code == part.trim() }
                    ?: throw InvalidInputException("Idioma OCR no admitido: \"${part.trim()}\"")
            }
    }
}
