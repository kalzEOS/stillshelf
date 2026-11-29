package com.stillshelf.app.ui.screens.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.stillshelf.app.core.model.AppThemeCustomColors

@Composable
internal fun CustomColorControls(colors: AppThemeCustomColors, resolved: ColorScheme, onColorChange: (String, String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ColorField("Accent", colors.accent, resolved.primary) { onColorChange("accent", it) }
        ColorField("Background", colors.background, resolved.background) { onColorChange("background", it) }
        ColorField("Surface", colors.surface, resolved.surface) { onColorChange("surface", it) }
    }
}

@Composable
private fun ColorField(label: String, saved: String?, fallback: Color, onChange: (String) -> Unit) {
    // Do not key editing state on the live saved value: persistence must not reset the cursor mid-entry.
    var draft by rememberSaveable(label) { mutableStateOf<String?>(null) }
    val input = draft ?: saved ?: "#%06X".format(fallback.toArgb() and 0xFFFFFF)
    val normalized = AppThemeCustomColors.normalize(input)
    OutlinedTextField(
        value = input,
        onValueChange = { value ->
            if (value.length <= 7) {
                draft = value
                AppThemeCustomColors.normalize(value)?.let(onChange)
            }
        },
        label = { Text(label) }, singleLine = true, isError = normalized == null,
        supportingText = { Text(if (normalized == null) "Enter a color such as #527A9F" else "Applies immediately") },
        leadingIcon = { Box(Modifier.size(24.dp).background(
            normalized?.removePrefix("#")?.toLong(16)?.let { Color(0xFF000000 or it) } ?: fallback)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        modifier = Modifier.fillMaxWidth()
    )
}
