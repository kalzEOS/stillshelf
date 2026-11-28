package com.stillshelf.app.ui.screens.appearance

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import com.stillshelf.app.ui.theme.AppThemeRegistry
import com.stillshelf.app.ui.theme.LocalAppThemeDefinition
import com.stillshelf.app.ui.theme.ThemedCard
import com.stillshelf.app.ui.theme.ThemedNavigationButton
import org.junit.Assert.assertEquals
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import com.stillshelf.app.ui.components.RootScaffold
import com.stillshelf.app.ui.components.MiniPlayerUiState
import com.stillshelf.app.ui.navigation.MainTab
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import com.stillshelf.app.ui.theme.AppThemeMode
import com.stillshelf.app.ui.theme.StillShelfTheme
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

    private fun scrollTo(text: String): SemanticsNodeInteraction {
        compose.onNodeWithTag("themes-styles-list").performScrollToNode(hasText(text))
        return compose.onNodeWithText(text).performScrollTo()
    }

    private fun scrollToTop() {
        compose.onNodeWithTag("themes-styles-list").performScrollToIndex(0)
    }

    @Test fun navigationStaysPinnedAndTitleMovesIntoTheHeaderWhenScrolled() {
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns MutableStateFlow(AppAppearanceUiState())
        var back = 0
        var home = 0
        compose.setContent { MaterialTheme {
            HostedThemesScreen(BackendProvider.NAVIDROME, onBack = { back++ }, onHome = { home++ }, viewModel = model)
        } }
        val initialBack = compose.onNodeWithContentDescription("Back").fetchSemanticsNode().positionOnScreen
        val initialHome = compose.onNodeWithContentDescription("Home").fetchSemanticsNode().positionOnScreen
        val expandedTitle = compose.onAllNodesWithText("Themes & styles").onFirst().fetchSemanticsNode().boundsInRoot
        val navigation = compose.onNodeWithContentDescription("Home").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue("Large title must extend below the pinned controls when opened", expandedTitle.bottom > navigation.bottom)
        compose.onNodeWithText("Navidrome").assertDoesNotExist()
        scrollTo("Reset to defaults").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        compose.onNodeWithContentDescription("Home").assertIsDisplayed()
        compose.onAllNodesWithText("Themes & styles").onLast().assertIsDisplayed()
        assertEquals(initialBack, compose.onNodeWithContentDescription("Back").fetchSemanticsNode().positionOnScreen)
        assertEquals(initialHome, compose.onNodeWithContentDescription("Home").fetchSemanticsNode().positionOnScreen)
        compose.onNodeWithContentDescription("Home").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.runOnIdle { assertEquals(1, home); assertEquals(1, back) }
    }

    @Test fun presetCardAdapterPreservesClicksAndDisabledState() {
        val preset = mutableStateOf(AppThemePreset.Classic)
        var calls = 0
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(preset.value)) {
                Column {
                    ThemedCard(onClick = { calls++ }) { Text("Active item") }
                    ThemedCard(onClick = { calls++ }, enabled = false) { Text("Disabled item") }
                    ThemedNavigationButton(Icons.Filled.Home, "Home", onClick = { calls++ })
                }
            }
        }
        AppThemePreset.entries.forEachIndexed { index, value ->
            compose.runOnIdle { preset.value = value }
            compose.onNodeWithText("Active item").performClick()
            compose.onNodeWithText("Disabled item").assertIsNotEnabled()
            compose.onNodeWithContentDescription("Home").performClick()
            compose.runOnIdle { assertEquals((index + 1) * 2, calls) }
        }
    }

    @Test fun navidromeChoiceTargetsOnlyNavidrome_andPreservesIndependentSelection() {
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns MutableStateFlow(AppAppearanceUiState(
            navidromeThemeSelection = AppThemeSelection.legacy(true)
        ))
        compose.setContent { MaterialTheme {
            HostedThemesScreen(BackendProvider.NAVIDROME, onBack = {}, viewModel = model)
        } }
        compose.onNodeWithText("Material").assertIsSelected()
        compose.onNodeWithText("Classic").performClick()
        verify(exactly = 1) { model.setThemePreset(BackendProvider.NAVIDROME, AppThemePreset.Classic) }
        verify(exactly = 0) { model.setThemePreset(BackendProvider.AUDIOBOOKSHELF, any()) }
        scrollTo("Dark").performClick()
        verify { model.setBackendThemeMode(BackendProvider.NAVIDROME, com.stillshelf.app.ui.theme.AppThemeMode.Dark) }
    }

    @Test fun validCustomHexAppliesImmediately_andInvalidInputDoesNotWrite() {
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns MutableStateFlow(AppAppearanceUiState(
            appThemeSelection = AppThemeSelection(colorSource = AppThemeColorSource.Custom)
        ))
        compose.setContent { MaterialTheme {
            HostedThemesScreen(BackendProvider.AUDIOBOOKSHELF, onBack = {}, viewModel = model)
        } }
        scrollTo("Accent").performTextReplacement("#123456")
        verify(exactly = 1) { model.setCustomColor(BackendProvider.AUDIOBOOKSHELF, "accent", "#123456") }
        compose.onNodeWithText("Accent").performTextReplacement("invalid")
        verify(exactly = 1) { model.setCustomColor(any(), any(), any()) }
        scrollTo("Reset to defaults").performClick()
        verify(exactly = 1) { model.resetTheme(BackendProvider.AUDIOBOOKSHELF) }
    }

    @Test fun allPresetsRenderInBothModes_andLargeTextWithoutLosingNavigation() {
        val state = MutableStateFlow(AppAppearanceUiState())
        val fontScale = mutableStateOf(1f)
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns state
        compose.setContent {
            val appearance by state.collectAsState()
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale.value)) {
                StillShelfTheme(appearance.themeMode, appearance.appThemeSelection) {
                    HostedThemesScreen(BackendProvider.AUDIOBOOKSHELF, onBack = {}, viewModel = model)
                }
            }
        }
        val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "theme-previews")
        directory.mkdirs()
        for (preset in AppThemePreset.entries) for (mode in listOf(AppThemeMode.Light, AppThemeMode.Dark)) {
            compose.runOnIdle { state.value = AppAppearanceUiState(themeMode = mode, appThemeSelection = AppThemeSelection(preset)) }
            scrollTo("Warm Vintage").assertIsDisplayed()
            scrollToTop()
            compose.onNodeWithContentDescription("Back").assertHasClickAction()
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            File(directory, "${preset.key}-${mode.name.lowercase()}.png").outputStream().use {
                image.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        compose.runOnIdle { fontScale.value = 1.6f }
        scrollTo("Warm Vintage").assertIsDisplayed()
        scrollTo("Reset to defaults").assertIsDisplayed()
        scrollToTop()
        compose.onNodeWithContentDescription("Back").assertHasClickAction()
    }
}

/** Exercise the real host's inset handoff, rather than rendering only an isolated page. */
@Composable
private fun HostedThemesScreen(
    backend: BackendProvider,
    onBack: () -> Unit,
    onHome: (() -> Unit)? = null,
    viewModel: AppAppearanceViewModel
) {
    RootScaffold(
        currentTab = MainTab.Settings, onTabSelected = {}, miniPlayerState = MiniPlayerUiState(),
        onMiniPlayerRewind15 = {}, onMiniPlayerPlayPause = {}, onMiniPlayerClick = {}, showMiniPlayer = false
    ) {
        ThemesStylesScreen(backend, onBack, onHome, viewModel)
    }
}
