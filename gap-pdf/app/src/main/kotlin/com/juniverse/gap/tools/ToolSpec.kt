package com.juniverse.gap.tools

import androidx.compose.ui.graphics.vector.ImageVector
import com.juniverse.gap.data.FileStore
import java.io.File

/**
 * Group a tool belongs to on the home screen.
 *
 * @property label the name shown to the user
 *
 * @author Java Universe
 */
enum class Category(val label: String) {
    ORGANIZE("Organizar"),
    CONVERT("Convertir"),
    EDIT("Editar"),
    SECURITY("Seguridad"),
    OPTIMIZE("Optimizar"),
}

/**
 * Kind of files a tool receives.
 *
 * @property mimeTypes the media types the file picker accepts
 * @property multiple whether several files can be chosen
 * @property minFiles the minimum number of files needed
 *
 * @author Java Universe
 */
enum class InputKind(val mimeTypes: Array<String>, val multiple: Boolean, val minFiles: Int) {
    PDF(arrayOf("application/pdf"), false, 1),
    PDF_LIST(arrayOf("application/pdf"), true, 2),
    IMAGES(arrayOf("image/*"), true, 1),
}

/**
 * Form fields: the generic screen draws them like `ToolModal` in react-pdf.
 *
 * @author Java Universe
 */
sealed interface Field {
    val key: String
    val label: String
    val showIf: String?

    data class Number(
        override val key: String, override val label: String,
        val default: Int, val min: Int, val max: Int,
        override val showIf: String? = null,
    ) : Field

    data class Select(
        override val key: String, override val label: String,
        val options: List<Pair<String, String>>, val default: String,
        override val showIf: String? = null,
    ) : Field

    data class Toggle(
        override val key: String, override val label: String,
        val default: Boolean = false, override val showIf: String? = null,
    ) : Field

    data class Text(
        override val key: String, override val label: String,
        val placeholder: String = "", val required: Boolean = false, val default: String = "",
        override val showIf: String? = null,
    ) : Field

    data class Password(
        override val key: String, override val label: String,
        val required: Boolean = true, override val showIf: String? = null,
    ) : Field
}

/**
 * Form values with typed access.
 *
 * @param map the raw values by field key
 *
 * @author Java Universe
 */
class Values(private val map: Map<String, Any>) {
    /**
     * Gets a numeric value.
     *
     * @param key the field key
     * @return the value as an integer
     */
    fun int(key: String): Int = map[key] as Int
    /**
     * Gets a text value.
     *
     * @param key the field key
     * @return the value as a string
     */
    fun string(key: String): String = map[key] as String
    /**
     * Gets a toggle value.
     *
     * @param key the field key
     * @return the value as a boolean
     */
    fun bool(key: String): Boolean = map[key] as Boolean
}

/**
 * Result of a tool: a single file (several are zipped) and, optionally, text.
 *
 * @property file the generated file
 * @property mime the media type of the file
 * @property message a summary shown to the user
 * @property text the text content, when the result is text
 *
 * @author Java Universe
 */
data class ToolOutput(
    val file: File,
    val mime: String,
    val message: String? = null,
    val text: String? = null,
)

/**
 * Execution environment received by the tools.
 *
 * @property engines the PDF engine services
 * @property fileStore the file storage helper
 * @property workDir the working folder of the operation
 * @property inputNames the display names of the input files
 * @property progress receives the progress between 0 and 1
 *
 * @author Java Universe
 */
class ToolEnv(
    val engines: PdfEngines,
    val fileStore: FileStore,
    val workDir: File,
    val inputNames: List<String>,
    val progress: (Float) -> Unit,
) {
    /** Name of the first file without extension, suitable to name the output. */
    val baseName: String
        get() = inputNames.firstOrNull().orEmpty().substringBeforeLast('.').ifBlank { "documento" }

    /**
     * Builds an output file inside the working folder.
     *
     * @param suffix the text appended to the base name, including the extension
     * @return the output file
     */
    fun outFile(suffix: String): File = File(workDir, "$baseName$suffix")
}

/**
 * Declarative description of a tool: its form and what it runs.
 *
 * @property id the unique identifier
 * @property title the name shown to the user
 * @property description a short explanation
 * @property category the home screen group
 * @property icon the icon of the tool
 * @property input the kind of files it receives
 * @property fields the form fields
 * @property unlockOnImport if false, the file is accepted even if encrypted (for example "Remove password")
 * @property run the action executed with the chosen files and values
 *
 * @author Java Universe
 */
class ToolSpec(
    val id: String,
    val title: String,
    val description: String,
    val category: Category,
    val icon: ImageVector,
    val input: InputKind,
    val fields: List<Field> = emptyList(),
    /** If false, the file is accepted even if it is encrypted (for example "Remove password"). */
    val unlockOnImport: Boolean = true,
    val run: ToolEnv.(files: List<File>, values: Values) -> ToolOutput,
)
