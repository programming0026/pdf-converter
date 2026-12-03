package com.juniverse.gap.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/**
 * Copies from/to the storage through SAF; no storage permissions are requested.
 *
 * @param context the context used to reach the cache folder and content resolver
 *
 * @author Java Universe
 */
class FileStore(private val context: Context) {

    val inputsDir: File get() = File(context.cacheDir, "inputs").apply { mkdirs() }
    val outputsDir: File get() = File(context.cacheDir, "outputs").apply { mkdirs() }

    /**
     * Creates a unique working folder for an operation.
     *
     * @return the new folder
     */
    fun newWorkDir(): File = File(outputsDir, UUID.randomUUID().toString()).apply { mkdirs() }

    /**
     * Gets the display name of a document.
     *
     * @param uri the address of the document
     * @return the file name, or "documento" if it is unknown
     */
    fun displayName(uri: Uri): String {
        if (uri.scheme == "file") return File(requireNotNull(uri.path)).name
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: "documento"
    }

    /**
     * Copies the content into the app cache so it can be opened with random access.
     *
     * @param uri the address of the document
     * @return the name and the cached copy
     */
    fun importUri(uri: Uri): ImportedFile {
        val name = displayName(uri)
        val target = File(inputsDir, "${UUID.randomUUID()}_${name.replace(Regex("[\\\\/:*?\"<>|]"), "_")}")
        val input = if (uri.scheme == "file") File(requireNotNull(uri.path)).inputStream()
        else requireNotNull(context.contentResolver.openInputStream(uri)) { "No se pudo abrir $name" }
        input.use { src -> target.outputStream().use { src.copyTo(it) } }
        return ImportedFile(name, target)
    }

    /**
     * Copies a file to a destination chosen by the user.
     *
     * @param source the file to copy
     * @param destination the address the content is written to
     */
    fun copyTo(source: File, destination: Uri) {
        requireNotNull(context.contentResolver.openOutputStream(destination)) { "No se pudo escribir el archivo" }
            .use { out -> source.inputStream().use { it.copyTo(out) } }
    }

    /**
     * Builds the intent that shares a file with other apps.
     *
     * @param file the file to share
     * @param mime the media type of the file
     * @return the share intent
     */
    fun share(file: File, mime: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Deletes the leftovers of previous operations (called when the app starts). */
    fun clearCaches() {
        inputsDir.deleteRecursively()
        outputsDir.deleteRecursively()
        File(context.cacheDir, "viewer").deleteRecursively()
    }
}

/**
 * A document copied into the app cache.
 *
 * @property name the original display name
 * @property file the cached copy
 *
 * @author Java Universe
 */
data class ImportedFile(val name: String, val file: File)
