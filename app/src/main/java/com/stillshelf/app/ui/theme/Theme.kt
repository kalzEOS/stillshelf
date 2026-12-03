package com.stillshelf.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import com.stillshelf.app.core.model.AppThemeColorSource
import com.stillshelf.app.core.model.AppThemeSelection

internal val ClassicLightColors = lightColorScheme(
    primary = StillShelfPrimary,
    onPrimary = StillShelfOnPrimary,
    secondary = StillShelfSecondary,
    onSecondary = StillShelfOnSecondary,
    background = StillShelfBackground,
    onBackground = StillShelfOnBackground,
    surface = StillShelfSurface,
    onSurface = StillShelfOnSurface,
    surfaceVariant = StillShelfSurfaceVariant,
    onSurfaceVariant = StillShelfOnSurfaceVariant,
    outline = StillShelfOutline
)

internal val ClassicDarkColors = darkColorScheme(
    primary = StillShelfOnPrimary,
    onPrimary = StillShelfPrimary,
    secondary = StillShelfSecondary,
    onSecondary = StillShelfOnSecondary,
    background = StillShelfDarkBackground,
    onBackground = StillShelfDarkOnBackground,
    surface = StillShelfDarkSurface,
    onSurface = StillShelfDarkOnSurface,
    surfaceVariant = StillShelfDarkSurfaceVariant,
    onSurfaceVariant = StillShelfDarkOnSurfaceVariant,
    outline = StillShelfDarkOutline
)

enum class AppThemeMode {
    FollowSystem,
    Light,
    Dark
}

val LocalMaterialDesignEnabled = staticCompositionLocalOf { false }

@Composable
fun StillShelfTheme(
    themeMode: AppThemeMode,
    selection: AppThemeSelection,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val powerSaveMode = rememberFrostPowerSaveMode()
    val definition = AppThemeRegistry.definition(selection.preset)
    val materialDesignEnabled = definition.surfaceTreatment == AppSurfaceTreatment.Tonal
    val darkTheme = when (themeMode) {
        AppThemeMode.FollowSystem -> isSystemInDarkTheme()
        AppThemeMode.Light -> false
        AppThemeMode.Dark -> true
    }
    val wallpaperColors = when {
        shouldUseWallpaperColors(selection) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        else -> null
    }
    val resolved = resolveAppTheme(selection, darkTheme, wallpaperColors)
    val colorScheme = resolved.colors
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(activity.window, view)
            // Edge-to-edge icons contrast with the app backdrop, not an unrelated custom card color.
            val useBackdrop = !definition.preserveLegacyStyling || selection.colorSource == AppThemeColorSource.Custom
            val statusBarColor = if (useBackdrop) colorScheme.background else colorScheme.surface
            val navigationBarColor = if (useBackdrop) colorScheme.background else if (materialDesignEnabled) {
                colorScheme.surfaceContainer
            } else {
                colorScheme.surface
            }
            insetsController.isAppearanceLightStatusBars = systemBarIconsAreDark(statusBarColor)
            insetsController.isAppearanceLightNavigationBars = systemBarIconsAreDark(navigationBarColor)
            @Suppress("DEPRECATION")
            activity.window.statusBarColor = statusBarColor.toArgb()
            @Suppress("DEPRECATION")
            activity.window.navigationBarColor = navigationBarColor.toArgb()
        }
    }
    CompositionLocalProvider(
        LocalMaterialDesignEnabled provides materialDesignEnabled,
        LocalAppThemeDefinition provides definition,
        LocalResolvedAppTheme provides resolved,
        LocalFrostPowerSaveMode provides powerSaveMode
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = definition.typography,
            shapes = definition.materialShapes,
            content = content
        )
    }
}

internal fun resolveAppTheme(selection: AppThemeSelection, dark: Boolean, wallpaper: ColorScheme? = null) =
    ResolvedAppTheme(
        AppThemeRegistry.definition(selection.preset), resolveAppThemeColors(selection, dark, wallpaper), dark,
        AppThemeSelection.normalizeFrostStrength(selection.frostStrength), selection.opaqueFrost,
        selection.frostQueueSurfaces
    )

