package com.stillshelf.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillshelf.app.core.datastore.SessionPreferences
import com.stillshelf.app.core.model.BackendProvider
import com.stillshelf.app.core.model.AppThemeSelection
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.core.model.AppThemeColorSource
import com.stillshelf.app.core.model.AppThemeCustomColors
import com.stillshelf.app.core.model.NavidromeContinuousPlaybackMode
import com.stillshelf.app.ui.theme.AppThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class AppAppearanceUiState(
    val themeMode: AppThemeMode = AppThemeMode.FollowSystem,
    val navidromeThemeMode: AppThemeMode = AppThemeMode.FollowSystem,
    val materialDesignEnabled: Boolean = false,
    val navidromeMaterialDesignEnabled: Boolean = false,
    val appThemeSelection: AppThemeSelection = AppThemeSelection(),
    val navidromeThemeSelection: AppThemeSelection = AppThemeSelection(),
    val navidromeImmersivePlayerEnabled: Boolean = false,
    val navidromeKeepScreenOnForLyrics: Boolean = false,
    val navidromeContinuousPlaybackEnabled: Boolean = false,
    val navidromeContinuousPlaybackMode: NavidromeContinuousPlaybackMode = NavidromeContinuousPlaybackMode.SAME_ARTIST,
    val immersivePlayerEnabled: Boolean = false,
    val playerBottomToolsStyle: String = "dock"
) {
    fun themeSelectionForBackend(selectedBackend: BackendProvider?): AppThemeSelection =
        if (selectedBackend == BackendProvider.NAVIDROME) navidromeThemeSelection else appThemeSelection

    fun themeModeForBackend(selectedBackend: BackendProvider?): AppThemeMode {
        return if (selectedBackend == BackendProvider.NAVIDROME) {
            navidromeThemeMode
        } else {
            themeMode
        }
    }

    fun materialDesignEnabledForBackend(selectedBackend: BackendProvider?): Boolean {
        return if (selectedBackend == BackendProvider.NAVIDROME) {
            navidromeMaterialDesignEnabled
        } else {
            materialDesignEnabled
        }
    }
}

