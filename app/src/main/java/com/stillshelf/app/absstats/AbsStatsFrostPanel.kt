package com.stillshelf.app.absstats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.ui.theme.LocalAppBackdropArtworkModel
import com.stillshelf.app.ui.theme.LocalAppThemeDefinition
import com.stillshelf.app.ui.theme.LocalResolvedAppTheme
import com.stillshelf.app.ui.theme.frostBlurRadius
import com.stillshelf.app.ui.theme.resolveFrostedSurfaceColors

@Composable
internal fun AbsStatsFrostPanel(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    visualHeight: Dp = 40.dp,
    content: @Composable () -> Unit
) {
    val definition = LocalAppThemeDefinition.current
    val resolved = LocalResolvedAppTheme.current
    val artwork = LocalAppBackdropArtworkModel.current
    val useArtworkFrost = definition.preset == AppThemePreset.FrostedGlass &&
        !resolved.opaqueFrost && artwork != null
    val frostColors = if (useArtworkFrost) {
        resolveFrostedSurfaceColors(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.onSurface,
            frost = true,
            strength = resolved.frostStrength
        )
    } else null

    Box(modifier) {
        if (frostColors != null) {
            Box(
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.Center)
                    .fillMaxWidth()
                    .height(visualHeight)
                    .clip(shape)
            ) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .blur(frostBlurRadius(resolved.frostStrength))
                        .clip(shape)
                )
                Box(Modifier.matchParentSize().background(frostColors.fill))
            }
        }
        content()
    }
}
