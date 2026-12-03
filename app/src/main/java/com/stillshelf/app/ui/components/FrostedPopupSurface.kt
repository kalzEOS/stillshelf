package com.stillshelf.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntRect
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Samples the host window once when a separate popup opens, then blurs only its panel bounds. */
@Composable
internal fun FrostedPopupSurface(
    artworkUrl: String?,
    modifier: Modifier,
    shape: Shape,
    captureEnabled: Boolean,
    prefetchedSnapshot: WindowBackdropSnapshot? = null,
    prefetchExpected: Boolean = false,
    content: @Composable (Color) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val window = remember(view, context) { context.findActivity()?.window }
    val canCapture = Build.VERSION.SDK_INT >= 26 && captureEnabled && artworkUrl.isNullOrBlank()
    var popupBounds by remember(window) { mutableStateOf<IntRect?>(null) }
    var snapshot by remember(window) { mutableStateOf<Bitmap?>(null) }
    var captureFinished by remember(window) { mutableStateOf(false) }

    LaunchedEffect(window, popupBounds, canCapture, prefetchedSnapshot) {
        snapshot = null
        val bounds = popupBounds
        if (bounds != null && prefetchedSnapshot != null) {
            snapshot = prefetchedSnapshot.crop(bounds)
            captureFinished = true
        } else if (prefetchExpected) {
            captureFinished = false
            return@LaunchedEffect
        } else if (window != null && popupBounds != null && canCapture) {
            captureFinished = false
            repeat(2) { attempt ->
                val captured = copyWindowRegion(window, popupBounds ?: return@LaunchedEffect)
                if (captured != null) {
                    snapshot = captured
                    captureFinished = true
                    return@LaunchedEffect
                }
                if (attempt == 0) delay(16)
            }
            captureFinished = true
        } else {
            // No host window/coordinates means there is nothing to sample; use the solid fallback.
            captureFinished = true
        }
    }
    FrostedPlayerControls(
        artworkUrl = artworkUrl,
        modifier = modifier,
        shape = shape,
        backdropBitmap = snapshot,
        capturePending = canCapture && (!captureFinished || (prefetchExpected && prefetchedSnapshot == null)),
        onBoundsChanged = if (canCapture && window != null) {
            { coordinates ->
                if (popupBounds == null) popupBounds = coordinates.toScreenRect()
            }
        } else null,
        content = content
    )
}

private fun LayoutCoordinates.toScreenRect(): IntRect {
    val position = positionOnScreen()
    return IntRect(position.x.toInt(), position.y.toInt(),
        (position.x + size.width).toInt(), (position.y + size.height).toInt())
}

internal data class WindowBackdropSnapshot(val bitmap: Bitmap, val screenLeft: Int, val screenTop: Int)

internal fun Context.hostWindow(): Window? = findActivity()?.window

internal suspend fun captureHostWindow(window: Window): WindowBackdropSnapshot? {
    val decor = window.decorView
    if (decor.width <= 0 || decor.height <= 0) return null
    val origin = IntArray(2)
    decor.getLocationOnScreen(origin)
    val sourceRect = Rect(0, 0, decor.width, decor.height)
    val bitmap = try { Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888) }
    catch (_: IllegalArgumentException) { return null }
    val copied = suspendCancellableCoroutine<Boolean> { continuation ->
        try {
            PixelCopy.request(window, sourceRect, bitmap, { result ->
                if (continuation.isActive) continuation.resume(result == PixelCopy.SUCCESS)
            }, Handler(Looper.getMainLooper()))
        } catch (_: IllegalArgumentException) {
            if (continuation.isActive) continuation.resume(false)
        }
    }
    return if (copied) WindowBackdropSnapshot(bitmap, origin[0], origin[1]) else null
}

private fun WindowBackdropSnapshot.crop(screenBounds: IntRect): Bitmap? {
    val source = Rect(screenBounds.left - screenLeft, screenBounds.top - screenTop,
        screenBounds.right - screenLeft, screenBounds.bottom - screenTop)
    if (!source.intersect(0, 0, bitmap.width, bitmap.height) || source.isEmpty) return null
    return Bitmap.createBitmap(bitmap, source.left, source.top, source.width(), source.height())
}

private suspend fun copyWindowRegion(window: Window, screenBounds: IntRect): Bitmap? {
    val decor = window.decorView
    if (decor.width <= 0 || decor.height <= 0) return null
    val windowScreenPosition = IntArray(2)
    decor.getLocationOnScreen(windowScreenPosition)
    val sourceRect = Rect(
        screenBounds.left - windowScreenPosition[0],
        screenBounds.top - windowScreenPosition[1],
        screenBounds.right - windowScreenPosition[0],
        screenBounds.bottom - windowScreenPosition[1]
    )
    if (!sourceRect.intersect(0, 0, decor.width, decor.height) || sourceRect.isEmpty) return null

    val bitmap = try {
        Bitmap.createBitmap(sourceRect.width(), sourceRect.height(), Bitmap.Config.ARGB_8888)
    } catch (_: IllegalArgumentException) {
        return null
    }
    return suspendCancellableCoroutine { continuation ->
        try {
            PixelCopy.request(window, sourceRect, bitmap, { result ->
                if (continuation.isActive && result == PixelCopy.SUCCESS) {
                    continuation.resume(bitmap)
                } else if (continuation.isActive) {
                    continuation.resume(null)
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: IllegalArgumentException) {
            if (continuation.isActive) continuation.resume(null)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
