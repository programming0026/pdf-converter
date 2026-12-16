package com.juniverse.gap.ui.tool

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.juniverse.gap.GapApplication
import com.juniverse.gap.pdf.PdfValidator
import com.juniverse.gap.pdf.model.InvalidInputException
import com.juniverse.gap.pdf.model.PasswordRequiredException
import com.juniverse.gap.tools.Field
import com.juniverse.gap.tools.ToolCatalog
import com.juniverse.gap.tools.ToolEnv
import com.juniverse.gap.tools.ToolOutput
import com.juniverse.gap.tools.ToolSpec
import com.juniverse.gap.tools.Values
import com.juniverse.gap.work.KeepAliveService
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * A file chosen as input of a tool.
 *
 * @property name the display name
 * @property file the cached copy
 * @property pageCount the number of pages, if known
 *
 * @author Java Universe
 */
data class InputItem(val name: String, val file: File, val pageCount: Int? = null)

/**
 * State of the tool screen.
 *
 * @property files the chosen input files
 * @property values the current form values
 * @property importing whether a file is being imported
 * @property running whether the operation is running
 * @property progress the progress between 0 and 1, or null if unknown
 * @property error the error message to show
 * @property result the output of the last operation
 * @property passwordPrompt the encrypted file waiting for a password
 * @property passwordError the error of the password dialog
 * @property fieldErrors the keys of the fields that are invalid
 *
 * @author Java Universe
 */
data class ToolUiState(
    val files: List<InputItem> = emptyList(),
    val values: Map<String, Any> = emptyMap(),
    val importing: Boolean = false,
    val running: Boolean = false,
    val progress: Float? = null,
    val error: String? = null,
    val result: ToolOutput? = null,
    /** Encrypted file waiting for a password. */
    val passwordPrompt: InputItem? = null,
    val passwordError: String? = null,
    val fieldErrors: Set<String> = emptySet(),
)

/**
 * State holder of a tool screen: imports files, validates the form and runs the tool.
 *
 * @param app the application
 * @param handle the saved state that carries the tool id
 *
 * @author Java Universe
 */
class ToolViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val gap = app as GapApplication
    val spec: ToolSpec = requireNotNull(ToolCatalog.byId(handle["toolId"] ?: "")) { "Herramienta desconocida" }

    private val _state = MutableStateFlow(ToolUiState(values = defaults()))
    val state: StateFlow<ToolUiState> = _state.asStateFlow()
    private var job: Job? = null

    /**
     * Builds the initial form values.
     *
     * @return the default value of each field by key
     */
    private fun defaults(): Map<String, Any> = spec.fields.associate { field ->
        field.key to when (field) {
            is Field.Number -> field.default
            is Field.Select -> field.default
            is Field.Toggle -> field.default
            is Field.Text -> field.default
            is Field.Password -> ""
        }
    }

    /**
     * Updates a form value and clears its error.
     *
     * @param key the field key
     * @param value the new value
     */
    fun setValue(key: String, value: Any) =
        _state.update { it.copy(values = it.values + (key to value), fieldErrors = it.fieldErrors - key) }

    /**
     * Imports the chosen documents, checking that each one is of the expected kind.
     *
     * @param uris the addresses of the chosen documents
     */
    fun addUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true, error = null) }
            try {
                for (uri in uris) importOne(uri)
            } catch (e: InvalidInputException) {
                _state.update { it.copy(error = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(error = "No se pudo abrir el archivo: ${e.message}") }
            } finally {
                _state.update { it.copy(importing = false) }
            }
        }
    }

    /**
     * Imports one document, asking for its password if it is encrypted.
     *
     * @param uri the address of the document
     * @throws InvalidInputException if it is not a PDF or an image as the tool requires
     */
    private suspend fun importOne(uri: Uri) = withContext(Dispatchers.IO) {
        val imported = gap.fileStore.importUri(uri)
        val isPdf = spec.input != com.juniverse.gap.tools.InputKind.IMAGES
        try {
            if (isPdf) PdfValidator.validatePdf(imported.file) else PdfValidator.validateImageFile(imported.file)
        } catch (e: InvalidInputException) {
            imported.file.delete()
            throw e
        }
        if (isPdf && spec.unlockOnImport && gap.engines.security.isProtected(imported.file)) {
            _state.update { it.copy(passwordPrompt = InputItem(imported.name, imported.file), passwordError = null) }
        } else {
            attach(InputItem(imported.name, imported.file, pageCountOrNull(imported.file, isPdf && spec.unlockOnImport)))
        }
    }

    /**
     * Counts the pages of a PDF without failing.
     *
     * @param file the PDF to read
     * @param readable whether the file can be read without a password
     * @return the number of pages, or null if unknown
     */
    private fun pageCountOrNull(file: File, readable: Boolean): Int? =
        if (readable) runCatching { gap.engines.text.pageCount(file) }.getOrNull() else null

    /**
     * Adds a file to the input list (or replaces it when the tool takes only one).
     *
     * @param item the file to attach
     */
    private fun attach(item: InputItem) = _state.update { s ->
        val files = if (spec.input.multiple) s.files + item else listOf(item)
        s.copy(files = files, result = null)
    }

    /**
     * Tries to unlock the pending encrypted file with the typed password.
     *
     * @param password the typed password
     */
    fun submitPassword(password: String) {
        val pending = _state.value.passwordPrompt ?: return
        viewModelScope.launch {
            val unlocked = withContext(Dispatchers.IO) {
                try {
                    val target = File(gap.fileStore.inputsDir, "${UUID.randomUUID()}_${pending.name}")
                    gap.engines.security.unlock(pending.file, target, password)
                    pending.file.delete()
                    InputItem(pending.name, target, pageCountOrNull(target, true))
                } catch (e: PasswordRequiredException) {
                    null
                }
            }
            if (unlocked == null) {
                _state.update { it.copy(passwordError = "Contraseña incorrecta") }
            } else {
                attach(unlocked)
                _state.update { it.copy(passwordPrompt = null, passwordError = null) }
            }
        }
    }

    /** Cancels the password dialog and discards the pending file. */
    fun dismissPassword() {
        _state.value.passwordPrompt?.file?.delete()
        _state.update { it.copy(passwordPrompt = null, passwordError = null) }
    }

    /**
     * Removes a file from the input list.
     *
     * @param index the position of the file
     */
    fun removeFile(index: Int) = _state.update { s -> s.copy(files = s.files.filterIndexed { i, _ -> i != index }) }

    /**
     * Moves a file in the input list.
     *
     * @param index the position of the file
     * @param delta the offset to move it (negative moves it up)
     */
    fun moveFile(index: Int, delta: Int) = _state.update { s ->
        val target = index + delta
        if (target !in s.files.indices) return@update s
        val list = s.files.toMutableList()
        list.add(target, list.removeAt(index))
        s.copy(files = list)
    }

    /** Hides the current error. */
    fun dismissError() = _state.update { it.copy(error = null) }

    /** Goes back to the form to run another operation with the same tool. */
    fun newOperation() = _state.update { it.copy(result = null, files = emptyList(), progress = null) }

    /** Cancels the running operation. */
    fun cancel() {
        job?.cancel()
    }

    /** Validates the form and runs the tool in the background. */
    fun run() {
        val current = _state.value
        if (current.running) return
        val invalid = spec.fields.filter { field -> isVisible(field, current.values) && isMissing(field, current.values) }.map { it.key }.toSet()
        when {
            current.files.size < spec.input.minFiles ->
                return _state.update { it.copy(error = if (spec.input.minFiles > 1) "Selecciona al menos ${spec.input.minFiles} archivos" else "Selecciona un archivo") }
            invalid.isNotEmpty() ->
                return _state.update { it.copy(fieldErrors = invalid, error = "Completa los campos obligatorios") }
        }

        _state.update { it.copy(running = true, progress = null, error = null, fieldErrors = emptySet(), result = null) }
        // Keeps the process alive if the user leaves the app during a long operation.
        KeepAliveService.begin(getApplication(), spec.title)
        job = viewModelScope.launch {
            val ctx = coroutineContext
            try {
                val output = withContext(Dispatchers.IO) {
                    val env = ToolEnv(
                        gap.engines, gap.fileStore, gap.fileStore.newWorkDir(),
                        current.files.map { it.name },
                    ) { fraction ->
                        ctx.ensureActive()
                        _state.update { it.copy(progress = fraction) }
                    }
                    with(spec) { env.run(current.files.map { it.file }, Values(current.values)) }
                }
                _state.update { it.copy(result = output) }
            } catch (e: CancellationException) {
                _state.update { it.copy(error = "Operación cancelada") }
            } catch (e: PasswordRequiredException) {
                _state.update { it.copy(error = "Contraseña incorrecta o documento protegido") }
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(error = e.message ?: "Datos no válidos") }
            } catch (e: OutOfMemoryError) {
                _state.update { it.copy(error = "El documento es demasiado grande para este dispositivo") }
            } catch (e: Exception) {
                _state.update { it.copy(error = "No se pudo completar la operación: ${e.message ?: e.javaClass.simpleName}") }
            } finally {
                KeepAliveService.end(getApplication())
                _state.update { it.copy(running = false, progress = null) }
            }
        }
    }

    companion object {
        /**
         * Tells whether a field is visible given the current values.
         *
         * @param field the field to check
         * @param values the current form values
         * @return true if its `showIf` condition holds or it has none
         */
        fun isVisible(field: Field, values: Map<String, Any>): Boolean {
            val condition = field.showIf ?: return true
            return if ('=' in condition) {
                val (key, expected) = condition.split('=', limit = 2)
                values[key] == expected
            } else {
                values[condition] == true
            }
        }

        /**
         * Tells whether a required field is empty.
         *
         * @param field the field to check
         * @param values the current form values
         * @return true if the field is required and empty
         */
        private fun isMissing(field: Field, values: Map<String, Any>): Boolean = when (field) {
            is Field.Text -> field.required && (values[field.key] as? String).isNullOrBlank()
            is Field.Password -> field.required && (values[field.key] as? String).isNullOrEmpty()
            else -> false
        }
    }
}
