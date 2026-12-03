package com.stillshelf.app.ui.theme

import android.os.Build
import android.os.PowerManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import com.stillshelf.app.core.model.AppThemePreset
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/** Shared page backdrop supplied by the app shell for inline frosted surfaces. */
val LocalAppBackdropFrostSource = staticCompositionLocalOf<HazeState?> { null }
/** Current playback artwork shared with small controls that need a compact cover-backed surface. */
val LocalAppBackdropArtworkModel = staticCompositionLocalOf<Any?> { null }
/** Sampled once by the app theme so visible rows do not each register a power-mode receiver. */
internal val LocalFrostPowerSaveMode = staticCompositionLocalOf { true }

@Composable
internal fun rememberFrostPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val powerManager = context.getSystemService(PowerManager::class.java)
    val powerSave = remember(powerManager) {
        mutableStateOf(powerManager?.isPowerSaveMode ?: true)
    }
    if (powerManager != null) {
        DisposableEffect(context, powerManager) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    powerSave.value = powerManager.isPowerSaveMode
                }
            }
            ContextCompat.registerReceiver(
                context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            powerSave.value = powerManager.isPowerSaveMode
            onDispose { context.unregisterReceiver(receiver) }
        }
    }
    return powerSave.value
}

@Composable
internal fun rememberMiniPlayerFrostSource(visible: Boolean): HazeState? {
    if (!liveFrostAvailable(visible)) return null
    return remember { HazeState() }
}

@Composable
internal fun liveFrostAvailable(visible: Boolean): Boolean {
    if (!visible || LocalAppThemeDefinition.current.preset != AppThemePreset.FrostedGlass ||
        LocalResolvedAppTheme.current.opaqueFrost ||
        Build.VERSION.SDK_INT < 32 || !HazeDefaults.blurEnabled()
    ) return false

    if (!LocalView.current.isHardwareAccelerated) return false
    return !LocalFrostPowerSaveMode.current
}

@Composable
internal fun frostedHomeSurface(source: HazeState?): FrostedSurfaceColors {
    val role = LocalAppThemeDefinition.current.navigationSurface
    val fill = appSurfaceColor(role)
    val foreground = appSurfaceContentColor(role)
    val strength = LocalResolvedAppTheme.current.frostStrength
    return if (source == null) FrostedSurfaceColors(fill, foreground)
    else remember(fill, foreground, strength) { resolveFrostedPanelColors(fill, foreground, strength) }
}

@Composable
internal fun Modifier.frostedInlineSurface(shape: Shape, fallback: Color): Modifier {
    val definition = LocalAppThemeDefinition.current
    if (definition.preset != AppThemePreset.FrostedGlass) return this
    val resolved = LocalResolvedAppTheme.current
    val source = LocalAppBackdropFrostSource.current.takeIf { !resolved.opaqueFrost }
    val treatment = frostedHomeSurface(source)
    return clip(shape).miniPlayerFrost(source, fallback, treatment, resolved.frostStrength)
}

internal fun Modifier.miniPlayerFrost(
    state: HazeState?,
    fallback: Color,
    treatment: FrostedSurfaceColors?,
    strength: Float
): Modifier = if (state != null && treatment != null && treatment.fill.alpha < 1f) {
    hazeChild(state = state, style = HazeDefaults.style(
        fallback, HazeTint(treatment.fill), frostBlurRadius(strength), 0f
    ))
} else background(treatment?.fill ?: fallback)

internal fun Modifier.frostRim(
    width: Dp,
    shape: Shape,
    outline: Color,
    treatment: FrostedSurfaceColors?,
    strength: Float
): Modifier {
    val highlight = if (treatment != null && treatment.fill.alpha < 1f) frostHighlightStrength(strength) else 0f
    if (highlight == 0f) return border(width, outline, shape)
    val rim = Brush.verticalGradient(
        0f to lerp(outline, Color.White.copy(alpha = .92f), highlight),
        .5f to lerp(outline, Color.White.copy(alpha = .40f), highlight),
        1f to lerp(outline, Color.Black.copy(alpha = .35f), highlight)
    )
    return border(width, rim, shape)
}
