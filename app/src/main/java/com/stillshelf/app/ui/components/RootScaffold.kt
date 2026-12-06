package com.stillshelf.app.ui.components

import com.stillshelf.app.ui.theme.rememberMiniPlayerFrostSource
import com.stillshelf.app.ui.theme.frostedHomeSurface
import com.stillshelf.app.ui.theme.frostRim
import com.stillshelf.app.ui.theme.miniPlayerFrost
import com.stillshelf.app.ui.theme.LocalResolvedAppTheme
import com.stillshelf.app.ui.theme.LocalAppBackdropFrostSource
import com.stillshelf.app.ui.theme.LocalAppBackdropArtworkModel
import dev.chrisbanes.haze.haze

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import coil.compose.AsyncImage
import com.stillshelf.app.ui.common.rememberCoverImageModel
import com.stillshelf.app.ui.navigation.MainTab
import com.stillshelf.app.ui.theme.LocalAppThemeDefinition
import com.stillshelf.app.core.model.AppThemePreset

@Composable
@Suppress("UNUSED_PARAMETER")
fun RootScaffold(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    miniPlayerState: MiniPlayerUiState,
    applyTopSafeInset: Boolean = true,
    onMiniPlayerHomeClick: (() -> Unit)? = null,
    onMiniPlayerRewind15: () -> Unit,
    onMiniPlayerPlayPause: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    showMiniPlayer: Boolean = true,
    content: @Composable (PaddingValues) -> Unit
) {
    val contentBottomInset = 0.dp
    // This source belongs to the mini-player overlay, which is a sibling of this content.
    val frostSource = rememberMiniPlayerFrostSource(showMiniPlayer)
    val playbackCoverUrl = miniPlayerState.item?.book?.coverUrl
    // This shared art source is independent of the queue's "Blur rows & controls" option.
    val inlineFrostSource = rememberMiniPlayerFrostSource(
        visible = !playbackCoverUrl.isNullOrBlank()
    )
    val inlineFrostArtwork = rememberCoverImageModel(
        playbackCoverUrl.takeIf {
            LocalAppThemeDefinition.current.preset == AppThemePreset.FrostedGlass &&
                !LocalResolvedAppTheme.current.opaqueFrost
        }
    )
    val view = LocalView.current
    val density = LocalDensity.current
    val systemInsets = ViewCompat.getRootWindowInsets(view)
        ?.getInsets(WindowInsetsCompat.Type.systemBars())
    val safeTopInset = with(density) { (systemInsets?.top ?: 0).toDp() }
    val safeBottomInset = with(density) { (systemInsets?.bottom ?: 0).toDp() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (inlineFrostSource != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .haze(inlineFrostSource)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (inlineFrostArtwork != null) {
                    AsyncImage(
                        model = inlineFrostArtwork,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        // Keep the cover art as a sampling source only; the app canvas stays theme-colored.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (applyTopSafeInset) safeTopInset else 0.dp)
                // Inset-aware children must not add this already-applied space again.
                .consumeWindowInsets(PaddingValues(top = if (applyTopSafeInset) safeTopInset else 0.dp))
                .then(if (frostSource != null) Modifier.haze(frostSource) else Modifier)
        ) {
            CompositionLocalProvider(
                LocalAppBackdropFrostSource provides inlineFrostSource,
                LocalAppBackdropArtworkModel provides inlineFrostArtwork
            ) {
                content(PaddingValues(bottom = contentBottomInset))
            }
        }
        if (safeBottomInset > 0.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(safeBottomInset)
                    .background(MaterialTheme.colorScheme.background)
            )
        }
        AnimatedVisibility(
            visible = showMiniPlayer,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(durationMillis = 260)
            ),
            exit = slideOutVertically(
                targetOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(durationMillis = 260)
            )
        ) {
            val compactMiniPlayer = onMiniPlayerHomeClick != null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = safeBottomInset + 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                MiniPlayerBar(
                    state = miniPlayerState,
                    onRewind15 = onMiniPlayerRewind15,
                    onPlayPause = onMiniPlayerPlayPause,
                    onClick = onMiniPlayerClick,
                    compactMode = compactMiniPlayer,
                    frostSource = frostSource,
                    modifier = Modifier.weight(1f)
                )
                if (onMiniPlayerHomeClick != null) {
                    val geometry = LocalAppThemeDefinition.current.geometry
                    val homeBubbleShape = geometry.navigation
                    val homeBubbleBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = geometry.borderOpacity)
                    val homeSurface = frostedHomeSurface(frostSource)
                    val strength = LocalResolvedAppTheme.current.frostStrength
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(54.dp)
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(homeBubbleShape)
                                .miniPlayerFrost(
                                    frostSource, homeSurface.fill.copy(alpha = 1f), homeSurface, strength
                                )
                                .frostRim(geometry.navigationBorderWidth, homeBubbleShape, homeBubbleBorderColor, homeSurface, strength)
                                .clickable(onClick = onMiniPlayerHomeClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = "Home",
                                tint = homeSurface.foreground
                            )
                        }
                    }
                }
            }
        }
        // enableEdgeToEdge makes the status bar transparent; keep its backdrop tied to
        // the app theme instead of allowing the artwork source to show through there.
        if (safeTopInset > 0.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(safeTopInset)
                    .background(MaterialTheme.colorScheme.background)
            )
        }
    }
}
