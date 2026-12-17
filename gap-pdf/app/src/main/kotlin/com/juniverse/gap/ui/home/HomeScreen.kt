package com.juniverse.gap.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import com.juniverse.gap.GapApplication
import com.juniverse.gap.ads.BannerAd
import com.juniverse.gap.ads.findActivity
import com.juniverse.gap.tools.Category
import com.juniverse.gap.tools.ToolCatalog
import com.juniverse.gap.tools.ToolSpec
import com.juniverse.gap.ui.components.BrandGradient
import com.juniverse.gap.ui.components.IconTile
import com.juniverse.gap.ui.components.accent
import com.juniverse.gap.ui.theme.LocalDarkTheme
import com.juniverse.gap.ui.theme.Palette

/**
 * Home screen: search, category filter and the tool grid.
 *
 * @param onToolClick called when a tool is chosen
 * @param onOpenPdf called when the user wants to open a PDF in the viewer
 * @param onToggleTheme called when the user switches between light and dark
 */
@Composable
fun HomeScreen(onToolClick: (ToolSpec) -> Unit, onOpenPdf: () -> Unit, onToggleTheme: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<Category?>(null) }
    val dark = LocalDarkTheme.current

    val filtered = remember(query, category) {
        val q = query.trim().lowercase()
        ToolCatalog.tools.filter { tool ->
            (category == null || tool.category == category) &&
                (q.isEmpty() || tool.title.lowercase().contains(q) || tool.description.lowercase().contains(q))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { BannerAd() },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Header(dark, onToggleTheme) }
            item { Hero(query, { query = it }, onOpenPdf) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { CategoryPill("Todas", category == null) { category = null } }
                    items(Category.entries) { c -> CategoryPill(c.label, category == c) { category = c } }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        "No encontramos herramientas para \"$query\".",
                        Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(filtered, key = { it.id }) { tool -> ToolCard(tool) { onToolClick(tool) } }
            item {
                Text(
                    "PDF Studio · Tus archivos se procesan en el dispositivo",
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { PrivacyLinks() }
        }
    }
}

/**
 * App bar with the logo and the theme switch.
 *
 * @param dark whether the dark theme is active
 * @param onToggleTheme called when the switch is pressed
 */
@Composable
private fun Header(dark: Boolean, onToggleTheme: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(BrandGradient), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Layers, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text("PDF Studio", Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.titleLarge)
        IconButton(
            onClick = onToggleTheme,
            modifier = Modifier.size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface),
        ) { Icon(if (dark) Icons.Filled.LightMode else Icons.Filled.DarkMode, "Cambiar tema", modifier = Modifier.size(18.dp)) }
    }
}

/**
 * Top section with the title, the search box and the open-PDF button.
 *
 * @param query the current search text
 * @param onQuery called when the search text changes
 * @param onOpenPdf called when the open-PDF button is pressed
 */
@Composable
private fun Hero(query: String, onQuery: (String) -> Unit, onOpenPdf: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(14.dp))
            Text("Todo tu PDF, en un solo lugar", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text("Convierte, edita y organiza", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Text(
            "tus PDF en segundos",
            style = MaterialTheme.typography.displaySmall.copy(brush = Brush.linearGradient(listOf(Palette.Brand600, Palette.Accent500))),
            textAlign = TextAlign.Center,
        )
        Button(onClick = onOpenPdf, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Icon(Icons.Filled.FileOpen, null)
            Text("Abrir un PDF", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            value = query, onValueChange = onQuery, singleLine = true,
            placeholder = { Text("Buscar una herramienta…") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Selectable chip used to filter by category.
 *
 * @param label the text of the chip
 * @param selected whether the chip is selected
 * @param onClick called when the chip is pressed
 */
@Composable
private fun CategoryPill(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = null,
    )
}

/**
 * Card that represents a tool.
 *
 * @param tool the tool to show
 * @param onClick called when the card is pressed
 */
@Composable
private fun ToolCard(tool: ToolSpec, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            IconTile(tool.icon, tool.category.accent())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tool.title, style = MaterialTheme.typography.titleMedium)
                Text(tool.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private const val PRIVACY_POLICY_URL = "https://github.com/programming0026/pdf-converter/blob/main/gap-pdf/PRIVACY_POLICY.md"

/** Footer links: the privacy policy and, where the law requires it, the ads consent options. */
@Composable
private fun PrivacyLinks() {
    val context = LocalContext.current
    val app = context.applicationContext as GapApplication
    val optionsRequired by app.ads.privacyOptionsRequired.collectAsState()

    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center) {
        TextButton(onClick = {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)))
            } catch (_: ActivityNotFoundException) {
                // No browser installed: nothing to open.
            }
        }) { Text("Política de privacidad", style = MaterialTheme.typography.bodySmall) }
        if (optionsRequired) {
            TextButton(onClick = { context.findActivity()?.let { app.ads.showPrivacyOptions(it) } }) {
                Text("Opciones de privacidad", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
