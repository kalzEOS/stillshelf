package com.stillshelf.app.ui.screens.appearance

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.stillshelf.app.ui.screens.BookListItem
import com.stillshelf.app.ui.theme.ThemedCardSurface
import com.stillshelf.app.ui.theme.ThemedOutlinedCard
import com.stillshelf.app.ui.theme.themedCardContainer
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

    @Test fun compactSettingsRemainReachableForBothBackendsAndLargeText() {
        val backend = mutableStateOf(BackendProvider.AUDIOBOOKSHELF)
        val viewport = mutableStateOf(androidx.compose.ui.unit.DpSize(320.dp, 600.dp))
        val fontScale = mutableStateOf(1f)
        val state = AppAppearanceUiState(
            appThemeSelection = AppThemeSelection(AppThemePreset.Nord, AppThemeColorSource.Custom),
            navidromeThemeSelection = AppThemeSelection(AppThemePreset.Midnight, AppThemeColorSource.Custom)
        )
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns MutableStateFlow(state)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale.value)) {
                StillShelfTheme(AppThemeMode.Light, state.themeSelectionForBackend(backend.value)) {
                    Box(Modifier.size(viewport.value.width, viewport.value.height)) {
                        HostedThemesScreen(backend.value, onBack = {}, onHome = {}, viewModel = model)
                    }
                }
            }
        }
        val profiles = listOf(
            Triple(320.dp, 600.dp, 1f), Triple(320.dp, 240.dp, 1f),
            Triple(320.dp, 300.dp, 1.6f), Triple(280.dp, 480.dp, 2f)
        )
        for (provider in listOf(BackendProvider.AUDIOBOOKSHELF, BackendProvider.NAVIDROME)) {
            for ((width, height, scale) in profiles) {
                compose.runOnIdle {
                    backend.value = provider
                    viewport.value = androidx.compose.ui.unit.DpSize(width, height)
                    fontScale.value = scale
                }
                scrollTo("Warm Vintage").assertIsDisplayed()
                scrollTo("Surface").assertIsDisplayed()
                scrollTo("Reset to defaults").assertIsDisplayed().assertHasClickAction()
                scrollToTop()
                compose.onNodeWithContentDescription("Back").assertIsDisplayed().assertHasClickAction()
                compose.onNodeWithContentDescription("Home").assertIsDisplayed().assertHasClickAction()
            }
        }
    }

    @Test fun transparentNordFramesDoNotDarkenTheBackdropInsideTheirOutline() {
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(AppThemePreset.Nord)) {
                Column(Modifier.padding(12.dp).then(Modifier.background(Color.Magenta))) {
                    ThemedCard(Modifier.size(100.dp, 80.dp).testTag("unfilled-card"),
                        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.Transparent)) {}
                    ThemedCardSurface(Modifier.size(100.dp, 80.dp).testTag("unfilled-panel"), color = Color.Transparent) {}
                }
            }
        }
        for (tag in listOf("unfilled-card", "unfilled-panel")) {
            val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            val center = pixels[pixels.width / 2, pixels.height / 2]
            org.junit.Assert.assertTrue("Empty $tag should retain its backdrop: $center",
                kotlin.math.abs(center.red - 1f) < .02f && center.green < .02f && kotlin.math.abs(center.blue - 1f) < .02f)
        }
    }

    @Test fun lyricsWindowIconsFollowDarkLightAndLiveCustomBackdrops() {
        val mode = mutableStateOf(AppThemeMode.Light)
        val selection = mutableStateOf(AppThemeSelection(AppThemePreset.Nord))
        var dialogView: android.view.View? = null
        compose.setContent {
            StillShelfTheme(mode.value, selection.value) {
                androidx.compose.ui.window.Dialog(onDismissRequest = {}, properties = androidx.compose.ui.window.DialogProperties(
                    usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
                    dismissOnBackPress = false, dismissOnClickOutside = false
                )) {
                    dialogView = androidx.compose.ui.platform.LocalView.current
                    com.stillshelf.app.ui.screens.navidrome.NavidromeLyricsSheetContent(
                        uiState = com.stillshelf.app.ui.screens.navidrome.NavidromeLyricsUiState(
                            trackTitle = "Fixture song", lyrics = listOf(NavidromeLyricsLine(null, "Fixture lyric line"))
                        ),
                        playbackPositionMs = 1_000, isPlaying = false, isRadio = false,
                        keepScreenOn = false, durationMs = 180_000, coverUrl = null,
                        onPrevious = {}, onPlayPause = {}, onNext = {}, onDismiss = {}
                    )
                }
            }
        }
        for (dark in listOf(false, true)) {
            compose.runOnIdle { mode.value = if (dark) AppThemeMode.Dark else AppThemeMode.Light }
            compose.onNodeWithText("Fixture lyric line").assertIsDisplayed()
            compose.runOnIdle {
                val view = requireNotNull(dialogView)
                val window = (view.parent as androidx.compose.ui.window.DialogWindowProvider).window
                val icons = androidx.core.view.WindowCompat.getInsetsController(window, view)
                assertEquals(!dark, icons.isAppearanceLightStatusBars)
                assertEquals(!dark, icons.isAppearanceLightNavigationBars)
            }
        }
        compose.runOnIdle {
            selection.value = AppThemeSelection(AppThemePreset.Nord, AppThemeColorSource.Custom,
                AppThemeCustomColors(background = "#999999", surface = "#FFFFFF"))
        }
        compose.runOnIdle {
            val view = requireNotNull(dialogView)
            val window = (view.parent as androidx.compose.ui.window.DialogWindowProvider).window
            assertEquals(true, androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars)
        }
        for (darkPanel in listOf(true, false)) {
            compose.runOnIdle {
                selection.value = AppThemeSelection(AppThemePreset.Nord, AppThemeColorSource.Custom,
                    AppThemeCustomColors(background = if (darkPanel) "#FFFFFF" else "#000000",
                        surface = if (darkPanel) "#000000" else "#FFFFFF"))
            }
            compose.runOnIdle {
                val view = requireNotNull(dialogView)
                val window = (view.parent as androidx.compose.ui.window.DialogWindowProvider).window
                val icons = androidx.core.view.WindowCompat.getInsetsController(window, view)
                assertEquals(!darkPanel, icons.isAppearanceLightStatusBars)
                assertEquals(!darkPanel, icons.isAppearanceLightNavigationBars)
            }
        }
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

    @Test fun warningDialogsKeepCancelConfirmAndDismissBehaviorForEveryPreset() {
        val preset = mutableStateOf(AppThemePreset.Classic)
        val visible = mutableStateOf(true)
        var confirmed = 0
        var cancelled = 0
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(preset.value)) {
                if (visible.value) com.stillshelf.app.ui.theme.ThemedAlertDialog(
                    onDismissRequest = { cancelled++; visible.value = false },
                    title = { Text("Reset fixture progress?") },
                    text = { Text("This is an isolated test. No library or playback state is connected.") },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmed++; visible.value = false }) { Text("Reset fixture") } },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { cancelled++; visible.value = false }) { Text("Cancel") } }
                )
            }
        }
        for ((index, value) in AppThemePreset.entries.withIndex()) {
            compose.runOnIdle { preset.value = value; visible.value = true }
            compose.onNodeWithText("Reset fixture progress?").assertIsDisplayed()
            compose.onNodeWithText("Cancel").performClick()
            compose.runOnIdle { assertEquals(index + 1, cancelled); assertEquals(index, confirmed); visible.value = true }
            compose.onNodeWithText("Reset fixture").performClick()
            compose.runOnIdle { assertEquals(index + 1, confirmed) }
        }
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test fun bottomSheetsRetainBackDismissalAcrossAllPresets() {
        val preset = mutableStateOf(AppThemePreset.Classic)
        val visible = mutableStateOf(true)
        var dismissed = 0
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(preset.value)) {
                val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                if (visible.value) com.stillshelf.app.ui.theme.ThemedBottomSheet(
                    sheetState = sheetState, onDismissRequest = { dismissed++; visible.value = false }
                ) { Text("Fixture sheet", Modifier.padding(24.dp)) }
            }
        }
        for ((index, value) in AppThemePreset.entries.withIndex()) {
            compose.runOnIdle { preset.value = value; visible.value = true }
            compose.onNodeWithText("Fixture sheet").assertIsDisplayed()
            androidx.test.espresso.Espresso.pressBack()
            compose.waitUntil(5_000) { dismissed == index + 1 }
            compose.onNodeWithText("Fixture sheet").assertDoesNotExist()
        }
    }

    @Test fun musicPlayerRendersEveryPresetAndKeepsTransportCallbacksWithoutAPlaybackService() {
        val selection = mutableStateOf(AppThemeSelection())
        val mode = mutableStateOf(AppThemeMode.Light)
        var played = 0
        val track = NavidromeTrack("theme-fixture", "A long fixture title for player layout", "Fixture artist", "Fixture album",
            albumId = null, artistId = null, trackNumber = 1, durationSeconds = 180, coverUrl = null,
            streamUrl = "about:blank", formatLabel = "FLAC", bitRateKbps = 900)
        compose.setContent {
            StillShelfTheme(mode.value, selection.value) {
                com.stillshelf.app.ui.screens.navidrome.NavidromeExpandedPlayerSheet(
                    state = NavidromePlayerState(currentTrack = track, queue = listOf(track), currentIndex = 0, positionMs = 20_000, durationMs = 180_000),
                    lyricsUiState = com.stillshelf.app.ui.screens.navidrome.NavidromeLyricsUiState(),
                    onDismiss = {}, onPrevious = {}, onPlayPause = { played++ }, onNext = {},
                    onSeekForward = {}, onSeekBackward = {}, onSelectTrack = {}, onSeekTo = {},
                    onRefreshAudioOutputs = {}, onSelectAudioOutput = {}, isFavorite = false,
                    onToggleFavorite = { false }, onShowLyrics = {}, onDismissLyrics = {}, onClearLyricsCache = {},
                    onLyricsModeChanged = {}, onRemoveFromQueueTrack = { false },
                    materialDesignEnabled = com.stillshelf.app.ui.theme.LocalMaterialDesignEnabled.current
                )
            }
        }
        var expected = 0
        for (preset in AppThemePreset.entries) for (display in listOf(AppThemeMode.Light, AppThemeMode.Dark)) {
            compose.runOnIdle { selection.value = AppThemeSelection(preset); mode.value = display }
            compose.onNodeWithText(track.title).assertIsDisplayed()
            compose.onNodeWithContentDescription("Play").performClick()
            expected++
            compose.runOnIdle { assertEquals(expected, played) }
        }
        compose.runOnIdle {
            selection.value = AppThemeSelection(AppThemePreset.WarmVintage, AppThemeColorSource.Custom,
                AppThemeCustomColors(background = "#FFFFFF", surface = "#000000"))
        }
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText(track.title).performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult
        ) { it(layouts) }
        assertEquals(Color.White, layouts.single().layoutInput.style.color)
    }

    @Test fun allCardContainersRenderThePresetBorderInsteadOfLegacyDecorativeBorders() {
        val preset = mutableStateOf(AppThemePreset.WarmVintage)
        var expected = Color.Transparent
        var borderPixel = 0
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(preset.value)) {
                val definition = LocalAppThemeDefinition.current
                val surface = MaterialTheme.colorScheme.surface
                expected = MaterialTheme.colorScheme.outline.copy(alpha = definition.cardBorderOpacity).compositeOver(surface)
                borderPixel = with(LocalDensity.current) { (definition.cardBorderWidth.toPx() / 2).toInt() }
                val legacy = BorderStroke(4.dp, Color.Magenta)
                Column(Modifier.padding(8.dp)) {
                    ThemedCard(Modifier.size(120.dp, 64.dp).testTag("card"),
                        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = surface), border = legacy) {}
                    ThemedOutlinedCard(Modifier.size(120.dp, 64.dp).testTag("outlined"),
                        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(containerColor = surface), border = legacy) {}
                    ThemedCardSurface(Modifier.size(120.dp, 64.dp).testTag("panel"), border = legacy) {}
                    Box(Modifier.size(120.dp, 64.dp).testTag("row").themedCardContainer(
                        legacyShape = RoundedCornerShape(24.dp), legacyColor = surface, legacyBorder = legacy))
                }
            }
        }
        for (value in listOf(AppThemePreset.Midnight, AppThemePreset.Nord, AppThemePreset.WarmVintage)) {
            compose.runOnIdle { preset.value = value }
            for (tag in listOf("card", "outlined", "panel", "row")) {
                val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
                val actual = pixels[pixels.width / 2, borderPixel]
                org.junit.Assert.assertTrue("$value $tag must use the preset outline: $actual vs $expected",
                    kotlin.math.abs(actual.red - expected.red) < .12f &&
                    kotlin.math.abs(actual.green - expected.green) < .12f &&
                    kotlin.math.abs(actual.blue - expected.blue) < .12f)
            }
        }
    }

    @Test fun realBookListRowsKeepNavigationAndActionsAcrossEveryPreset() {
        val preset = mutableStateOf(AppThemePreset.Classic)
        val custom = mutableStateOf(AppThemeCustomColors())
        var opened = 0
        var collected = 0
        var destructive = 0
        val book = BookSummary("theme-fixture", "fixture", "Theme test book", "Test author", null,
            durationSeconds = 3600.0, coverUrl = null, currentTimeSeconds = 600.0, progressPercent = .16)
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(preset.value,
                if (custom.value == AppThemeCustomColors()) AppThemeColorSource.Theme else AppThemeColorSource.Custom,
                custom.value)) {
                Column(Modifier.padding(12.dp)) {
                    BookListItem(book, onClick = { opened++ }, isDownloaded = false, downloadProgressPercent = 42,
                        onAddToCollection = { collected++ }, onMarkFinished = { destructive++ },
                        onResetProgress = { destructive++ }, onToggleDownload = { destructive++ })
                }
            }
        }
        for ((index, value) in AppThemePreset.entries.withIndex()) {
            compose.runOnIdle { preset.value = value }
            compose.onNodeWithText("Theme test book").performClick()
            compose.onNodeWithContentDescription("Book actions").performClick()
            compose.onNodeWithText("Add to Collection").performClick()
            compose.runOnIdle {
                assertEquals(index + 1, opened)
                assertEquals(index + 1, collected)
                assertEquals(0, destructive)
            }
        }
        // Root and panel ink must remain readable with opposing custom brightness in every preset.
        for (value in AppThemePreset.entries) for (darkPanel in listOf(true, false)) {
            compose.runOnIdle {
                preset.value = value
                custom.value = AppThemeCustomColors(
                    background = if (darkPanel) "#FFFFFF" else "#000000",
                    surface = if (darkPanel) "#000000" else "#FFFFFF"
                )
            }
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithText("Theme test book").performSemanticsAction(
                androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult
            ) { it(layouts) }
            assertEquals(if (darkPanel) Color.White else Color.Black, layouts.single().layoutInput.style.color)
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
