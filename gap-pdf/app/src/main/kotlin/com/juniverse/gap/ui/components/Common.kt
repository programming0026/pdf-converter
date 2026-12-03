package com.juniverse.gap.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.juniverse.gap.tools.Category
import com.juniverse.gap.ui.theme.LocalDarkTheme
import com.juniverse.gap.ui.theme.Palette

/**
 * Colors per category, equivalent to the `ACCENTS` map in ToolCard.jsx.
 *
 * @property solid the strong color
 * @property tintLight the soft background used in the light theme
 *
 * @author Java Universe
 */
data class Accent(val solid: Color, val tintLight: Color) {
    val tint: Color @Composable get() = if (LocalDarkTheme.current) solid.copy(alpha = 0.12f) else tintLight
}

/**
 * Gets the colors of a category.
 *
 * @return the accent of the category
 */
fun Category.accent(): Accent = when (this) {
    Category.ORGANIZE -> Accent(Palette.Brand600, Palette.Brand50)
    Category.CONVERT -> Accent(Palette.Accent600, Color(0xFFECFEFF))
    Category.EDIT -> Accent(Palette.Violet600, Color(0xFFF5F3FF))
    Category.SECURITY -> Accent(Palette.Rose600, Color(0xFFFFF1F2))
    Category.OPTIMIZE -> Accent(Palette.Emerald600, Color(0xFFECFDF5))
}

/**
 * Rounded tile with an icon, tinted with the accent.
 *
 * @param icon the icon to draw
 * @param accent the colors of the tile
 * @param size the size of the tile
 */
@Composable
fun IconTile(icon: ImageVector, accent: Accent, size: Dp = 44.dp) {
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(accent.tint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent.solid, modifier = Modifier.size(size * 0.5f))
    }
}

/** Brand → accent gradient (logo and highlighted text of the web). */
val BrandGradient: Brush get() = Brush.linearGradient(listOf(Palette.Brand500, Palette.Accent500))

/**
 * Border used by the cards.
 *
 * @return the border stroke
 */
@Composable
fun cardBorder() = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
