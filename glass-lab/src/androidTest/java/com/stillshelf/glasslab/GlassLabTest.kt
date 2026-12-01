package com.stillshelf.glasslab

import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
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
    @Test fun recordsDiagnosticFrameCostsForIdenticalOpaqueAndFrostMovement() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(GlassLabActivity::class.java).use { scenario ->
            val worker = HandlerThread("glass-lab-frame-metrics").apply { start() }
            try {
                for (reduced in listOf(true, false)) {
                    val samples = java.util.Collections.synchronizedList(mutableListOf<Long>())
                    val dropped = java.util.concurrent.atomic.AtomicInteger()
                    val listener = Window.OnFrameMetricsAvailableListener { _, frame, missed ->
                        samples.add(frame.getMetric(FrameMetrics.TOTAL_DURATION))
                        dropped.addAndGet(missed)
                    }
                    val finished = CountDownLatch(1)
                    scenario.onActivity { activity ->
                        activity.scene.reduceTransparency = reduced
                        var remaining = 180
                        val move = object : Runnable {
                            override fun run() {
                                activity.scene.advanceSource()
                                if (--remaining > 0) activity.scene.postOnAnimation(this)
                                else finished.countDown()
                            }
                        }
                        activity.window.addOnFrameMetricsAvailableListener(listener, Handler(worker.looper))
                        activity.scene.postOnAnimation(move)
                    }
                    assertTrue(finished.await(15, TimeUnit.SECONDS))
                    scenario.onActivity { it.window.removeOnFrameMetricsAvailableListener(listener) }
                    val drained = CountDownLatch(1)
                    Handler(worker.looper).post { drained.countDown() }
                    assertTrue(drained.await(5, TimeUnit.SECONDS))
                    val values = synchronized(samples) { samples.sorted() }
                    assertTrue("Expected actual drawn frames", values.size > 100)
                    val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "evidence").apply { mkdirs() }
                    File(directory, "${if (reduced) "opaque" else "frost"}-frames.txt").writeText(
                        "Debug diagnostic only; includes warmup, not a performance acceptance result.\n" +
                            "frames=${values.size} listener_drops=${dropped.get()}\n" +
                            "p50_ms=${values[values.size / 2] / 1e6} p95_ms=${values[(values.size * .95).toInt()] / 1e6}\n" +
                            values.joinToString("\n", postfix = "\n"))
                }
            } finally { worker.quitSafely() }
        }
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
                instrumentation.waitForIdleSync()
                val shot = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                scenario.onActivity {
                    val origin = IntArray(2)
                    it.scene.getLocationOnScreen(origin)
                    val x = origin[0] + it.scene.width / 2
                    val y = origin[1] + (it.scene.height * .3f + 155 * it.resources.displayMetrics.density).toInt()
                    val opaque = if (dark) android.graphics.Color.rgb(27, 38, 53)
                        else android.graphics.Color.rgb(226, 235, 246)
                    if (reduced) assertEquals("Opaque fallback must cover the source", opaque, shot.getPixel(x, y))
                    else if (it.scene.renderingFrost) assertNotEquals("Frost must sample the source", opaque, shot.getPixel(x, y))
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
