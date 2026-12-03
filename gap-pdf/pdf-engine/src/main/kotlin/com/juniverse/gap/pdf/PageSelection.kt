package com.juniverse.gap.pdf

import com.juniverse.gap.pdf.model.InvalidInputException

/**
 * Interprets page selections such as `1-3, 5, 8-10` (1-based).
 *
 * @author Java Universe
 */
object PageSelection {

    /**
     * Parses a page selection.
     *
     * @param text the selection, with ranges and single pages separated by commas or semicolons
     * @param totalPages the number of pages in the document
     * @return the unique pages, sorted, inside `1..totalPages`
     * @throws InvalidInputException if the text is not valid or is outside the range
     */
    fun parse(text: String, totalPages: Int): List<Int> {
        PdfValidator.ensure(text.isNotBlank()) { "Indica al menos una página" }
        val pages = sortedSetOf<Int>()
        for (part in text.split(',', ';')) {
            val token = part.trim()
            if (token.isEmpty()) continue
            val bounds = token.split('-').map { it.trim() }
            val (start, end) = when (bounds.size) {
                1 -> parseNumber(bounds[0]).let { it to it }
                2 -> parseNumber(bounds[0]) to parseNumber(bounds[1])
                else -> throw InvalidInputException("Rango no válido: \"$token\"")
            }
            PdfValidator.ensure(start in 1..totalPages && end in 1..totalPages) {
                "Las páginas deben estar entre 1 y $totalPages"
            }
            PdfValidator.ensure(start <= end) { "Rango invertido: \"$token\"" }
            pages += start..end
        }
        PdfValidator.ensure(pages.isNotEmpty()) { "Indica al menos una página" }
        return pages.toList()
    }

    /**
     * Parses a page number.
     *
     * @param value the text to parse
     * @return the page number
     * @throws InvalidInputException if the text is not a number
     */
    private fun parseNumber(value: String): Int =
        value.toIntOrNull() ?: throw InvalidInputException("\"$value\" no es un número de página")
}
