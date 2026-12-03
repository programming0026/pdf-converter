package com.juniverse.gap.ui.viewer

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.juniverse.gap.GapApplication
import com.juniverse.gap.pdf.PdfPageRenderer
import com.juniverse.gap.pdf.model.PasswordRequiredException
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * State of the viewer.
 *
 * @author Java Universe
 */
sealed interface ViewerState {
    data object Loading : ViewerState
    data class NeedsPassword(val wrong: Boolean) : ViewerState
    data class Ready(val name: String, val file: File, val pageCount: Int) : ViewerState
    data class Failed(val message: String) : ViewerState
}

/**
 * State holder of the viewer: opens the document, unlocks it and renders pages with a cache.
 *
 * @param app the application
 * @param handle the saved state that carries the request id
 *
 * @author Java Universe
 */
class ViewerViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val gap = app as GapApplication
    // The Uri travels through the app container: Uris encoded in the navigation route are decoded twice.
    private val uri: Uri? = gap.viewerRequests[handle.get<String>("id")]

    private val _state = MutableStateFlow<ViewerState>(ViewerState.Loading)
    val state: StateFlow<ViewerState> = _state.asStateFlow()

    private var name = "documento.pdf"
    private var source: File? = null
    private var renderer: PdfPageRenderer? = null
    private val renderLock = Mutex() // PdfRenderer only supports one open page at a time

    // ~1/8 of the available memory for rendered thumbnails.
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt().coerceAtMost(96 * 1024 * 1024)) {
        /**
         * Measures a cached page by its size in bytes.
         *
         * @param key the cache key
         * @param value the cached bitmap
         * @return the size in bytes
         */
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    init {
        viewModelScope.launch {
            try {
                val requested = uri ?: throw IllegalStateException("el documento ya no está disponible")
                val imported = withContext(Dispatchers.IO) { gap.fileStore.importUri(requested) }
                name = imported.name
                source = imported.file
                val protected = withContext(Dispatchers.IO) { gap.engines.security.isProtected(imported.file) }
                if (protected) _state.value = ViewerState.NeedsPassword(false) else open(imported.file)
            } catch (e: Exception) {
                _state.value = ViewerState.Failed("No se pudo abrir el PDF: ${e.message}")
            }
        }
    }

    /**
     * Unlocks the document with a password and opens it.
     *
     * @param password the typed password
     */
    fun unlock(password: String) {
        val input = source ?: return
        viewModelScope.launch {
            try {
                val unlocked = withContext(Dispatchers.IO) {
                    File(gap.fileStore.inputsDir, "${UUID.randomUUID()}_$name").also {
                        gap.engines.security.unlock(input, it, password)
                    }
                }
                open(unlocked)
            } catch (e: PasswordRequiredException) {
                _state.value = ViewerState.NeedsPassword(true)
            } catch (e: Exception) {
                _state.value = ViewerState.Failed("No se pudo abrir el PDF: ${e.message}")
            }
        }
    }

    /**
     * Opens the renderer for a PDF and publishes the ready state.
     *
     * @param file the unprotected PDF
     */
    private suspend fun open(file: File) {
        try {
            val opened = withContext(Dispatchers.IO) { PdfPageRenderer(file) }
            renderer = opened
            source = file
            _state.value = ViewerState.Ready(name, file, opened.pageCount)
        } catch (e: Exception) {
            _state.value = ViewerState.Failed("El archivo no es un PDF válido o está dañado")
        }
    }

    /**
     * Renders (or gets from cache) a page at a given width.
     *
     * @param index the page index (0-based)
     * @param widthPx the width in pixels
     * @return the rendered page, or null if no document is open
     */
    suspend fun page(index: Int, widthPx: Int): Bitmap? {
        val key = "$index@$widthPx"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            renderLock.withLock {
                cache.get(key) ?: renderer?.renderToWidth(index, widthPx)?.also { cache.put(key, it) }
            }
        }
    }

    /** Releases the renderer and the page cache. */
    override fun onCleared() {
        renderer?.close()
        cache.evictAll()
    }
}
