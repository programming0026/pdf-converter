package com.juniverse.gap.tools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.WaterDrop
import com.juniverse.gap.pdf.PageSelection
import com.juniverse.gap.pdf.PdfValidator
import com.juniverse.gap.pdf.model.CompressionLevel
import com.juniverse.gap.pdf.model.ConversionOptions
import com.juniverse.gap.pdf.model.ImageFormat
import com.juniverse.gap.pdf.model.ImagePageMode
import com.juniverse.gap.pdf.model.OcrLanguage
import com.juniverse.gap.pdf.model.OcrMode
import com.juniverse.gap.pdf.model.PdfPermissions
import com.juniverse.gap.pdf.model.WatermarkOptions
import java.io.File
import kotlin.math.roundToInt

private const val PDF = "application/pdf"
private const val ZIP = "application/zip"

private val OCR_MODES = listOf(
    "AUTO" to "Automático (solo páginas escaneadas)",
    "ALWAYS" to "Siempre (todas las páginas)",
    "NEVER" to "Nunca (solo texto digital)",
)
private val OCR_LANGUAGES = listOf("spa+eng" to "Español + Inglés", "spa" to "Español", "eng" to "Inglés")

/**
 * Builds the conversion options from the form values.
 *
 * @param v the form values
 * @return the conversion options
 */
private fun conversionOptions(v: Values) = ConversionOptions(
    pageSeparators = v.bool("pageSeparators"),
    removePageNumbers = v.bool("removePageNumbers"),
    ocrMode = OcrMode.valueOf(v.string("ocr")),
    ocrLanguages = OcrLanguage.fromTesseractCode(v.string("lang")),
)

private val CONVERSION_FIELDS = listOf(
    Field.Toggle("pageSeparators", "Separar páginas"),
    Field.Toggle("removePageNumbers", "Eliminar números de página", default = true),
    Field.Select("ocr", "Modo OCR", OCR_MODES, "AUTO"),
    Field.Select("lang", "Idiomas OCR", OCR_LANGUAGES, "spa+eng"),
)

/**
 * One tool per feature. P0 → P2 according to the project backlog.
 *
 * @author Java Universe
 */
object ToolCatalog {

