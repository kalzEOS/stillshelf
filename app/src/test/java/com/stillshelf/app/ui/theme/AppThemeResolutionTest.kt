package com.stillshelf.app.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.stillshelf.app.core.model.AppThemeColorSource
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.core.model.AppThemeSelection
import org.junit.Assert.assertEquals
import com.stillshelf.app.BuildConfig
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppThemeResolutionTest {
    @Test
    fun everyPresetHasExactlyOneDefinition() {
        assertEquals(AppThemePreset.entries.toSet(), AppThemeRegistry.definitions.map { it.preset }.toSet())
        assertEquals(AppThemePreset.entries.size, AppThemeRegistry.definitions.size)
    }

    @Test
    fun frostedGlassStorageKeyResolvesAnOpaquePaletteBeforeThePickerExposesIt() {
        val selection = AppThemeSelection.fromPreferences("frosted_glass", "theme", false)
        assertEquals(AppThemePreset.FrostedGlass, selection.preset)
        assertEquals(Color(0xFFE2EBF6), resolveAppThemeColors(selection, false).surface)
        assertEquals(Color(0xFF1B2635), resolveAppThemeColors(selection, true).surface)
        assertEquals(BuildConfig.SHOW_FROSTED_GLASS_PRESET,
            AppThemeRegistry.selectableDefinitions.any { it.preset == selection.preset })
    }

    @Test
    fun explicitWallpaperAndMaterialDefaultUsePhonePalette_otherThemesUseTheirOwnPalette() {
        val wallpaper = lightColorScheme(primary = Color.Magenta)
        for (preset in AppThemePreset.entries) {
            val themed = AppThemeSelection(preset, AppThemeColorSource.Theme)
            val dynamic = themed.copy(colorSource = AppThemeColorSource.Wallpaper)
            assertEquals(Color.Magenta, resolveAppThemeColors(dynamic, false, wallpaper).primary)
            if (AppThemeRegistry.definition(preset).wallpaperPaletteByDefault) {
                assertEquals(Color.Magenta, resolveAppThemeColors(themed, false, wallpaper).primary)
            } else {
                assertEquals(resolveAppThemeColors(themed, false).primary,
                    resolveAppThemeColors(themed, false, wallpaper).primary)
                assertNotEquals(Color.Magenta, resolveAppThemeColors(themed, false, wallpaper).primary)
            }
        }
    }

    @Test
    fun materialPresetDefaultMatchesOriginalMaterialToggle_inBothModes() {
        val wallpaper = lightColorScheme(primary = Color.Magenta, surface = Color.Gray, surfaceVariant = Color.DarkGray)
        for (dark in listOf(false, true)) {
            val legacy = resolveAppThemeColors(AppThemeSelection.legacy(true), dark, wallpaper)
            val selected = resolveAppThemeColors(AppThemeSelection(AppThemePreset.Material), dark, wallpaper)
            assertEquals(legacy.toString(), selected.toString())
        }
    }

    @Test
    fun materialCustomColorsOverrideThePhonePalette() {
        val custom = com.stillshelf.app.core.model.AppThemeCustomColors("#335577", "#FFFFFF", "#EEEEEE")
        val selection = AppThemeSelection(AppThemePreset.Material, AppThemeColorSource.Custom, custom)
        val first = resolveAppThemeColors(selection, false, lightColorScheme(primary = Color.Magenta))
        val second = resolveAppThemeColors(selection, false, lightColorScheme(primary = Color.Green))
        assertEquals(first.primary, second.primary)
        assertEquals(Color.White, second.background)
        assertEquals(Color(0xFFEEEEEE), second.surface)
    }

    @Test
    fun unavailableWallpaperColors_fallBackToSamePresetPalette_inBothDisplayModes() {
        for (preset in AppThemePreset.entries) {
            for (dark in listOf(false, true)) {
                val themed = AppThemeSelection(preset, AppThemeColorSource.Theme)
                val wallpaper = themed.copy(colorSource = AppThemeColorSource.Wallpaper)
                val expected = resolveAppThemeColors(themed, dark)
                val actual = resolveAppThemeColors(wallpaper, dark)
                assertEquals(expected.primary, actual.primary)
                assertEquals(expected.background, actual.background)
                assertEquals(expected.surface, actual.surface)
                assertEquals(expected.surfaceContainer, actual.surfaceContainer)
            }
        }
    }

    @Test
    fun freshClassicKeepsExistingPaletteAndTypography() {
        val light = resolveAppThemeColors(AppThemeSelection(), false)
        val dark = resolveAppThemeColors(AppThemeSelection(), true)
        assertEquals(StillShelfPrimary, light.primary)
        assertEquals(StillShelfBackground, light.background)
        assertEquals(StillShelfSurface, light.surface)
        assertEquals(StillShelfDarkBackground, dark.background)
        assertEquals(StillShelfDarkSurface, dark.surface)
        assertEquals(StillShelfTypography, AppThemeRegistry.definition(AppThemePreset.Classic).typography)
    }
}
