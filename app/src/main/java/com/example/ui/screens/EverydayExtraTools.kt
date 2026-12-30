package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun copyQuickText(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

private fun gcdLong(a: Long, b: Long): Long {
    var x = abs(a)
    var y = abs(b)
    while (y != 0L) {
        val t = x % y
        x = y
        y = t
    }
    return if (x == 0L) 1L else x
}

private fun colorToHex(c: Color): String {
    val r = (c.red * 255f).roundToInt().coerceIn(0, 255)
    val g = (c.green * 255f).roundToInt().coerceIn(0, 255)
    val b = (c.blue * 255f).roundToInt().coerceIn(0, 255)
    return String.format(Locale.US, "#%02X%02X%02X", r, g, b)
}

private fun rgbToHsl(rInt: Int, gInt: Int, bInt: Int): Triple<Int, Int, Int> {
    val r = rInt / 255f
    val g = gInt / 255f
    val b = bInt / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val l = (max + min) / 2f
    val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
    val h = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return Triple(h.roundToInt(), (s * 100f).roundToInt(), (l * 100f).roundToInt())
}

// 1. Color Picker & Palette Studio
@Composable
fun ColorStudioTool() {
    val context = LocalContext.current
    var red by remember { mutableFloatStateOf(37f) }
    var green by remember { mutableFloatStateOf(99f) }
    var blue by remember { mutableFloatStateOf(235f) }

    val r = red.roundToInt().coerceIn(0, 255)
    val g = green.roundToInt().coerceIn(0, 255)
    val b = blue.roundToInt().coerceIn(0, 255)
    val color = Color(r, g, b)
    val hex = colorToHex(color)
    val (h, s, l) = rgbToHsl(r, g, b)
    val rgbText = "rgb($r, $g, $b)"
    val hslText = "hsl($h, $s%, $l%)"

    val palette = remember(r, g, b) {
        val base = android.graphics.Color.HSVToColor(FloatArray(3).also { android.graphics.Color.RGBToHSV(r, g, b, it) })
        fun shiftHue(delta: Float): Color {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(base, hsv)
            hsv[0] = (hsv[0] + delta + 360f) % 360f
            return Color(android.graphics.Color.HSVToColor(hsv))
        }
        fun shade(factor: Float): Color = Color(
            (r * factor).roundToInt().coerceIn(0, 255),
            (g * factor).roundToInt().coerceIn(0, 255),
            (b * factor).roundToInt().coerceIn(0, 255),
        )
        listOf(
            "Base" to color,
            "Complement" to shiftHue(180f),
            "Analog -" to shiftHue(-30f),
            "Analog +" to shiftHue(30f),
            "Triad 1" to shiftHue(120f),
            "Triad 2" to shiftHue(240f),
            "Dark" to shade(0.6f),
            "Deep" to shade(0.35f),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Color Picker & Palette Studio", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Text("Mix RGB colors, copy HEX/RGB/HSL values, and grab matching harmonies offline.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Surface(
            shape = MaterialTheme.shapes.large,
            color = color,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth().height(110.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                val fg = if (lum > 150f) Color.Black else Color.White
                Text(hex, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold), color = fg)
            }
        }

        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Red: $r", style = MaterialTheme.typography.labelLarge, color = Color(0xFFEF4444))
                Slider(value = red, onValueChange = { red = it }, valueRange = 0f..255f)
                Text("Green: $g", style = MaterialTheme.typography.labelLarge, color = Color(0xFF22C55E))
                Slider(value = green, onValueChange = { green = it }, valueRange = 0f..255f)
                Text("Blue: $b", style = MaterialTheme.typography.labelLarge, color = Color(0xFF3B82F6))
                Slider(value = blue, onValueChange = { blue = it }, valueRange = 0f..255f)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("HEX" to hex, "RGB" to rgbText, "HSL" to hslText).forEach { (label, valText) ->
                OutlinedButton(
                    onClick = { copyQuickText(context, label, valText) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }

        Text("Harmonies & Shades (tap to copy)", style = MaterialTheme.typography.titleMedium)
        palette.chunked(4).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { (name, swatch) ->
                    val swatchHex = colorToHex(swatch)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { copyQuickText(context, name, swatchHex) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(swatch),
                        )
                        Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        Text(swatchHex, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
    }
}

// 2. Aspect Ratio & Resolution Calculator
@Composable
fun AspectRatioTool() {
    var widthText by remember { mutableStateOf("1920") }
    var heightText by remember { mutableStateOf("1080") }
    var targetWidthText by remember { mutableStateOf("1280") }

    val w = widthText.toLongOrNull()?.takeIf { it > 0 } ?: 1920L
    val h = heightText.toLongOrNull()?.takeIf { it > 0 } ?: 1080L
    val divisor = gcdLong(w, h)
    val ratioW = w / divisor
    val ratioH = h / divisor
    val targetW = targetWidthText.toLongOrNull()?.takeIf { it > 0 } ?: w
    val scaledH = ((targetW.toDouble() * h.toDouble()) / w.toDouble()).roundToInt()
    val megaPixels = (w.toDouble() * h.toDouble()) / 1_000_000.0

    val presets = listOf(
        "16:9 HD" to (1920 to 1080),
        "9:16 Reel" to (1080 to 1920),
        "1:1 Post" to (1080 to 1080),
        "4:5 IG" to (1080 to 1350),
        "4:3 Tab" to (1600 to 1200),
        "21:9 Wide" to (2560 to 1080),
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Aspect Ratio & Resolution", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Text("Simplify screen/photo ratios and scale dimensions without distortion.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (label, pair) ->
                FilterChip(
                    selected = w == pair.first.toLong() && h == pair.second.toLong(),
                    onClick = {
                        widthText = pair.first.toString()
                        heightText = pair.second.toString()
                    },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = widthText,
                onValueChange = { widthText = it.filter(Char::isDigit) },
                label = { Text("Width (px)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it.filter(Char::isDigit) },
                label = { Text("Height (px)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Simplified Ratio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("$ratioW : $ratioH", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                Text(String.format(Locale.US, "Decimal: %.3f • %.2f MP", w.toDouble() / h.toDouble(), megaPixels), style = MaterialTheme.typography.bodySmall)
            }
        }

        OutlinedTextField(
            value = targetWidthText,
            onValueChange = { targetWidthText = it.filter(Char::isDigit) },
            label = { Text("Scale to New Width (px)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Scaled Output: $targetW × $scaledH px",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

// 3. Number System / Base Converter (Binary, Octal, Decimal, Hex)
@Composable
fun BaseConverterTool() {
    val context = LocalContext.current
    var selectedBase by remember { mutableIntStateOf(10) }
    var inputValue by remember { mutableStateOf("255") }

    val parsed = remember(inputValue, selectedBase) {
        val clean = inputValue.trim().uppercase(Locale.US)
        if (clean.isEmpty()) null
        else runCatching { BigInteger(clean, selectedBase) }.getOrNull()
    }

    val bases = listOf(10 to "DEC", 2 to "BIN", 8 to "OCT", 16 to "HEX")

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Number System Converter", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Text("Instant Decimal ↔ Binary ↔ Octal ↔ Hexadecimal conversion for CS & SEE exams.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bases.forEach { (base, label) ->
                FilterChip(
                    selected = selectedBase == base,
                    onClick = {
                        val current = parsed
                        selectedBase = base
                        if (current != null) inputValue = current.toString(base).uppercase(Locale.US)
                    },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        OutlinedTextField(
            value = inputValue,
            onValueChange = { inputValue = it.uppercase(Locale.US) },
            label = { Text("Enter Base-$selectedBase value") },
            singleLine = true,
            isError = inputValue.isNotBlank() && parsed == null,
            supportingText = {
                if (inputValue.isNotBlank() && parsed == null) Text("Invalid digits for base $selectedBase")
            },
            modifier = Modifier.fillMaxWidth().testTag("base_converter_input"),
        )

        if (parsed != null) {
            bases.forEach { (base, label) ->
                val out = parsed.toString(base).uppercase(Locale.US)
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("$label ($base)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(72.dp))
                        Text(out, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        IconButton(onClick = { copyQuickText(context, label, out) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label")
                        }
                    }
                }
            }
            val bitLen = parsed.abs().bitLength().coerceAtLeast(1)
            val ascii = if (parsed >= BigInteger.valueOf(32) && parsed <= BigInteger.valueOf(126)) "'${parsed.toInt().toChar()}'" else "Non-printable"
            Text("Bits needed: $bitLen • ASCII character: $ascii", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// 4. Roman Numeral Converter
private val ROMAN_MAP = listOf(
    1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
    100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
    10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
)

private fun intToRoman(num: Int): String {
    if (num !in 1..3999) return "Out of range (1–3999)"
    var rem = num
    val sb = StringBuilder()
    for ((v, s) in ROMAN_MAP) {
        while (rem >= v) {
            sb.append(s)
            rem -= v
        }
    }
    return sb.toString()
}

private fun romanToInt(raw: String): Int? {
    val map = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
    val s = raw.trim().uppercase(Locale.US)
    if (s.isEmpty() || s.any { it !in map }) return null
    var total = 0
    for (i in s.indices) {
        val v = map.getValue(s[i])
        val next = if (i + 1 < s.length) map.getValue(s[i + 1]) else 0
        total += if (v < next) -v else v
    }
    return total.takeIf { it in 1..3999 }
}

@Composable
fun RomanNumeralTool() {
    val context = LocalContext.current
    var mode by remember { mutableIntStateOf(0) } // 0 = Num -> Roman, 1 = Roman -> Num
    var input by remember { mutableStateOf("2026") }

    val result = if (mode == 0) {
        val n = input.toIntOrNull()
        if (n != null) intToRoman(n) else "Enter 1–3999"
    } else {
        romanToInt(input)?.toString() ?: "Enter valid Roman (I–MMMCMXCIX)"
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Roman Numeral Converter", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0; input = "2026" }, label = { Text("Number → Roman") }, modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = mode == 1, onClick = { mode = 1; input = "MMXXVI" }, label = { Text("Roman → Number") }, modifier = Modifier.heightIn(min = 48.dp))
        }
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text(if (mode == 0) "Decimal Number (1–3999)" else "Roman Numeral") },
            keyboardOptions = KeyboardOptions(keyboardType = if (mode == 0) KeyboardType.Number else KeyboardType.Text),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(result, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                IconButton(onClick = { copyQuickText(context, "Result", result) }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy result")
                }
            }
        }
        Text("Quick Reference: I=1 • V=5 • X=10 • L=50 • C=100 • D=500 • M=1000", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// 5. JSON Formatter, Validator & Minifier
@Composable
fun JsonFormatterTool() {
    val context = LocalContext.current
    var input by remember { mutableStateOf("""{"app":"Evernia","creator":"Samir Kumal","tools":65}""") }
    var output by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun process(indent: Int?) {
        val raw = input.trim()
        if (raw.isEmpty()) {
            errorMsg = "Paste JSON first."
            output = ""
            return
        }
        runCatching {
            val formatted = when {
                raw.startsWith("{") -> {
                    val obj = JSONObject(raw)
                    if (indent != null) obj.toString(indent) else obj.toString()
                }
                raw.startsWith("[") -> {
                    val arr = JSONArray(raw)
                    if (indent != null) arr.toString(indent) else arr.toString()
                }
                else -> throw IllegalArgumentException("JSON must start with { or [")
            }
            output = formatted
            errorMsg = null
        }.onFailure { err ->
            errorMsg = err.localizedMessage ?: "Invalid JSON syntax"
            output = ""
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("JSON Formatter & Validator", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("Input JSON") },
            minLines = 5,
            maxLines = 9,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { process(2) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Format (2)") }
            OutlinedButton(onClick = { process(null) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Minify") }
            OutlinedButton(onClick = { process(4) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("4 Spaces") }
        }
        errorMsg?.let {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text("Invalid JSON: $it", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
        }
        if (output.isNotEmpty()) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Valid JSON ✓", style = MaterialTheme.typography.labelLarge, color = Color(0xFF16A34A))
                        IconButton(onClick = { copyQuickText(context, "JSON", output) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy JSON")
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        Text(output, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                    }
                }
            }
        }
    }
}

// 6. Text Compare / Diff Checker
@Composable
fun TextDiffTool() {
    var textA by remember { mutableStateOf("Evernia is fast\nKumal AI answers clearly\nOld line here") }
    var textB by remember { mutableStateOf("Evernia is fast\nKumal AI shows tables & diagrams\nNew line added") }

    val linesA = remember(textA) { textA.lines() }
    val linesB = remember(textB) { textB.lines() }
    val maxLines = maxOf(linesA.size, linesB.size)

    val diffCount = remember(linesA, linesB) {
        (0 until maxLines).count { i -> linesA.getOrNull(i) != linesB.getOrNull(i) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Text Compare & Diff Checker", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        OutlinedTextField(value = textA, onValueChange = { textA = it }, label = { Text("Original Text (A)") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = textB, onValueChange = { textB = it }, label = { Text("Modified Text (B)") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())

        Text(
            text = if (diffCount == 0) "Identical! No differences found." else "$diffCount changed line(s) detected",
            style = MaterialTheme.typography.labelLarge,
            color = if (diffCount == 0) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary,
        )

        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until maxLines) {
                    val a = linesA.getOrNull(i)
                    val b = linesB.getOrNull(i)
                    if (a == b) {
                        Text("  ${i + 1}: ${a.orEmpty()}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        if (a != null) {
                            Box(modifier = Modifier.fillMaxWidth().background(Color(0xFFEF4444).copy(alpha = 0.16f)).padding(4.dp)) {
                                Text("− ${i + 1}: $a", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily), color = Color(0xFFEF4444))
                            }
                        }
                        if (b != null) {
                            Box(modifier = Modifier.fillMaxWidth().background(Color(0xFF22C55E).copy(alpha = 0.16f)).padding(4.dp)) {
                                Text("+ ${i + 1}: $b", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily), color = Color(0xFF16A34A))
                            }
                        }
                    }
                }
            }
        }
    }
}

// 7. Smart Shopping Unit Price Comparator
private data class PricePack(val name: String, val price: String, val qty: String)

@Composable
fun UnitPriceCompareTool() {
    val packs = remember {
        mutableStateListOf(
            PricePack("Pack A", "220", "500"),
            PricePack("Pack B", "410", "1000"),
        )
    }

    val computed = packs.mapIndexed { idx, p ->
        val pr = p.price.toDoubleOrNull()?.takeIf { it > 0 }
        val qt = p.qty.toDoubleOrNull()?.takeIf { it > 0 }
        val perUnit = if (pr != null && qt != null) pr / qt else null
        Triple(idx, p, perUnit)
    }
    val bestIdx = computed.filter { it.third != null }.minByOrNull { it.third!! }?.first

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Best Value Price Comparator", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Text("Compare 2–4 packs by price and weight/qty (g, ml, pcs) to find the cheapest deal.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        computed.forEach { (idx, pack, perUnit) ->
            val isBest = idx == bestIdx && computed.count { it.third != null } >= 2
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (isBest) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer,
                border = if (isBest) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isBest) "${pack.name}  •  BEST VALUE ★" else pack.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = if (isBest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        if (packs.size > 2) {
                            IconButton(onClick = { packs.removeAt(idx) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove pack")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pack.price,
                            onValueChange = { packs[idx] = pack.copy(price = it.filter { c -> c.isDigit() || c == '.' }) },
                            label = { Text("Price (Rs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = pack.qty,
                            onValueChange = { packs[idx] = pack.copy(qty = it.filter { c -> c.isDigit() || c == '.' }) },
                            label = { Text("Qty (g/ml/pcs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (perUnit != null) {
                        Text(String.format(Locale.US, "Rs %.3f per unit • Rs %.2f per 100 units", perUnit, perUnit * 100), style = MaterialTheme.typography.bodySmall, color = if (isBest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (packs.size < 4) {
            OutlinedButton(
                onClick = { packs.add(PricePack("Pack ${('A' + packs.size)}", "", "")) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Pack to Compare")
            }
        }
    }
}

// 8. World Time Zone & Meeting Converter
@Composable
fun TimeZoneMeetingTool() {
    var baseHour by remember { mutableFloatStateOf(12f) }
    var baseMinute by remember { mutableFloatStateOf(0f) }
    var baseZoneId by remember { mutableStateOf("Asia/Kathmandu") }

    val zones = remember {
        listOf(
            "Nepal (NPT)" to "Asia/Kathmandu",
            "India (IST)" to "Asia/Kolkata",
            "UTC / GMT" to "UTC",
            "UK (London)" to "Europe/London",
            "Dubai (GST)" to "Asia/Dubai",
            "Germany (CET)" to "Europe/Berlin",
            "Japan (JST)" to "Asia/Tokyo",
            "Australia (SYD)" to "Australia/Sydney",
            "USA (New York)" to "America/New_York",
            "USA (LA)" to "America/Los_Angeles",
        )
    }

    val fmt = remember { DateTimeFormatter.ofPattern("hh:mm a • EEE", Locale.US) }
    val baseZdt = remember(baseHour, baseMinute, baseZoneId) {
        val h = baseHour.roundToInt().coerceIn(0, 23)
        val m = ((baseMinute.roundToInt() / 15) * 15).coerceIn(0, 45)
        ZonedDateTime.of(LocalDate.now(), LocalTime.of(h, m), ZoneId.of(baseZoneId))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Time Zone Meeting Converter", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            zones.take(5).forEach { (label, id) ->
                FilterChip(
                    selected = baseZoneId == id,
                    onClick = { baseZoneId = id },
                    label = { Text(label.substringBefore(" ")) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Selected Time: ${baseZdt.format(fmt)}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                Text("Hour: ${baseHour.roundToInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = baseHour, onValueChange = { baseHour = it }, valueRange = 0f..23f)
                Text("Minute: ${((baseMinute.roundToInt() / 15) * 15).coerceIn(0, 45)}", style = MaterialTheme.typography.labelMedium)
                Slider(value = baseMinute, onValueChange = { baseMinute = it }, valueRange = 0f..45f)
            }
        }
        zones.forEach { (label, id) ->
            val converted = baseZdt.withZoneSameInstant(ZoneId.of(id))
            Surface(shape = MaterialTheme.shapes.medium, color = if (id == baseZoneId) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(converted.format(fmt), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
