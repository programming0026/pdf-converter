package com.juniverse.gap

import android.app.Application
import com.juniverse.gap.ads.AdManager
import com.juniverse.gap.data.FileStore
import com.juniverse.gap.data.Settings
import com.juniverse.gap.pdf.PdfFiles
import com.juniverse.gap.tools.PdfEngines

/**
 * Application class: holds the shared services of the app.
 *
 * @author Java Universe
 */
class GapApplication : Application() {
    val settings by lazy { Settings(this) }
    val fileStore by lazy { FileStore(this) }
    val engines by lazy { PdfEngines(this) }
    val ads by lazy { AdManager(this) }

    /** Documents waiting to be opened in the viewer, by route identifier. */
    val viewerRequests = java.util.concurrent.ConcurrentHashMap<String, android.net.Uri>()

    /** Initializes PdfBox and clears the leftovers of previous operations in the background. */
    override fun onCreate() {
        super.onCreate()
        PdfFiles.init(this)
        Thread { fileStore.clearCaches() }.start()
    }
}
