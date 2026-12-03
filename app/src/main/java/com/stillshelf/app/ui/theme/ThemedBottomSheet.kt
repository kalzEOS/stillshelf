package com.stillshelf.app.ui.theme

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.material3.ModalBottomSheet as MaterialBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stillshelf.app.ui.components.FrostedPopupSurface
import com.stillshelf.app.ui.components.LocalPlayerPopupArtwork
import com.stillshelf.app.ui.components.WindowBackdropSnapshot
import com.stillshelf.app.ui.components.captureHostWindow
import com.stillshelf.app.ui.components.hostWindow

/** Preserve the platform sheet state, gestures and insets while styling its visible shell. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemedBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = overlaySurface(BottomSheetDefaults.ContainerColor),
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    frostArtworkUrl: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val resolvedShape = appSheetShape(shape)
    val useFrost = liveFrostAvailable(true)
    val popupArtwork = frostArtworkUrl ?: LocalPlayerPopupArtwork.current
    val context = LocalContext.current
    val view = LocalView.current
    val hostWindow = remember(view, context) { context.hostWindow() }
    var backdropSnapshot by remember(hostWindow) { mutableStateOf<WindowBackdropSnapshot?>(null) }
    var backdropCaptureFinished by remember(hostWindow) { mutableStateOf(false) }
    LaunchedEffect(useFrost, popupArtwork, hostWindow) {
        backdropCaptureFinished = false
        backdropSnapshot = if (useFrost && popupArtwork.isNullOrBlank() && hostWindow != null) {
            captureHostWindow(hostWindow)
        } else {
            null
        }
        backdropCaptureFinished = true
    }
    MaterialBottomSheet(
        // Material positions the sheet inside this modifier. An outline here stays at the
        // unshifted origin, drawing a ghost rectangle over the page behind shorter sheets.
        // Keep this layout shell unframed; cards inside the sheet retain their preset borders.
        onDismissRequest = onDismissRequest, modifier = modifier,
        sheetState = sheetState, sheetMaxWidth = sheetMaxWidth, shape = resolvedShape,
        containerColor = if (useFrost) Color.Transparent else containerColor,
        contentColor = contentColor, tonalElevation = if (useFrost) 0.dp else tonalElevation,
        scrimColor = scrimColor, dragHandle = dragHandle, contentWindowInsets = contentWindowInsets,
        properties = properties,
        content = {
            if (useFrost) {
                FrostedPopupSurface(
                    artworkUrl = popupArtwork,
                    modifier = Modifier.fillMaxWidth(),
                    shape = resolvedShape,
                    captureEnabled = true,
                    prefetchedSnapshot = backdropSnapshot,
                    prefetchExpected = popupArtwork.isNullOrBlank() && hostWindow != null && !backdropCaptureFinished
                ) { ink ->
                    CompositionLocalProvider(LocalContentColor provides ink) {
                        Column(content = content)
                    }
                }
            } else {
                content()
            }
        }
    )
}
