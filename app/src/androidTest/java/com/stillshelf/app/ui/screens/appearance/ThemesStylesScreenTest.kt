package com.stillshelf.app.ui.screens.appearance

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import com.stillshelf.app.ui.screens.navidrome.NavidromeMiniPlayerBar
import com.stillshelf.app.ui.theme.rememberMiniPlayerFrostSource
import dev.chrisbanes.haze.haze

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import org.junit.Assert.assertTrue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.toArgb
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
import com.stillshelf.app.ui.components.AppDropdownMenu
import com.stillshelf.app.ui.components.AppDropdownMenuItem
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

    @Test fun musicMiniPlayerSamplesItsBackdropWithoutChangingTransport() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 32 &&
            context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == false)
        val backdrop = mutableStateOf(Color.Red)
        val track = NavidromeTrack("frost-fixture", "Frost sample track", "Artist", "Album",
            albumId = null, artistId = null, trackNumber = 1, durationSeconds = 180,
            coverUrl = null, streamUrl = "about:blank", formatLabel = "FLAC", bitRateKbps = 900)
        var opens = 0
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(AppThemePreset.FrostedGlass)) {
                val frostSource = rememberMiniPlayerFrostSource(true)
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().then(if (frostSource != null) Modifier.haze(frostSource)
                        else Modifier).background(backdrop.value))
                    NavidromeMiniPlayerBar(
                        state = NavidromePlayerState(currentTrack = track),
                        onPrevious = {}, onPlayPause = {}, onNext = {}, onOpenPlayer = { opens++ },
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        frostSource = frostSource
                    )
                }
            }
        }
        val title = compose.onNodeWithText(track.title, useUnmergedTree = true)
        fun panelPixel() = title.captureToImage().toPixelMap()[0, 0]
        val red = panelPixel()
        compose.runOnIdle { backdrop.value = Color.Blue }
        assertTrue("The music mini-player should reveal the blue backdrop", panelPixel().blue > red.blue)
        compose.onNodeWithText(track.title).performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }

    @Test fun liveFrostSamplesTheContentBehindTheAudiobookMiniPlayer() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 32 &&
            context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == false)
        val backdrop = mutableStateOf(Color.Red)
        val preset = mutableStateOf(AppThemePreset.FrostedGlass)
        val menuExpanded = mutableStateOf(false)
        var homeClicks = 0
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(preset.value)) {
                RootScaffold(
                    currentTab = MainTab.Settings, onTabSelected = {},
                    miniPlayerState = MiniPlayerUiState(displayTitle = "Frost test"),
                    onMiniPlayerHomeClick = { homeClicks++ },
                    onMiniPlayerRewind15 = {}, onMiniPlayerPlayPause = {}, onMiniPlayerClick = {}
                ) {
                    Box(Modifier.fillMaxSize().background(backdrop.value)) {
                        androidx.compose.material3.TextButton(
                            onClick = { menuExpanded.value = true },
                            modifier = Modifier.align(Alignment.TopCenter)
                        ) { Text("Open popup") }
                        AppDropdownMenu(
                            expanded = menuExpanded.value,
                            onDismissRequest = { menuExpanded.value = false }
                        ) {
                            AppDropdownMenuItem(text = { Text("Popup frost sample") }, onClick = { menuExpanded.value = false })
                        }
                    }
                }
            }
        }
        fun playerPixel() = compose.onNodeWithText("Frost test", useUnmergedTree = true)
            .captureToImage().toPixelMap()[0, 0]
        fun homePixel() = compose.onNodeWithContentDescription("Home", useUnmergedTree = true)
            .captureToImage().toPixelMap()[0, 0]
        val redFrost = playerPixel()
        val redHome = homePixel()
        compose.onNodeWithText("Open popup").performClick()
        fun menuPixel() = compose.onNodeWithText("Popup frost sample")
            .captureToImage().toPixelMap()[0, 0]
        val redMenu = menuPixel()
        val popupReviewDirectory = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "theme-review")
        popupReviewDirectory.mkdirs()
        File(popupReviewDirectory, "global-popup-menu.png").outputStream().use {
            InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithText("Popup frost sample").performClick()
        compose.runOnIdle { backdrop.value = Color.Blue }
        val blueFrost = playerPixel()
        compose.onNodeWithText("Open popup").performClick()
        compose.onNodeWithText("Popup frost sample", useUnmergedTree = true).assertIsDisplayed()
        compose.waitUntil(5_000) { menuPixel().blue > redMenu.blue }
        val blueMenu = menuPixel()
        assertTrue("The blue source should contribute more blue", blueFrost.blue > redFrost.blue)
        assertTrue("A popup menu should share the live backdrop", blueMenu.blue > redMenu.blue)
        assertTrue("Home should share the same live source", homePixel().blue > redHome.blue)
        compose.onNodeWithContentDescription("Home").performClick()
        compose.runOnIdle { assertEquals(1, homeClicks) }
        compose.runOnIdle { preset.value = AppThemePreset.Classic }
        val opaque = playerPixel()
        compose.runOnIdle { backdrop.value = Color.Red }
        assertEquals(opaque, playerPixel())
    }

    @Test fun batterySaverRemovesAndRestoresLiveFrostOnTheEmulator() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        org.junit.Assume.assumeTrue(
            InstrumentationRegistry.getArguments().getString("glassPowerTest") == "true" &&
                android.os.Build.FINGERPRINT.startsWith("google/sdk_gphone") &&
                android.os.Build.VERSION.SDK_INT >= 32
        )
        val powerManager = instrumentation.targetContext.getSystemService(android.os.PowerManager::class.java)
        org.junit.Assume.assumeFalse(powerManager.isPowerSaveMode)
        // Set emulator night mode before launching this test. Otherwise Android can
        // recreate the test host when saver starts and remove its injected content.
        val configuration = instrumentation.targetContext.resources.configuration
        org.junit.Assume.assumeTrue(configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES)
        fun shell(command: String) {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
                .use { it.readBytes() }
        }
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(AppThemePreset.FrostedGlass)) {
                Text(if (rememberMiniPlayerFrostSource(true) != null) "Live frost" else "Opaque frost")
            }
        }
        try {
            compose.onNodeWithText("Live frost").assertIsDisplayed()
            shell("dumpsys battery unplug")
            compose.waitUntil(5_000) {
                val battery = instrumentation.targetContext.registerReceiver(
                    null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)
                )
                battery?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, -1) == 0
            }
            shell("cmd power set-mode 1")
            compose.waitUntil(5_000) { powerManager.isPowerSaveMode }
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Opaque frost").fetchSemanticsNodes().isNotEmpty() }
            shell("cmd power set-mode 0")
            compose.waitUntil(5_000) { compose.onAllNodesWithText("Live frost").fetchSemanticsNodes().isNotEmpty() }
        } finally {
            shell("cmd power set-mode 0")
            shell("dumpsys battery reset")
        }
    }

    @Test fun optInBuildExposesFrostedGlassInThePicker() {
        org.junit.Assume.assumeTrue(com.stillshelf.app.BuildConfig.SHOW_FROSTED_GLASS_PRESET)
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns MutableStateFlow(AppAppearanceUiState())
        compose.setContent {
            MaterialTheme {
                HostedThemesScreen(BackendProvider.NAVIDROME, onBack = {}, viewModel = model)
            }
        }
        scrollTo("Frosted Glass").performClick()
        verify(exactly = 1) { model.setThemePreset(BackendProvider.NAVIDROME, AppThemePreset.FrostedGlass) }
    }

    @Test fun glassPreviewOpensAndClosesWithoutSelectingAPreset() {
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns MutableStateFlow(AppAppearanceUiState())
        compose.setContent {
            MaterialTheme {
                HostedThemesScreen(BackendProvider.AUDIOBOOKSHELF, onBack = {}, viewModel = model)
            }
        }
        scrollTo("Preview Frosted Glass").performClick()
        compose.onNodeWithText("Frosted Glass preview").assertIsDisplayed()
        compose.onNodeWithText("Now playing").assertIsDisplayed()
        val strength = compose.onNodeWithContentDescription("Frost strength")
        if (strength.isDisplayed()) {
            strength.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(1f) }
            strength.assert(
                SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo,
                    androidx.compose.ui.semantics.ProgressBarRangeInfo(1f, 0f..1f)
                )
            )
            compose.onNodeWithText("Opaque fallback").performClick()
            strength.assertIsNotEnabled()
            compose.onNodeWithText("Opaque fallback").performClick()
        }
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = File(context.getExternalFilesDir(null), "theme-review").apply { mkdirs() }
            File(directory, "frosted-glass-preview.png").outputStream().use {
                compose.onNode(isDialog()).captureToImage().asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Frosted Glass preview").assertDoesNotExist()
        verify(exactly = 0) { model.setThemePreset(any(), any()) }
    }

    @Test fun audiobookPlayerControlsStayReadableAcrossCustomBackdropsAndToolStyles() {
        val state = MutableStateFlow(AppAppearanceUiState())
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns state
        val player = mockk<com.stillshelf.app.ui.screens.PlayerViewModel>(relaxed = true)
        every { player.uiState } returns MutableStateFlow(com.stillshelf.app.playback.controller.PlaybackUiState(
            book = BookSummary("fixture", "fixture", "Fixture", "Author", null, durationSeconds = 180.0,
                coverUrl = "android.resource://android/drawable/btn_star_big_on"),
            durationMs = 180_000))
        every { player.previewItem } returns MutableStateFlow(null)
        every { player.chapters } returns MutableStateFlow(listOf(BookChapter("Sample chapter", 0.0, 180.0)))
        every { player.bookmarks } returns MutableStateFlow(listOf(BookBookmark("b1", "fixture", "Sample bookmark", 60.0)))
        every { player.actionMessage } returns MutableStateFlow(null)
        every { player.markFinishedUndoEvents } returns kotlinx.coroutines.flow.MutableSharedFlow<Unit>()
        every { player.controlPrefs } returns MutableStateFlow(com.stillshelf.app.ui.screens.PlayerControlPrefs())
        every { player.downloadedBookKeys } returns MutableStateFlow(setOf("fixture"))
        every { player.downloadProgressPercent } returns MutableStateFlow(null)
        every { player.downloadProgressByUiKey } returns MutableStateFlow(emptyMap())
        val collections = mockk<com.stillshelf.app.ui.screens.CollectionPickerViewModel>(relaxed = true)
        every { collections.uiState } returns MutableStateFlow(com.stillshelf.app.ui.screens.CollectionPickerUiState())
        compose.setContent {
            val appearance by state.collectAsState()
            StillShelfTheme(AppThemeMode.Light, appearance.appThemeSelection) {
                com.stillshelf.app.ui.screens.PlayerScreen(viewModel = player, appearanceViewModel = model,
                    collectionPickerViewModel = collections)
            }
        }
        val profiles = listOf(
            AppThemeCustomColors(background = "#FFFFFF", surface = "#000000"),
            AppThemeCustomColors(background = "#000000", surface = "#FFFFFF"),
            AppThemeCustomColors(background = "#FFFFFF", surface = "#999999")
        )
        for (preset in AppThemePreset.entries) for (style in listOf("flat", "buttons", "dock")) {
            for ((index, colors) in profiles.withIndex()) {
                compose.runOnIdle {
                    state.value = AppAppearanceUiState(materialDesignEnabled = preset == AppThemePreset.Material,
                        playerBottomToolsStyle = style,
                        appThemeSelection = AppThemeSelection(preset, AppThemeColorSource.Custom, colors))
                }
                val node = compose.onNodeWithText("Speed", useUnmergedTree = true)
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                val pixels = node.captureToImage().toPixelMap()
                val backdrop = pixels[0, 0]
                val ink = layouts.single().layoutInput.style.color.compositeOver(backdrop)
                org.junit.Assert.assertTrue("$preset $style $index label contrast",
                    com.stillshelf.app.ui.theme.themeContrast(ink, backdrop) >= 4.5f)
                val icon = compose.onNodeWithContentDescription("Play", useUnmergedTree = true).captureToImage().toPixelMap()
                val iconBackdrop = icon[0, 0]
                var visiblePixels = 0
                for (x in 0 until icon.width) for (y in 0 until icon.height) {
                    if (com.stillshelf.app.ui.theme.themeContrast(icon[x, y], iconBackdrop) >= 3f) visiblePixels++
                }
                org.junit.Assert.assertTrue("$preset $style $index play icon contrast", visiblePixels > 15)
                if (preset == AppThemePreset.WarmVintage && style == "flat") {
                    val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "theme-review")
                    directory.mkdirs()
                    File(directory, "custom-player-$index.png").outputStream().use {
                        compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
        }
        compose.runOnIdle {
            state.value = AppAppearanceUiState(
                playerBottomToolsStyle = "dock", appThemeSelection = AppThemeSelection(AppThemePreset.FrostedGlass)
            )
        }
        val playerReviewDirectory = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "theme-review")
        playerReviewDirectory.mkdirs()
        File(playerReviewDirectory, "frosted-player-tools.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.runOnIdle { state.value = state.value.copy(playerBottomToolsStyle = "buttons") }
        File(playerReviewDirectory, "frosted-player-buttons.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.runOnIdle { state.value = state.value.copy(immersivePlayerEnabled = true) }
        val immersiveLabelLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText("Speed", useUnmergedTree = true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(immersiveLabelLayouts) }
        assertTrue("Immersive player keeps its light tool label", immersiveLabelLayouts.single().layoutInput.style.color.luminance() > 0.9f)
        File(playerReviewDirectory, "immersive-player-controls.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.runOnIdle { state.value = state.value.copy(playerBottomToolsStyle = "dock") }
        compose.runOnIdle { state.value = state.value.copy(immersivePlayerEnabled = false) }
        val fixtureTitle = hasText("Fixture", substring = true)
        compose.onAllNodes(hasClickAction() and (fixtureTitle or hasAnyDescendant(fixtureTitle)))
            .onFirst().performClick()
        compose.onNodeWithText("Sample chapter").assertIsDisplayed()
        compose.onNodeWithText("Blur rows & controls").performClick()
        verify(exactly = 1) { model.setFrostListSurfaces(BackendProvider.AUDIOBOOKSHELF, true) }
        compose.runOnIdle {
            state.value = state.value.copy(appThemeSelection = state.value.appThemeSelection.copy(frostQueueSurfaces = true))
        }
        compose.onNodeWithText("Bookmarks").performClick()
        compose.onNodeWithText("Sample bookmark").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("Speed").performClick()
        compose.onNodeWithContentDescription("Increase speed").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("Timer").performClick()
        compose.onNodeWithText("Start").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithContentDescription("Output").performClick()
        compose.onNodeWithText("Choose where audio plays").assertIsDisplayed()
        compose.onNodeWithText("No output devices detected.").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithContentDescription("Download").performClick()
        compose.onNodeWithText("Remove download?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("More").performClick()
        compose.onNodeWithText("Bottom Tools Style").assertIsDisplayed()
        compose.onNodeWithText("Reset Book Progress").performClick()
        compose.onNodeWithText("Reset Book Progress?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Bottom Tools Style").assertIsDisplayed()
        compose.onNodeWithText("Dock").performClick()
        compose.onNodeWithText("Timer").performClick()
        compose.onNodeWithText("Custom time").performClick()
        compose.onNodeWithText("Hours").assertIsDisplayed()
        compose.onNodeWithText("Set").performClick()
        compose.onNodeWithText("Start").performClick()
        compose.onNodeWithText("Speed").performClick()
        compose.onAllNodesWithText("Soft", useUnmergedTree = true).onFirst().performClick()
        compose.onNodeWithText("Reduce sharpness in higher frequencies.").assertIsDisplayed()
        verify(exactly = 0) { player.onPlayPauseClick() }
    }

    @Test fun materialCustomEditorMatchesRootPaletteAndUsesTheRightPanelInkForBothBackends() {
        val backend = mutableStateOf(BackendProvider.AUDIOBOOKSHELF)
        val selection = AppThemeSelection(AppThemePreset.Material, AppThemeColorSource.Custom)
        val state = MutableStateFlow(AppAppearanceUiState(appThemeSelection = selection, navidromeThemeSelection = selection))
        val model = mockk<AppAppearanceViewModel>(relaxed = true)
        every { model.uiState } returns state
        var backgroundHex = ""
        var surfaceHex = ""
        var pageInk = Color.Unspecified
        compose.setContent {
            val appearance by state.collectAsState()
            StillShelfTheme(appearance.themeModeForBackend(backend.value), appearance.themeSelectionForBackend(backend.value)) {
                fun hex(color: Color) = "#%06X".format(color.toArgb() and 0xFFFFFF)
                backgroundHex = hex(MaterialTheme.colorScheme.background)
                surfaceHex = hex(MaterialTheme.colorScheme.surface)
                pageInk = MaterialTheme.colorScheme.onBackground
                HostedThemesScreen(backend.value, onBack = {}, viewModel = model)
            }
        }
        for (provider in listOf(BackendProvider.AUDIOBOOKSHELF, BackendProvider.NAVIDROME)) {
            compose.runOnIdle { backend.value = provider }
            for (dark in listOf(false, true)) {
                compose.runOnIdle {
                    val mode = if (dark) AppThemeMode.Dark else AppThemeMode.Light
                    state.value = AppAppearanceUiState(themeMode = mode, navidromeThemeMode = mode,
                        appThemeSelection = selection, navidromeThemeSelection = selection)
                }
                scrollTo("Background")
                assertEquals(backgroundHex, compose.onNodeWithText("Background").fetchSemanticsNode()
                    .config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
                scrollTo("Surface")
                assertEquals(surfaceHex, compose.onNodeWithText("Surface").fetchSemanticsNode()
                    .config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
            }
            for (darkPanel in listOf(false, true)) {
                compose.runOnIdle {
                    val custom = selection.copy(customColors = AppThemeCustomColors(
                        background = if (darkPanel) "#FFFFFF" else "#000000",
                        surface = if (darkPanel) "#000000" else "#FFFFFF"))
                    state.value = AppAppearanceUiState(appThemeSelection = custom, navidromeThemeSelection = custom)
                }
                scrollTo("DISPLAY MODE")
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                compose.onNodeWithText("DISPLAY MODE").performSemanticsAction(
                    androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertEquals(pageInk, layouts.single().layoutInput.style.color)
                scrollTo("Background")
                val textLayouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                compose.onNodeWithText("Background").performSemanticsAction(
                    androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(textLayouts) }
                assertEquals(if (darkPanel) Color.White else Color.Black, textLayouts.single().layoutInput.style.color)
            }
        }
    }

    @Test fun inheritedCustomFieldsTrackPaletteChangesWithoutDiscardingAnEditingDraft() {
        val background = mutableStateOf(Color.White)
        compose.setContent {
            MaterialTheme {
                CustomColorControls(AppThemeCustomColors(), MaterialTheme.colorScheme.copy(background = background.value)) { _, _ -> }
            }
        }
        compose.onNodeWithText("Background").assertTextContains("#FFFFFF")
        compose.runOnIdle { background.value = Color.Black }
        compose.onNodeWithText("Background").assertTextContains("#000000")
        compose.onNodeWithText("Background").performTextReplacement("#12")
        compose.runOnIdle { background.value = Color.White }
        compose.onNodeWithText("Background").assertTextContains("#12")
    }

    @Test fun playerToolsFrameIndividualButtonsAndLeaveLayoutGroupsUnfilled() {
        val preset = mutableStateOf(AppThemePreset.Nord)
        var edgeY = 0
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(preset.value)) {
                val definition = LocalAppThemeDefinition.current
                edgeY = with(LocalDensity.current) { (definition.cardBorderWidth.toPx() / 2).toInt() }
                Column(Modifier.background(Color.Magenta).padding(12.dp)) {
                    ThemedCard(Modifier.size(180.dp, 70.dp).testTag("tools-group"),
                        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.Transparent),
                        applyPresetFrame = false) {}
                    com.stillshelf.app.ui.screens.PlayerBottomToolItem(
                        modifier = Modifier.size(100.dp, 70.dp).testTag("tool-button"), label = "Speed",
                        imageVector = Icons.Filled.Home, topText = "1x", showIconBubble = false,
                        applyPresetFrame = true, onClick = {}
                    )
                    com.stillshelf.app.ui.screens.PlayerBottomToolItem(
                        modifier = Modifier.size(100.dp, 70.dp).testTag("flat-tool"), label = "Timer",
                        imageVector = Icons.Filled.Home, showIconBubble = false, onClick = {}
                    )
                }
            }
        }
        for (value in listOf(AppThemePreset.Nord, AppThemePreset.Midnight, AppThemePreset.WarmVintage)) {
            compose.runOnIdle { preset.value = value }
            compose.waitForIdle()
            for (tag in listOf("tools-group", "flat-tool", "tool-button")) {
                val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
                val actual = pixels[pixels.width / 2, edgeY]
                // Cut and rounded outlines rasterize differently: test presence, not exact edge coverage.
                val difference = kotlin.math.abs(actual.red - 1f) + actual.green + kotlin.math.abs(actual.blue - 1f)
                org.junit.Assert.assertTrue("$value $tag: $actual",
                    if (tag == "tool-button") difference > .08f else difference < .04f)
            }
        }
    }

    @Test fun podcastShowAndEpisodeRowsUsePresetFramesAndKeepTheirActions() {
        val preset = mutableStateOf(AppThemePreset.Nord)
        var opens = 0
        var plays = 0
        var expected = Color.Unspecified
        var edgeY = 0
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(preset.value)) {
                val definition = LocalAppThemeDefinition.current
                expected = MaterialTheme.colorScheme.outline.copy(alpha = definition.cardBorderOpacity)
                    .compositeOver(MaterialTheme.colorScheme.surface)
                edgeY = with(LocalDensity.current) { (definition.cardBorderWidth.toPx() / 2).toInt() }
                Column(Modifier.size(320.dp, 420.dp).padding(12.dp)) {
                    Box(Modifier.testTag("show-row")) {
                        com.stillshelf.app.ui.screens.podcasts.PodcastShowListItem(
                            PodcastShow("show", "library", "Fixture podcast", "Author", null, null, 3, null),
                            onClick = { opens++ })
                    }
                    com.stillshelf.app.ui.theme.ThemedListDivider(Modifier.testTag("list-gap"))
                    Box(Modifier.testTag("episode-row")) {
                        com.stillshelf.app.ui.screens.podcasts.EpisodeRow(
                            episode = PodcastEpisode("episode", "show", "Fixture episode", description = "Description",
                                pubDate = null, durationSeconds = 1800.0, season = null, episode = null, audioUrl = null),
                            isCurrent = false, isPlaying = false, progressFraction = null, cachedProgressFraction = null,
                            isDownloaded = false, downloadProgressPercent = null, allowDeviceDownloads = false,
                            onOpenDetails = { opens++ }, onPlay = { plays++ }, onTogglePlayPause = {},
                            onMarkPlayed = {}, onMarkUnplayed = {}, onToggleDownload = {}, onResetProgress = {}
                        )
                    }
                }
            }
        }
        for (value in listOf(AppThemePreset.Nord, AppThemePreset.Midnight, AppThemePreset.WarmVintage)) {
            compose.runOnIdle { preset.value = value }
            for (tag in listOf("show-row", "episode-row")) {
                val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
                val actual = pixels[pixels.width / 2, edgeY]
                org.junit.Assert.assertTrue("$value $tag: $actual vs $expected",
                    kotlin.math.abs(actual.red - expected.red) < .08f && kotlin.math.abs(actual.green - expected.green) < .08f &&
                        kotlin.math.abs(actual.blue - expected.blue) < .08f)
            }
            compose.onNodeWithTag("list-gap").assertHeightIsEqualTo(8.dp)
            compose.onNodeWithText("Fixture podcast").performClick()
            compose.onNodeWithText("Fixture episode").performClick()
            compose.onNodeWithContentDescription("Play episode").performClick()
        }
        assertEquals(6, opens)
        assertEquals(3, plays)
    }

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
