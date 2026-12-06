package com.stillshelf.app.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stillshelf.app.core.model.AppThemePreset

@Composable
fun ThemedNavigationButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    buttonSize: Dp? = null,
    iconTint: androidx.compose.ui.graphics.Color? = null
) {
    val definition = LocalAppThemeDefinition.current
    val geometry = definition.geometry
    val shape = if (definition.preserveLegacyStyling) CircleShape else geometry.navigation
    val border = if (definition.preserveLegacyStyling) Modifier else Modifier.border(
        geometry.navigationBorderWidth,
        MaterialTheme.colorScheme.outline.copy(alpha = geometry.borderOpacity), shape
    )
    val resolved = LocalResolvedAppTheme.current
    val frostSource = LocalAppBackdropFrostSource.current
    val backdropArtwork = LocalAppBackdropArtworkModel.current
    val strength = resolved.frostStrength
    val useArtworkFrost = definition.preset == AppThemePreset.FrostedGlass &&
        !resolved.opaqueFrost && backdropArtwork != null && liveFrostAvailable(visible = true)
    val frostSurface = if (useArtworkFrost) {
        resolveFrostedPanelColors(
            appSurfaceColor(definition.navigationSurface),
            appSurfaceContentColor(definition.navigationSurface),
            strength
        )
    } else {
        frostedHomeSurface(frostSource)
    }
    IconButton(
        modifier = Modifier.size(buttonSize ?: if (definition.preserveLegacyStyling) 42.dp else 48.dp)
            .clip(shape)
            .then(
                if (useArtworkFrost) Modifier else Modifier.miniPlayerFrost(
                    frostSource,
                    appSurfaceColor(definition.navigationSurface),
                    frostSurface,
                    strength
                )
            )
            .frostRim(
                geometry.navigationBorderWidth,
                shape,
                MaterialTheme.colorScheme.outline.copy(alpha = geometry.borderOpacity),
                frostSurface.takeIf { frostSource != null || useArtworkFrost },
                strength
            )
            .then(if (frostSource == null && !useArtworkFrost) border else Modifier),
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            if (useArtworkFrost) {
                AsyncImage(
                    model = backdropArtwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().blur(frostBlurRadius(strength))
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(frostSurface.fill)
                )
            }
            Icon(
                icon,
                contentDescription,
                tint = iconTint ?: if (frostSource != null || useArtworkFrost) frostSurface.foreground
                    else appSurfaceContentColor(definition.navigationSurface)
            )
        }
    }
}
