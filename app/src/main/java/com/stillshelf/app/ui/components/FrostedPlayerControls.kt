package com.stillshelf.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.stillshelf.app.ui.common.rememberCoverImageModel
import com.stillshelf.app.ui.theme.LocalAppThemeDefinition
import com.stillshelf.app.ui.theme.LocalResolvedAppTheme
import com.stillshelf.app.ui.theme.ThemedBottomSheet
import com.stillshelf.app.ui.theme.appSheetShape
import com.stillshelf.app.ui.theme.frostBlurRadius
import com.stillshelf.app.ui.theme.frostRim
import com.stillshelf.app.ui.theme.liveFrostAvailable
import com.stillshelf.app.ui.theme.miniPlayerFrost
import com.stillshelf.app.ui.theme.resolveFrostedSurfaceColors
import dev.chrisbanes.haze.HazeState

/** The player's cover supplies the backdrop only inside the control panel. */
@Composable
internal fun FrostedPlayerControls(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    shape: Shape = LocalAppThemeDefinition.current.geometry.playerPanel,
    onClick: (() -> Unit)? = null,
    sharedBackdrop: HazeState? = null,
    content: @Composable (Color) -> Unit
) {
    val theme = LocalAppThemeDefinition.current
    val strength = LocalResolvedAppTheme.current.frostStrength
    val colors = MaterialTheme.colorScheme
    val blur = sharedBackdrop != null || liveFrostAvailable(!artworkUrl.isNullOrBlank())
    val treatment = remember(colors.surface, colors.onSurface, blur, strength) {
        resolveFrostedSurfaceColors(colors.surface, colors.onSurface, blur, strength)
    }
    Box(
        modifier.fillMaxWidth().clip(shape).background(colors.background)
            .then(if (sharedBackdrop != null) Modifier.miniPlayerFrost(
                sharedBackdrop, colors.surface, treatment, strength
            ) else Modifier)
            .frostRim(theme.cardBorderWidth, shape, colors.outline.copy(alpha = theme.cardBorderOpacity), treatment, strength)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        if (sharedBackdrop == null && treatment.fill.alpha < 1f) {
            AsyncImage(
                model = rememberCoverImageModel(artworkUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().blur(frostBlurRadius(strength))
            )
        }
        if (sharedBackdrop == null) Box(Modifier.matchParentSize().background(treatment.fill))
        content(treatment.foreground)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FrostedPlayerToolSheet(
    artworkUrl: String?,
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val frost = !artworkUrl.isNullOrBlank() && liveFrostAvailable(true)
    ThemedBottomSheet(
        onDismissRequest = onDismissRequest, sheetState = sheetState, dragHandle = null,
        containerColor = if (frost) Color.Transparent else if (artworkUrl != null) colors.surface
        else colors.surface.copy(alpha = .94f)
    ) {
        if (frost) {
            FrostedPlayerControls(artworkUrl, shape = appSheetShape(BottomSheetDefaults.ExpandedShape)) { ink ->
                MaterialTheme(colorScheme = colors.copy(onSurface = ink, onSurfaceVariant = ink)) {
                    CompositionLocalProvider(LocalContentColor provides ink) {
                        androidx.compose.foundation.layout.Column(content = content)
                    }
                }
            }
        } else content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FrostedPlayerAlertDialog(
    artworkUrl: String?,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.(Color) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val theme = LocalAppThemeDefinition.current
    val frost = !artworkUrl.isNullOrBlank() && liveFrostAvailable(true)
    BasicAlertDialog(onDismissRequest = onDismissRequest) {
        FrostedPlayerControls(
            artworkUrl = artworkUrl.takeIf { frost },
            shape = theme.geometry.dialog
        ) { ink ->
            val foreground = if (frost) ink else colors.onSurface
            MaterialTheme(colorScheme = colors.copy(onSurface = foreground, onSurfaceVariant = foreground)) {
                CompositionLocalProvider(LocalContentColor provides foreground) {
                    androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                        content(foreground)
                    }
                }
            }
        }
    }
}
