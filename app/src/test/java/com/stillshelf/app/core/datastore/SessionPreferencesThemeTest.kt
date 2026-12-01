package com.stillshelf.app.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.stillshelf.app.core.model.AppThemeColorSource
import com.stillshelf.app.core.model.AppThemeCustomColors
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.core.model.AppThemeSelection
import com.stillshelf.app.core.model.BackendProvider
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPreferencesThemeTest {
    @Test fun concurrentPartialUpdatesDoNotLoseOtherChoices_andResetIsBackendSpecific() = runBlocking {
        val directory = createTempDirectory("theme-atomic").toFile()
        val job = SupervisorJob()
        try {
            val preferences = SessionPreferences(PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { File(directory, "session.preferences_pb") }
            ))
            val backend = BackendProvider.NAVIDROME
            val colors = AppThemeCustomColors("#112233", "#FFFFFF", "#445566")
            coroutineScope {
                launch { preferences.updateThemeSelection(backend) { it.copy(preset = AppThemePreset.Material) } }
                launch { preferences.updateThemeSelection(backend) { it.copy(colorSource = AppThemeColorSource.Custom) } }
                launch { preferences.updateThemeSelection(backend) { it.copy(customColors = colors) } }
            }
            val expected = AppThemeSelection(AppThemePreset.Material, AppThemeColorSource.Custom, colors)
            assertEquals(expected, withTimeout(5_000) {
                preferences.state.first { it.navidromeThemeSelection == expected }.navidromeThemeSelection
            })
            preferences.setThemeSelection(BackendProvider.AUDIOBOOKSHELF, AppThemeSelection())
            assertEquals(expected, preferences.state.first().navidromeThemeSelection)
        } finally {
            job.cancelAndJoin()
            directory.deleteRecursively()
        }
    }

    @Test
    fun legacyPreferences_preserveBothBackendsWithoutRewritingOldKeys() = runBlocking {
        val directory = createTempDirectory("theme-legacy").toFile()
        val job = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { File(directory, "session.preferences_pb") }
            )
            store.edit {
                it[booleanPreferencesKey("material_design_enabled")] = true
                it[booleanPreferencesKey("navidrome_material_design_enabled")] = false
                it[stringPreferencesKey("app_theme_mode")] = "dark"
                it[stringPreferencesKey("navidrome_theme_mode")] = "light"
            }
            val state = SessionPreferences(store).state.first()
            assertEquals(AppThemeSelection.legacy(true), state.appThemeSelection)
            assertEquals(AppThemeSelection.legacy(false), state.navidromeThemeSelection)
            assertEquals("dark", state.appThemeMode)
            assertEquals("light", state.navidromeThemeMode)
            assertEquals(null, store.data.first()[stringPreferencesKey("app_theme_preset")])
        } finally {
            job.cancelAndJoin()
            directory.deleteRecursively()
        }
    }

    @Test
    fun explicitSelections_persistIndependently_andLegacyTogglesRemainFunctional() = runBlocking {
        val directory = createTempDirectory("theme-selection").toFile()
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        val file = File(directory, "session.preferences_pb")
        try {
            val firstStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + firstJob), produceFile = { file }
            )
            val preferences = SessionPreferences(firstStore)
            val customColors = AppThemeCustomColors("#123456", "#FFFFFF", "#112233")
            val classicWallpaper = AppThemeSelection(AppThemePreset.Classic, AppThemeColorSource.Custom, customColors, .8f)
            val materialThemeColors = AppThemeSelection(
                AppThemePreset.Material, AppThemeColorSource.Theme, frostStrength = .2f,
                opaqueFrost = true, frostQueueSurfaces = true
            )
            preferences.setThemeSelection(BackendProvider.AUDIOBOOKSHELF, classicWallpaper)
            preferences.setThemeSelection(BackendProvider.NAVIDROME, materialThemeColors)
            val state = withTimeout(5_000) {
                preferences.state.first { it.appThemeSelection == classicWallpaper &&
                    it.navidromeThemeSelection == materialThemeColors }
            }
            assertEquals(classicWallpaper, state.appThemeSelection)
            assertEquals(materialThemeColors, state.navidromeThemeSelection)
            assertFalse(state.materialDesignEnabled)
            assertTrue(state.navidromeMaterialDesignEnabled)
            firstJob.cancelAndJoin()

            val reopened = SessionPreferences(PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + secondJob), produceFile = { file }
            ))
            assertEquals(classicWallpaper, reopened.state.first().appThemeSelection)
            assertEquals(materialThemeColors, reopened.state.first().navidromeThemeSelection)
            reopened.setMaterialDesignEnabled(true)
            reopened.setNavidromeMaterialDesignEnabled(false)
            val updated = withTimeout(5_000) {
                reopened.state.first {
                    it.appThemeSelection == AppThemeSelection.legacy(true).copy(customColors = customColors, frostStrength = .8f) &&
                        it.navidromeThemeSelection == AppThemeSelection.legacy(false).copy(
                            frostStrength = .2f, opaqueFrost = true, frostQueueSurfaces = true
                        )
                }
            }
            assertTrue(updated.materialDesignEnabled)
            assertFalse(updated.navidromeMaterialDesignEnabled)
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            directory.deleteRecursively()
        }
    }

    @Test
    fun freshAndUnknownPreferences_haveSafeLegacyCompatibleFallbacks() {
        assertEquals(AppThemeSelection(), AppThemeSelection.fromPreferences(null, null, false))
        assertEquals(AppThemeSelection.legacy(true), AppThemeSelection.fromPreferences("unknown", "invalid", true))
        assertEquals(
            AppThemeSelection(AppThemePreset.Classic, AppThemeColorSource.Theme),
            AppThemeSelection.fromPreferences("classic", "theme", true)
        )
    }
}
