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
    content: @Composable ColumnScope.() -> Unit
) {
    val definition = LocalAppThemeDefinition.current
    Card(modifier = modifier, shape = if (definition.preserveLegacyStyling) shape else definition.geometry.card,
        colors = colors, elevation = if (definition.preserveLegacyStyling) elevation else
            CardDefaults.cardElevation(defaultElevation = definition.cardElevation),
        border = themedCardBorder(definition, border), content = content)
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
    content: @Composable ColumnScope.() -> Unit
) {
    val definition = LocalAppThemeDefinition.current
    Card(onClick = onClick, modifier = modifier, enabled = enabled,
        shape = if (definition.preserveLegacyStyling) shape else definition.geometry.card,
        colors = colors, elevation = if (definition.preserveLegacyStyling) elevation else
            CardDefaults.cardElevation(defaultElevation = definition.cardElevation),
        border = themedCardBorder(definition, border), interactionSource = interactionSource, content = content)
}

@Composable
private fun themedCardBorder(definition: AppThemeDefinition, legacy: BorderStroke?): BorderStroke? =
    if (definition.preserveLegacyStyling) legacy else legacy ?: BorderStroke(
        definition.cardBorderWidth, MaterialTheme.colorScheme.outline.copy(alpha = definition.cardBorderOpacity)
    )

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
