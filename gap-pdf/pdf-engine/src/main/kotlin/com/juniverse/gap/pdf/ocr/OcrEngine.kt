package com.juniverse.gap.pdf.ocr

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import com.juniverse.gap.pdf.model.OcrLanguage
import com.juniverse.gap.pdf.model.PdfEngineException
import com.juniverse.gap.pdf.model.TextLine
import java.io.Closeable
import java.io.File

/**
 * Offline OCR with Tesseract. The `.traineddata` files travel in `assets/tessdata` and are copied
 * once to `filesDir/tesseract/tessdata`, where Tesseract requires them.
 *
 * @param context any context; the application context is kept
 * @param minConfidence lines recognized with a lower confidence (0-100) are dropped
 *
 * @author Java Universe
 */
class OcrEngine(context: Context, private val minConfidence: Int = 30) : Closeable {
    private val appContext = context.applicationContext
    private val dataRoot = File(appContext.filesDir, "tesseract")
    private var api: TessBaseAPI? = null
    private var loadedLanguage: String? = null

    /**
     * Lists the languages bundled with the app.
     *
     * @return the language codes, without extension
     */
    fun availableLanguages(): List<String> =
        appContext.assets.list(ASSET_DIR).orEmpty()
            .filter { it.endsWith(EXT) }
            .map { it.removeSuffix(EXT) }

    /**
     * Recognizes the lines of text of a page image.
     *
     * @param page the page image
     * @param pageNumber the page number (1-based)
     * @param languages the languages to recognize
     * @param dpi the resolution used to render the image
     * @return the recognized lines
     */
    fun recognize(page: Bitmap, pageNumber: Int, languages: List<OcrLanguage>, dpi: Int): List<TextLine> {
        val engine = engineFor(OcrLanguage.toTesseractCode(languages))
        engine.setImage(page)
        engine.utF8Text
        val iterator = engine.resultIterator ?: return emptyList()
        val result = mutableListOf<TextLine>()
        val boxes = mutableListOf<Int>()
        val level = TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE
        iterator.begin()
        do {
            val text = iterator.getUTF8Text(level)?.trim().orEmpty()
            if (text.isEmpty() || iterator.confidence(level) < minConfidence) continue
            val rect = iterator.getBoundingRect(level)
            result += TextLine(
                text = text,
                fontSize = rect.height() * 72f / dpi * LINE_BOX_TO_FONT_SIZE,
                bold = false,
                pageNumber = pageNumber,
            )
            boxes += rect.top
            boxes += rect.bottom
        } while (iterator.next(level))
        iterator.delete()

        return result.mapIndexed { i, line ->
            val isLast = i == result.lastIndex
            val paragraphEnd = isLast || run {
                val currentBottom = boxes[i * 2 + 1]
                val nextTop = boxes[(i + 1) * 2]
                val height = currentBottom - boxes[i * 2]
                val gap = nextTop - currentBottom
                gap < 0 || gap > height * PARAGRAPH_GAP_RATIO
            }
            line.copy(paragraphEnd = paragraphEnd)
        }
    }

    /**
     * Gets the Tesseract instance for a language, reusing the loaded one when possible.
     *
     * @param language the Tesseract language string, for example `spa+eng`
     * @return the initialized instance
     * @throws PdfEngineException if the OCR cannot be started
     */
    private fun engineFor(language: String): TessBaseAPI {
        val normalized = language
        api?.takeIf { loadedLanguage == normalized }?.let { return it }
        api?.recycle()
        api = null

        installTessData(normalized)
        val engine = TessBaseAPI()
        if (!engine.init(dataRoot.absolutePath, normalized)) {
            engine.recycle()
            throw PdfEngineException("No se pudo iniciar el OCR para \"$normalized\"")
        }
        engine.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
        api = engine
        loadedLanguage = normalized
        return engine
    }

    /**
     * Copies the `.traineddata` files of the languages to where Tesseract expects them.
     *
     * @param language the Tesseract language string, for example `spa+eng`
     * @throws PdfEngineException if a language is not bundled
     */
    private fun installTessData(language: String) {
        val target = File(dataRoot, ASSET_DIR).apply { mkdirs() }
        val available = availableLanguages()
        for (lang in language.split('+')) {
            if (lang !in available) {
                throw PdfEngineException("El idioma OCR \"$lang\" no está incluido. Disponibles: ${available.joinToString()}")
            }
            val file = File(target, lang + EXT)
            if (!file.exists()) {
                appContext.assets.open("$ASSET_DIR/$lang$EXT").use { input ->
                    file.outputStream().use { input.copyTo(it) }
                }
            }
        }
    }

    /** Releases the Tesseract instance. */
    override fun close() {
        api?.recycle()
        api = null
        loadedLanguage = null
    }

    private companion object {
        const val ASSET_DIR = "tessdata"
        const val EXT = ".traineddata"
        const val LINE_BOX_TO_FONT_SIZE = 0.75f
        const val PARAGRAPH_GAP_RATIO = 0.8f
    }
}
