package com.stillshelf.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.stillshelf.app.core.model.AppThemeCustomColors

internal fun parseThemeColor(value: String?): Color? = AppThemeCustomColors.normalize(value)
    ?.removePrefix("#")?.toLong(16)?.let { Color(0xFF000000 or it) }

/** Choose the better black/white contrast, including for arbitrary user-supplied opaque colors. */
internal fun readableOn(color: Color): Color = if (color.luminance() > 0.179f) Color.Black else Color.White

/** Preserve familiar ink when legible, otherwise use the stronger contrast on the drawn backdrop. */
internal fun readableForeground(preferred: Color, backdrop: Color): Color =
    if (themeContrast(preferred, backdrop) >= 4.5f) preferred else readableOn(backdrop)

internal fun themeContrast(first: Color, second: Color): Float {
    val a = first.luminance(); val b = second.luminance()
    return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
}

/** Primary is also used for text and selection indicators; an arbitrary accent can disappear. */
private fun readableAccent(accent: Color, background: Color, surface: Color): Color {
    fun score(color: Color) = minOf(themeContrast(color, background), themeContrast(color, surface))
    var best = accent
    var bestScore = score(accent)
    if (bestScore >= 4.5f) return accent
    val targets = listOf(Color.Black, Color.White)
    for (step in 1..200) {
        for (target in targets) {
            val candidate = lerp(accent, target, step / 200f)
            val contrast = score(candidate)
            if (contrast >= 4.5f) return candidate
            if (contrast > bestScore) { best = candidate; bestScore = contrast }
        }
    }
    return best
}

internal fun ColorScheme.withCustomColors(colors: AppThemeCustomColors): ColorScheme {
    if (colors == AppThemeCustomColors()) return this
    val accent = parseThemeColor(colors.accent) ?: primary
    val bg = parseThemeColor(colors.background) ?: background
    val panel = parseThemeColor(colors.surface) ?: surface
    val accessibleAccent = readableAccent(accent, bg, panel)
    val accessibleError = readableAccent(error, bg, panel)
    val errorPanel = lerp(panel, accessibleError, 0.18f)
    val ink = readableOn(panel)
    val variant = lerp(panel, ink, 0.08f)
    val container = lerp(panel, accent, 0.18f)
    return copy(
        primary = accessibleAccent, onPrimary = readableOn(accessibleAccent),
        primaryContainer = container, onPrimaryContainer = readableOn(container),
        secondary = accessibleAccent, onSecondary = readableOn(accessibleAccent),
        secondaryContainer = container, onSecondaryContainer = readableOn(container),
        tertiary = accessibleAccent, onTertiary = readableOn(accessibleAccent),
        tertiaryContainer = container, onTertiaryContainer = readableOn(container),
        error = accessibleError, onError = readableOn(accessibleError),
        errorContainer = errorPanel, onErrorContainer = readableOn(errorPanel),
        background = bg, onBackground = readableOn(bg), surface = panel, onSurface = ink,
        surfaceVariant = variant, onSurfaceVariant = readableOn(variant),
        surfaceTint = accent, outline = lerp(panel, ink, 0.6f), outlineVariant = lerp(panel, ink, 0.3f),
        surfaceContainerLowest = bg, surfaceContainerLow = lerp(panel, bg, 0.25f),
        surfaceContainer = panel, surfaceContainerHigh = lerp(panel, ink, 0.05f),
        surfaceContainerHighest = variant, surfaceDim = lerp(panel, Color.Black, 0.1f),
        surfaceBright = lerp(panel, Color.White, 0.1f),
        inverseSurface = ink, inverseOnSurface = panel,
        inversePrimary = if (readableOn(accent) == ink) accent else lerp(accent, panel, 0.6f)
    )
}
