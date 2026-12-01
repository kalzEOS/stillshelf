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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.ui.theme.AppThemeRegistry

@Composable
internal fun FrostedGlassPreview(colors: ColorScheme, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val supportsBlur = Build.VERSION.SDK_INT >= 31 &&
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == false
    var opaque by remember { mutableStateOf(false) }
    val frost = supportsBlur && !opaque
    val definition = AppThemeRegistry.definition(AppThemePreset.FrostedGlass)
    val artwork = Brush.horizontalGradient(
        listOf(colors.primary, colors.tertiary, colors.primaryContainer, colors.secondary)
    )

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
                                    .background(listOf(colors.primary, colors.tertiary, colors.secondary)[index])
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().clip(definition.geometry.miniPlayer)) {
                        if (frost) {
                            Box(Modifier.matchParentSize().blur(16.dp).background(artwork))
                        }
                        Row(
                            Modifier.fillMaxWidth().background(
                                if (frost) colors.surface.copy(alpha = .90f) else colors.surface
                            ).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Now playing", Modifier.weight(1f), color = colors.onSurface)
                            Icon(Icons.Filled.PlayArrow, null, tint = colors.onSurface)
                        }
                    }
                }
                if (supportsBlur) {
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
                Text("This preview uses sample artwork.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
