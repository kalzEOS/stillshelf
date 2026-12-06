package com.stillshelf.app.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillshelf.app.core.model.AppThemeCustomColors
import com.stillshelf.app.core.model.AppThemePreset

private fun palette(accent: String, background: String, surface: String, dark: Boolean): ColorScheme =
    (if (dark) darkColorScheme() else lightColorScheme()).withCustomColors(
        AppThemeCustomColors(accent, background, surface)
    )

private fun typography(headings: FontFamily, weight: FontWeight): Typography {
    val base = StillShelfTypography
    fun androidx.compose.ui.text.TextStyle.heading() = copy(fontFamily = headings, fontWeight = weight)
    return base.copy(
        displayLarge = base.displayLarge.heading(), displayMedium = base.displayMedium.heading(),
        displaySmall = base.displaySmall.heading(), headlineLarge = base.headlineLarge.heading(),
        headlineMedium = base.headlineMedium.heading(), headlineSmall = base.headlineSmall.heading(),
        titleLarge = base.titleLarge.heading(), titleMedium = base.titleMedium.heading(),
        titleSmall = base.titleSmall.heading(),
        labelLarge = base.labelLarge.copy(fontFamily = headings),
        labelMedium = base.labelMedium.copy(fontFamily = headings),
        labelSmall = base.labelSmall.copy(fontFamily = headings)
    )
}

internal fun midnightTheme() = AppThemeDefinition(
    preset = AppThemePreset.Midnight, displayName = "Mono", surfaceTreatment = AppSurfaceTreatment.Preset,
    lightColors = palette("#59429C", "#FFFFFF", "#F5F5F7", false),
    darkColors = palette("#C4ACFF", "#000000", "#111114", true),
    geometry = AppThemeGeometry(
        card = RoundedCornerShape(3.dp), settingsGroup = RoundedCornerShape(3.dp),
        artwork = RoundedCornerShape(2.dp), miniPlayer = RoundedCornerShape(4.dp),
        navigation = CutCornerShape(7.dp), miniPlayerBorderWidth = 1.dp,
        control = CutCornerShape(4.dp), playerPanel = RoundedCornerShape(4.dp),
        dialog = RoundedCornerShape(6.dp), sheet = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
        navigationBorderWidth = 1.dp, borderOpacity = 0.8f
    ),
    typography = typography(MonoFontFamily, FontWeight.SemiBold).let {
        it.copy(
            bodyLarge = it.bodyLarge.copy(fontFamily = MonoFontFamily),
            bodyMedium = it.bodyMedium.copy(fontFamily = MonoFontFamily),
            bodySmall = it.bodySmall.copy(fontFamily = MonoFontFamily)
        )
    },
    materialShapes = Shapes(RoundedCornerShape(2.dp), RoundedCornerShape(3.dp),
        RoundedCornerShape(4.dp), RoundedCornerShape(6.dp), RoundedCornerShape(8.dp)),
    preserveLegacyStyling = false, cardBorderWidth = 1.dp, cardBorderOpacity = 0.65f,
    miniPlayerSurface = AppSurfaceRole.Background, navigationSurface = AppSurfaceRole.Background
)

