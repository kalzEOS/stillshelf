package com.stillshelf.app.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Shared threshold so scroll-to-top controls appear at the same point across list screens. */
const val ScrollToTopVisibleItemThreshold = 4

@Composable
fun ThemedScrollToTopButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.85f),
        exit = fadeOut() + scaleOut(targetScale = 0.85f),
        modifier = modifier
    ) {
        ThemedNavigationButton(
            icon = Icons.Outlined.KeyboardArrowUp,
            contentDescription = "Scroll to top",
            onClick = onClick,
            buttonSize = 48.dp
        )
    }
}