    val tools: List<ToolSpec> = listOf(
        // ---- P0 ----
        ToolSpec(
            id = "merge", title = "Combinar PDF",
            description = "Une varios PDF en un único documento, en el orden que elijas.",
            category = Category.ORGANIZE, icon = Icons.Filled.CallMerge, input = InputKind.PDF_LIST,
            run = { files, _ ->
                val out = outFile("_combinado.pdf")
                engines.edit.merge(files, out)
                ToolOutput(out, PDF, "${files.size} documentos combinados")
            },
        ),
        ToolSpec(
            id = "split", title = "Dividir PDF",
            description = "Divide un PDF en varios archivos por número de páginas o por tamaño.",
            category = Category.ORGANIZE, icon = Icons.Filled.ContentCut, input = InputKind.PDF,
            fields = listOf(
                Field.Select("mode", "Dividir por", listOf("pages" to "Número de páginas", "size" to "Tamaño máximo"), "pages"),
                Field.Number("pagesPerFile", "Páginas por archivo", default = 1, min = 1, max = 5000, showIf = "mode=pages"),
                Field.Number("sizeMb", "Tamaño máximo por archivo (MB)", default = 1, min = 1, max = 100, showIf = "mode=size"),
            ),
            run = { files, v ->
                val dir = File(workDir, "partes")
                val parts = if (v.string("mode") == "pages") {
                    engines.edit.splitByPages(files[0], dir, baseName, v.int("pagesPerFile"))
                } else {
                    engines.edit.splitByMaxSize(files[0], dir, baseName, v.int("sizeMb") * 1024L * 1024L)
                }
                val zip = outFile("_partes.zip")
                engines.zip.zip(parts, zip)
                ToolOutput(zip, ZIP, "${parts.size} archivos generados")
            },
        ),
        ToolSpec(
            id = "extractPages", title = "Extraer páginas",
            description = "Obtén un nuevo PDF solo con las páginas que necesitas.",
            category = Category.ORGANIZE, icon = Icons.Filled.FileUpload, input = InputKind.PDF,
            fields = listOf(Field.Text("pages", "Páginas", placeholder = "Ej. 1-3, 5, 8-10", required = true)),
            run = { files, v ->
                val total = engines.text.pageCount(files[0])
                val pages = PageSelection.parse(v.string("pages"), total)
                val out = outFile("_paginas.pdf")
                engines.edit.extractPages(files[0], out, pages)
                ToolOutput(out, PDF, "${pages.size} páginas extraídas")
            },
        ),
        ToolSpec(
            id = "rotate", title = "Rotar PDF",
            description = "Gira todas las páginas o solo las que elijas.",
            category = Category.ORGANIZE, icon = Icons.Filled.RotateRight, input = InputKind.PDF,
            fields = listOf(
                Field.Select("angle", "Ángulo de rotación", listOf("90" to "90° a la derecha", "180" to "180°", "270" to "90° a la izquierda"), "90"),
                Field.Text("pages", "Páginas (vacío = todas)", placeholder = "Ej. 2, 4-6"),
            ),
            run = { files, v ->
                val selection = v.string("pages").trim()
                val pages = if (selection.isEmpty()) null
                else PageSelection.parse(selection, engines.text.pageCount(files[0])).toSet()
                val out = outFile("_rotado.pdf")
                engines.edit.rotate(files[0], out, v.string("angle").toInt(), pages)
                ToolOutput(out, PDF, "Páginas rotadas")
            },
        ),
        ToolSpec(
            id = "imageToPdf", title = "Imágenes a PDF",
            description = "Convierte fotos o escaneos en un documento PDF, una página por imagen.",
            category = Category.CONVERT, icon = Icons.Filled.Image, input = InputKind.IMAGES,
            fields = listOf(
                Field.Select("mode", "Tamaño de página", listOf("A4" to "A4 (ajustar imagen)", "ORIGINAL_SIZE" to "Tamaño de la imagen"), "A4"),
            ),
            run = { files, v ->
                val out = outFile(".pdf")
                engines.conversion.imagesToPdf(files, out, ImagePageMode.valueOf(v.string("mode")), progress)
                ToolOutput(out, PDF, "${files.size} imágenes convertidas")
            },
        ),
        ToolSpec(
            id = "pdfToImage", title = "PDF a imágenes",
            description = "Exporta cada página como imagen (ZIP si son varias).",
            category = Category.CONVERT, icon = Icons.Filled.PhotoLibrary, input = InputKind.PDF,
            fields = listOf(
                Field.Number("dpi", "Resolución (DPI)", default = 150, min = 72, max = 600),
                Field.Select("format", "Formato", listOf("JPEG" to "JPG", "PNG" to "PNG"), "JPEG"),
            ),
            run = { files, v ->
                val images = engines.conversion.pdfToImages(
                    files[0], File(workDir, "paginas"), baseName, v.int("dpi"),
                    ImageFormat.valueOf(v.string("format")), progress,
                )
                if (images.size == 1) {
                    val mime = if (images[0].extension == "png") "image/png" else "image/jpeg"
                    ToolOutput(images[0], mime, "1 imagen generada")
                } else {
                    val zip = outFile("_imagenes.zip")
                    engines.zip.zip(images, zip)
                    ToolOutput(zip, ZIP, "${images.size} imágenes generadas")
                }
            },
        ),

        // ---- P1 ----
        ToolSpec(
            id = "extractText", title = "Extraer texto",
            description = "Obtén el texto del documento completo o de las páginas que elijas.",
            category = Category.EDIT, icon = Icons.Filled.Description, input = InputKind.PDF,
            fields = listOf(Field.Text("pages", "Páginas (vacío = todas)", placeholder = "Ej. 1-3, 5")),
            run = { files, v ->
                val selection = v.string("pages").trim()
                val pages = if (selection.isEmpty()) null
                else PageSelection.parse(selection, engines.text.pageCount(files[0]))
                val text = engines.text.extractText(files[0], pages)
                val out = outFile(".txt")
                out.writeText(text, Charsets.UTF_8)
                val message = if (text.isBlank()) "No se encontró texto digital. Prueba la herramienta OCR." else "${text.length} caracteres extraídos"
                ToolOutput(out, "text/plain", message, text)
            },
        ),
        ToolSpec(
            id = "compress", title = "Comprimir PDF",
            description = "Reduce el tamaño del archivo optimizando sus imágenes.",
            category = Category.OPTIMIZE, icon = Icons.Filled.Compress, input = InputKind.PDF,
            fields = listOf(
                Field.Select(
                    "level", "Nivel de compresión",
                    listOf("LOW" to "Baja (mejor calidad)", "MEDIUM" to "Media (recomendada)", "HIGH" to "Alta (menor tamaño)"),
                    "MEDIUM",
                ),
            ),
            run = { files, v ->
                val out = outFile("_comprimido.pdf")
                val result = engines.optimize.compress(files[0], out, CompressionLevel.valueOf(v.string("level")), onProgress = progress)
                val percent = if (result.originalBytes > 0) (result.savedBytes * 100f / result.originalBytes).roundToInt() else 0
                val message = if (result.savedBytes == 0L) "No se pudo reducir más este documento"
                else "${formatSize(result.originalBytes)} → ${formatSize(result.resultBytes)} (−$percent %)"
                ToolOutput(out, PDF, message)
            },
        ),
        ToolSpec(
            id = "watermark", title = "Marca de agua",
            description = "Añade un texto en diagonal sobre cada página del documento.",
            category = Category.EDIT, icon = Icons.Filled.WaterDrop, input = InputKind.PDF,
            fields = listOf(
                Field.Text("text", "Texto de la marca de agua", placeholder = "Ej. CONFIDENCIAL", required = true),
                Field.Select("angle", "Ángulo del texto", listOf("45" to "45° (diagonal)", "0" to "Horizontal", "90" to "Vertical"), "45"),
                Field.Select("opacity", "Opacidad", listOf("15" to "Suave", "30" to "Media", "60" to "Fuerte"), "30"),
                Field.Number("size", "Tamaño de letra", default = 50, min = 12, max = 150),
            ),
            run = { files, v ->
                val out = outFile("_marca.pdf")
                engines.edit.watermark(
                    files[0], out,
                    WatermarkOptions(v.string("text"), v.string("angle").toInt(), v.string("opacity").toInt() / 100f, v.int("size").toFloat()),
                )
                ToolOutput(out, PDF, "Marca de agua añadida")
            },
        ),
        ToolSpec(
            id = "protect", title = "Proteger PDF",
            description = "Cifra el documento con contraseña y limita imprimir, copiar o editar.",
            category = Category.SECURITY, icon = Icons.Filled.Lock, input = InputKind.PDF,
            fields = listOf(
                Field.Password("password", "Contraseña"),
                Field.Password("confirm", "Repite la contraseña"),
                Field.Toggle("allowPrint", "Permitir imprimir", default = true),
                Field.Toggle("allowCopy", "Permitir copiar texto", default = true),
                Field.Toggle("allowModify", "Permitir modificar", default = true),
            ),
            run = { files, v ->
                PdfValidator.ensure(v.string("password") == v.string("confirm")) { "Las contraseñas no coinciden" }
                val out = outFile("_protegido.pdf")
                engines.security.protect(
                    files[0], out, v.string("password"),
                    PdfPermissions(v.bool("allowPrint"), v.bool("allowCopy"), v.bool("allowModify")),
                )
                ToolOutput(out, PDF, "Documento protegido")
            },
        ),
        ToolSpec(
            id = "removePassword", title = "Quitar contraseña",
            description = "Elimina la contraseña de un PDF protegido.",
            category = Category.SECURITY, icon = Icons.Filled.LockOpen, input = InputKind.PDF,
            fields = listOf(Field.Password("password", "Contraseña actual", required = false)),
            unlockOnImport = false,
            run = { files, v ->
                val out = outFile("_sin_contrasena.pdf")
                engines.security.unlock(files[0], out, v.string("password"))
                ToolOutput(out, PDF, "Contraseña eliminada")
            },
        ),

        // ---- P2 ----
        ToolSpec(
            id = "ocr", title = "OCR sin conexión",
            description = "Reconoce el texto de documentos escaneados, sin enviar nada a internet.",
            category = Category.CONVERT, icon = Icons.Filled.DocumentScanner, input = InputKind.PDF,
            fields = listOf(
                Field.Select("lang", "Idiomas", OCR_LANGUAGES, "spa+eng"),
                Field.Select("ocr", "Modo", OCR_MODES.filter { it.first != "NEVER" }, "ALWAYS"),
            ),
            run = { files, v ->
                val out = outFile("_ocr.txt")
                val result = engines.ocrText.recognize(files[0], out, OcrLanguage.fromTesseractCode(v.string("lang")), OcrMode.valueOf(v.string("ocr")), onProgress = progress)
                ToolOutput(out, "text/plain", "OCR aplicado a ${result.ocrPages.size} de ${result.pageCount} páginas", out.readText())
            },
        ),
        ToolSpec(
            id = "pdfToDocx", title = "PDF a DOCX",
            description = "Convierte el PDF en un documento de Word editable, con OCR si es un escaneo.",
            category = Category.CONVERT, icon = Icons.Filled.Article, input = InputKind.PDF,
            fields = CONVERSION_FIELDS,
            run = { files, v ->
                val out = outFile(".docx")
                val result = engines.docx.convert(files[0], out, conversionOptions(v), onProgress = progress)
                ToolOutput(out, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", conversionMessage(result.pageCount, result.ocrPages.size))
            },
        ),
        ToolSpec(
            id = "pdfToMarkdown", title = "PDF a Markdown",
            description = "Convierte el PDF en Markdown, con OCR para documentos escaneados.",
            category = Category.CONVERT, icon = Icons.Filled.Code, input = InputKind.PDF,
            fields = CONVERSION_FIELDS,
            run = { files, v ->
                val out = outFile(".md")
                val result = engines.markdown.convert(files[0], out, conversionOptions(v), onProgress = progress)
                ToolOutput(out, "text/markdown", conversionMessage(result.pageCount, result.ocrPages.size), out.readText())
            },
        ),
    )

    /**
     * Finds a tool by its identifier.
     *
     * @param id the identifier of the tool
     * @return the tool, or null if it does not exist
     */
    fun byId(id: String): ToolSpec? = tools.firstOrNull { it.id == id }

    /**
     * Builds the summary of a conversion.
     *
     * @param pages the number of converted pages
     * @param ocrPages the number of pages that used OCR
     * @return the message shown to the user
     */
    private fun conversionMessage(pages: Int, ocrPages: Int) =
        if (ocrPages > 0) "$pages páginas convertidas ($ocrPages con OCR)" else "$pages páginas convertidas"
}

/**
 * Formats a size in bytes as B, KB or MB.
 *
 * @param bytes the size in bytes
 * @return the readable size
 */
fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${(bytes / 1024f * 10).roundToInt() / 10f} KB"
    else -> "${(bytes / 1048576f * 10).roundToInt() / 10f} MB"
}
