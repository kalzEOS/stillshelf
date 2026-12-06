package com.stillshelf.app.ui.theme

import com.stillshelf.app.BuildConfig

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stillshelf.app.core.model.AppThemePreset

/** Semantic roles: consumers choose a role, never a preset ID or a literal corner radius. */
@Immutable
data class AppThemeGeometry(
    val card: Shape = RoundedCornerShape(18.dp),
    val settingsGroup: Shape = RoundedCornerShape(18.dp),
    val artwork: Shape = RoundedCornerShape(8.dp),
    val miniPlayer: Shape = RoundedCornerShape(24.dp),
    val navigation: Shape = RoundedCornerShape(24.dp),
    val control: Shape = RoundedCornerShape(18.dp),
    val playerPanel: Shape = RoundedCornerShape(28.dp),
    val dialog: Shape = RoundedCornerShape(28.dp),
    val sheet: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    val miniPlayerBorderWidth: Dp = 1.5.dp,
    val navigationBorderWidth: Dp = 1.5.dp,
    val borderOpacity: Float = 0.72f
)

enum class AppSurfaceTreatment { Classic, Tonal, Preset }
enum class AppSurfaceRole { Surface, Background, Raised, AccentContainer }

@Immutable
data class AppThemeDefinition(
    val preset: AppThemePreset,
    val displayName: String,
    val surfaceTreatment: AppSurfaceTreatment,
    val lightColors: ColorScheme = ClassicLightColors,
    val darkColors: ColorScheme = ClassicDarkColors,
    val geometry: AppThemeGeometry = AppThemeGeometry(),
    val typography: Typography = StillShelfTypography,
    val materialShapes: Shapes = Shapes(),
    val preserveLegacyStyling: Boolean = true,
    val cardBorderWidth: Dp = 0.dp,
    val cardBorderOpacity: Float = 0.4f,
    val cardElevation: Dp = 0.dp,
    val miniPlayerSurface: AppSurfaceRole = AppSurfaceRole.Surface,
    val navigationSurface: AppSurfaceRole = AppSurfaceRole.Surface,
    val wallpaperPaletteByDefault: Boolean = false
)

/** One registration point for complete presets. Existing presets intentionally retain their styling. */
object AppThemeRegistry {
    val definitions: List<AppThemeDefinition> = listOf(
        AppThemeDefinition(AppThemePreset.Classic, "Classic", AppSurfaceTreatment.Classic),
        AppThemeDefinition(AppThemePreset.Material, "Material", AppSurfaceTreatment.Tonal,
            wallpaperPaletteByDefault = true),
        midnightTheme(), nordTheme(), warmVintageTheme(), frostedGlassTheme()
    )

    val selectableDefinitions = if (BuildConfig.SHOW_FROSTED_GLASS_PRESET) definitions
        else definitions.filterNot { it.preset == AppThemePreset.FrostedGlass }

    fun definition(preset: AppThemePreset): AppThemeDefinition = definitions.first { it.preset == preset }
}

val LocalAppThemeDefinition = staticCompositionLocalOf {
    AppThemeRegistry.definition(AppThemePreset.Classic)
}

/** The single resolved appearance supplied at the root; backend preference ownership stays outside UI. */
@Immutable
data class ResolvedAppTheme(
    val definition: AppThemeDefinition,
    val colors: ColorScheme,
    val dark: Boolean,
    val frostStrength: Float = com.stillshelf.app.core.model.AppThemeSelection.DEFAULT_FROST_STRENGTH,
    val opaqueFrost: Boolean = false,
    val frostQueueSurfaces: Boolean = false
)

val LocalResolvedAppTheme = staticCompositionLocalOf {
    ResolvedAppTheme(AppThemeRegistry.definition(AppThemePreset.Classic), ClassicLightColors, false)
}