/** Platform-independent resolution also used by previews; null wallpaper colors means unavailable. */
internal fun resolveAppThemeColors(
    selection: AppThemeSelection,
    darkTheme: Boolean,
    wallpaperColors: ColorScheme? = null
): ColorScheme {
    val definition = AppThemeRegistry.definition(selection.preset)
    val base = if (shouldUseWallpaperColors(selection) && wallpaperColors != null) {
        wallpaperColors
    } else {
        if (darkTheme) definition.darkColors else definition.lightColors
    }
    val styled = when (definition.surfaceTreatment) {
        AppSurfaceTreatment.Classic -> base.withNonMaterialSectionSurfaces(darkTheme)
        AppSurfaceTreatment.Tonal -> base.withPronouncedSectionSurfaces(darkTheme)
        AppSurfaceTreatment.Preset -> base
    }
    return if (selection.colorSource == AppThemeColorSource.Custom) styled.withCustomColors(selection.customColors) else styled
}

/** Material's native palette is the phone palette, as it was with the original Material toggle. */
internal fun shouldUseWallpaperColors(selection: AppThemeSelection): Boolean =
    selection.colorSource == AppThemeColorSource.Wallpaper ||
        AppThemeRegistry.definition(selection.preset).wallpaperPaletteByDefault

private fun ColorScheme.withPronouncedSectionSurfaces(darkTheme: Boolean): ColorScheme {
    val sectionLift = if (darkTheme) 0.035f else 0.025f
    val cardLift = if (darkTheme) 0.02f else 0.015f
    val outlineLift = if (darkTheme) 0.1f else 0.06f

    // Keep Material mode panels close to the base dark surface, with gentle separation.
    val elevatedSurface = lerp(surface, surfaceVariant, cardLift)
    val groupedSurface = lerp(surfaceVariant, surface, if (darkTheme) 0.35f else 0.2f)

    return copy(
        background = lerp(background, surface, sectionLift),
        surface = elevatedSurface,
        surfaceVariant = groupedSurface,
        outline = lerp(outline, onSurface, outlineLift),
        surfaceContainerLow = lerp(surfaceContainerLow, surface, if (darkTheme) 0.3f else 0.18f),
        surfaceContainer = lerp(surfaceContainer, surface, if (darkTheme) 0.35f else 0.22f),
        surfaceContainerHigh = lerp(surfaceContainerHigh, surface, if (darkTheme) 0.4f else 0.26f),
        surfaceContainerHighest = lerp(surfaceContainerHighest, surface, if (darkTheme) 0.45f else 0.3f)
    )
}

private fun ColorScheme.withNonMaterialSectionSurfaces(darkTheme: Boolean): ColorScheme {
    val lowMix = if (darkTheme) 0.22f else 0.24f
    val midMix = if (darkTheme) 0.32f else 0.36f
    val highMix = if (darkTheme) 0.42f else 0.48f
    val highestMix = if (darkTheme) 0.5f else 0.58f

    val containerLow = lerp(surface, surfaceVariant, lowMix)
    val container = lerp(surface, surfaceVariant, midMix)
    val containerHigh = lerp(surface, surfaceVariant, highMix)
    val containerHighest = lerp(surface, surfaceVariant, highestMix)
    val containerLowest = lerp(surface, background, if (darkTheme) 0.24f else 0.16f)
    val surfaceDimmed = if (darkTheme) {
        lerp(surface, background, 0.26f)
    } else {
        lerp(surface, surfaceVariant, 0.24f)
    }
    val surfaceBrighter = if (darkTheme) {
        lerp(surface, onSurface, 0.08f)
    } else {
        lerp(surface, background, 0.06f)
    }

    return copy(
        surfaceContainerLowest = containerLowest,
        surfaceContainerLow = containerLow,
        surfaceContainer = container,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = containerHighest,
        surfaceDim = surfaceDimmed,
        surfaceBright = surfaceBrighter
    )
}
