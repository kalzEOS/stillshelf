package com.stillshelf.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppPanelShape { Card, SettingsGroup, Player, Control }

internal fun resolvePanelShape(definition: AppThemeDefinition, legacy: Shape, role: AppPanelShape): Shape =
    if (definition.preserveLegacyStyling) legacy else when (role) {
        AppPanelShape.Card -> definition.geometry.card
        AppPanelShape.SettingsGroup -> definition.geometry.settingsGroup
        AppPanelShape.Player -> definition.geometry.playerPanel
        AppPanelShape.Control -> definition.geometry.control
    }

/** An intentionally unfilled frame must not cast a dark shadow through its own empty center. */
internal fun presetSurfaceElevation(definition: AppThemeDefinition, color: Color): Dp =
    if (color.alpha == 0f) 0.dp else definition.cardElevation

/** Card frame for custom containers. Pair text-bearing rows with [ThemedCardRow] for readable ink. */
@Composable
fun Modifier.themedCardContainer(
    legacyShape: Shape? = null,
    legacyColor: Color = Color.Transparent,
    legacyBorder: BorderStroke? = null,
    semanticColor: Boolean = false,
    semanticBorder: Boolean = false
): Modifier {
    val definition = LocalAppThemeDefinition.current
    val colors = MaterialTheme.colorScheme
    val opposingInk = readableOn(colors.background) != readableOn(colors.surface)
    if (definition.preserveLegacyStyling && legacyShape == null && !opposingInk) return this
    val shape = if (definition.preserveLegacyStyling && legacyShape != null) legacyShape else definition.geometry.card
    val color = when {
        definition.preserveLegacyStyling && !opposingInk -> legacyColor
        // Transparent legacy highlights still need a readable panel when custom brightness differs.
        definition.preserveLegacyStyling || semanticColor -> legacyColor.compositeOver(colors.surface)
        else -> colors.surface
    }
    val border = themedCardBorder(legacyBorder, semanticBorder)
    val elevation = if (definition.preserveLegacyStyling) 0.dp else definition.cardElevation
    return this
        .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
        .clip(shape).background(color)
        .then(if (border != null) Modifier.border(border, shape) else Modifier)
}

/** A custom card row must use surface ink, even when custom background/surface brightness differs. */
@Composable
fun ThemedCardRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable RowScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val opposingInk = readableOn(colors.background) != readableOn(colors.surface)
    val ink = if (LocalAppThemeDefinition.current.preserveLegacyStyling && !opposingInk) LocalContentColor.current
        else MaterialTheme.colorScheme.onSurface
    CompositionLocalProvider(LocalContentColor provides ink) {
        Row(modifier, horizontalArrangement, verticalAlignment, content)
    }
}

/** Surface-based panels use the same card frame as Card-based panels, preserving their layout. */
@Composable
fun ThemedCardSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    border: BorderStroke? = null,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    semanticBorder: Boolean = false,
    shapeRole: AppPanelShape = AppPanelShape.Card,
    content: @Composable () -> Unit
) {
    val definition = LocalAppThemeDefinition.current
    Surface(
        modifier = modifier,
        shape = resolvePanelShape(definition, shape, shapeRole),
        color = color, contentColor = contentColor,
        border = themedCardBorder(border, semanticBorder),
        tonalElevation = if (definition.preserveLegacyStyling) tonalElevation else 0.dp,
        shadowElevation = if (definition.preserveLegacyStyling) shadowElevation else presetSurfaceElevation(definition, color),
        content = content
    )
}
