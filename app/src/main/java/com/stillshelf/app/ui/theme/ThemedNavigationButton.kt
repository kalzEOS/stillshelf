package com.stillshelf.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
fun ThemedNavigationButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    val definition = LocalAppThemeDefinition.current
    val geometry = definition.geometry
    val shape = if (definition.preserveLegacyStyling) CircleShape else geometry.navigation
    val border = if (definition.preserveLegacyStyling) Modifier else Modifier.border(
        geometry.navigationBorderWidth,
        MaterialTheme.colorScheme.outline.copy(alpha = geometry.borderOpacity), shape
    )
    IconButton(
        modifier = Modifier.size(if (definition.preserveLegacyStyling) 42.dp else 48.dp)
            .clip(shape).background(appSurfaceColor(definition.navigationSurface)).then(border),
        onClick = onClick
    ) {
        Icon(icon, contentDescription, tint = appSurfaceContentColor(definition.navigationSurface))
    }
}
