package com.stillshelf.app.ui.screens.appearance

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import com.stillshelf.app.ui.theme.ThemedCard as Card
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillshelf.app.core.model.*
import com.stillshelf.app.ui.screens.AppAppearanceViewModel
import com.stillshelf.app.ui.screens.navidrome.StandardTopScreen
import com.stillshelf.app.ui.theme.*

@Composable
fun ThemesStylesScreen(
    backend: BackendProvider,
    onBack: () -> Unit,
    onHome: (() -> Unit)? = null,
    viewModel: AppAppearanceViewModel = hiltViewModel()
) {
    val appearance by viewModel.uiState.collectAsStateWithLifecycle()
    val selection = appearance.themeSelectionForBackend(backend)
    val mode = appearance.themeModeForBackend(backend)
    val dark = when (mode) {
        AppThemeMode.FollowSystem -> isSystemInDarkTheme()
        AppThemeMode.Light -> false
        AppThemeMode.Dark -> true
    }
    val context = LocalContext.current
    var showGlassPreview by remember { mutableStateOf(false) }
    val wallpaper = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null
    if (showGlassPreview) {
        FrostedGlassPreview(
            colors = resolveAppThemeColors(selection.copy(preset = AppThemePreset.FrostedGlass), dark, wallpaper),
            onDismiss = { showGlassPreview = false }
        )
    }
    BackHandler(onBack = onBack)
    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        StandardTopScreen(
            title = "Themes & styles",
            onBack = onBack,
            onHome = onHome,
            imePaddingEnabled = true,
            lazyColumnModifier = Modifier.testTag("themes-styles-list")
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shapeRole = AppPanelShape.SettingsGroup,
                        shape = LocalAppThemeDefinition.current.geometry.settingsGroup,
                        colors = CardDefaults.cardColors(containerColor = if (LocalMaterialDesignEnabled.current) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else MaterialTheme.colorScheme.surface),
                        border = if (LocalMaterialDesignEnabled.current) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f))
                        } else null
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            SectionLabel("THEME PRESETS")
                            BoxWithConstraints {
                                val columns = if (maxWidth >= 280.dp && LocalDensity.current.fontScale < 1.4f) 2 else 1
                                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AppThemeRegistry.selectableDefinitions.chunked(columns).forEach { row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            row.forEach { definition ->
                                                ThemePresetPreview(
                                                    definition = definition,
                                                    colors = resolveAppThemeColors(selection.copy(preset = definition.preset), dark, wallpaper),
                                                    selected = selection.preset == definition.preset,
                                                    onClick = { viewModel.setThemePreset(backend, definition.preset) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (row.size < columns) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { showGlassPreview = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Preview Frosted Glass")
                            }
                        }
                    }
                    if (selection.preset == AppThemePreset.FrostedGlass) {
                        Text(
                            "Frosted Glass may use more battery while blur is active. Blur pauses automatically in Battery Saver mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        var strength by remember(backend, selection.frostStrength) {
                            mutableFloatStateOf(selection.frostStrength)
                        }
                        SectionLabel("FROST STRENGTH")
                        Slider(
                            value = strength,
                            enabled = !selection.opaqueFrost,
                            onValueChange = { strength = it },
                            onValueChangeFinished = { viewModel.setFrostStrength(backend, strength) }
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Clear", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Text("Frosted", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            Modifier.fillMaxWidth().toggleable(
                                selection.opaqueFrost, role = Role.Switch,
                                onValueChange = { viewModel.setOpaqueFrost(backend, it) }
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Opaque glass surfaces", Modifier.weight(1f))
                            Switch(checked = selection.opaqueFrost, onCheckedChange = null)
                        }
                    }
                    HorizontalDivider()
                    SectionLabel("DISPLAY MODE")
                    // Wrapping also accommodates large font sizes and translated labels.
                    Column(Modifier.selectableGroup()) {
                        listOf(AppThemeMode.FollowSystem to "System", AppThemeMode.Light to "Light", AppThemeMode.Dark to "Dark")
                            .forEach { (value, label) ->
                                ChoiceRow(label, mode == value) { viewModel.setBackendThemeMode(backend, value) }
                            }
                    }
                    HorizontalDivider()
                    SectionLabel("COLOR SOURCE")
                    if (selection.colorSource == AppThemeColorSource.Theme && wallpaper != null &&
                        AppThemeRegistry.definition(selection.preset).wallpaperPaletteByDefault) {
                        Text("Material uses your phone's wallpaper palette by default.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
                    }
                    Column(Modifier.selectableGroup()) {
                        ChoiceRow("Theme colors", selection.colorSource == AppThemeColorSource.Theme) {
                            viewModel.setThemeColorSource(backend, AppThemeColorSource.Theme)
                        }
                        ChoiceRow(
                            if (wallpaper == null) "Wallpaper colors · unavailable on this device" else "Wallpaper colors",
                            selection.colorSource == AppThemeColorSource.Wallpaper,
                            enabled = wallpaper != null
                        ) { viewModel.setThemeColorSource(backend, AppThemeColorSource.Wallpaper) }
                        ChoiceRow("Custom colors", selection.colorSource == AppThemeColorSource.Custom) {
                            viewModel.setThemeColorSource(backend, AppThemeColorSource.Custom)
                        }
                    }
                    if (selection.colorSource == AppThemeColorSource.Custom) {
                        val resolved = resolveAppThemeColors(selection, dark, wallpaper)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shapeRole = AppPanelShape.SettingsGroup,
                            colors = CardDefaults.cardColors(containerColor = resolved.surface)
                        ) {
                            Box(Modifier.padding(12.dp)) {
                                key(backend, selection.preset, mode) {
                                    CustomColorControls(selection.customColors, resolved) { role, value ->
                                        viewModel.setCustomColor(backend, role, value)
                                    }
                                }
                            }
                        }
                        Text("Custom colors are shared by light and dark mode. Accent shades and text adjust for readability.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
                        if (minOf(themeContrast(resolved.primary, resolved.background),
                                themeContrast(resolved.primary, resolved.surface)) < 4.5f) {
                            Text("For clearer accents, choose background and surface colors with similar brightness.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                    TextButton(onClick = { viewModel.resetTheme(backend) }) { Text("Reset to defaults") }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = LocalContentColor.current)
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun ThemePresetPreview(
    definition: AppThemeDefinition,
    colors: ColorScheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val border = MaterialTheme.colorScheme.primary
    val geometry = definition.geometry
    Surface(
        modifier.selectable(selected, role = Role.RadioButton, onClick = onClick),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(if (selected) 3.dp else 1.dp,
            if (selected) border else MaterialTheme.colorScheme.outlineVariant),
        color = colors.background
    ) {
        MaterialTheme(colorScheme = colors, typography = definition.typography, shapes = definition.materialShapes) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Library", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium, color = colors.onBackground,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                repeat(3) { index ->
                    Surface(shape = geometry.card, color = colors.surfaceContainerHigh,
                        shadowElevation = definition.cardElevation,
                        border = if (definition.preserveLegacyStyling) null else BorderStroke(
                            definition.cardBorderWidth, colors.outline.copy(alpha = definition.cardBorderOpacity))) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(22.dp).clip(geometry.artwork).background(colors.primary.copy(alpha = 0.45f)))
                            Spacer(Modifier.width(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.fillMaxWidth(0.8f + index * 0.05f).height(5.dp).background(colors.onSurface))
                                Box(Modifier.fillMaxWidth(0.55f).height(3.dp).background(colors.onSurfaceVariant.copy(alpha = 0.5f)))
                            }
                        }
                    }
                }
                Surface(shape = geometry.miniPlayer, color = appSurfaceColor(definition.miniPlayerSurface),
                    border = BorderStroke(geometry.miniPlayerBorderWidth, colors.outline.copy(alpha = geometry.borderOpacity))) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).height(5.dp).background(colors.primary))
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = appSurfaceContentColor(definition.miniPlayerSurface), modifier = Modifier.size(18.dp))
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(definition.displayName, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                        color = colors.onBackground, maxLines = 2)
                    Surface(shape = geometry.navigation, color = appSurfaceColor(definition.navigationSurface),
                        border = BorderStroke(geometry.navigationBorderWidth, colors.outline.copy(alpha = geometry.borderOpacity))) {
                        Icon(Icons.Filled.Home, null, tint = appSurfaceContentColor(definition.navigationSurface),
                            modifier = Modifier.padding(4.dp).size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    if (selected) Icon(Icons.Filled.CheckCircle, null, tint = colors.onBackground, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
