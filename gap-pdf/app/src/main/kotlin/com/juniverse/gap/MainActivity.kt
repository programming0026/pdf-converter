package com.juniverse.gap

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.juniverse.gap.ui.home.HomeScreen
import com.juniverse.gap.ui.theme.GapTheme
import com.juniverse.gap.ui.theme.LocalDarkTheme
import com.juniverse.gap.ui.tool.ToolScreen
import com.juniverse.gap.ui.viewer.ViewerScreen
import java.util.UUID
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Single activity of the app; it hosts the navigation and receives PDFs opened from other apps.
 *
 * @author Java Universe
 */
class MainActivity : ComponentActivity() {
    /** PDF received from another app ("Open with…"); the UI consumes it only once. */
    private var incoming by mutableStateOf<Uri?>(null)

    /**
     * Starts the ads, reads an incoming PDF and sets the Compose content.
     *
     * @param savedInstanceState the saved state, null on a fresh start
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GapApplication
        app.ads.start(this)
        if (savedInstanceState == null) incoming = extractPdfUri(intent)

        setContent {
            val darkPref by app.settings.darkTheme.collectAsState(initial = null)
            GapTheme(darkOverride = darkPref) {
                GapNavigation(incoming = incoming, onIncomingHandled = { incoming = null })
            }
        }
    }

    /**
     * Receives a PDF opened from another app while the activity is already running.
     *
     * @param intent the new intent
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incoming = extractPdfUri(intent)
    }

    /**
     * Gets the PDF address from a "view" intent.
     *
     * @param intent the received intent
     * @return the address, or null if the intent is not a "view" one
     */
    private fun extractPdfUri(intent: Intent?): Uri? = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.data
        else -> null
    }
}

/**
 * Navigation graph: home, tool and viewer screens.
 *
 * @param incoming a PDF received from another app, or null
 * @param onIncomingHandled called once the incoming PDF was opened in the viewer
 */
@Composable
private fun GapNavigation(incoming: Uri?, onIncomingHandled: () -> Unit) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val app = context.applicationContext as GapApplication
    val scope = rememberCoroutineScope()
    val dark = LocalDarkTheme.current

    /**
     * Opens the viewer for a document: the address travels through the application container, not through the route.
     *
     * @param uri the address of the document
     * @param controller the navigation controller that shows the viewer
     */
    fun openViewer(uri: Uri, controller: NavController = nav) {
        val id = UUID.randomUUID().toString()
        app.viewerRequests[id] = uri
        controller.navigate("viewer/$id")
    }

    LaunchedEffect(incoming) {
        if (incoming != null) {
            openViewer(incoming)
            onIncomingHandled()
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) openViewer(uri)
    }

    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onToolClick = { nav.navigate("tool/${it.id}") },
                onOpenPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                onToggleTheme = { scope.launch { app.settings.setDarkTheme(!dark) } },
            )
        }
        composable("tool/{toolId}") {
            ToolScreen(onBack = { nav.popBackStack() }, onOpenViewer = { openViewer(it) })
        }
        composable("viewer/{id}") {
            ViewerScreen(onBack = { nav.popBackStack() })
        }
    }
}
