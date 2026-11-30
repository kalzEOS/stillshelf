package com.stillshelf.app.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

internal fun systemBarIconsAreDark(background: Color): Boolean = readableOn(background) == Color.Black

/** Call sites select a role; new themes never require a preset-name check in a screen. */
@Composable
fun appControlShape(legacy: Shape): Shape = LocalAppThemeDefinition.current.let {
    if (it.preserveLegacyStyling) legacy else it.geometry.control
}

@Composable
fun appSheetShape(legacy: Shape): Shape = LocalAppThemeDefinition.current.let {
    if (it.preserveLegacyStyling) legacy else it.geometry.sheet
}

/** An inset-free outline: no layout, pointer, focus or dismissal behavior is changed. */
@Composable
internal fun Modifier.presetOutline(shape: Shape): Modifier {
    val definition = LocalAppThemeDefinition.current
    if (definition.preserveLegacyStyling) return this
    val border = themedCardBorder() ?: return this
    return border(border, shape)
}

/** Photo edges need a clearer ring than borders drawn against uniform card surfaces. */
@Composable
internal fun Modifier.presetPortraitOutline(): Modifier {
    val definition = LocalAppThemeDefinition.current
    if (definition.preserveLegacyStyling || themedCardBorder() == null) return this
    return border(
        width = maxOf(definition.cardBorderWidth, 1.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = maxOf(definition.cardBorderOpacity, 0.65f)),
        shape = CircleShape
    )
}

@Composable
internal fun overlaySurface(legacy: Color): Color =
    if (LocalAppThemeDefinition.current.preserveLegacyStyling) legacy else MaterialTheme.colorScheme.surface
