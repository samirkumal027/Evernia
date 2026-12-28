package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private enum class GraphFunctionType(val label: String, val formulaHint: String) {
    QUADRATIC("Parabola", "y = a x² + b x + c"),
    LINEAR("Line", "y = m x + c"),
    CUBIC("Cubic", "y = a x³ + b x² + c x + d"),
    SINE("Sine", "y = a · sin(b x) + c"),
    COSINE("Cosine", "y = a · cos(b x) + c"),
    EXPONENTIAL("Exponential", "y = a · bˣ"),
}

private fun fmt(v: Double): String {
    val clean = if (abs(v) < 1e-6) 0.0 else v
    return if (abs(clean - clean.toInt()) < 1e-4) clean.toInt().toString() else String.format(Locale.US, "%.2f", clean)
}

@Composable
fun GraphLabTool() {
    var tab by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text("Graph Plotter") },
                modifier = Modifier.testTag("graph_lab_tab_plot"),
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text("Instant Solvers") },
                modifier = Modifier.testTag("graph_lab_tab_solver"),
            )
        }

        if (tab == 0) {
            InteractiveGraphPlotter()
        } else {
            InstantFormulaSolverTab()
        }
    }
}

@Composable
private fun InteractiveGraphPlotter() {
    var fnType by remember { mutableStateOf(GraphFunctionType.QUADRATIC) }
    var a by remember { mutableFloatStateOf(1f) }
    var b by remember { mutableFloatStateOf(0f) }
    var c by remember { mutableFloatStateOf(-1f) }
    var d by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(6f) } // half-range on X and Y axes

    val eval: (Double) -> Double = { x ->
        when (fnType) {
            GraphFunctionType.QUADRATIC -> a * x * x + b * x + c
            GraphFunctionType.LINEAR -> a * x + c
            GraphFunctionType.CUBIC -> a * x * x * x + b * x * x + c * x + d
            GraphFunctionType.SINE -> a * sin(b * x) + c
            GraphFunctionType.COSINE -> a * cos(b * x) + c
            GraphFunctionType.EXPONENTIAL -> a * (b.coerceIn(0.2f, 4f)).toDouble().pow(x)
        }
    }

    val liveEquation = when (fnType) {
        GraphFunctionType.QUADRATIC -> "y = ${fmt(a.toDouble())}x² + ${fmt(b.toDouble())}x + ${fmt(c.toDouble())}"
        GraphFunctionType.LINEAR -> "y = ${fmt(a.toDouble())}x + ${fmt(c.toDouble())}"
        GraphFunctionType.CUBIC -> "y = ${fmt(a.toDouble())}x³ + ${fmt(b.toDouble())}x² + ${fmt(c.toDouble())}x + ${fmt(d.toDouble())}"
        GraphFunctionType.SINE -> "y = ${fmt(a.toDouble())}·sin(${fmt(b.toDouble())}x) + ${fmt(c.toDouble())}"
        GraphFunctionType.COSINE -> "y = ${fmt(a.toDouble())}·cos(${fmt(b.toDouble())}x) + ${fmt(c.toDouble())}"
        GraphFunctionType.EXPONENTIAL -> "y = ${fmt(a.toDouble())}·(${fmt(b.coerceIn(0.2f, 4f).toDouble())})ˣ"
    }

    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val axisColor = MaterialTheme.colorScheme.onSurface
    val curveColor = MaterialTheme.colorScheme.primary
    val vertexColor = Color(0xFFE11D48)
    val rootColor = Color(0xFF0D9488)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GraphFunctionType.entries.forEach { t ->
                FilterChip(
                    selected = fnType == t,
                    onClick = {
                        fnType = t
                        when (t) {
                            GraphFunctionType.SINE, GraphFunctionType.COSINE -> { a = 2f; b = 1f; c = 0f; d = 0f }
                            GraphFunctionType.EXPONENTIAL -> { a = 1f; b = 2f; c = 0f; d = 0f }
                            GraphFunctionType.LINEAR -> { a = 1f; b = 0f; c = 1f; d = 0f }
                            GraphFunctionType.CUBIC -> { a = 0.3f; b = 0f; c = -2f; d = 0f }
                            GraphFunctionType.QUADRATIC -> { a = 1f; b = 0f; c = -1f; d = 0f }
                        }
                    },
                    label = { Text(t.label) },
                )
            }
        }

        // Live Equation Header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = liveEquation,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = fnType.formulaHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                )
            }
        }

        // Interactive Coordinate Plane Canvas
        Surface(
            shape = MaterialTheme.shapes.large,
            border = everniaCardBorder(1.dp),
            color = surfaceBg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .padding(6.dp)
                    .testTag("graph_lab_canvas"),
            ) {
                val w = size.width
                val h = size.height
                val half = zoom.toDouble()
                fun toScreenX(x: Double): Float = ((x + half) / (2.0 * half) * w).toFloat()
                fun toScreenY(y: Double): Float = ((half - y) / (2.0 * half) * h).toFloat()

                val step = if (half <= 7) 1 else if (half <= 12) 2 else 4
                val textPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    textSize = 10.sp.toPx()
                    color = labelColor
                }

                // Grid lines & ticks
                var g = -half.toInt()
                while (g <= half.toInt()) {
                    if (g % step == 0) {
                        val sx = toScreenX(g.toDouble())
                        val sy = toScreenY(g.toDouble())
                        drawLine(gridColor, Offset(sx, 0f), Offset(sx, h), strokeWidth = 1f)
                        drawLine(gridColor, Offset(0f, sy), Offset(w, sy), strokeWidth = 1f)
                        if (g != 0) {
                            drawContext.canvas.nativeCanvas.drawText(g.toString(), sx + 2f, toScreenY(0.0) + 12.sp.toPx(), textPaint)
                            drawContext.canvas.nativeCanvas.drawText(g.toString(), toScreenX(0.0) + 4f, sy + 4f, textPaint)
                        }
                    }
                    g++
                }

                // Axes
                val originX = toScreenX(0.0)
                val originY = toScreenY(0.0)
                drawLine(axisColor, Offset(0f, originY), Offset(w, originY), strokeWidth = 2.4f)
                drawLine(axisColor, Offset(originX, 0f), Offset(originX, h), strokeWidth = 2.4f)

                // Plot curve
                val path = Path()
                var started = false
                val samples = 240
                for (i in 0..samples) {
                    val x = -half + (2.0 * half * i / samples)
                    val y = eval(x)
                    if (!y.isFinite() || abs(y) > half * 4.0) {
                        started = false
                        continue
                    }
                    val sx = toScreenX(x)
                    val sy = toScreenY(y)
                    if (!started) {
                        path.moveTo(sx, sy)
                        started = true
                    } else {
                        path.lineTo(sx, sy)
                    }
                }
                drawPath(path, color = curveColor, style = Stroke(width = 3.6f, cap = StrokeCap.Round))

                // Y-intercept marker
                val y0 = eval(0.0)
                if (y0.isFinite() && abs(y0) <= half) {
                    drawCircle(color = rootColor, radius = 6.dp.toPx(), center = Offset(toScreenX(0.0), toScreenY(y0)))
                }

                // Quadratic vertex & real roots markers
                if (fnType == GraphFunctionType.QUADRATIC && abs(a) > 1e-4f) {
                    val vx = -b.toDouble() / (2.0 * a.toDouble())
                    val vy = eval(vx)
                    if (abs(vx) <= half && abs(vy) <= half) {
                        drawCircle(color = vertexColor, radius = 7.dp.toPx(), center = Offset(toScreenX(vx), toScreenY(vy)))
                    }
                    val disc = b.toDouble() * b - 4.0 * a * c
                    if (disc >= 0) {
                        val r1 = (-b - sqrt(disc)) / (2.0 * a)
                        val r2 = (-b + sqrt(disc)) / (2.0 * a)
                        listOf(r1, r2).forEach { r ->
                            if (abs(r) <= half) {
                                drawCircle(color = rootColor, radius = 6.dp.toPx(), center = Offset(toScreenX(r), originY))
                            }
                        }
                    }
                }
            }
        }

        // Key Math Properties Card
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Key Properties", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                val yInt = eval(0.0)
                Text("• y-intercept: (0, ${fmt(yInt)})", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                if (fnType == GraphFunctionType.QUADRATIC) {
                    if (abs(a) < 1e-4f) {
                        Text("• Linear (a = 0)", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val disc = b.toDouble() * b - 4.0 * a * c
                        val vx = -b.toDouble() / (2.0 * a)
                        val vy = eval(vx)
                        Text("• Vertex: (${fmt(vx)}, ${fmt(vy)})  |  Opens: ${if (a > 0) "Upward ∪" else "Downward ∩"}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                        Text("• Discriminant Δ = b² − 4ac = ${fmt(disc)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                        val rootsText = when {
                            disc > 0 -> "x₁ = ${fmt((-b - sqrt(disc)) / (2 * a))}, x₂ = ${fmt((-b + sqrt(disc)) / (2 * a))}"
                            abs(disc) < 1e-5 -> "Double root x = ${fmt(-b / (2.0 * a))}"
                            else -> "No real roots (complex)"
                        }
                        Text("• Roots: $rootsText", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                    }
                } else if (fnType == GraphFunctionType.LINEAR) {
                    Text("• Slope m = ${fmt(a.toDouble())}  |  x-intercept: ${if (abs(a) > 1e-4f) "(${fmt((-c / a).toDouble())}, 0)" else "None"}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                }
            }
        }

        // Sliders
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ParamSlider(if (fnType == GraphFunctionType.LINEAR) "Slope m" else "a", a, -5f..5f) { a = it }
                if (fnType != GraphFunctionType.LINEAR) {
                    ParamSlider(
                        if (fnType == GraphFunctionType.EXPONENTIAL) "Base b" else "b",
                        if (fnType == GraphFunctionType.EXPONENTIAL) b.coerceIn(0.2f, 4f) else b,
                        if (fnType == GraphFunctionType.EXPONENTIAL) 0.2f..4f else -5f..5f,
                    ) { b = it }
                }
                if (fnType != GraphFunctionType.EXPONENTIAL) {
                    ParamSlider("c", c, -6f..6f) { c = it }
                }
                if (fnType == GraphFunctionType.CUBIC) {
                    ParamSlider("d", d, -6f..6f) { d = it }
                }
                ParamSlider("Zoom ±", zoom, 3f..16f) { zoom = it }
            }
        }
    }
}

@Composable
private fun ParamSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(fmt(value.toDouble()), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily), color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun InstantFormulaSolverTab() {
    var mode by remember { mutableIntStateOf(0) } // 0=CI, 1=Quadratic, 2=AS/GS Series

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Compound Interest") })
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Quadratic Solver") })
            FilterChip(selected = mode == 2, onClick = { mode = 2 }, label = { Text("AS / GS Series") })
        }

        when (mode) {
            0 -> CompoundInterestSolver()
            1 -> QuadraticInstantSolver()
            else -> SeriesInstantSolver()
        }
    }
}

