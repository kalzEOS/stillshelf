package com.stillshelf.app.ui.theme

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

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

@Composable
internal fun overlaySurface(legacy: Color): Color =
    if (LocalAppThemeDefinition.current.preserveLegacyStyling) legacy else MaterialTheme.colorScheme.surface
