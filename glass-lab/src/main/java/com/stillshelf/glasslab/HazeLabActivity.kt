package com.stillshelf.glasslab

import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

class HazeLabActivity : ComponentActivity() {
    private var frameOffset by mutableIntStateOf(0)
    private var nativeScene: FrostSceneView? = null

    internal fun advanceBenchmark() {
        nativeScene?.advanceSource()
        frameOffset = (frameOffset + 24) % 56
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val powerSave = getSystemService(PowerManager::class.java).isPowerSaveMode
        val benchmark = intent.getStringExtra("benchmark")
        setContent {
            if (benchmark == "native") {
                AndroidView(
                    modifier = Modifier.fillMaxSize().systemBarsPadding(),
                    factory = { context -> FrostSceneView(context).also { nativeScene = it } },
                    onRelease = { nativeScene = null }
                )
            } else {
                HazeComparison(powerSave, benchmark) { frameOffset }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HazeComparison(powerSave: Boolean, benchmark: String?, frameOffset: () -> Int) {
    var reduced by remember { mutableStateOf(benchmark == "opaque") }
    var dark by remember { mutableStateOf(false) }
    var offset by remember { mutableIntStateOf(0) }
    var showSheet by remember { mutableStateOf(false) }
    val state = remember { HazeState() }
    val surface = if (dark) Color(0xFF1B2635) else Color(0xFFE2EBF6)
    val foreground = if (dark) Color.White else Color(0xFF121F31)
    val backdrop = if (dark) listOf(Color(0xFF101A2C), Color(0xFF394A5E))
        else listOf(Color(0xFFCDE0F4), Color(0xFFF6F3EE))
    val useFrost = !reduced && !powerSave && Build.VERSION.SDK_INT >= 32 && HazeDefaults.blurEnabled()
    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
        Column(Modifier.fillMaxSize().background(surface).systemBarsPadding()) {
            if (benchmark == null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = { dark = !dark }) { Text("Palette") }
                TextButton(onClick = { reduced = !reduced }) { Text("Frost / opaque") }
                TextButton(onClick = { offset = (offset + 24) % 56 }) { Text("Move source") }
                TextButton(onClick = { showSheet = true }) { Text("Sheet") }
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Canvas(Modifier.matchParentSize().then(if (useFrost) Modifier.haze(state) else Modifier)) {
                    drawRect(Brush.linearGradient(backdrop, end = Offset(size.width, size.height)))
                    val step = 28.dp.toPx()
                    val shift = (if (benchmark == null) offset else frameOffset()).dp.toPx()
                    for (i in -2..(size.height / step).toInt() + 2) {
                        drawRect(
                            if (i % 2 == 0) Color(0xFF5A8BB5) else Color(0xFFB58067),
                            Offset(size.width * .35f, i * step + shift),
                            Size(size.width * .45f, step / 2)
                        )
                    }
                }
                val treatment = if (useFrost) {
                    Modifier.hazeChild(
                        state = state,
                        style = HazeDefaults.style(surface, HazeTint(surface.copy(alpha = .82f)), 16.dp, 0f)
                    )
                } else Modifier.background(surface)
                BoxWithConstraints(Modifier.matchParentSize()) {
                Column(
                    Modifier.padding(top = maxHeight * .3f, start = 24.dp, end = 24.dp).fillMaxWidth()
                        .heightIn(min = 180.dp).testTag("comparison panel")
                        .clip(RoundedCornerShape(28.dp)).then(treatment).padding(20.dp)
                ) {
                    Text("Sharp fixture title", color = foreground, style = MaterialTheme.typography.titleLarge)
                    Text(if (useFrost) "Haze 1.0.2" else "Coordinated opaque fallback", color = foreground)
                    Text("No book or song is connected", color = foreground)
                }
                }
            }
        }
        if (showSheet) {
            ModalBottomSheet(onDismissRequest = { showSheet = false }, containerColor = surface, contentColor = foreground) {
                Text("Opaque sheet fallback", Modifier.padding(24.dp))
                TextButton(onClick = { showSheet = false }) { Text("Close sheet") }
            }
        }
    }
}
