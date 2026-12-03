package com.stillshelf.app.ui.theme

import androidx.compose.material3.AlertDialog as MaterialAlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.stillshelf.app.ui.components.FrostedPopupSurface
import com.stillshelf.app.ui.components.LocalPlayerPopupArtwork

/** Theme the dialog shell; callers retain their actions, validation and dismissal semantics. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ThemedAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = overlaySurface(AlertDialogDefaults.containerColor),
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    val definition = LocalAppThemeDefinition.current
    val resolvedShape = if (definition.preserveLegacyStyling) shape else definition.geometry.dialog
    if (liveFrostAvailable(true)) {
        BasicAlertDialog(onDismissRequest = onDismissRequest, modifier = modifier, properties = properties) {
            FrostedPopupSurface(
                artworkUrl = LocalPlayerPopupArtwork.current,
                modifier = Modifier.widthIn(min = 280.dp, max = 560.dp).presetOutline(resolvedShape),
                shape = resolvedShape,
                captureEnabled = true
            ) { ink ->
                val scheme = MaterialTheme.colorScheme.copy(onSurface = ink, onSurfaceVariant = ink)
                MaterialTheme(colorScheme = scheme) {
                    CompositionLocalProvider(LocalContentColor provides ink) {
                        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            if (icon != null) androidx.compose.foundation.layout.Box(
                                Modifier.fillMaxWidth(), contentAlignment = Alignment.Center
                            ) { icon() }
                            if (title != null) androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) { title() }
                            if (text != null) androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) { text() }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (dismissButton != null) dismissButton()
                                confirmButton()
                            }
                        }
                    }
                }
            }
        }
    } else {
        MaterialAlertDialog(
            onDismissRequest = onDismissRequest, confirmButton = confirmButton,
            modifier = modifier.presetOutline(resolvedShape), dismissButton = dismissButton,
            icon = icon, title = title, text = text, shape = resolvedShape,
            containerColor = containerColor, iconContentColor = iconContentColor,
            titleContentColor = titleContentColor, textContentColor = textContentColor,
            tonalElevation = tonalElevation, properties = properties
        )
    }
}
