package com.stillshelf.app.ui.screens.appearance

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.test.platform.app.InstrumentationRegistry
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.core.model.AppThemeSelection
import com.stillshelf.app.ui.theme.AppThemeMode
import com.stillshelf.app.ui.theme.StillShelfTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MonoTypographyDeviceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun bundledMonoHasEqualGlyphAdvancesInHeadingsLabelsAndBody() {
        val widths = mutableListOf<Pair<Int, Int>>()
        compose.setContent {
            StillShelfTheme(AppThemeMode.Light, AppThemeSelection(AppThemePreset.Midnight)) {
                val measurer = rememberTextMeasurer()
                val styles = with(MaterialTheme.typography) { listOf(titleLarge, labelLarge, bodyLarge) }
                widths.clear()
                styles.forEach { style ->
                    widths += measurer.measure(AnnotatedString("iiiiiiii"), style).size.width to
                        measurer.measure(AnnotatedString("WWWWWWWW"), style).size.width
                }
                Surface {
                    Column {
                        styles.forEach { style ->
                            Text("Mono — Artists / Albums", style = style)
                            Text("iiiiiiii WWWWWWWW 01234567", style = style)
                        }
                    }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(3, widths.size)
            widths.forEach { (narrow, wide) -> assertEquals(narrow, wide) }
            // Diagnostic only: generic alias behavior varies by OEM/user configuration.
            val paint = Paint().apply { typeface = Typeface.MONOSPACE; textSize = 24f }
            Log.i("MonoFontTest", "Generic alias widths: i=${paint.measureText("iiiiiiii")}, W=${paint.measureText("WWWWWWWW")}")
        }
        val directory = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)
        File(directory, "mono-font-verification.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
