package com.stillshelf.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.stillshelf.app.core.model.AppThemePreset

/** One adapter keeps legacy arguments intact and applies preset styling consistently across screens. */
@Composable
fun ThemedCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    semanticBorder: Boolean = false,
    shapeRole: AppPanelShape = AppPanelShape.Card,
    applyPresetFrame: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val definition = LocalAppThemeDefinition.current
    val resolved = LocalResolvedAppTheme.current
    val inlineFrostSource = LocalAppBackdropFrostSource.current.takeIf {
        shapeRole == AppPanelShape.SettingsGroup && definition.preset == AppThemePreset.FrostedGlass &&
            liveFrostAvailable(visible = true)
    }
    val surfaceColor = colors.containerColor
    val frostColors = inlineFrostSource?.let {
        resolveFrostedPanelColors(surfaceColor, MaterialTheme.colorScheme.onSurface, resolved.frostStrength)
    }
    val cardColors = if (frostColors == null) colors else CardDefaults.cardColors(
        containerColor = Color.Transparent,
        contentColor = frostColors.foreground
    )
    val panelShape = resolvePanelShape(definition, shape, shapeRole)
    val useFrostRim = frostColors != null && !semanticBorder && applyPresetFrame
    val cardModifier = if (frostColors == null) modifier else modifier
        .clip(panelShape)
        .miniPlayerFrost(inlineFrostSource, surfaceColor, frostColors, resolved.frostStrength)
        .then(if (useFrostRim) Modifier.frostRim(
            definition.cardBorderWidth.takeIf { it > 0.dp } ?: 1.dp,
            panelShape,
            MaterialTheme.colorScheme.outline.copy(alpha = definition.cardBorderOpacity),
            frostColors,
            resolved.frostStrength
        ) else Modifier)
    Card(modifier = cardModifier, shape = panelShape,
        colors = cardColors, elevation = if (definition.preserveLegacyStyling || !applyPresetFrame) elevation else
            CardDefaults.cardElevation(defaultElevation = presetSurfaceElevation(definition, colors.containerColor)),
        border = if (useFrostRim) null else if (applyPresetFrame) themedCardBorder(border, semanticBorder) else border,
        content = content)
}

@Composable
fun ThemedCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    semanticBorder: Boolean = false,
    shapeRole: AppPanelShape = AppPanelShape.Card,
    content: @Composable ColumnScope.() -> Unit
) {
    val definition = LocalAppThemeDefinition.current
    val resolved = LocalResolvedAppTheme.current
    val inlineFrostSource = LocalAppBackdropFrostSource.current.takeIf {
        shapeRole == AppPanelShape.SettingsGroup && definition.preset == AppThemePreset.FrostedGlass &&
            liveFrostAvailable(visible = true)
    }
    val surfaceColor = colors.containerColor
    val frostColors = inlineFrostSource?.let {
        resolveFrostedPanelColors(surfaceColor, MaterialTheme.colorScheme.onSurface, resolved.frostStrength)
    }
    val cardColors = if (frostColors == null) colors else CardDefaults.cardColors(
        containerColor = Color.Transparent,
        contentColor = frostColors.foreground
    )
    val panelShape = resolvePanelShape(definition, shape, shapeRole)
    val useFrostRim = frostColors != null && !semanticBorder
    val cardModifier = if (frostColors == null) modifier else modifier
        .clip(panelShape)
        .miniPlayerFrost(inlineFrostSource, surfaceColor, frostColors, resolved.frostStrength)
        .then(if (useFrostRim) Modifier.frostRim(
            definition.cardBorderWidth.takeIf { it > 0.dp } ?: 1.dp,
            panelShape,
            MaterialTheme.colorScheme.outline.copy(alpha = definition.cardBorderOpacity),
            frostColors,
            resolved.frostStrength
        ) else Modifier)
    Card(onClick = onClick, modifier = cardModifier, enabled = enabled,
        shape = panelShape,
        colors = cardColors, elevation = if (definition.preserveLegacyStyling) elevation else
            CardDefaults.cardElevation(defaultElevation = presetSurfaceElevation(definition, colors.containerColor)),
        border = if (useFrostRim) null else themedCardBorder(border, semanticBorder),
        interactionSource = interactionSource, content = content)
}

@Composable
fun themedCardBorder(legacy: BorderStroke? = null, semantic: Boolean = false): BorderStroke? =
    resolveCardBorder(LocalAppThemeDefinition.current, MaterialTheme.colorScheme.outline, legacy, semantic)

internal fun resolveCardBorder(
    definition: AppThemeDefinition,
    outline: Color,
    legacy: BorderStroke?,
    semantic: Boolean
): BorderStroke? = when {
    definition.preserveLegacyStyling || (semantic && legacy != null) -> legacy
    definition.cardBorderWidth.value > 0f -> BorderStroke(
        definition.cardBorderWidth, outline.copy(alpha = definition.cardBorderOpacity)
    )
    else -> null
}

@Composable
fun appSurfaceColor(role: AppSurfaceRole): Color = themedSurfaceColor(MaterialTheme.colorScheme, role)

internal fun themedSurfaceColor(colors: ColorScheme, role: AppSurfaceRole): Color = when (role) {
    AppSurfaceRole.Surface -> colors.surface
    AppSurfaceRole.Background -> colors.background
    AppSurfaceRole.Raised -> colors.surfaceContainerHigh
    AppSurfaceRole.AccentContainer -> colors.primaryContainer
}

@Composable
fun appSurfaceContentColor(role: AppSurfaceRole): Color = themedSurfaceContentColor(MaterialTheme.colorScheme, role)

internal fun themedSurfaceContentColor(colors: ColorScheme, role: AppSurfaceRole): Color = when (role) {
    AppSurfaceRole.Surface -> colors.onSurface
    AppSurfaceRole.Background -> colors.onBackground
    AppSurfaceRole.Raised -> readableOn(colors.surfaceContainerHigh)
    AppSurfaceRole.AccentContainer -> colors.onPrimaryContainer
}
