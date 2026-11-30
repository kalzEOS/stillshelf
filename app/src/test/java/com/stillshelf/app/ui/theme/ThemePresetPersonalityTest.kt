package com.stillshelf.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.stillshelf.app.core.model.*
import org.junit.Assert.*
import org.junit.Test

class ThemePresetPersonalityTest {
    @Test fun monoRetainsSavedIdentityAndUsesMonospaceForEveryTextRole() {
        val definition = AppThemeRegistry.definition(AppThemePreset.Midnight)
        assertEquals("Mono", definition.displayName)
        assertEquals("midnight", definition.preset.key)
        assertEquals(AppThemePreset.Midnight, AppThemePreset.fromKey("midnight"))
        with(definition.typography) {
            listOf(displayLarge, displayMedium, displaySmall, headlineLarge, headlineMedium,
                headlineSmall, titleLarge, titleMedium, titleSmall, bodyLarge, bodyMedium,
                bodySmall, labelLarge, labelMedium, labelSmall).forEach {
                assertEquals(FontFamily.Monospace, it.fontFamily)
            }
        }
    }

    private val newPresets = listOf(AppThemePreset.Midnight, AppThemePreset.Nord, AppThemePreset.WarmVintage)

    @Test fun newPresetsHaveDifferentGeometryTypographyAndPlayerSurfacesEvenWithSameColors() {
        val definitions = newPresets.map(AppThemeRegistry::definition)
        assertEquals(3, definitions.map { it.geometry.card }.toSet().size)
        assertEquals(3, definitions.map { it.geometry.navigation }.toSet().size)
        assertEquals(3, definitions.map { it.geometry.control }.toSet().size)
        assertEquals(3, definitions.map { it.geometry.playerPanel }.toSet().size)
        assertEquals(3, definitions.map { it.geometry.dialog }.toSet().size)
        assertEquals(3, definitions.map { it.geometry.sheet }.toSet().size)
        assertEquals(3, definitions.map { it.typography.titleLarge.fontFamily }.toSet().size)
        assertEquals(3, definitions.map { it.miniPlayerSurface }.toSet().size)
        assertTrue(definitions.none { it.preserveLegacyStyling })
        val colors = AppThemeCustomColors("#88C0D0", "#17191C", "#25282F")
        val resolved = newPresets.map { resolveAppThemeColors(AppThemeSelection(it, AppThemeColorSource.Custom, colors), true) }
        assertEquals(1, resolved.map { it.primary }.toSet().size)
        assertEquals(1, resolved.map { it.background }.toSet().size)
    }

    @Test fun midnightHasBlackDarkModeAndCrispWhiteLightMode() {
        val selection = AppThemeSelection(AppThemePreset.Midnight)
        assertEquals(Color.Black, resolveAppThemeColors(selection, true).background)
        assertEquals(Color.White, resolveAppThemeColors(selection, false).background)
    }

    @Test fun playerAndNavigationForegroundsFollowTheirOwnSurfaceWhenCustomColorsDisagree() {
        for (preset in AppThemePreset.entries) {
            val scheme = resolveAppThemeColors(AppThemeSelection(preset, AppThemeColorSource.Custom,
                AppThemeCustomColors("#4488BB", "#FFFFFF", "#101010")), true)
            for (role in AppSurfaceRole.entries) {
                assertTrue(themeContrast(themedSurfaceColor(scheme, role), themedSurfaceContentColor(scheme, role)) >= 4.5f)
            }
        }
    }

    @Test fun familiarPresetsRetainLegacyOverrides_andAllPalettesHaveReadableSurfaceText() {
        assertTrue(AppThemeRegistry.definition(AppThemePreset.Classic).preserveLegacyStyling)
        assertTrue(AppThemeRegistry.definition(AppThemePreset.Material).preserveLegacyStyling)
        for (preset in newPresets) for (dark in listOf(true, false)) {
            val scheme = resolveAppThemeColors(AppThemeSelection(preset), dark)
            assertTrue(themeContrast(scheme.onBackground, scheme.background) >= 4.5f)
            assertTrue(themeContrast(scheme.onSurface, scheme.surface) >= 4.5f)
        }
    }
}
