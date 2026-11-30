package com.stillshelf.app.ui.theme

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.*
import androidx.compose.material3.ModalBottomSheet as MaterialBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    content: @Composable ColumnScope.() -> Unit
) {
    val resolvedShape = appSheetShape(shape)
    MaterialBottomSheet(
        // Material positions the sheet inside this modifier. An outline here stays at the
        // unshifted origin, drawing a ghost rectangle over the page behind shorter sheets.
        // Keep this layout shell unframed; cards inside the sheet retain their preset borders.
        onDismissRequest = onDismissRequest, modifier = modifier,
        sheetState = sheetState, sheetMaxWidth = sheetMaxWidth, shape = resolvedShape,
        containerColor = containerColor, contentColor = contentColor, tonalElevation = tonalElevation,
        scrimColor = scrimColor, dragHandle = dragHandle, contentWindowInsets = contentWindowInsets,
        properties = properties, content = content
    )
}
