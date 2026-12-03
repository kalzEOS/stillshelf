package com.stillshelf.app.ui.screens.appearance

import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.ui.theme.AppThemeRegistry
import com.stillshelf.app.ui.theme.resolveFrostedSurfaceColors
import com.stillshelf.app.ui.theme.frostBlurRadius
import com.stillshelf.app.ui.theme.frostRim

@Composable
internal fun FrostedGlassPreview(colors: ColorScheme, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val supportsBlur = Build.VERSION.SDK_INT >= 32 &&
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == false
    var opaque by remember { mutableStateOf(false) }
    var strength by rememberSaveable { mutableFloatStateOf(.5f) }
    val frost = supportsBlur && !opaque
    val panel = remember(colors.surface, colors.onSurface, frost, strength) {
        resolveFrostedSurfaceColors(colors.surface, colors.onSurface, frost, strength)
    }
    val definition = AppThemeRegistry.definition(AppThemePreset.FrostedGlass)
    val coverColors = listOf(colors.primary, Color(0xFFB66458), Color(0xFFCFAD65))
    val artwork = Brush.horizontalGradient(0f to coverColors[0], .33f to coverColors[0],
        .35f to coverColors[1], .66f to coverColors[1], .68f to coverColors[2], 1f to coverColors[2])

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Frosted Glass preview") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    Modifier.fillMaxWidth().clip(definition.geometry.settingsGroup)
                        .background(colors.background).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Library", color = colors.onBackground, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) { index ->
                            Box(
                                Modifier.weight(1f).height(52.dp).clip(definition.geometry.artwork)
                                    .background(coverColors[index])
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().clip(definition.geometry.miniPlayer).frostRim(
                        definition.geometry.miniPlayerBorderWidth, definition.geometry.miniPlayer,
                        colors.outline.copy(alpha = definition.geometry.borderOpacity), panel, strength
                    )) {
                        if (panel.fill.alpha < 1f) {
                            Box(Modifier.matchParentSize().blur(frostBlurRadius(strength)).background(artwork))
                        }
                        Row(
                            Modifier.fillMaxWidth().background(panel.fill).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Now playing", Modifier.weight(1f), color = panel.foreground)
                            Icon(Icons.Filled.PlayArrow, null, tint = panel.foreground)
                        }
                    }
                }
                if (supportsBlur) {
                    Text("Frost strength", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = strength,
                        onValueChange = { strength = it },
                        enabled = !opaque,
                        modifier = Modifier.semantics { contentDescription = "Frost strength" }
                    )
                    Row(
                        Modifier.fillMaxWidth().toggleable(opaque, role = Role.Switch) { opaque = it },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Opaque fallback")
                        Switch(checked = opaque, onCheckedChange = null)
                    }
                } else {
                    Text("Showing opaque fallback", style = MaterialTheme.typography.bodySmall)
                }
                if (frost && panel.fill.alpha == 1f) {
                    Text("Using an opaque surface for text contrast.", style = MaterialTheme.typography.bodySmall)
                }
                Text("This preview uses sample artwork.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
