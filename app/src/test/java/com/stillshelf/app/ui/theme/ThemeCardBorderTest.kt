package com.stillshelf.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.stillshelf.app.core.model.AppThemePreset
import org.junit.Assert.*
import org.junit.Test

class ThemeCardBorderTest {
    private val decorative = BorderStroke(1.dp, Color.Black.copy(alpha = .1f))
    private val warning = BorderStroke(2.dp, Color.Red)

    @Test fun presetFramesReplaceFaintDecorativeBordersButKeepMeaningfulWarnings() {
        for (preset in listOf(AppThemePreset.Midnight, AppThemePreset.Nord, AppThemePreset.WarmVintage)) {
            val definition = AppThemeRegistry.definition(preset)
            val expected = BorderStroke(definition.cardBorderWidth, Color.Blue.copy(alpha = definition.cardBorderOpacity))
            assertEquals(expected, resolveCardBorder(definition, Color.Blue, decorative, false))
            assertEquals(expected, resolveCardBorder(definition, Color.Blue, null, false))
            assertEquals(expected, resolveCardBorder(definition, Color.Blue, null, true))
            assertSame(warning, resolveCardBorder(definition, Color.Blue, warning, true))
        }
    }

    @Test fun familiarThemesKeepExistingBordersAndUnframedCards() {
        for (preset in listOf(AppThemePreset.Classic, AppThemePreset.Material)) {
            val definition = AppThemeRegistry.definition(preset)
            assertSame(decorative, resolveCardBorder(definition, Color.Blue, decorative, false))
            assertNull(resolveCardBorder(definition, Color.Blue, null, false))
        }
    }
}