@HiltViewModel
class AppAppearanceViewModel @Inject constructor(
    private val sessionPreferences: SessionPreferences
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(AppAppearanceUiState())
    val uiState: StateFlow<AppAppearanceUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionPreferences.state
                .map { state ->
                    AppAppearanceUiState(
                        themeMode = parseThemeMode(state.appThemeMode),
                        navidromeThemeMode = parseThemeMode(state.navidromeThemeMode),
                        materialDesignEnabled = state.materialDesignEnabled,
                        navidromeMaterialDesignEnabled = state.navidromeMaterialDesignEnabled,
                        appThemeSelection = state.appThemeSelection,
                        navidromeThemeSelection = state.navidromeThemeSelection,
                        navidromeImmersivePlayerEnabled = state.navidromeImmersivePlayerEnabled,
                        navidromeKeepScreenOnForLyrics = state.navidromeKeepScreenOnForLyrics,
                        navidromeContinuousPlaybackEnabled = state.navidromeContinuousPlaybackEnabled,
                        navidromeContinuousPlaybackMode = state.navidromeContinuousPlaybackMode,
                        immersivePlayerEnabled = state.immersivePlayerEnabled,
                        playerBottomToolsStyle = state.playerBottomToolsStyle
                    )
                }
                .distinctUntilChanged()
                .collect { appearanceState ->
                    mutableUiState.value = appearanceState
                }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            sessionPreferences.setAppThemeMode(mode.toPreferenceValue())
        }
    }

    fun setThemeSelection(backend: BackendProvider, selection: AppThemeSelection) {
        viewModelScope.launch { sessionPreferences.setThemeSelection(backend, selection) }
    }

    fun setThemePreset(backend: BackendProvider, preset: AppThemePreset) {
        viewModelScope.launch { sessionPreferences.updateThemeSelection(backend) { it.copy(preset = preset) } }
    }

    fun setThemeColorSource(backend: BackendProvider, source: AppThemeColorSource) {
        viewModelScope.launch { sessionPreferences.updateThemeSelection(backend) { it.copy(colorSource = source) } }
    }

    fun setFrostStrength(backend: BackendProvider, strength: Float) {
        viewModelScope.launch {
            sessionPreferences.updateThemeSelection(backend) {
                it.copy(frostStrength = AppThemeSelection.normalizeFrostStrength(strength))
            }
        }
    }

    fun setOpaqueFrost(backend: BackendProvider, opaque: Boolean) {
        viewModelScope.launch {
            sessionPreferences.updateThemeSelection(backend) { it.copy(opaqueFrost = opaque) }
        }
    }

    fun setNavidromeFrostQueueSurfaces(enabled: Boolean) {
        viewModelScope.launch {
            sessionPreferences.updateThemeSelection(BackendProvider.NAVIDROME) {
                it.copy(frostQueueSurfaces = enabled)
            }
        }
    }

    fun setCustomColor(backend: BackendProvider, role: String, value: String) {
        val normalized = AppThemeCustomColors.normalize(value) ?: return
        viewModelScope.launch {
            sessionPreferences.updateThemeSelection(backend) { selection ->
                val colors = selection.customColors
                selection.copy(customColors = when (role) {
                    "accent" -> colors.copy(accent = normalized)
                    "background" -> colors.copy(background = normalized)
                    "surface" -> colors.copy(surface = normalized)
                    else -> colors
                })
            }
        }
    }

    fun setBackendThemeMode(backend: BackendProvider, mode: AppThemeMode) {
        if (backend == BackendProvider.NAVIDROME) setNavidromeThemeMode(mode) else setThemeMode(mode)
    }

    fun resetTheme(backend: BackendProvider) {
        setThemeSelection(backend, AppThemeSelection())
        setBackendThemeMode(backend, AppThemeMode.FollowSystem)
    }

    fun setNavidromeThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            sessionPreferences.setNavidromeThemeMode(mode.toPreferenceValue())
        }
    }

    fun setMaterialDesignEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionPreferences.setMaterialDesignEnabled(enabled)
        }
    }

    fun setNavidromeMaterialDesignEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionPreferences.setNavidromeMaterialDesignEnabled(enabled)
        }
    }

    fun setNavidromeImmersivePlayerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionPreferences.setNavidromeImmersivePlayerEnabled(enabled)
        }
    }

    fun setNavidromeKeepScreenOnForLyrics(enabled: Boolean) {
        viewModelScope.launch {
            sessionPreferences.setNavidromeKeepScreenOnForLyrics(enabled)
        }
    }

    fun setNavidromeContinuousPlaybackEnabled(enabled: Boolean) {
        viewModelScope.launch { sessionPreferences.setNavidromeContinuousPlaybackEnabled(enabled) }
    }

    fun setNavidromeContinuousPlaybackMode(mode: NavidromeContinuousPlaybackMode) {
        viewModelScope.launch { sessionPreferences.setNavidromeContinuousPlaybackMode(mode) }
    }

    fun setImmersivePlayerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionPreferences.setImmersivePlayerEnabled(enabled)
        }
    }

    fun setPlayerBottomToolsStyle(style: String) {
        viewModelScope.launch {
            sessionPreferences.setPlayerBottomToolsStyle(style)
        }
    }

    private fun parseThemeMode(raw: String?): AppThemeMode {
        return when (raw?.lowercase()) {
            "light" -> AppThemeMode.Light
            "dark" -> AppThemeMode.Dark
            else -> AppThemeMode.FollowSystem
        }
    }
}

private fun AppThemeMode.toPreferenceValue(): String {
    return when (this) {
        AppThemeMode.FollowSystem -> "follow_system"
        AppThemeMode.Light -> "light"
        AppThemeMode.Dark -> "dark"
    }
}