internal fun nordTheme() = AppThemeDefinition(
    preset = AppThemePreset.Nord, displayName = "Nord", surfaceTreatment = AppSurfaceTreatment.Preset,
    lightColors = palette("#356576", "#ECEFF4", "#E5E9F0", false),
    darkColors = palette("#88C0D0", "#2E3440", "#3B4252", true),
    geometry = AppThemeGeometry(
        card = RoundedCornerShape(14.dp), settingsGroup = RoundedCornerShape(20.dp),
        artwork = RoundedCornerShape(10.dp), miniPlayer = RoundedCornerShape(30.dp),
        navigation = RoundedCornerShape(30.dp), miniPlayerBorderWidth = 0.5.dp,
        control = RoundedCornerShape(18.dp), playerPanel = RoundedCornerShape(24.dp),
        dialog = RoundedCornerShape(24.dp), sheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        navigationBorderWidth = 0.5.dp, borderOpacity = 0.3f
    ),
    typography = typography(FontFamily.SansSerif, FontWeight.Medium).let {
        it.copy(titleLarge = it.titleLarge.copy(letterSpacing = 0.4.sp),
            titleMedium = it.titleMedium.copy(letterSpacing = 0.3.sp))
    },
    materialShapes = Shapes(RoundedCornerShape(6.dp), RoundedCornerShape(10.dp),
        RoundedCornerShape(14.dp), RoundedCornerShape(20.dp), RoundedCornerShape(28.dp)),
    preserveLegacyStyling = false, cardBorderWidth = 0.5.dp, cardBorderOpacity = 0.25f,
    cardElevation = 2.dp, miniPlayerSurface = AppSurfaceRole.Raised, navigationSurface = AppSurfaceRole.Raised
)

internal fun warmVintageTheme() = AppThemeDefinition(
    preset = AppThemePreset.WarmVintage, displayName = "Warm Vintage", surfaceTreatment = AppSurfaceTreatment.Preset,
    lightColors = palette("#8C421F", "#F8F1E5", "#EDE0CD", false),
    darkColors = palette("#EDBA82", "#281D17", "#3B2B21", true),
    geometry = AppThemeGeometry(
        card = RoundedCornerShape(6.dp), settingsGroup = RoundedCornerShape(8.dp),
        artwork = RoundedCornerShape(3.dp), miniPlayer = RoundedCornerShape(8.dp),
        navigation = RoundedCornerShape(8.dp), miniPlayerBorderWidth = 2.dp,
        control = RoundedCornerShape(6.dp), playerPanel = RoundedCornerShape(8.dp),
        dialog = RoundedCornerShape(8.dp), sheet = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        navigationBorderWidth = 2.dp, borderOpacity = 0.8f
    ),
    typography = typography(FontFamily.Serif, FontWeight.SemiBold),
    materialShapes = Shapes(RoundedCornerShape(2.dp), RoundedCornerShape(4.dp),
        RoundedCornerShape(6.dp), RoundedCornerShape(8.dp), RoundedCornerShape(12.dp)),
    preserveLegacyStyling = false, cardBorderWidth = 1.5.dp, cardBorderOpacity = 0.7f,
    miniPlayerSurface = AppSurfaceRole.AccentContainer, navigationSurface = AppSurfaceRole.AccentContainer
)

// Available to the appearance pipeline while the picker awaits the live-renderer gate.
internal fun frostedGlassTheme() = AppThemeDefinition(
    preset = AppThemePreset.FrostedGlass,
    displayName = "Frosted Glass",
    surfaceTreatment = AppSurfaceTreatment.Preset,
    lightColors = palette("#285F88", "#EDF3FA", "#E2EBF6", false),
    darkColors = palette("#A8D1F3", "#101A2C", "#1B2635", true),
    geometry = AppThemeGeometry(
        card = RoundedCornerShape(16.dp),
        settingsGroup = RoundedCornerShape(20.dp),
        miniPlayer = RoundedCornerShape(28.dp),
        navigation = RoundedCornerShape(28.dp),
        miniPlayerBorderWidth = 1.dp,
        navigationBorderWidth = 1.dp,
        borderOpacity = 0.42f
    ),
    materialShapes = Shapes(
        RoundedCornerShape(8.dp), RoundedCornerShape(12.dp), RoundedCornerShape(16.dp),
        RoundedCornerShape(24.dp), RoundedCornerShape(28.dp)
    ),
    preserveLegacyStyling = false,
    cardBorderWidth = 1.dp,
    cardBorderOpacity = 0.25f,
    miniPlayerSurface = AppSurfaceRole.Raised,
    navigationSurface = AppSurfaceRole.Raised
)
