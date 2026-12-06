package com.stillshelf.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.ui.common.rememberCoverImageModel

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

/**
 * Shared library row surface. Frosted Glass uses slider-controlled frost, preferring row artwork
 * and falling back to the currently playing artwork when absent. Player queue blur modes are
 * handled by the player surfaces and do not control these rows.
 */
@Composable
fun ThemedCardRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    backdropArtworkUrl: String? = null,
    backdropArtworkModel: Any? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable RowScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val theme = LocalAppThemeDefinition.current
    val resolved = LocalResolvedAppTheme.current
    val opposingInk = readableOn(colors.background) != readableOn(colors.surface)
    val useFrostedRow = theme.preset == AppThemePreset.FrostedGlass &&
        !resolved.opaqueFrost && liveFrostAvailable(visible = true)
    val frostColors = if (useFrostedRow) {
        resolveFrostedSurfaceColors(colors.surface, colors.onSurface, true, resolved.frostStrength)
    } else null
    val ink = frostColors?.foreground ?: if (theme.preserveLegacyStyling && !opposingInk) {
        LocalContentColor.current
    } else {
        colors.onSurface
    }
    val themedColors = if (frostColors == null) colors else colors.copy(
        onSurface = ink,
        onSurfaceVariant = ink,
        onBackground = ink
    )
    val backdropModel = when {
        backdropArtworkModel != null -> backdropArtworkModel
        !backdropArtworkUrl.isNullOrBlank() -> rememberCoverImageModel(backdropArtworkUrl)
        else -> LocalAppBackdropArtworkModel.current
    }
    if (useFrostedRow) {
        val shape = resolvePanelShape(theme, theme.geometry.card, AppPanelShape.Card)
        Box(modifier.clip(shape)) {
            if (backdropModel != null) {
                AsyncImage(
                    model = backdropModel,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.matchParentSize().blur(frostBlurRadius(resolved.frostStrength))
                )
            }
            Box(Modifier.matchParentSize().background(frostColors?.fill ?: colors.surface))
            MaterialTheme(colorScheme = themedColors) {
                CompositionLocalProvider(LocalContentColor provides ink) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(contentPadding),
                        horizontalArrangement = horizontalArrangement,
                        verticalAlignment = verticalAlignment,
                        content = content
                    )
                }
            }
        }
    } else {
        CompositionLocalProvider(LocalContentColor provides ink) {
            Row(
                modifier.then(Modifier.padding(contentPadding)),
                horizontalArrangement,
                verticalAlignment,
                content
            )
        }
    }
}

/** Compact empty-state panel that samples local artwork, then current playback artwork. */
@Composable
fun ThemedArtworkEmptySurface(
    modifier: Modifier = Modifier,
    shape: Shape = LocalAppThemeDefinition.current.geometry.card,
    backdropArtworkUrl: String? = null,
    backdropArtworkModel: Any? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val theme = LocalAppThemeDefinition.current
    if (theme.preset != AppThemePreset.FrostedGlass) {
        Box(modifier, content = content)
        return
    }

    val colors = MaterialTheme.colorScheme
    val resolved = LocalResolvedAppTheme.current
    val artworkModel = when {
        backdropArtworkModel != null -> backdropArtworkModel
        !backdropArtworkUrl.isNullOrBlank() -> rememberCoverImageModel(backdropArtworkUrl)
        else -> LocalAppBackdropArtworkModel.current
    }
    val useBlur = !resolved.opaqueFrost && liveFrostAvailable(artworkModel != null)
    val frost = remember(colors.surface, colors.onSurface, useBlur, resolved.frostStrength) {
        resolveFrostedSurfaceColors(colors.surface, colors.onSurface, useBlur, resolved.frostStrength)
    }
    val contentScheme = colors.copy(onSurface = frost.foreground, onSurfaceVariant = frost.foreground)
    Box(modifier.clip(shape)) {
        if (useBlur && artworkModel != null) {
            AsyncImage(
                model = artworkModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().blur(frostBlurRadius(resolved.frostStrength))
            )
        }
        Box(Modifier.matchParentSize().background(frost.fill))
        val border = themedCardBorder()
        if (border != null) Box(Modifier.matchParentSize().border(border, shape))
        MaterialTheme(colorScheme = contentScheme) {
            CompositionLocalProvider(LocalContentColor provides frost.foreground) {
                Box(Modifier.fillMaxWidth().padding(contentPadding), content = content)
            }
        }
    }
}

@Composable
fun ThemedEmptyStateMessage(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
    backdropArtworkUrl: String? = null
) {
    if (LocalAppThemeDefinition.current.preset == AppThemePreset.FrostedGlass) {
        ThemedArtworkEmptySurface(
            modifier = modifier.fillMaxWidth(),
            backdropArtworkUrl = backdropArtworkUrl,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            androidx.compose.material3.Text(
                text = text,
                modifier = Modifier.fillMaxWidth(),
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = textAlign
            )
        }
    } else {
        androidx.compose.material3.Text(
            text = text,
            modifier = modifier,
            style = style,
            color = color,
            textAlign = textAlign
        )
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
    val resolved = LocalResolvedAppTheme.current
    val inlineFrostSource = LocalAppBackdropFrostSource.current.takeIf {
        shapeRole == AppPanelShape.SettingsGroup && definition.preset == AppThemePreset.FrostedGlass &&
            liveFrostAvailable(visible = true)
    }
    val frostColors = inlineFrostSource?.let {
        resolveFrostedPanelColors(color, contentColor, resolved.frostStrength)
    }
    val panelShape = resolvePanelShape(definition, shape, shapeRole)
    val useFrostRim = frostColors != null && !semanticBorder
    val surfaceModifier = if (frostColors == null) modifier else modifier
        .clip(panelShape)
        .miniPlayerFrost(inlineFrostSource, color, frostColors, resolved.frostStrength)
        .then(if (useFrostRim) Modifier.frostRim(
            definition.cardBorderWidth.takeIf { it > 0.dp } ?: 1.dp,
            panelShape,
            MaterialTheme.colorScheme.outline.copy(alpha = definition.cardBorderOpacity),
            frostColors,
            resolved.frostStrength
        ) else Modifier)
    Surface(
        modifier = surfaceModifier,
        shape = panelShape,
        color = if (frostColors != null) Color.Transparent else color,
        contentColor = frostColors?.foreground ?: contentColor,
        border = if (useFrostRim) null else themedCardBorder(border, semanticBorder),
        tonalElevation = if (definition.preserveLegacyStyling) tonalElevation else 0.dp,
        shadowElevation = if (definition.preserveLegacyStyling) shadowElevation else presetSurfaceElevation(definition, color),
        content = content
    )
}
