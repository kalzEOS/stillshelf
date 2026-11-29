package com.stillshelf.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.stillshelf.app.core.model.AppThemePreset
import org.junit.Assert.*
import org.junit.Test

class ThemeSurfaceContractTest {
    @Test fun eachPanelKindUsesItsOwnRoleAndLegacyOverridesStayIntact() {
        val legacy = RoundedCornerShape(41.dp)
        for (preset in AppThemePreset.entries) {
            val definition = AppThemeRegistry.definition(preset)
            for ((role, expected) in listOf(
                AppPanelShape.Card to definition.geometry.card,
                AppPanelShape.SettingsGroup to definition.geometry.settingsGroup,
                AppPanelShape.Player to definition.geometry.playerPanel,
                AppPanelShape.Control to definition.geometry.control
            )) {
                assertSame(if (definition.preserveLegacyStyling) legacy else expected,
                    resolvePanelShape(definition, legacy, role))
            }
        }
    }

    @Test fun aDefinitionCanOverrideRolesWithoutItsPresetIdControllingPresentation() {
        val geometry = AppThemeGeometry(settingsGroup = RoundedCornerShape(35.dp), playerPanel = RoundedCornerShape(9.dp))
        val definition = AppThemeRegistry.definition(AppThemePreset.Classic).copy(
            preserveLegacyStyling = false, geometry = geometry
        )
        assertSame(geometry.settingsGroup, resolvePanelShape(definition, RoundedCornerShape(1.dp), AppPanelShape.SettingsGroup))
        assertSame(geometry.playerPanel, resolvePanelShape(definition, RoundedCornerShape(1.dp), AppPanelShape.Player))
    }

    @Test fun transparentFramesDoNotCastShadowsThroughTheirEmptyCenters() {
        val nord = AppThemeRegistry.definition(AppThemePreset.Nord)
        assertTrue(nord.cardElevation > 0.dp)
        assertEquals(0.dp, presetSurfaceElevation(nord, Color.Transparent))
        assertEquals(nord.cardElevation, presetSurfaceElevation(nord, Color.White))
        assertEquals(nord.cardElevation, presetSurfaceElevation(nord, Color.White.copy(alpha = .98f)))
    }

    @Test fun systemIconsUseTheStrongerContrastOnDarkLightAndMiddleGrayBackdrops() {
        assertFalse(systemBarIconsAreDark(Color.Black))
        assertFalse(systemBarIconsAreDark(Color(0xFF444444)))
        assertTrue(systemBarIconsAreDark(Color.White))
        assertTrue(systemBarIconsAreDark(Color(0xFF999999)))
        for (background in listOf(Color.Black, Color.White, Color(0xFF777777), Color(0xFF999999))) {
            val ink = if (systemBarIconsAreDark(background)) Color.Black else Color.White
            assertTrue(themeContrast(ink, background) >= 4.5f)
        }
    }
}
