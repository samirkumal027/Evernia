package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface as AndroidSurface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.everniaCardBorder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// =====================================================================
// 1. Compass & Bubble Level (Real SensorManager + DisplayManager)
// =====================================================================

@Composable
fun CompassLevelTool() {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val displayManager = remember { context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager }
    val accelSensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val magSensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) }

    var headingDeg by remember { mutableFloatStateOf(0f) }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val hasCompass = accelSensor != null && magSensor != null

    DisposableEffect(sensorManager, accelSensor, magSensor) {
        if (sensorManager == null || accelSensor == null) return@DisposableEffect onDispose {}
        val gravity = FloatArray(3)
        val geomag = FloatArray(3)
        val rMat = FloatArray(9)
        val remapped = FloatArray(9)
        val orient = FloatArray(3)
        var hasGrav = false
        var hasMag = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGrav = true
                        tiltX = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                        tiltY = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomag, 0, 3)
                        hasMag = true
                    }
                }
                if (hasGrav && hasMag && SensorManager.getRotationMatrix(rMat, null, gravity, geomag)) {
                    val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: AndroidSurface.ROTATION_0
                    val (axisX, axisY) = when (rotation) {
                        AndroidSurface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                        AndroidSurface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                        AndroidSurface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                    }
                    SensorManager.remapCoordinateSystem(rMat, axisX, axisY, remapped)
                    SensorManager.getOrientation(remapped, orient)
                    val deg = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).toFloat()
                    headingDeg = deg
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
        magSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val cardinal = when (headingDeg) {
        in 337.5f..360f, in 0f..22.5f -> "N"
        in 22.5f..67.5f -> "NE"
        in 67.5f..112.5f -> "E"
        in 112.5f..157.5f -> "SE"
        in 157.5f..202.5f -> "S"
        in 202.5f..247.5f -> "SW"
        in 247.5f..292.5f -> "W"
        else -> "NW"
    }
    val primary = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error
    val outline = MaterialTheme.colorScheme.outlineVariant

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Compass & Bubble Level", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
        if (!hasCompass) {
            Text(
                "This device doesn't report a magnetometer sensor, so live compass heading isn't available. Bubble level uses the accelerometer if present.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.5.dp),
            modifier = Modifier.size(220.dp),
        ) {
            Canvas(modifier = Modifier.size(220.dp).padding(18.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f
                drawCircle(color = outline, radius = radius, style = Stroke(3f))
                for (i in 0 until 36) {
                    val ang = Math.toRadians(i * 10.0)
                    val len = if (i % 9 == 0) 18f else if (i % 3 == 0) 12f else 6f
                    val sx = center.x + (radius - len) * sin(ang).toFloat()
                    val sy = center.y - (radius - len) * cos(ang).toFloat()
                    val ex = center.x + radius * sin(ang).toFloat()
                    val ey = center.y - radius * cos(ang).toFloat()
                    drawLine(if (i == 0) error else outline, Offset(sx, sy), Offset(ex, ey), strokeWidth = if (i % 9 == 0) 4f else 2f)
                }
                rotate(degrees = -headingDeg, pivot = center) {
                    val north = Path().apply {
                        moveTo(center.x, center.y - radius + 24f)
                        lineTo(center.x - 14f, center.y)
                        lineTo(center.x + 14f, center.y)
                        close()
                    }
                    val south = Path().apply {
                        moveTo(center.x, center.y + radius - 24f)
                        lineTo(center.x - 14f, center.y)
                        lineTo(center.x + 14f, center.y)
                        close()
                    }
                    drawPath(north, error)
                    drawPath(south, primary.copy(alpha = 0.7f))
                }
                drawCircle(color = Color.White, radius = 8f, center = center)
            }
        }
        Text("${headingDeg.toInt()}° $cardinal", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = primary)

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Surface Bubble Level", style = MaterialTheme.typography.titleSmall)
                Canvas(modifier = Modifier.size(110.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension / 2f
                    drawCircle(outline, r, style = Stroke(3f))
                    drawCircle(outline, r * 0.35f, style = Stroke(2f))
                    val bx = c.x - tiltX * (r * 0.65f)
                    val by = c.y + tiltY * (r * 0.65f)
                    val isFlat = abs(tiltX) < 0.08f && abs(tiltY) < 0.08f
                    drawCircle(if (isFlat) Color(0xFF10B981) else primary, radius = 14f, center = Offset(bx, by))
                }
                val isFlat = abs(tiltX) < 0.08f && abs(tiltY) < 0.08f
                Text(
                    if (isFlat) "Perfectly Level!" else "Tilt X: ${(tiltX * 90).toInt()}° • Y: ${(tiltY * 90).toInt()}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isFlat) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// =====================================================================
// 2. Flashlight & SOS Light (Real CameraManager Torch + Screen Fallback)
// =====================================================================

@Composable
fun FlashlightTool() {
    val context = LocalContext.current
    val cameraManager = remember { context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager }
    val torchCameraId = remember(cameraManager) {
        runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
    var torchOn by remember { mutableStateOf(false) }
    var sosMode by remember { mutableStateOf(false) }
    var screenLight by remember { mutableStateOf(false) }

    fun setTorch(on: Boolean) {
        if (torchCameraId != null && cameraManager != null) {
            runCatching { cameraManager.setTorchMode(torchCameraId, on) }
        }
    }

    LaunchedEffect(sosMode) {
        if (sosMode) {
            val pattern = listOf(180L, 180L, 180L, 180L, 180L, 420L, 520L, 180L, 520L, 180L, 520L, 420L, 180L, 180L, 180L, 180L, 180L, 900L)
            while (sosMode) {
                for (i in pattern.indices) {
                    val on = i % 2 == 0
                    torchOn = on
                    setTorch(on)
                    delay(pattern[i])
                    if (!sosMode) break
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            sosMode = false
            setTorch(false)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Flashlight & SOS Light", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
        Surface(
            shape = CircleShape,
            color = if (torchOn || screenLight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.size(160.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (torchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                    contentDescription = "Flashlight state",
                    tint = if (torchOn || screenLight) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(64.dp),
                )
            }
        }
        Text(
            text = when {
                torchCameraId == null -> "No rear camera flash detected — use Screen White Light below."
                sosMode -> "SOS Morse signal blinking…"
                torchOn -> "Flashlight is ON"
                else -> "Flashlight is OFF"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    sosMode = false
                    val next = !torchOn
                    torchOn = next
                    setTorch(next)
                },
                enabled = torchCameraId != null,
                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("flashlight_toggle_button"),
            ) {
                Text(if (torchOn) "Turn OFF" else "Turn ON")
            }
            OutlinedButton(
                onClick = {
                    val next = !sosMode
                    sosMode = next
                    if (!next) {
                        torchOn = false
                        setTorch(false)
                    }
                },
                enabled = torchCameraId != null,
                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("flashlight_sos_button"),
            ) {
                Text(if (sosMode) "Stop SOS" else "SOS Blink")
            }
        }
        OutlinedButton(
            onClick = { screenLight = !screenLight },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(if (screenLight) "Close White Screen Light" else "Use Bright White Screen Light")
        }
        if (screenLight) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text("Screen Light Active", color = Color.DarkGray, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// =====================================================================
// 3. Decision Spinner, Coin Toss & Dice Roller
// =====================================================================

@Composable
fun DecisionToolsSuite() {
    var tab by remember { mutableIntStateOf(0) }
    var optionsText by remember { mutableStateOf("Math, Science, English, Break, Nepali") }
    var pickedWinner by remember { mutableStateOf<String?>(null) }
    val wheelAngle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    var coinSide by remember { mutableStateOf("Heads") }
    var dice1 by remember { mutableIntStateOf(1) }
    var dice2 by remember { mutableIntStateOf(6) }
    var twoDice by remember { mutableStateOf(false) }

    val options = remember(optionsText) {
        optionsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Yes", "No") }
    }
    val palette = listOf(Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF14B8A6))

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Decision Spinner, Coin & Dice", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Spin Wheel") })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Coin Toss") })
            FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Dice Roll") })
        }

        when (tab) {
            0 -> {
                OutlinedTextField(
                    value = optionsText,
                    onValueChange = { optionsText = it },
                    label = { Text("Options (comma separated)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(200.dp)) {
                        val sweep = 360f / options.size
                        rotate(wheelAngle.value) {
                            options.forEachIndexed { i, _ ->
                                drawArc(
                                    color = palette[i % palette.size],
                                    startAngle = i * sweep - 90f,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                )
                            }
                        }
                        // Top pointer triangle
                        val ptr = Path().apply {
                            moveTo(size.width / 2f, 22f)
                            lineTo(size.width / 2f - 14f, 0f)
                            lineTo(size.width / 2f + 14f, 0f)
                            close()
                        }
                        drawPath(ptr, Color.White)
                    }
                }
                pickedWinner?.let {
                    Text("Result: $it", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                }
                Button(
                    onClick = {
                        scope.launch {
                            val idx = Random.nextInt(options.size)
                            val sweep = 360f / options.size
                            val target = wheelAngle.value + 1080f + (360f - (idx * sweep + sweep / 2f))
                            wheelAngle.animateTo(target, tween(1400, easing = FastOutSlowInEasing))
                            pickedWinner = options[idx]
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("decision_spin_button"),
                ) { Text("Spin the Wheel") }
            }
            1 -> Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(
                        modifier = Modifier.size(120.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(coinSide, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    }
                    Button(
                        onClick = { coinSide = if (Random.nextBoolean()) "Heads" else "Tails" },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("decision_coin_button"),
                    ) { Text("Flip Coin") }
                }
            }
            else -> Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    FilterChip(selected = twoDice, onClick = { twoDice = !twoDice }, label = { Text(if (twoDice) "2 Dice Mode" else "1 Die Mode") })
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        DiceFace(dice1)
                        if (twoDice) DiceFace(dice2)
                    }
                    Text(
                        "Total: ${if (twoDice) dice1 + dice2 else dice1}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Button(
                        onClick = {
                            dice1 = Random.nextInt(1, 7)
                            dice2 = Random.nextInt(1, 7)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("decision_dice_button"),
                    ) {
                        Icon(Icons.Filled.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Roll Dice")
                    }
                }
            }
        }
    }
}

@Composable
private fun DiceFace(value: Int) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(84.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(value.toString(), style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        }
    }
}

// =====================================================================
// 4. Breathing & Relax Timer (4-7-8 & Box 4-4-4-4)
// =====================================================================

@Composable
fun BreathingTimerTool() {
    var mode by remember { mutableIntStateOf(0) } // 0 = 4-7-8, 1 = Box
    var running by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf("Ready") }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var cycles by remember { mutableIntStateOf(0) }
    val ringScale = remember { Animatable(0.55f) }

    LaunchedEffect(running, mode) {
        if (!running) {
            phase = "Ready"
            secondsLeft = 0
            ringScale.snapTo(0.55f)
            return@LaunchedEffect
        }
        val phases = if (mode == 0) {
            listOf(Triple("Inhale", 4, 1f), Triple("Hold", 7, 1f), Triple("Exhale", 8, 0.45f))
        } else {
            listOf(Triple("Inhale", 4, 1f), Triple("Hold", 4, 1f), Triple("Exhale", 4, 0.45f), Triple("Hold", 4, 0.45f))
        }
        while (running) {
            for ((label, dur, targetScale) in phases) {
                phase = label
                launch { ringScale.animateTo(targetScale, tween(dur * 1000, easing = FastOutSlowInEasing)) }
                for (s in dur downTo 1) {
                    secondsLeft = s
                    delay(1000L)
                    if (!running) break
                }
                if (!running) break
            }
            if (running) cycles++
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Breathing & Relax Timer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0; running = false; cycles = 0 }, label = { Text("4-7-8 Calm") })
            FilterChip(selected = mode == 1, onClick = { mode = 1; running = false; cycles = 0 }, label = { Text("Box 4-4-4-4") })
        }
        Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(210.dp)) {
                drawCircle(primary.copy(alpha = 0.16f), radius = (size.minDimension / 2f) * ringScale.value)
                drawCircle(primary.copy(alpha = 0.45f), radius = (size.minDimension / 2f) * ringScale.value * 0.72f)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(phase, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = primary)
                if (running) Text("${secondsLeft}s", style = MaterialTheme.typography.headlineMedium)
            }
        }
        Text("Completed Cycles: $cycles", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = { running = !running },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("breathing_toggle_button"),
        ) { Text(if (running) "Pause Session" else "Start Breathing") }
    }
}

// =====================================================================
// 5. Typing Speed Test (English & Nepali Practice)
// =====================================================================

@Composable
fun TypingSpeedTestTool() {
    val samples = remember {
        listOf(
            "Consistent daily practice builds clarity, confidence, and speed in every skill you learn.",
            "Nepal is home to towering Himalayan peaks, rich cultural traditions, and vibrant communities.",
            "सफलता एकै दिनमा आउँदैन, तर हरेक दिनको सानो प्रयासले ठूलो लक्ष्यमा पुर्‍याउँछ।",
        )
    }
    var idx by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var startMs by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    val target = samples[idx]
    val isDone = typed.length >= target.length && startMs > 0L

    LaunchedEffect(startMs, isDone) {
        if (startMs > 0L && !isDone) {
            while (!isDone) {
                elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(1)
                delay(500L)
            }
        }
    }

    val correctChars = typed.indices.count { i -> i < target.length && typed[i] == target[i] }
    val accuracy = if (typed.isEmpty()) 100 else (correctChars * 100 / typed.length)
    val words = typed.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    val wpm = if (elapsedSec <= 0) 0 else (words * 60 / elapsedSec)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Typing Speed Test", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("English 1", "English 2", "नेपाली").forEachIndexed { i, label ->
                FilterChip(
                    selected = idx == i,
                    onClick = { idx = i; typed = ""; startMs = 0L; elapsedSec = 0 },
                    label = { Text(label) },
                )
            }
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(target, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
        }
        OutlinedTextField(
            value = typed,
            onValueChange = {
                if (startMs == 0L && it.isNotEmpty()) startMs = System.currentTimeMillis()
                typed = it
            },
            label = { Text("Start typing here…") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("typing_input"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Speed: $wpm WPM", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            Text("Accuracy: $accuracy%", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Text("Time: ${elapsedSec}s", style = MaterialTheme.typography.bodyMedium)
        }
        if (isDone) {
            Text("Completed! Final speed: $wpm WPM with $accuracy% accuracy.", color = Color(0xFF10B981), style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
            onClick = { typed = ""; startMs = 0L; elapsedSec = 0 },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Restart Test")
        }
    }
}
