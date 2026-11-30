package com.stillshelf.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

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
    Card(modifier = modifier, shape = resolvePanelShape(definition, shape, shapeRole),
        colors = colors, elevation = if (definition.preserveLegacyStyling || !applyPresetFrame) elevation else
            CardDefaults.cardElevation(defaultElevation = presetSurfaceElevation(definition, colors.containerColor)),
        border = if (applyPresetFrame) themedCardBorder(border, semanticBorder) else border, content = content)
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
    Card(onClick = onClick, modifier = modifier, enabled = enabled,
        shape = resolvePanelShape(definition, shape, shapeRole),
        colors = colors, elevation = if (definition.preserveLegacyStyling) elevation else
            CardDefaults.cardElevation(defaultElevation = presetSurfaceElevation(definition, colors.containerColor)),
        border = themedCardBorder(border, semanticBorder), interactionSource = interactionSource, content = content)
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
