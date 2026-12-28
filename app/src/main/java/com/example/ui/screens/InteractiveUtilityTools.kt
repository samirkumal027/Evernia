package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.core.content.ContextCompat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.data.CurrencyInfo
import com.example.data.NepaliDateConverter
import com.example.data.SimpleDate
import com.example.data.WorldCurrencies
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.EverniaViewModel
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
private fun ResultBanner(title: String, value: String, subtitle: String? = null) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily), color = MaterialTheme.colorScheme.onPrimaryContainer)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
fun StandardCalculatorTool() {
    var display by remember { mutableStateOf("0") }
    var firstOp by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var clearOnNext by remember { mutableStateOf(false) }

    fun pressDigit(d: String) {
        if (clearOnNext || display == "0") {
            display = if (d == ".") "0." else d
            clearOnNext = false
        } else if (!(d == "." && display.contains("."))) {
            display += d
        }
    }

    fun evaluate(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "-" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        else -> b
    }

    fun pressOp(op: String) {
        val current = display.toDoubleOrNull() ?: 0.0
        if (op == "C") {
            display = "0"; firstOp = null; pendingOp = null; clearOnNext = false; return
        }
        if (op == "√") {
            display = if (current >= 0) formatNum(sqrt(current)) else "Error"; clearOnNext = true; return
        }
        if (op == "x²") {
            display = formatNum(current.pow(2)); clearOnNext = true; return
        }
        if (op == "=") {
            val a = firstOp
            val p = pendingOp
            if (a != null && p != null) {
                val res = evaluate(a, current, p)
                display = if (res.isNaN()) "Error" else formatNum(res)
                firstOp = null; pendingOp = null; clearOnNext = true
            }
            return
        }
        firstOp = current
        pendingOp = op
        clearOnNext = true
    }

    val rows = listOf(
        listOf("C", "√", "x²", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "=", ""),
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultBanner(
            title = if (pendingOp != null) "${firstOp?.let { formatNum(it) }} $pendingOp" else "Calculator",
            value = display,
        )
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    if (key.isEmpty()) Spacer(Modifier.weight(1f))
                    else {
                        val isOp = key in listOf("C", "√", "x²", "÷", "×", "-", "+", "=")
                        Surface(
                            onClick = { if (isOp) pressOp(key) else pressDigit(key) },
                            shape = MaterialTheme.shapes.medium,
                            color = when (key) {
                                "=" -> MaterialTheme.colorScheme.primary
                                "C", "√", "x²", "÷", "×", "-", "+" -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (key == "=") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatNum(value: Double): String {
    return if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e12) value.toLong().toString()
    else String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
}

@Composable
fun AgeAndDateCalculatorTool() {
    var modeBs by remember { mutableStateOf(true) } // Default BS/AD switch for Nepal & global users
    var yearStr by remember { mutableStateOf("2060") }
    var monthStr by remember { mutableStateOf("1") }
    var dayStr by remember { mutableStateOf("1") }

    val todayAd = remember { NepaliDateConverter.todayAd() }
    val todayBs = remember(todayAd) { NepaliDateConverter.adToBs(todayAd.year, todayAd.month, todayAd.day) }

    val by = yearStr.toIntOrNull()
    val bm = monthStr.toIntOrNull()
    val bd = dayStr.toIntOrNull()

    val breakdown = remember(modeBs, by, bm, bd) {
        if (by == null || bm == null || bd == null) null
        else if (modeBs) NepaliDateConverter.calculateAgeFromBs(SimpleDate(by, bm, bd), todayAd)
        else NepaliDateConverter.calculateAgeFromAd(SimpleDate(by, bm, bd), todayAd)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // BS / AD Calendar Switch
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = modeBs,
                onClick = {
                    if (!modeBs) {
                        modeBs = true
                        val converted = by?.let { y -> bm?.let { m -> bd?.let { d -> NepaliDateConverter.adToBs(y, m, d) } } }
                        yearStr = (converted?.year ?: 2060).toString()
                        monthStr = (converted?.month ?: 1).toString()
                        dayStr = (converted?.day ?: 1).toString()
                    }
                },
                label = { Text("BS (विक्रम संवत्)") },
            )
            FilterChip(
                selected = !modeBs,
                onClick = {
                    if (modeBs) {
                        modeBs = false
                        val converted = by?.let { y -> bm?.let { m -> bd?.let { d -> NepaliDateConverter.bsToAd(y, m, d) } } }
                        yearStr = (converted?.year ?: 2003).toString()
                        monthStr = (converted?.month ?: 4).toString()
                        dayStr = (converted?.day ?: 14).toString()
                    }
                },
                label = { Text("AD (Gregorian)") },
            )
        }

        Text(
            text = if (modeBs) "Enter Birth Date (BS: 2000–2090)" else "Enter Birth Date (AD: 1944–2032)",
            style = MaterialTheme.typography.titleMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(yearStr, { yearStr = it.filter(Char::isDigit).take(4) }, label = { Text("Year") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1.3f))
            OutlinedTextField(monthStr, { monthStr = it.filter(Char::isDigit).take(2) }, label = { Text("Month") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(dayStr, { dayStr = it.filter(Char::isDigit).take(2) }, label = { Text("Day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        }

        if (breakdown != null) {
            val bsMonthName = NepaliDateConverter.bsMonthsEn.getOrNull(breakdown.birthBs.month - 1).orEmpty()
            val bsMonthNe = NepaliDateConverter.bsMonthsNe.getOrNull(breakdown.birthBs.month - 1).orEmpty()
            ResultBanner(
                title = "Exact Age",
                value = "${breakdown.years} yrs, ${breakdown.months} mos, ${breakdown.days} days",
                subtitle = "Total lived: ${breakdown.totalDays} days • Next birthday in ${breakdown.daysUntilNextBirthday} days",
            )
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Converted Dates", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("Birth (AD): ${breakdown.birthAd.format()}", style = MaterialTheme.typography.bodyMedium)
                    Text("Birth (BS): ${breakdown.birthBs.format()} ($bsMonthName / $bsMonthNe)", style = MaterialTheme.typography.bodyMedium)
                    Text("Today (AD): ${breakdown.todayAd.format()}  •  Today (BS): ${breakdown.todayBs.format()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            ResultBanner(
                title = "Age & BS ↔ AD Converter",
                value = "Enter a valid date",
                subtitle = "Today: ${todayAd.format()} AD${todayBs?.let { " • ${it.format()} BS" }.orEmpty()}",
            )
        }
    }
}

@Composable
fun PercentageCalculatorTool() {
    var percent by remember { mutableStateOf("15") }
    var total by remember { mutableStateOf("200") }
    val p = percent.toDoubleOrNull() ?: 0.0
    val t = total.toDoubleOrNull() ?: 0.0
    val part = t * (p / 100.0)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(percent, { percent = it }, label = { Text("Percent (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            OutlinedTextField(total, { total = it }, label = { Text("Base Value") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        ResultBanner("$p% of $t", formatNum(part), "Discounted: ${formatNum(t - part)} • Increased: ${formatNum(t + part)}")
    }
}

@Composable
fun UnitConverterTool() {
    val units = listOf("Length (km ↔ mi)", "Weight (kg ↔ lb)", "Temp (°C ↔ °F)")
    var selected by remember { mutableStateOf(0) }
    var input by remember { mutableStateOf("10") }
    val v = input.toDoubleOrNull() ?: 0.0

    val out = when (selected) {
        0 -> "${formatNum(v)} km = ${formatNum(v * 0.621371)} mi\n${formatNum(v)} mi = ${formatNum(v * 1.60934)} km"
        1 -> "${formatNum(v)} kg = ${formatNum(v * 2.20462)} lb\n${formatNum(v)} lb = ${formatNum(v * 0.453592)} kg"
        else -> "${formatNum(v)} °C = ${formatNum((v * 9 / 5) + 32)} °F\n${formatNum(v)} °F = ${formatNum((v - 32) * 5 / 9)} °C"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            units.forEachIndexed { i, label ->
                FilterChip(selected = selected == i, onClick = { selected = i }, label = { Text(label) })
            }
        }
        OutlinedTextField(input, { input = it }, label = { Text("Value") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        ResultBanner("Converted Values", out)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyConverterTool(viewModel: EverniaViewModel) {
    val state by viewModel.currencyState.collectAsStateWithLifecycle()
    var amount by remember { mutableStateOf("100") }
    var from by remember { mutableStateOf("USD") }
    var to by remember { mutableStateOf("NPR") }
    var pickingFor by remember { mutableStateOf<String?>(null) } // "from" or "to"
    var searchQuery by remember { mutableStateOf("") }

    val fromInfo = remember(from) { WorldCurrencies.find(from) }
    val toInfo = remember(to) { WorldCurrencies.find(to) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            label = { Text("Amount") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .weight(1f)
                    .clickable { searchQuery = ""; pickingFor = "from" },
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("FROM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text("${fromInfo.flag} ${fromInfo.code}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(fromInfo.country, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            IconButton(
                onClick = {
                    val tmp = from
                    from = to
                    to = tmp
                },
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap currencies", tint = MaterialTheme.colorScheme.primary)
            }
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .weight(1f)
                    .clickable { searchQuery = ""; pickingFor = "to" },
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("TO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text("${toInfo.flag} ${toInfo.code}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(toInfo.country, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }

        // Quick popular currency chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("NPR", "USD", "INR", "EUR", "GBP", "AED", "SAR", "QAR", "JPY", "KRW", "AUD", "MYR").forEach { code ->
                val info = WorldCurrencies.find(code)
                FilterChip(
                    selected = to == code,
                    onClick = { to = code },
                    label = { Text("${info.flag} $code") },
                )
            }
        }

        Button(
            onClick = { viewModel.convertCurrency(amount.toDoubleOrNull() ?: 1.0, from, to) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) { Text("Convert $from → $to") }

        when (val s = state) {
            is UiState.Loading -> CircularProgressIndicator()
            is UiState.Success -> ResultBanner(
                "${fromInfo.flag} $amount $from =",
                "${toInfo.flag} ${String.format(Locale.US, "%,.2f", s.data.first)} $to",
                s.data.second,
            )
            is UiState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else -> Unit
        }
    }

    pickingFor?.let { targetSide ->
        val filteredCurrencies = remember(searchQuery) { WorldCurrencies.search(searchQuery) }
        ModalBottomSheet(onDismissRequest = { pickingFor = null }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    text = if (targetSide == "from") "Select Source Currency (${WorldCurrencies.all.size})" else "Select Target Currency (${WorldCurrencies.all.size})",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search country, code or currency...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filteredCurrencies, key = { it.code }) { c: CurrencyInfo ->
                        val isSelected = if (targetSide == "from") from == c.code else to == c.code
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    if (targetSide == "from") from = c.code else to = c.code
                                    pickingFor = null
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(c.flag, style = MaterialTheme.typography.titleLarge)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${c.code} — ${c.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(c.country, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun WordCounterTool() {
    var text by remember { mutableStateOf("") }
    val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val chars = text.length
    val readMin = (words / 200.0).coerceAtLeast(if (words > 0) 0.5 else 0.0)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(text, { text = it }, label = { Text("Enter or paste text") }, minLines = 5, modifier = Modifier.fillMaxWidth())
        ResultBanner("Live Metrics", "$words words • $chars chars", "Est. reading time: ${formatNum(readMin)} min")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { text = text.uppercase() }, modifier = Modifier.weight(1f)) { Text("UPPER") }
            OutlinedButton(onClick = { text = text.lowercase() }, modifier = Modifier.weight(1f)) { Text("lower") }
            OutlinedButton(onClick = {
                text = text.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
            }, modifier = Modifier.weight(1f)) { Text("Title") }
        }
    }
}

@Composable
fun PasswordGeneratorTool() {
    val context = LocalContext.current
    var length by remember { mutableFloatStateOf(16f) }
    var generated by remember { mutableStateOf("") }
    fun generate() {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%&*_-+"
        val rng = SecureRandom()
        generated = (1..length.roundToInt()).map { alphabet[rng.nextInt(alphabet.length)] }.joinToString("")
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Length: ${length.roundToInt()} characters", style = MaterialTheme.typography.titleSmall)
        Slider(value = length, onValueChange = { length = it }, valueRange = 8f..32f)
        Button(onClick = ::generate, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Generate Strong Password") }
        if (generated.isNotBlank()) {
            ResultBanner("Generated Password", generated)
            OutlinedButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Password", generated))
            }, modifier = Modifier.fillMaxWidth()) { Text("Copy to Clipboard") }
        }
    }
}

@Composable
fun RandomNumberTool() {
    var minStr by remember { mutableStateOf("1") }
    var maxStr by remember { mutableStateOf("100") }
    var result by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(minStr, { minStr = it }, label = { Text("Min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(maxStr, { maxStr = it }, label = { Text("Max") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        }
        Button(onClick = {
            val lo = minStr.toIntOrNull() ?: 1
            val hi = (maxStr.toIntOrNull() ?: 100).coerceAtLeast(lo)
            val r = SecureRandom().nextInt(hi - lo + 1) + lo
            result = r.toString()
        }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Draw Random Number") }
        result?.let { ResultBanner("Result", it) }
    }
}

@Composable
fun GradeCalculatorTool() {
    var scores by remember { mutableStateOf("88, 92, 79, 95, 84") }
    val nums = scores.split(",").mapNotNull { it.trim().toDoubleOrNull() }.filter { it in 0.0..100.0 }
    val avg = if (nums.isNotEmpty()) nums.average() else 0.0
    val gpa = (avg / 25.0).coerceIn(0.0, 4.0)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(scores, { scores = it }, label = { Text("Comma-separated scores (0–100)") }, modifier = Modifier.fillMaxWidth())
        ResultBanner("Estimated Average & GPA", "${formatNum(avg)}%  •  GPA ${String.format(Locale.US, "%.2f", gpa)}", "${nums.size} subjects counted")
    }
}

@Composable
fun BillSplitterTool() {
    var totalStr by remember { mutableStateOf("120") }
    var peopleStr by remember { mutableStateOf("4") }
    var tipStr by remember { mutableStateOf("10") }
    val total = totalStr.toDoubleOrNull() ?: 0.0
    val people = (peopleStr.toIntOrNull() ?: 1).coerceAtLeast(1)
    val tip = tipStr.toDoubleOrNull() ?: 0.0
    val grand = total * (1 + tip / 100.0)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(totalStr, { totalStr = it }, label = { Text("Bill") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            OutlinedTextField(tipStr, { tipStr = it }, label = { Text("Tip %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            OutlinedTextField(peopleStr, { peopleStr = it }, label = { Text("People") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        }
        ResultBanner("Each Person Pays", formatNum(grand / people), "Total with tip: ${formatNum(grand)}")
    }
}

@Composable
fun ProfitMarginTool() {
    var costStr by remember { mutableStateOf("60") }
    var priceStr by remember { mutableStateOf("100") }
    val cost = costStr.toDoubleOrNull() ?: 0.0
    val price = priceStr.toDoubleOrNull() ?: 0.0
    val profit = price - cost
    val margin = if (price > 0) (profit / price) * 100.0 else 0.0
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(costStr, { costStr = it }, label = { Text("Unit Cost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            OutlinedTextField(priceStr, { priceStr = it }, label = { Text("Selling Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        ResultBanner("Profit & Margin", "${formatNum(profit)} profit", "Margin: ${formatNum(margin)}% • Planning tool only (not financial advice).")
    }
}

private fun resizeBitmapIfNeeded(source: Bitmap, maxEdgePx: Int?): Bitmap {
    if (maxEdgePx == null || maxEdgePx <= 0) return source
    val maxDim = maxOf(source.width, source.height)
    if (maxDim <= maxEdgePx) return source
    val scale = maxEdgePx.toFloat() / maxDim.toFloat()
    val w = (source.width * scale).roundToInt().coerceAtLeast(1)
    val h = (source.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, w, h, true)
}

private fun savePhotoToGallery(
    context: Context,
    bitmap: Bitmap,
    format: String,
    quality: Int,
): Result<Uri> = runCatching {
    val isPng = format == "PNG"
    val ext = if (isPng) "png" else "jpg"
    val mime = if (isPng) "image/png" else "image/jpeg"
    val filename = "evernia_world_${System.currentTimeMillis()}.$ext"
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
        put(MediaStore.Images.Media.MIME_TYPE, mime)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Evernia World")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Unable to create image entry in gallery.")
    val compressFmt = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
    resolver.openOutputStream(uri)?.use { out ->
        if (!bitmap.compress(compressFmt, if (isPng) 100 else quality, out)) {
            error("Failed to encode image.")
        }
    } ?: error("Unable to open gallery output stream.")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
    uri
}

@Composable
fun ImageStudioTool() {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var quality by remember { mutableFloatStateOf(82f) }
    var format by remember { mutableStateOf("JPEG") }
    var maxEdgePreset by remember { mutableStateOf<Int?>(null) }
    var infoText by remember { mutableStateOf("Pick a photo to resize, compress, save to Gallery (Pictures/Evernia World), save as a file, or share.") }
    var saveStatus by remember { mutableStateOf<String?>(null) }

    val processedBitmap = remember(bitmap, maxEdgePreset) {
        bitmap?.let { resizeBitmapIfNeeded(it, maxEdgePreset) }
    }

    fun updateEstimate(bmp: Bitmap?, fmtName: String, q: Int) {
        if (bmp == null) return
        val baos = ByteArrayOutputStream()
        val fmt = if (fmtName == "PNG") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        bmp.compress(fmt, if (fmtName == "PNG") 100 else q, baos)
        infoText = "${bmp.width} × ${bmp.height} px • Est. $fmtName size: ${baos.size() / 1024} KB"
    }

    val performGallerySave: () -> Unit = {
        val outBmp = processedBitmap
        if (outBmp != null) {
            savePhotoToGallery(context, outBmp, format, quality.roundToInt())
                .onSuccess {
                    saveStatus = "Saved to Gallery (Pictures/Evernia World)!"
                }
                .onFailure { err ->
                    saveStatus = "Save failed: ${err.localizedMessage ?: "Unknown error"}"
                }
        }
    }

    val writePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) performGallerySave()
        else saveStatus = "Storage access denied. Use 'Save As File' to choose a folder directly."
    }

    val safSaveJpegLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg"),
    ) { uri ->
        val outBmp = processedBitmap
        if (uri != null && outBmp != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    if (!outBmp.compress(Bitmap.CompressFormat.JPEG, quality.roundToInt(), out)) {
                        error("Failed to compress JPEG.")
                    }
                } ?: error("Unable to open chosen file.")
            }.onSuccess {
                saveStatus = "Photo saved to your selected folder."
            }.onFailure {
                saveStatus = it.localizedMessage ?: "File save failed."
            }
        }
    }

    val safSavePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        val outBmp = processedBitmap
        if (uri != null && outBmp != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    if (!outBmp.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        error("Failed to compress PNG.")
                    }
                } ?: error("Unable to open chosen file.")
            }.onSuccess {
                saveStatus = "PNG photo saved to your selected folder."
            }.onFailure {
                saveStatus = it.localizedMessage ?: "File save failed."
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ ->
                        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                bitmap = bmp
                saveStatus = null
                updateEstimate(resizeBitmapIfNeeded(bmp, maxEdgePreset), format, quality.roundToInt())
            } catch (_: Exception) {
                infoText = "Unable to decode selected image."
            }
        }
    }

    val resizeOptions = listOf(null to "Original", 1080 to "1080px", 720 to "720px", 480 to "480px")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Choose Photo")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = format == "JPEG",
                onClick = {
                    format = "JPEG"
                    updateEstimate(processedBitmap, "JPEG", quality.roundToInt())
                },
                label = { Text("JPG") },
            )
            FilterChip(
                selected = format == "PNG",
                onClick = {
                    format = "PNG"
                    updateEstimate(processedBitmap, "PNG", quality.roundToInt())
                },
                label = { Text("PNG") },
            )
        }
        Text("Resize Preset", style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            resizeOptions.forEach { (preset, label) ->
                FilterChip(
                    selected = maxEdgePreset == preset,
                    onClick = {
                        maxEdgePreset = preset
                        bitmap?.let { updateEstimate(resizeBitmapIfNeeded(it, preset), format, quality.roundToInt()) }
                    },
                    label = { Text(label) },
                )
            }
        }
        Text(
            if (format == "PNG") "Quality: Lossless (100%)" else "Quality: ${quality.roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
        )
        Slider(
            value = quality,
            onValueChange = {
                quality = it
                updateEstimate(processedBitmap, format, it.roundToInt())
            },
            valueRange = 20f..100f,
            enabled = format != "PNG",
        )
        processedBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Selected preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(210.dp).background(Color.Black.copy(alpha = 0.2f)),
            )
        }
        ResultBanner("File Studio Output", infoText)

        saveStatus?.let { status ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(12.dp))
            }
        }

        // Save to Gallery / Save As File / Share buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) performGallerySave()
                        else writePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        performGallerySave()
                    }
                },
                enabled = processedBitmap != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Gallery")
            }
            OutlinedButton(
                onClick = {
                    val ts = System.currentTimeMillis()
                    if (format == "PNG") safSavePngLauncher.launch("evernia_world_$ts.png")
                    else safSaveJpegLauncher.launch("evernia_world_$ts.jpg")
                },
                enabled = processedBitmap != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save As File")
            }
        }

        OutlinedButton(
            onClick = {
                val outBmp = processedBitmap ?: return@OutlinedButton
                savePhotoToGallery(context, outBmp, format, quality.roundToInt())
                    .onSuccess { uri ->
                        val mime = if (format == "PNG") "image/png" else "image/jpeg"
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = mime
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, "Share Photo"))
                    }
                    .onFailure { saveStatus = it.localizedMessage ?: "Share unavailable." }
            },
            enabled = processedBitmap != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Share Photo")
        }
    }
}

@Composable
fun TextToSpeechTool() {
    val context = LocalContext.current
    var text by remember { mutableStateOf("Welcome to EVERNIA WORLD — Everything, Everywhere, All in One.") }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
        }
        tts = engine
        onDispose { engine.stop(); engine.shutdown() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(text, { text = it }, label = { Text("Text to speak aloud") }, minLines = 4, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "studio_tts") }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Speak") }
            OutlinedButton(onClick = { tts?.stop() }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Stop") }
        }
    }
}

@Composable
fun WellnessGuideTool() {
    var weightKg by remember { mutableStateOf("65") }
    val w = weightKg.toDoubleOrNull() ?: 65.0
    val waterLiters = w * 0.033
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(weightKg, { weightKg = it }, label = { Text("Body weight (kg) — general guide") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        ResultBanner("Daily Hydration Estimate", "${String.format(Locale.US, "%.1f", waterLiters)} L / day", "Recommended sleep window: 7–9 hours • General wellness education only, not medical advice.")
    }
}
