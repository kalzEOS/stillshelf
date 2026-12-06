package com.stillshelf.glasslab

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import android.view.MotionEvent
import android.view.View
import android.annotation.TargetApi

/** Native reference experiment. Never install this as a general-purpose app capture engine. */
internal class FrostSceneView(context: Context) : View(context) {
    var dark = false
        set(value) { field = value; invalidate() }
    var reduceTransparency = false
        set(value) { field = value; invalidate() }
    var sourceOffset = 0f
        private set
    var renderingFrost = false
        private set
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val panel = RectF()
    private val clip = Path()
    private var renderer: NativeFrost? = null
    private val density = resources.displayMetrics.density

    init {
        contentDescription = "Synthetic scrolling artwork with sharp foreground text"
        if (Build.VERSION.SDK_INT >= 29) isForceDarkAllowed = false
    }

    fun advanceSource() { sourceOffset += 24 * density; invalidate() }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) { advanceSource(); performClick() }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = density
        panel.set(24*d, height * .3f, width - 24*d, height * .3f + 180*d)
        clip.reset()
        clip.addRoundRect(panel, 28*d, 28*d, Path.Direction.CW)
        renderingFrost = canRenderFrost(Build.VERSION.SDK_INT, canvas.isHardwareAccelerated,
            reduceTransparency, context.getSystemService(PowerManager::class.java).isPowerSaveMode,
            width > 0 && height > 0)
        if (renderingFrost && Build.VERSION.SDK_INT >= 31) {
            val native = renderer ?: NativeFrost().also { renderer = it }
            native.draw(canvas, width, height, panel, clip, 16*d, ::drawSource)
        } else {
            renderer?.release()
            renderer = null
            drawSource(canvas)
        }
        // Foreground never enters the recorded source or the blurred node.
        paint.shader = null
        paint.color = if (dark) Color.rgb(27, 38, 53) else Color.rgb(226, 235, 246)
        paint.alpha = if (renderingFrost) 210 else 255
        canvas.drawRoundRect(panel, 28*d, 28*d, paint)
        paint.alpha = 255
        paint.color = if (dark) Color.WHITE else Color.rgb(18, 31, 49)
        paint.textSize = 22*d
        canvas.drawText("Sharp fixture title", panel.left + 20*d, panel.top + 48*d, paint)
        paint.textSize = 16*d
        canvas.drawText(if (renderingFrost) "Native frost • synthetic source" else "Coordinated opaque fallback",
            panel.left + 20*d, panel.top + 84*d, paint)
        canvas.drawText("No book or song is connected", panel.left + 20*d, panel.top + 120*d, paint)
    }

    private fun drawSource(canvas: Canvas) {
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
            if (dark) Color.rgb(16, 26, 44) else Color.rgb(205, 224, 244),
            if (dark) Color.rgb(57, 74, 94) else Color.rgb(246, 243, 238), Shader.TileMode.CLAMP)
        paint.alpha = 255
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        val stripe = 28 * density
        for (i in -2..(height / stripe).toInt() + 2) {
            paint.color = if (i % 2 == 0) Color.rgb(90, 139, 181) else Color.rgb(181, 128, 103)
            val y = i * stripe + sourceOffset % (2 * stripe)
            canvas.drawRect(width * .35f, y, width * .8f, y + stripe / 2, paint)
        }
    }

    override fun onDetachedFromWindow() {
        renderer?.release()
        renderer = null
        super.onDetachedFromWindow()
    }
}

@TargetApi(31)
private class NativeFrost {
    private val source = RenderNode("glass-lab-source")
    private val effect = RenderNode("glass-lab-panel")
    private var radius = 0f

    fun draw(canvas: Canvas, width: Int, height: Int, panel: RectF, clip: Path,
             blurRadius: Float, drawSource: (Canvas) -> Unit) {
        source.setPosition(0, 0, width, height)
        val recording = source.beginRecording()
        try { drawSource(recording) } finally { source.endRecording() }
        canvas.drawRenderNode(source)
        // Include a blur margin around the panel, then clip the final output to its visible shell.
        val margin = (blurRadius * 3).toInt()
        val left = panel.left.toInt() - margin
        val top = panel.top.toInt() - margin
        effect.setPosition(left, top, panel.right.toInt() + margin, panel.bottom.toInt() + margin)
        val sampling = effect.beginRecording()
        try { sampling.translate(-left.toFloat(), -top.toFloat()); sampling.drawRenderNode(source) }
        finally { effect.endRecording() }
        if (radius != blurRadius) {
            effect.setRenderEffect(RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP))
            radius = blurRadius
        }
        val saved = canvas.save()
        canvas.clipPath(clip)
        canvas.drawRenderNode(effect)
        canvas.restoreToCount(saved)
    }

    fun release() { effect.discardDisplayList(); source.discardDisplayList() }
}
