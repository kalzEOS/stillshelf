package com.stillshelf.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/** Keep outlined cards' familiar defaults while sharing the preset's card presentation. */
@Composable
fun ThemedOutlinedCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.outlinedShape,
    colors: CardColors = CardDefaults.outlinedCardColors(),
    elevation: CardElevation = CardDefaults.outlinedCardElevation(),
    border: BorderStroke = CardDefaults.outlinedCardBorder(),
    shapeRole: AppPanelShape = AppPanelShape.Card,
    content: @Composable ColumnScope.() -> Unit
) = ThemedCard(modifier, shape, colors, elevation, border, shapeRole = shapeRole, content = content)

@Composable
fun ThemedOutlinedCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CardDefaults.outlinedShape,
    colors: CardColors = CardDefaults.outlinedCardColors(),
    elevation: CardElevation = CardDefaults.outlinedCardElevation(),
    border: BorderStroke = CardDefaults.outlinedCardBorder(enabled),
    interactionSource: MutableInteractionSource? = null,
    shapeRole: AppPanelShape = AppPanelShape.Card,
    content: @Composable ColumnScope.() -> Unit
) = ThemedCard(onClick, modifier, enabled, shape, colors, elevation, border, interactionSource,
    shapeRole = shapeRole, content = content)
