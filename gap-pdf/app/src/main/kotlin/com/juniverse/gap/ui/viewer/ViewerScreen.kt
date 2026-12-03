package com.juniverse.gap.ui.viewer

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.juniverse.gap.GapApplication
import com.juniverse.gap.ads.BannerAd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * PDF viewer screen.
 *
 * @param onBack called when the user goes back
 * @param viewModel the state holder of the viewer
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(onBack: () -> Unit, viewModel: ViewerViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val app = context.applicationContext as GapApplication
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val ready = state as? ViewerState.Ready

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && ready != null) scope.launch(Dispatchers.IO) { app.fileStore.copyTo(ready.file, uri) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(ready?.name ?: "Visor", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        if (ready != null) {
                            Text("Página ${listState.firstVisibleItemIndex + 1} de ${ready.pageCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                actions = {
                    if (ready != null) {
                        IconButton(onClick = {
                            context.startActivity(Intent.createChooser(app.fileStore.share(ready.file, "application/pdf"), "Compartir PDF"))
                        }) { Icon(Icons.Filled.Share, "Compartir") }
                        IconButton(onClick = { saver.launch(ready.name) }) { Icon(Icons.Filled.Save, "Guardar copia") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = { BannerAd() },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
            when (val s = state) {
                ViewerState.Loading -> CircularProgressIndicator()
                is ViewerState.Failed -> Text(s.message, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.error)
                is ViewerState.NeedsPassword -> UnlockDialog(s.wrong, viewModel::unlock, onBack)
                is ViewerState.Ready -> PageList(s.pageCount, viewModel, listState)
            }
        }
    }
}

/**
 * Scrollable list of pages. Double tap toggles the zoom 1× / 2×; when zoomed it also scrolls horizontally.
 *
 * @param pageCount the number of pages
 * @param viewModel the viewer that renders the pages
 * @param listState the scroll state of the list
 */
@Composable
private fun PageList(pageCount: Int, viewModel: ViewerViewModel, listState: androidx.compose.foundation.lazy.LazyListState) {
    var zoom by remember { mutableFloatStateOf(1f) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val columnWidth = maxWidth * zoom
        val contentWidth = columnWidth - 16.dp
        val widthPx = with(density) { contentWidth.toPx() }.toInt().coerceAtLeast(1)
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoom = if (zoom > 1f) 1f else 2f }) }
                .horizontalScroll(rememberScrollState()),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.width(columnWidth),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(List(pageCount) { it }) { index, _ ->
                    val bitmap by produceState<android.graphics.Bitmap?>(null, index, widthPx) {
                        value = viewModel.page(index, widthPx)
                    }
                    val shape = RoundedCornerShape(4.dp)
                    val modifier = Modifier.fillMaxWidth().shadow(2.dp, shape).clip(shape).background(Color.White)
                    val image = bitmap
                    if (image == null) {
                        Box(modifier.aspectRatio(0.707f), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.padding(32.dp)) }
                    } else {
                        Image(image.asImageBitmap(), "Página ${index + 1}", modifier.aspectRatio(image.width.toFloat() / image.height))
                    }
                }
            }
        }
    }
}

/**
 * Dialog that asks for the password of the document.
 *
 * @param wrong whether the previous password was wrong
 * @param onSubmit called with the typed password
 * @param onCancel called when the dialog is closed
 */
@Composable
private fun UnlockDialog(wrong: Boolean, onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Documento protegido") },
        text = {
            OutlinedTextField(
                value = password, onValueChange = { password = it }, singleLine = true,
                label = { Text("Contraseña") },
                visualTransformation = PasswordVisualTransformation(),
                isError = wrong, supportingText = if (wrong) ({ Text("Contraseña incorrecta") }) else null,
            )
        },
        confirmButton = { TextButton(onClick = { onSubmit(password) }, enabled = password.isNotEmpty()) { Text("Abrir") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancelar") } },
    )
}
