package com.stillshelf.app.ui.theme

import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.stillshelf.app.core.model.AppThemePreset
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

@Composable
internal fun rememberMiniPlayerFrostSource(visible: Boolean): HazeState? {
    if (!visible || LocalAppThemeDefinition.current.preset != AppThemePreset.FrostedGlass ||
        Build.VERSION.SDK_INT < 32 || !HazeDefaults.blurEnabled()
    ) return null

    val powerManager = LocalContext.current.getSystemService(PowerManager::class.java)
    if (!LocalView.current.isHardwareAccelerated || powerManager?.isPowerSaveMode != false) return null
    return remember { HazeState() }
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
