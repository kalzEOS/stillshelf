package com.stillshelf.glasslab

import android.graphics.Bitmap
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class GlassLabTest {
    @Test fun recordsDiagnosticFrameCostsAcrossRenderersWithTheSameSourceMotion() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeTrue(Build.VERSION.SDK_INT >= 32 && !context.getSystemService(PowerManager::class.java).isPowerSaveMode)
        val worker = HandlerThread("glass-lab-frame-metrics").apply { start() }
        try {
            for (mode in listOf("opaque", "native", "haze", "haze", "native", "opaque")) {
                val intent = Intent(context, HazeLabActivity::class.java).putExtra("benchmark", mode)
                ActivityScenario.launch<HazeLabActivity>(intent).use { scenario ->
                    val samples = java.util.Collections.synchronizedList(mutableListOf<Long>())
                    val dropped = java.util.concurrent.atomic.AtomicInteger()
                    val listener = Window.OnFrameMetricsAvailableListener { _, frame, missed ->
                        samples.add(frame.getMetric(FrameMetrics.TOTAL_DURATION))
                        dropped.addAndGet(missed)
                    }
                    val finished = CountDownLatch(1)
                    scenario.onActivity { activity ->
                        val root = activity.window.decorView
                        var remaining = 330
                        val move = object : Runnable {
                            override fun run() {
                                if (remaining == 300) {
                                    activity.window.addOnFrameMetricsAvailableListener(listener, Handler(worker.looper))
                                }
                                activity.advanceBenchmark()
                                if (--remaining > 0) root.postOnAnimationDelayed(this, 8)
                                else finished.countDown()
                            }
                        }
                        root.postOnAnimation(move)
                    }
                    assertTrue(finished.await(20, TimeUnit.SECONDS))
                    scenario.onActivity { it.window.removeOnFrameMetricsAvailableListener(listener) }
                    val drained = CountDownLatch(1)
                    Handler(worker.looper).post { drained.countDown() }
                    assertTrue(drained.await(5, TimeUnit.SECONDS))
                    val values = synchronized(samples) { samples.filter { it >= 0 }.sorted() }
                    assertTrue("Expected at least 100 drawn frames for $mode; got ${values.size}", values.size >= 100)
                    Log.i("GlassLabFrames", "$mode frames=${values.size} listener_drops=${dropped.get()} " +
                        "p50_ms=${values[values.size / 2] / 1e6} p95_ms=${values[(values.size * .95).toInt()] / 1e6}")
                }
            }
        } finally { worker.quitSafely() }
    }

    @Test fun rendersBothPalettesAndFallbackWithSyntheticMovementAndRecreation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(GlassLabActivity::class.java).use { scenario ->
            for (dark in listOf(false, true)) for (reduced in listOf(false, true)) {
                scenario.onActivity { it.scene.dark = dark; it.scene.reduceTransparency = reduced }
                instrumentation.waitForIdleSync()
                // Wait for a drawn frame, not only a drained main-thread queue.
                val drawn = java.util.concurrent.CountDownLatch(1)
                scenario.onActivity { it.scene.postOnAnimation { it.scene.postOnAnimation { drawn.countDown() } } }
                assertTrue(drawn.await(5, java.util.concurrent.TimeUnit.SECONDS))
                scenario.onActivity {
                    assertEquals(!reduced && android.os.Build.VERSION.SDK_INT >= 31 &&
                        !it.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode,
                        it.scene.renderingFrost)
                    val old = it.scene.sourceOffset
                    it.scene.advanceSource()
                    assertTrue(it.scene.sourceOffset > old)
                }
                val movedFrame = CountDownLatch(1)
                scenario.onActivity {
                    it.scene.postOnAnimation { it.scene.postOnAnimation { movedFrame.countDown() } }
                }
                assertTrue(movedFrame.await(5, TimeUnit.SECONDS))
                val shot = if (Build.VERSION.SDK_INT >= 26) {
                    requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                } else {
                    var bitmap: Bitmap? = null
                    scenario.onActivity {
                        bitmap = Bitmap.createBitmap(it.scene.width, it.scene.height, Bitmap.Config.ARGB_8888)
                        it.scene.draw(android.graphics.Canvas(requireNotNull(bitmap)))
                    }
                    requireNotNull(bitmap)
                }
                scenario.onActivity {
                    val origin = IntArray(2)
                    if (Build.VERSION.SDK_INT >= 26) it.scene.getLocationOnScreen(origin)
                    val x = origin[0] + it.scene.width / 2
                    val y = origin[1] + (it.scene.height * .3f + 155 * it.resources.displayMetrics.density).toInt()
                    val opaque = if (dark) android.graphics.Color.rgb(27, 38, 53)
                        else android.graphics.Color.rgb(226, 235, 246)
                    if (!it.scene.renderingFrost) {
                        for (sampleX in listOf(x - it.scene.width / 5, x, x + it.scene.width / 5)) {
                            val pixel = shot.getPixel(sampleX, y)
                            // Compositor screenshots can round by a few channel values.
                            for (shift in listOf(0, 8, 16)) {
                                val difference = ((pixel shr shift) and 255) - ((opaque shr shift) and 255)
                                assertTrue("Opaque fallback channel differs by $difference", kotlin.math.abs(difference) <= 3)
                            }
                        }
                    } else assertNotEquals("Frost must sample the source", opaque, shot.getPixel(x, y))
                }
                val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "evidence").apply { mkdirs() }
                File(directory, "${if (dark) "dark" else "light"}-${if (reduced) "opaque" else "frost"}.png")
                    .outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                shot.recycle()
            }
            scenario.recreate()
            instrumentation.waitForIdleSync()
            scenario.onActivity { assertEquals(0f, it.scene.sourceOffset); assertFalse(it.scene.reduceTransparency) }
        }
    }
}
