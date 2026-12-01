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

internal fun frostHighlightStrength(strength: Float): Float {
    val topEnd = ((strength - .7f) / .3f).coerceIn(0f, 1f)
    return topEnd * topEnd
}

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
        val highlight = frostHighlightStrength(strength)
        val foreground = if (highlight > 0f && themeContrast(preferred, opaqueSurface) >= 4.5f) {
            if (preferred.luminance() < opaqueSurface.luminance()) Color.Black else Color.White
        } else preferred
        val foregroundLuminance = foreground.luminance()
        val desiredAlpha = .94f - .60f * strength.coerceIn(0f, 1f) - .22f * highlight
        fun hasContrast(alpha: Float): Boolean {
            val tint = opaqueSurface.copy(alpha = alpha)
            val darkest = tint.compositeOver(Color.Black)
            val lightest = tint.compositeOver(Color.White)
            val closestBackdrop = when {
                foregroundLuminance < darkest.luminance() -> darkest
                foregroundLuminance > lightest.luminance() -> lightest
                else -> return false
            }
            return themeContrast(foreground, closestBackdrop) >= 4.5f
        }
        if (hasContrast(desiredAlpha)) {
            return FrostedSurfaceColors(opaqueSurface.copy(alpha = desiredAlpha), foreground)
        }
        if (hasContrast(.99f)) {
            var low = desiredAlpha
            var high = .99f
            repeat(8) {
                val mid = (low + high) / 2f
                if (hasContrast(mid)) high = mid else low = mid
            }
            return FrostedSurfaceColors(opaqueSurface.copy(alpha = high), foreground)
        }
    }
    return FrostedSurfaceColors(opaqueSurface, readableForeground(preferred, opaqueSurface))
}
