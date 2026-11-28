package com.stillshelf.app.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.stillshelf.app.core.model.AppThemeColorSource
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.core.model.AppThemeSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppThemeResolutionTest {
    @Test
    fun everyPresetHasExactlyOneDefinition() {
        assertEquals(AppThemePreset.entries.toSet(), AppThemeRegistry.definitions.map { it.preset }.toSet())
        assertEquals(AppThemePreset.entries.size, AppThemeRegistry.definitions.size)
    }

    @Test
    fun wallpaperColors_areIndependentOfPreset_andThemeSourceIgnoresWallpaper() {
        val wallpaper = lightColorScheme(primary = Color.Magenta)
        for (preset in AppThemePreset.entries) {
            val themed = AppThemeSelection(preset, AppThemeColorSource.Theme)
            val dynamic = themed.copy(colorSource = AppThemeColorSource.Wallpaper)
            assertEquals(Color.Magenta, resolveAppThemeColors(dynamic, false, wallpaper).primary)
            assertEquals(resolveAppThemeColors(themed, false).primary,
                resolveAppThemeColors(themed, false, wallpaper).primary)
            assertNotEquals(Color.Magenta, resolveAppThemeColors(themed, false, wallpaper).primary)
        }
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
