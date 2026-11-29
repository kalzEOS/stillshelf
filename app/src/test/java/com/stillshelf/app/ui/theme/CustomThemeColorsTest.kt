package com.stillshelf.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.stillshelf.app.core.model.*
import org.junit.Assert.*
import org.junit.Test

class CustomThemeColorsTest {
    @Test fun controlsUseReadableInkOnOpposingAndMiddleGrayBackdrops() {
        assertEquals(Color.Black, readableForeground(Color(0xFFF5F5F5), Color.White))
        assertEquals(Color.White, readableForeground(Color(0xFF1C1C1C), Color.Black))
        assertEquals(Color.Black, readableForeground(Color.White, Color(0xFF999999)))
        for (backdrop in listOf(Color.White, Color.Black, Color(0xFF777777), Color(0xFF999999))) {
            assertTrue(themeContrast(readableForeground(Color.White, backdrop), backdrop) >= 4.5f)
        }
    }

    @Test fun legibleLegacyControlInkIsPreserved() {
        val lightInk = Color(0xFFF5F5F5)
        val darkInk = Color(0xFF1C1C1C)
        assertEquals(lightInk, readableForeground(lightInk, Color.Black))
        assertEquals(darkInk, readableForeground(darkInk, Color.White))
    }

    @Test fun invalidAndTransparentValuesFallBackSafely() {
        assertNull(parseThemeColor("#00112233"))
        assertNull(parseThemeColor("invalid"))
        assertNull(parseThemeColor("#123"))
        assertEquals(Color(0xFF123ABC), parseThemeColor(" 123abc "))
        assertEquals(AppThemeCustomColors(), AppThemeCustomColors.fromStorage("invalid"))
        assertEquals(AppThemeCustomColors("#AABBCC", null, "#112233"),
            AppThemeCustomColors.fromStorage("aabbcc|bad|112233"))
    }

    @Test fun customPaletteHonorsOpaqueColorsAndDerivesReadableForegrounds() {
        for (preset in AppThemePreset.entries) for (dark in listOf(true, false)) {
            val custom = AppThemeCustomColors("#F8D65C", "#FFFFFF", "#101010")
            val scheme = resolveAppThemeColors(AppThemeSelection(preset, AppThemeColorSource.Custom, custom), dark)
            assertEquals(Color(0xFFF8D65C), scheme.surfaceTint)
            // White and this near-black surface cannot share one accent with 4.5:1 against both.
            // The resolver maximizes the weaker contrast while foreground pairs still meet 4.5:1.
            assertTrue(themeContrast(scheme.primary, scheme.background) >= 4.3f)
            assertTrue(themeContrast(scheme.primary, scheme.surface) >= 4.3f)
            assertEquals(Color.White, scheme.background)
            assertEquals(Color(0xFF101010), scheme.surface)
            listOf(scheme.primary to scheme.onPrimary, scheme.background to scheme.onBackground,
                scheme.surface to scheme.onSurface, scheme.surfaceVariant to scheme.onSurfaceVariant,
                scheme.primaryContainer to scheme.onPrimaryContainer).forEach { (bg, fg) ->
                val a = bg.luminance(); val b = fg.luminance()
                assertTrue((maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f) >= 4.5f)
            }
        }
    }

    @Test fun paleAccentOnPaleSurfacesGetsReadableShades() {
        val scheme = resolveAppThemeColors(AppThemeSelection(
            colorSource = AppThemeColorSource.Custom,
            customColors = AppThemeCustomColors("#FFFFFF", "#FFFFFF", "#EEEEEE")
        ), false)
        assertTrue(themeContrast(scheme.primary, scheme.background) >= 4.5f)
        assertTrue(themeContrast(scheme.primary, scheme.surface) >= 4.5f)
        assertTrue(themeContrast(scheme.error, scheme.surface) >= 4.5f)
    }

    @Test fun customValuesOnlyAffectCustomSource() {
        for (source in listOf(AppThemeColorSource.Theme, AppThemeColorSource.Wallpaper)) {
            val selection = AppThemeSelection(colorSource = source)
            val before = resolveAppThemeColors(selection, false)
            val after = resolveAppThemeColors(selection.copy(customColors = AppThemeCustomColors("#FF0000")), false)
            assertEquals(before.primary, after.primary)
            assertEquals(before.background, after.background)
        }
    }
}
