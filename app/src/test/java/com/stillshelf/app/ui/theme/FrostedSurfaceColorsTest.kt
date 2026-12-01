package com.stillshelf.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrostedSurfaceColorsTest {
    @Test
    fun stockLightAndDarkSurfacesKeepTheirTextAndSomeTransparency() {
        for ((surface, ink) in listOf(Color(0xFFE2EBF6) to Color.Black, Color(0xFF1B2635) to Color.White)) {
            val treatment = resolveFrostedSurfaceColors(surface, ink, frost = true)
            assertTrue(treatment.fill.alpha < 1f)
            assertEquals(ink, treatment.foreground)
        }
    }

    @Test
    fun intermediateCustomSurfaceFallsBackWhenInkIsTooCloseToTheBackdropRange() {
        val surface = Color(0xFF777777)
        val treatment = resolveFrostedSurfaceColors(surface, Color(0xFF787878), frost = true)
        assertEquals(surface, treatment.fill)
        assertTrue(themeContrast(treatment.foreground, treatment.fill) >= 4.5f)
    }

    @Test
    fun arbitraryArtworkPreservesTextContrast() {
        for (surface in listOf(Color(0xFF747B8A), Color(0xFF1B2635), Color.Red, Color.White)) {
            val treatment = resolveFrostedSurfaceColors(surface, readableOn(surface), frost = true, strength = 1f)
            for (artwork in listOf(Color.Black, Color.White, Color.Yellow, Color.Blue)) {
                assertTrue(themeContrast(treatment.foreground, treatment.fill.compositeOver(artwork)) >= 4.5f)
            }
        }
    }

    @Test
    fun strongerFrostLetsMoreArtworkThroughOnStockPalettes() {
        for (surface in listOf(Color(0xFF1B2635), Color(0xFFE2EBF6))) {
            val ink = readableOn(surface)
            val subtle = resolveFrostedSurfaceColors(surface, ink, frost = true, strength = 0f)
            val strong = resolveFrostedSurfaceColors(surface, ink, frost = true, strength = 1f)
            assertTrue(strong.fill.alpha < subtle.fill.alpha)
        }
    }
}
