package com.juniverse.gap.data

import android.content.ContentResolver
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

    /** The thread that clears the leftovers of the previous run; nothing is written to the cache until it ends. */
    @Volatile
    private var cleaner: Thread? = null

    val inputsDir: File get() = cacheSubDir("inputs")
    val outputsDir: File get() = cacheSubDir("outputs")

    /**
     * Gets a folder of the cache, waiting first for the startup cleanup so it cannot delete fresh files.
     *
     * @param name the name of the folder
     * @return the folder, created if needed
     */
    private fun cacheSubDir(name: String): File {
        cleaner?.join()
        return File(context.cacheDir, name).apply { mkdirs() }
    }

    /**
     * Creates the path of a new file in the inputs folder, with a unique and safe name.
     *
     * @param displayName the name the document had
     * @return the file to write
     */
    fun newInputFile(displayName: String): File =
        File(inputsDir, "${UUID.randomUUID()}_${displayName.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").take(100)}")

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
        require(uri.scheme == ContentResolver.SCHEME_CONTENT) { "Origen del archivo no admitido (${uri.scheme}://)" }
        val target = newInputFile(name)
        val input = requireNotNull(context.contentResolver.openInputStream(uri)) { "No se pudo abrir $name" }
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
     * Gets the `content://` address of one of the app files, the only kind the app accepts as a source.
     *
     * @param file a file inside the cache folders of the app
     * @return the address served by the file provider
     */
    fun uriFor(file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /**
     * Builds the intent that shares a file with other apps.
     *
     * @param file the file to share
     * @param mime the media type of the file
     * @return the share intent
     */
    fun share(file: File, mime: String): Intent {
        val uri = uriFor(file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Deletes the leftovers of previous operations in the background (called when the app starts). Any later use of
     * the cache folders waits for it to finish, so a document opened from another app right at startup is not lost.
     */
    fun clearCachesAsync() {
        cleaner = Thread {
            File(context.cacheDir, "inputs").deleteRecursively()
            File(context.cacheDir, "outputs").deleteRecursively()
            File(context.cacheDir, "viewer").deleteRecursively()
        }.also { it.start() }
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
