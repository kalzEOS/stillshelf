package com.stillshelf.app.ui.screens.appearance

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.stillshelf.app.core.model.*
import com.stillshelf.app.ui.screens.AppAppearanceUiState
import com.stillshelf.app.ui.screens.AppAppearanceViewModel
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemesStylesScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun navidromeChoiceTargetsOnlyNavidrome_andPreservesIndependentSelection() {
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns MutableStateFlow(AppAppearanceUiState(
            navidromeThemeSelection = AppThemeSelection.legacy(true)
        ))
        compose.setContent { MaterialTheme {
            ThemesStylesScreen(BackendProvider.NAVIDROME, onBack = {}, viewModel = model)
        } }
        compose.onNodeWithText("Material").assertIsSelected()
        compose.onNodeWithText("Classic").performClick()
        verify(exactly = 1) { model.setThemePreset(BackendProvider.NAVIDROME, AppThemePreset.Classic) }
        verify(exactly = 0) { model.setThemePreset(BackendProvider.AUDIOBOOKSHELF, any()) }
        compose.onNodeWithText("Dark").performScrollTo().performClick()
        verify { model.setBackendThemeMode(BackendProvider.NAVIDROME, com.stillshelf.app.ui.theme.AppThemeMode.Dark) }
    }

    @Test fun validCustomHexAppliesImmediately_andInvalidInputDoesNotWrite() {
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns MutableStateFlow(AppAppearanceUiState(
            appThemeSelection = AppThemeSelection(colorSource = AppThemeColorSource.Custom)
        ))
        compose.setContent { MaterialTheme {
            ThemesStylesScreen(BackendProvider.AUDIOBOOKSHELF, onBack = {}, viewModel = model)
        } }
        compose.onNodeWithText("Accent").performScrollTo().performTextReplacement("#123456")
        verify(exactly = 1) { model.setCustomColor(BackendProvider.AUDIOBOOKSHELF, "accent", "#123456") }
        compose.onNodeWithText("Accent").performTextReplacement("invalid")
        verify(exactly = 1) { model.setCustomColor(any(), any(), any()) }
        compose.onNodeWithText("Reset to defaults").performScrollTo().performClick()
        verify(exactly = 1) { model.resetTheme(BackendProvider.AUDIOBOOKSHELF) }
    }
}