@Composable
private fun CompoundInterestSolver() {
    var pStr by remember { mutableStateOf("10000") }
    var rStr by remember { mutableStateOf("10") }
    var tStr by remember { mutableStateOf("2") }
    var freq by remember { mutableIntStateOf(1) } // 1=Annual, 2=Half-Yearly, 4=Quarterly, 12=Monthly

    val p = pStr.toDoubleOrNull() ?: 0.0
    val r = rStr.toDoubleOrNull() ?: 0.0
    val t = tStr.toDoubleOrNull() ?: 0.0
    val amount = if (p > 0 && t >= 0) p * (1.0 + (r / (100.0 * freq))).pow(freq * t) else 0.0
    val ci = amount - p
    val si = (p * r * t) / 100.0

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Compound Interest & Amount (Copy Style)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(pStr, { pStr = it }, label = { Text("Principal P") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(rStr, { rStr = it }, label = { Text("Rate R (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(tStr, { tStr = it }, label = { Text("Time T (yr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "Annual", 2 to "Half-Yearly", 4 to "Quarterly", 12 to "Monthly").forEach { (f, lbl) ->
                    FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(lbl) })
                }
            }
            HorizontalDivider()
            val formulaText = when (freq) {
                1 -> "CA = P (1 + R / 100)ᵀ"
                2 -> "CA = P (1 + R / 200)²ᵀ"
                4 -> "CA = P (1 + R / 400)⁴ᵀ"
                else -> "CA = P (1 + R / 1200)¹²ᵀ"
            }
            Text(
                text = """
                Given:  P = ${fmt(p)},  R = ${fmt(r)}%,  T = ${fmt(t)} yr
                Formula: $formulaText
                Substitute: CA = ${fmt(p)} × (1 + ${fmt(r / freq)} / 100)^${fmt(freq * t)}
                Compound Amount (CA) = ${fmt(amount)}
                Compound Interest (CI) = CA − P = ${fmt(ci)}
                Simple Interest (SI) = PTR / 100 = ${fmt(si)}
                Difference (CI − SI) = ${fmt(ci - si)}
                """.trimIndent(),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun QuadraticInstantSolver() {
    var aStr by remember { mutableStateOf("1") }
    var bStr by remember { mutableStateOf("-5") }
    var cStr by remember { mutableStateOf("6") }
    val a = aStr.toDoubleOrNull() ?: 0.0
    val b = bStr.toDoubleOrNull() ?: 0.0
    val c = cStr.toDoubleOrNull() ?: 0.0
    val disc = b * b - 4 * a * c

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quadratic Equation: ax² + bx + c = 0", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(aStr, { aStr = it }, label = { Text("a") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(bStr, { bStr = it }, label = { Text("b") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(cStr, { cStr = it }, label = { Text("c") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            HorizontalDivider()
            val solText = if (abs(a) < 1e-9) {
                if (abs(b) < 1e-9) "Enter non-zero a or b." else "Linear equation: x = ${fmt(-c / b)}"
            } else {
                val base = "Δ = b² − 4ac = (${fmt(b)})² − 4(${fmt(a)})(${fmt(c)}) = ${fmt(disc)}\n"
                when {
                    disc > 0 -> {
                        val r1 = (-b + sqrt(disc)) / (2 * a)
                        val r2 = (-b - sqrt(disc)) / (2 * a)
                        base + "x = (−b ± √Δ) / 2a\nx₁ = ${fmt(r1)}   and   x₂ = ${fmt(r2)}\nVertex = (${fmt(-b / (2 * a))}, ${fmt(c - b * b / (4 * a))})"
                    }
                    abs(disc) < 1e-6 -> base + "Equal Real Roots: x = ${fmt(-b / (2 * a))}"
                    else -> {
                        val real = -b / (2 * a)
                        val imag = sqrt(-disc) / (2 * a)
                        base + "Complex Roots:\nx = ${fmt(real)} ± ${fmt(abs(imag))}i"
                    }
                }
            }
            Text(solText, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily, lineHeight = 22.sp))
        }
    }
}

@Composable
private fun SeriesInstantSolver() {
    var isGeom by remember { mutableStateOf(false) }
    var aStr by remember { mutableStateOf("2") }
    var drStr by remember { mutableStateOf("3") }
    var nStr by remember { mutableStateOf("10") }

    val a = aStr.toDoubleOrNull() ?: 0.0
    val dr = drStr.toDoubleOrNull() ?: 0.0
    val n = (nStr.toIntOrNull() ?: 0).coerceIn(0, 200)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !isGeom, onClick = { isGeom = false }, label = { Text("Arithmetic (AS)") })
                FilterChip(selected = isGeom, onClick = { isGeom = true }, label = { Text("Geometric (GS)") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(aStr, { aStr = it }, label = { Text("First a") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(drStr, { drStr = it }, label = { Text(if (isGeom) "Ratio r" else "Diff d") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(nStr, { nStr = it }, label = { Text("Terms n") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            }
            HorizontalDivider()
            val out = if (!isGeom) {
                val tn = a + (n - 1) * dr
                val sn = (n / 2.0) * (2 * a + (n - 1) * dr)
                "tₙ = a + (n − 1)d\nt$n = ${fmt(a)} + (${n - 1})(${fmt(dr)}) = ${fmt(tn)}\n\nSₙ = (n / 2)[2a + (n − 1)d]\nS$n = ${fmt(sn)}"
            } else {
                val tn = a * dr.pow(n - 1)
                val sn = if (abs(dr - 1.0) < 1e-6) a * n else a * (dr.pow(n) - 1.0) / (dr - 1.0)
                "tₙ = a · rⁿ⁻¹\nt$n = ${fmt(a)} · (${fmt(dr)})^${n - 1} = ${fmt(tn)}\n\nSₙ = a(rⁿ − 1) / (r − 1)\nS$n = ${fmt(sn)}"
            }
            Text(out, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily, lineHeight = 22.sp))
        }
    }
}
