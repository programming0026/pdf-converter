package com.juniverse.gap.ui.tool

import android.app.Activity
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.lifecycle.viewmodel.compose.viewModel
import com.juniverse.gap.GapApplication
import com.juniverse.gap.ads.BannerAd
import com.juniverse.gap.ads.findActivity
import com.juniverse.gap.tools.Field
import com.juniverse.gap.tools.InputKind
import com.juniverse.gap.tools.ToolOutput
import com.juniverse.gap.ui.components.accent
import com.juniverse.gap.ui.components.IconTile
import com.juniverse.gap.ui.components.cardBorder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generic screen of a tool: file picker, form, progress and result.
 *
 * @param onBack called when the user goes back
 * @param onOpenViewer called to open a generated PDF in the viewer
 * @param viewModel the state holder of the tool
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolScreen(onBack: () -> Unit, onOpenViewer: (Uri) -> Unit, viewModel: ToolViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val spec = viewModel.spec
    val context = LocalContext.current
    val app = context.applicationContext as GapApplication
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { viewModel.addUris(it) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val runWithNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            scope.launch {
                if (!app.settings.notificationsAsked.first()) {
                    app.settings.markNotificationsAsked()
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        viewModel.run()
    }
    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.addUris(listOf(uri))
    }

    LaunchedEffect(state.result) {
        if (state.result != null) context.findActivity()?.let { app.ads.onOperationCompleted(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(spec.title, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = { BannerAd() },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val result = state.result
            if (result != null) {
                ResultPanel(
                    result = result,
                    onOpen = { file -> onOpenViewer(Uri.fromFile(file)) },
                    onAnother = viewModel::newOperation,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(spec.icon, spec.category.accent())
                    Text(spec.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                FilePicker(
                    kind = spec.input,
                    items = state.files,
                    importing = state.importing,
                    onPick = {
                        if (spec.input.multiple) picker.launch(spec.input.mimeTypes) else singlePicker.launch(spec.input.mimeTypes)
                    },
                    onRemove = viewModel::removeFile,
                    onMove = viewModel::moveFile,
                )

                spec.fields.filter { ToolViewModel.isVisible(it, state.values) }.forEach { field ->
                    FieldInput(field, state.values, field.key in state.fieldErrors, viewModel::setValue)
                }

                state.error?.let { ErrorBanner(it) }

                if (state.running) {
                    RunningIndicator(state.progress, onCancel = viewModel::cancel)
                } else {
                    Button(onClick = runWithNotificationPermission, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("Procesar", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }

    state.passwordPrompt?.let { pending ->
        PasswordDialog(pending.name, state.passwordError, viewModel::submitPassword, viewModel::dismissPassword)
    }
}

/**
 * Area to choose, reorder and remove the input files.
 *
 * @param kind the kind of files accepted
 * @param items the files already chosen
 * @param importing whether a file is being imported
 * @param onPick called to open the system file picker
 * @param onRemove called with the index of the file to remove
 * @param onMove called with the index of a file and the offset to move it
 */
@Composable
private fun FilePicker(
    kind: InputKind,
    items: List<InputItem>,
    importing: Boolean,
    onPick: () -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    val label = when (kind) {
        InputKind.PDF -> "Elegir un PDF"
        InputKind.PDF_LIST -> "Añadir PDF"
        InputKind.IMAGES -> "Añadir imágenes"
    }
    OutlinedCard(
        onClick = onPick,
        enabled = !importing,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (importing) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            else Icon(Icons.Filled.UploadFile, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (kind.minFiles > 1) Text("Mínimo ${kind.minFiles} archivos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    items.forEachIndexed { index, item ->
        OutlinedCard(border = cardBorder(), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp))
                    item.pageCount?.let {
                        Text("$it ${if (it == 1) "página" else "páginas"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (kind.multiple && items.size > 1) {
                    IconButton(onClick = { onMove(index, -1) }, enabled = index > 0) { Icon(Icons.Filled.ArrowUpward, "Subir") }
                    IconButton(onClick = { onMove(index, 1) }, enabled = index < items.lastIndex) { Icon(Icons.Filled.ArrowDownward, "Bajar") }
                }
                IconButton(onClick = { onRemove(index) }) { Icon(Icons.Filled.Close, "Quitar") }
            }
        }
    }
}

/**
 * Draws the input of a form field.
 *
 * @param field the field to draw
 * @param values the current form values
 * @param isError whether the field must be shown as invalid
 * @param onChange called with the key and the new value
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FieldInput(field: Field, values: Map<String, Any>, isError: Boolean, onChange: (String, Any) -> Unit) {
    when (field) {
        is Field.Text -> OutlinedTextField(
            value = values[field.key] as String,
            onValueChange = { onChange(field.key, it) },
            label = { Text(field.label + if (field.required) " *" else "") },
            placeholder = { Text(field.placeholder) },
            isError = isError,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        is Field.Password -> OutlinedTextField(
            value = values[field.key] as String,
            onValueChange = { onChange(field.key, it) },
            label = { Text(field.label + if (field.required) " *" else "") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isError = isError,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        is Field.Number -> OutlinedTextField(
            value = (values[field.key] as Int).toString(),
            onValueChange = { text ->
                val digits = text.filter(Char::isDigit).take(5)
                onChange(field.key, digits.toIntOrNull()?.coerceAtMost(field.max) ?: field.min)
            },
            label = { Text(field.label) },
            supportingText = { Text("Entre ${field.min} y ${field.max}") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        is Field.Toggle -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(field.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = values[field.key] as Boolean, onCheckedChange = { onChange(field.key, it) })
        }
        is Field.Select -> {
            var expanded by remember { mutableStateOf(false) }
            val current = values[field.key] as String
            ExposedDropdownMenuBox(expanded, { expanded = it }) {
                OutlinedTextField(
                    value = field.options.firstOrNull { it.first == current }?.second.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(field.label) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded, { expanded = false }) {
                    field.options.forEach { (value, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { onChange(field.key, value); expanded = false })
                    }
                }
            }
        }
    }
}

/**
 * Banner that shows an error message.
 *
 * @param message the message to show
 */
@Composable
private fun ErrorBanner(message: String) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Progress indicator with a cancel button.
 *
 * @param progress the progress between 0 and 1, or null if unknown
 * @param onCancel called when the user cancels the operation
 */
@Composable
private fun RunningIndicator(progress: Float?, onCancel: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (progress == null) "Procesando…" else "Procesando… ${(progress * 100).toInt()} %",
                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onCancel) { Text("Cancelar") }
        }
    }
}

/**
 * Panel with the result of an operation: preview, open, save and share.
 *
 * @param result the output of the tool
 * @param onOpen called to open a generated PDF
 * @param onAnother called to start another operation
 */
@Composable
private fun ResultPanel(result: ToolOutput, onOpen: (java.io.File) -> Unit, onAnother: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as GapApplication
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var saveError by remember { mutableStateOf<String?>(null) }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(result.mime)) { uri ->
        if (uri != null) scope.launch {
            saveError = try {
                withContext(Dispatchers.IO) { app.fileStore.copyTo(result.file, uri) }
                null
            } catch (e: Exception) {
                "No se pudo guardar: ${e.message}"
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.CheckCircle, null, tint = com.juniverse.gap.ui.theme.Palette.Emerald500, modifier = Modifier.size(36.dp))
            Column {
                Text("¡Listo!", style = MaterialTheme.typography.headlineSmall)
                result.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        OutlinedCard(border = cardBorder(), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(result.file.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(com.juniverse.gap.tools.formatSize(result.file.length()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        result.text?.takeIf { it.isNotBlank() }?.let { text ->
            OutlinedCard(border = cardBorder(), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(text.take(PREVIEW_CHARS) + if (text.length > PREVIEW_CHARS) "\n…" else "", Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
            }
        }

        Button(
            onClick = { context.startActivity(Intent.createChooser(app.fileStore.share(result.file, result.mime), "Compartir")) },
            modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp),
        ) { Icon(Icons.Filled.Share, null); Spacer(Modifier.size(8.dp)); Text("Compartir") }

        OutlinedButton(onClick = { saver.launch(result.file.name) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Filled.Save, null); Spacer(Modifier.size(8.dp)); Text("Guardar en el dispositivo")
        }
        if (result.mime == "application/pdf") {
            OutlinedButton(onClick = { onOpen(result.file) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Filled.FileOpen, null); Spacer(Modifier.size(8.dp)); Text("Abrir")
            }
        }
        saveError?.let { ErrorBanner(it) }
        TextButton(onClick = onAnother, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Hacer otra operación") }
    }
}

private const val PREVIEW_CHARS = 2000

/**
 * Dialog that asks for the password of an encrypted file.
 *
 * @param name the name of the file
 * @param error the error to show, or null
 * @param onSubmit called with the typed password
 * @param onDismiss called when the dialog is closed
 */
@Composable
private fun PasswordDialog(name: String, error: String?, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Documento protegido") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("\"$name\" está cifrado. Introduce la contraseña para usarlo.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("Contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    singleLine = true,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSubmit(password) }, enabled = password.isNotEmpty()) { Text("Desbloquear") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
