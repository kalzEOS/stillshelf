package com.stillshelf.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

internal fun frostBlurRadius(strength: Float): androidx.compose.ui.unit.Dp {
    val normalized = strength.coerceIn(0f, 1f)
    val extraStrength = (normalized * 2f - 1f).coerceAtLeast(0f)
    return (8f + 36f * normalized + 20f * extraStrength * extraStrength).dp
}

internal data class FrostedSurfaceColors(val fill: Color, val foreground: Color)

/** Bound contrast even when the captured artwork changes behind the surface. */
internal fun resolveFrostedSurfaceColors(
    surface: Color,
    preferredForeground: Color,
    frost: Boolean,
    strength: Float = .5f
): FrostedSurfaceColors {
    val opaqueSurface = surface.copy(alpha = 1f)
    val preferred = preferredForeground.copy(alpha = 1f)
    if (frost) {
        val foregroundLuminance = preferred.luminance()
        val desiredAlpha = .94f - .60f * strength.coerceIn(0f, 1f)
        for (step in 0..10) {
            val alpha = desiredAlpha + (.99f - desiredAlpha) * step / 10f
            val tint = opaqueSurface.copy(alpha = alpha)
            val darkest = tint.compositeOver(Color.Black)
            val lightest = tint.compositeOver(Color.White)
            val closestBackdrop = when {
                foregroundLuminance < darkest.luminance() -> darkest
                foregroundLuminance > lightest.luminance() -> lightest
                else -> continue
            }
            if (themeContrast(preferred, closestBackdrop) >= 4.5f) {
                return FrostedSurfaceColors(tint, preferred)
            }
        }
    }
    return FrostedSurfaceColors(opaqueSurface, readableForeground(preferred, opaqueSurface))
}
