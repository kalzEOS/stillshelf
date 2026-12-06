package com.stillshelf.glasslab

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** No StillShelf dependency, network, storage, media session, preferences or playback service. */
class GlassLabActivity : Activity() {
    internal lateinit var scene: FrostSceneView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scene = FrostSceneView(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        // The lab owns both palettes; system Force Dark must not transform pixel evidence.
        if (Build.VERSION.SDK_INT >= 29) root.isForceDarkAllowed = false
        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        root.addView(TextView(this).apply {
            text = "Isolated glass renderer • synthetic content only"
            setPadding(16, 8, 16, 8)
        })
        val actions = LinearLayout(this)
        fun button(label: String, action: () -> Unit) {
            actions.addView(Button(this).apply { text = label; setOnClickListener { action() } },
                LinearLayout.LayoutParams(0, -2, 1f))
        }
        button("Light / dark") { scene.dark = !scene.dark }
        button("Frost / opaque") { scene.reduceTransparency = !scene.reduceTransparency }
        button("Move source") { scene.advanceSource() }
        root.addView(actions)
        root.addView(Button(this).apply {
            text = "Open Compose frost comparison"
            setOnClickListener { startActivity(Intent(this@GlassLabActivity, HazeLabActivity::class.java)) }
        })
        root.addView(scene, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }
}
