package com.stillshelf.glasslab

import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HazeLabTest {
    @get:Rule val compose = createAndroidComposeRule<HazeLabActivity>()

    @Test fun sourceAndForegroundSurvivePaletteFallbackAndModalTransitions() {
        compose.onNodeWithText("Sharp fixture title").assertIsDisplayed()
        compose.onNodeWithText("Move source").performClick()
        compose.onNodeWithText("Palette").performClick()
        val frostVisible = compose.onAllNodes(androidx.compose.ui.test.hasText("Haze 1.0.2"))
            .fetchSemanticsNodes().isNotEmpty()
        val frosted = if (frostVisible) samplePanel() else emptyList()
        if (frostVisible) {
            compose.onNodeWithText("Move source").performClick()
            assertTrue("Moving the source must change the frosted pixels", frosted != samplePanel())
        }
        compose.onNodeWithText("Frost / opaque").performClick()
        compose.onNodeWithText("Coordinated opaque fallback").assertIsDisplayed()
        if (Build.VERSION.SDK_INT >= 26) {
            val opaque = samplePanel()
            assertEquals(Color(0xFF1B2635).toArgb(), opaque.first())
            if (frostVisible) assertTrue("Frost must show the backdrop through the tint", frosted != opaque)
        }
        compose.onNodeWithText("Sheet", substring = false).performClick()
        compose.onNodeWithText("Opaque sheet fallback").assertIsDisplayed()
        compose.onNodeWithText("Close sheet").performClick()
        compose.onNodeWithText("Sharp fixture title").assertIsDisplayed()
    }

    private fun samplePanel(): List<Int> {
        val pixels = compose.onNodeWithTag("comparison panel").captureToImage().toPixelMap()
        return (2..8).map { pixels[pixels.width / 2, pixels.height * (60 + it * 4) / 100].toArgb() }
    }
}
