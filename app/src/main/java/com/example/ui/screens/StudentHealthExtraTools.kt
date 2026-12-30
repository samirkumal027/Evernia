package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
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
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private fun copyToolText(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// 9. Compound Interest & Fixed Deposit (FD) Calculator
@Composable
fun CompoundInterestTool() {
    var principalStr by remember { mutableStateOf("100000") }
    var rateStr by remember { mutableStateOf("10") }
    var yearsStr by remember { mutableStateOf("5") }
    var compFreq by remember { mutableIntStateOf(1) } // 1, 2, 4, 12

    val p = principalStr.toDoubleOrNull()?.takeIf { it > 0 } ?: 0.0
    val r = (rateStr.toDoubleOrNull() ?: 0.0) / 100.0
    val t = yearsStr.toDoubleOrNull()?.takeIf { it >= 0 } ?: 0.0
    val compoundTotal = p * (1.0 + r / compFreq).pow(compFreq * t)
    val compoundInterest = (compoundTotal - p).coerceAtLeast(0.0)
    val simpleInterest = p * r * t
    val gainOverSimple = (compoundInterest - simpleInterest).coerceAtLeast(0.0)
    val pRatio = if (compoundTotal > 0) (p / compoundTotal).toFloat().coerceIn(0f, 1f) else 1f

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Compound Interest & FD", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Text("Compare compound growth vs simple interest for bank FDs and savings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        OutlinedTextField(value = principalStr, onValueChange = { principalStr = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Principal Amount (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = rateStr, onValueChange = { rateStr = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Annual Rate (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = yearsStr, onValueChange = { yearsStr = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Time (Years)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "Yearly", 2 to "Half-Yearly", 4 to "Quarterly", 12 to "Monthly").forEach { (n, label) ->
                FilterChip(selected = compFreq == n, onClick = { compFreq = n }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Maturity Amount", style = MaterialTheme.typography.labelMedium)
                Text(String.format(Locale.US, "Rs %,.2f", compoundTotal), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                LinearProgressIndicator(progress = { pRatio }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp)))
                Text(String.format(Locale.US, "Principal: Rs %,.0f  •  Interest: Rs %,.2f", p, compoundInterest), style = MaterialTheme.typography.bodySmall)
                Text(String.format(Locale.US, "Simple Interest: Rs %,.2f  •  Extra CI Gain: +Rs %,.2f", simpleInterest, gainOverSimple), style = MaterialTheme.typography.bodySmall, color = Color(0xFF16A34A))
            }
        }
    }
}

// 10. BMI, BMR & Daily Calorie Calculator
@Composable
fun BodyMetricsTool() {
    var isMale by remember { mutableStateOf(true) }
    var ageStr by remember { mutableStateOf("20") }
    var heightCmStr by remember { mutableStateOf("170") }
    var weightKgStr by remember { mutableStateOf("65") }
    var activityFactor by remember { mutableFloatStateOf(1.375f) }

    val age = ageStr.toIntOrNull()?.coerceIn(10, 100) ?: 20
    val heightCm = heightCmStr.toDoubleOrNull()?.coerceIn(80.0, 250.0) ?: 170.0
    val weightKg = weightKgStr.toDoubleOrNull()?.coerceIn(20.0, 250.0) ?: 65.0
    val hM = heightCm / 100.0
    val bmi = weightKg / (hM * hM)
    val bmiLabel = when {
        bmi < 18.5 -> "Underweight" to Color(0xFF3B82F6)
        bmi < 25.0 -> "Normal Weight" to Color(0xFF16A34A)
        bmi < 30.0 -> "Overweight" to Color(0xFFF59E0B)
        else -> "Obese" to Color(0xFFEF4444)
    }
    val bmr = 10 * weightKg + 6.25 * heightCm - 5 * age + (if (isMale) 5 else -161)
    val tdee = bmr * activityFactor
    val idealMin = 18.5 * hM * hM
    val idealMax = 24.9 * hM * hM

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("BMI, BMR & Calorie Calculator", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = isMale, onClick = { isMale = true }, label = { Text("Male") }, modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = !isMale, onClick = { isMale = false }, label = { Text("Female") }, modifier = Modifier.heightIn(min = 48.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = ageStr, onValueChange = { ageStr = it.filter(Char::isDigit) }, label = { Text("Age") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
            OutlinedTextField(value = heightCmStr, onValueChange = { heightCmStr = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Height (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1.1f))
            OutlinedTextField(value = weightKgStr, onValueChange = { weightKgStr = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Weight (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1.1f))
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                1.2f to "Sedentary",
                1.375f to "Light",
                1.55f to "Moderate",
                1.725f to "Active",
                1.9f to "Athlete",
            ).forEach { (factor, label) ->
                FilterChip(selected = abs(activityFactor - factor) < 0.01f, onClick = { activityFactor = factor }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(String.format(Locale.US, "BMI: %.1f (%s)", bmi, bmiLabel.first), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = bmiLabel.second)
                Text(String.format(Locale.US, "Healthy Weight Range: %.1f – %.1f kg", idealMin, idealMax), style = MaterialTheme.typography.bodySmall)
                Text(String.format(Locale.US, "BMR (Resting): %.0f kcal/day", bmr), style = MaterialTheme.typography.bodyMedium)
                Text(String.format(Locale.US, "Daily Maintenance (TDEE): %.0f kcal/day", tdee), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                Text(String.format(Locale.US, "Mild Cut: %.0f kcal • Lean Bulk: %.0f kcal", tdee - 350, tdee + 300), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// 11. Interactive Periodic Table (All 118 Elements)
private data class ChemElement(val z: Int, val symbol: String, val name: String, val mass: String, val category: String)

private val ALL_ELEMENTS = listOf(
    ChemElement(1, "H", "Hydrogen", "1.008", "Nonmetal"),
    ChemElement(2, "He", "Helium", "4.003", "Noble Gas"),
    ChemElement(3, "Li", "Lithium", "6.94", "Alkali"),
    ChemElement(4, "Be", "Beryllium", "9.012", "Alkaline"),
    ChemElement(5, "B", "Boron", "10.81", "Metalloid"),
    ChemElement(6, "C", "Carbon", "12.011", "Nonmetal"),
    ChemElement(7, "N", "Nitrogen", "14.007", "Nonmetal"),
    ChemElement(8, "O", "Oxygen", "15.999", "Nonmetal"),
    ChemElement(9, "F", "Fluorine", "18.998", "Halogen"),
    ChemElement(10, "Ne", "Neon", "20.180", "Noble Gas"),
    ChemElement(11, "Na", "Sodium", "22.990", "Alkali"),
    ChemElement(12, "Mg", "Magnesium", "24.305", "Alkaline"),
    ChemElement(13, "Al", "Aluminium", "26.982", "Metal"),
    ChemElement(14, "Si", "Silicon", "28.085", "Metalloid"),
    ChemElement(15, "P", "Phosphorus", "30.974", "Nonmetal"),
    ChemElement(16, "S", "Sulfur", "32.06", "Nonmetal"),
    ChemElement(17, "Cl", "Chlorine", "35.45", "Halogen"),
    ChemElement(18, "Ar", "Argon", "39.948", "Noble Gas"),
    ChemElement(19, "K", "Potassium", "39.098", "Alkali"),
    ChemElement(20, "Ca", "Calcium", "40.078", "Alkaline"),
    ChemElement(21, "Sc", "Scandium", "44.956", "Transition"),
    ChemElement(22, "Ti", "Titanium", "47.867", "Transition"),
    ChemElement(23, "V", "Vanadium", "50.942", "Transition"),
    ChemElement(24, "Cr", "Chromium", "51.996", "Transition"),
    ChemElement(25, "Mn", "Manganese", "54.938", "Transition"),
    ChemElement(26, "Fe", "Iron", "55.845", "Transition"),
    ChemElement(27, "Co", "Cobalt", "58.933", "Transition"),
    ChemElement(28, "Ni", "Nickel", "58.693", "Transition"),
    ChemElement(29, "Cu", "Copper", "63.546", "Transition"),
    ChemElement(30, "Zn", "Zinc", "65.38", "Transition"),
    ChemElement(31, "Ga", "Gallium", "69.723", "Metal"),
    ChemElement(32, "Ge", "Germanium", "72.630", "Metalloid"),
    ChemElement(33, "As", "Arsenic", "74.922", "Metalloid"),
    ChemElement(34, "Se", "Selenium", "78.971", "Nonmetal"),
    ChemElement(35, "Br", "Bromine", "79.904", "Halogen"),
    ChemElement(36, "Kr", "Krypton", "83.798", "Noble Gas"),
    ChemElement(37, "Rb", "Rubidium", "85.468", "Alkali"),
    ChemElement(38, "Sr", "Strontium", "87.62", "Alkaline"),
    ChemElement(39, "Y", "Yttrium", "88.906", "Transition"),
    ChemElement(40, "Zr", "Zirconium", "91.224", "Transition"),
    ChemElement(41, "Nb", "Niobium", "92.906", "Transition"),
    ChemElement(42, "Mo", "Molybdenum", "95.95", "Transition"),
    ChemElement(43, "Tc", "Technetium", "98", "Transition"),
    ChemElement(44, "Ru", "Ruthenium", "101.07", "Transition"),
    ChemElement(45, "Rh", "Rhodium", "102.91", "Transition"),
    ChemElement(46, "Pd", "Palladium", "106.42", "Transition"),
    ChemElement(47, "Ag", "Silver", "107.87", "Transition"),
    ChemElement(48, "Cd", "Cadmium", "112.41", "Transition"),
    ChemElement(49, "In", "Indium", "114.82", "Metal"),
    ChemElement(50, "Sn", "Tin", "118.71", "Metal"),
    ChemElement(51, "Sb", "Antimony", "121.76", "Metalloid"),
    ChemElement(52, "Te", "Tellurium", "127.60", "Metalloid"),
    ChemElement(53, "I", "Iodine", "126.90", "Halogen"),
    ChemElement(54, "Xe", "Xenon", "131.29", "Noble Gas"),
    ChemElement(55, "Cs", "Cesium", "132.91", "Alkali"),
    ChemElement(56, "Ba", "Barium", "137.33", "Alkaline"),
    ChemElement(57, "La", "Lanthanum", "138.91", "Lanthanide"),
    ChemElement(58, "Ce", "Cerium", "140.12", "Lanthanide"),
    ChemElement(59, "Pr", "Praseodymium", "140.91", "Lanthanide"),
    ChemElement(60, "Nd", "Neodymium", "144.24", "Lanthanide"),
    ChemElement(61, "Pm", "Promethium", "145", "Lanthanide"),
    ChemElement(62, "Sm", "Samarium", "150.36", "Lanthanide"),
    ChemElement(63, "Eu", "Europium", "151.96", "Lanthanide"),
    ChemElement(64, "Gd", "Gadolinium", "157.25", "Lanthanide"),
    ChemElement(65, "Tb", "Terbium", "158.93", "Lanthanide"),
    ChemElement(66, "Dy", "Dysprosium", "162.50", "Lanthanide"),
    ChemElement(67, "Ho", "Holmium", "164.93", "Lanthanide"),
    ChemElement(68, "Er", "Erbium", "167.26", "Lanthanide"),
    ChemElement(69, "Tm", "Thulium", "168.93", "Lanthanide"),
    ChemElement(70, "Yb", "Ytterbium", "173.05", "Lanthanide"),
    ChemElement(71, "Lu", "Lutetium", "174.97", "Lanthanide"),
    ChemElement(72, "Hf", "Hafnium", "178.49", "Transition"),
    ChemElement(73, "Ta", "Tantalum", "180.95", "Transition"),
    ChemElement(74, "W", "Tungsten", "183.84", "Transition"),
    ChemElement(75, "Re", "Rhenium", "186.21", "Transition"),
    ChemElement(76, "Os", "Osmium", "190.23", "Transition"),
    ChemElement(77, "Ir", "Iridium", "192.22", "Transition"),
    ChemElement(78, "Pt", "Platinum", "195.08", "Transition"),
    ChemElement(79, "Au", "Gold", "196.97", "Transition"),
    ChemElement(80, "Hg", "Mercury", "200.59", "Transition"),
    ChemElement(81, "Tl", "Thallium", "204.38", "Metal"),
    ChemElement(82, "Pb", "Lead", "207.2", "Metal"),
    ChemElement(83, "Bi", "Bismuth", "208.98", "Metal"),
    ChemElement(84, "Po", "Polonium", "209", "Metalloid"),
    ChemElement(85, "At", "Astatine", "210", "Halogen"),
    ChemElement(86, "Rn", "Radon", "222", "Noble Gas"),
    ChemElement(87, "Fr", "Francium", "223", "Alkali"),
    ChemElement(88, "Ra", "Radium", "226", "Alkaline"),
    ChemElement(89, "Ac", "Actinium", "227", "Actinide"),
    ChemElement(90, "Th", "Thorium", "232.04", "Actinide"),
    ChemElement(91, "Pa", "Protactinium", "231.04", "Actinide"),
    ChemElement(92, "U", "Uranium", "238.03", "Actinide"),
    ChemElement(93, "Np", "Neptunium", "237", "Actinide"),
    ChemElement(94, "Pu", "Plutonium", "244", "Actinide"),
    ChemElement(95, "Am", "Americium", "243", "Actinide"),
    ChemElement(96, "Cm", "Curium", "247", "Actinide"),
    ChemElement(97, "Bk", "Berkelium", "247", "Actinide"),
    ChemElement(98, "Cf", "Californium", "251", "Actinide"),
    ChemElement(99, "Es", "Einsteinium", "252", "Actinide"),
    ChemElement(100, "Fm", "Fermium", "257", "Actinide"),
    ChemElement(101, "Md", "Mendelevium", "258", "Actinide"),
    ChemElement(102, "No", "Nobelium", "259", "Actinide"),
    ChemElement(103, "Lr", "Lawrencium", "266", "Actinide"),
    ChemElement(104, "Rf", "Rutherfordium", "267", "Transition"),
    ChemElement(105, "Db", "Dubnium", "268", "Transition"),
    ChemElement(106, "Sg", "Seaborgium", "269", "Transition"),
    ChemElement(107, "Bh", "Bohrium", "270", "Transition"),
    ChemElement(108, "Hs", "Hassium", "277", "Transition"),
    ChemElement(109, "Mt", "Meitnerium", "278", "Transition"),
    ChemElement(110, "Ds", "Darmstadtium", "281", "Transition"),
    ChemElement(111, "Rg", "Roentgenium", "282", "Transition"),
    ChemElement(112, "Cn", "Copernicium", "285", "Transition"),
    ChemElement(113, "Nh", "Nihonium", "286", "Metal"),
    ChemElement(114, "Fl", "Flerovium", "289", "Metal"),
    ChemElement(115, "Mc", "Moscovium", "290", "Metal"),
    ChemElement(116, "Lv", "Livermorium", "293", "Metal"),
    ChemElement(117, "Ts", "Tennessine", "294", "Halogen"),
    ChemElement(118, "Og", "Oganesson", "294", "Noble Gas"),
)

private fun categoryAccent(cat: String): Color = when (cat) {
    "Nonmetal" -> Color(0xFF22C55E)
    "Noble Gas" -> Color(0xFFA855F7)
    "Alkali" -> Color(0xFFEF4444)
    "Alkaline" -> Color(0xFFF97316)
    "Metalloid" -> Color(0xFF14B8A6)
    "Halogen" -> Color(0xFF06B6D4)
    "Transition" -> Color(0xFF3B82F6)
    "Lanthanide" -> Color(0xFFEC4899)
    "Actinide" -> Color(0xFFF43F5E)
    else -> Color(0xFF64748B)
}

@Composable
fun PeriodicTableTool() {
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("All") }
    var picked by remember { mutableStateOf<ChemElement?>(null) }

    val cats = remember { listOf("All", "Nonmetal", "Noble Gas", "Alkali", "Alkaline", "Halogen", "Metalloid", "Transition", "Metal", "Lanthanide", "Actinide") }
    val filtered = remember(query, selectedCat) {
        val q = query.trim().lowercase(Locale.US)
        ALL_ELEMENTS.filter { el ->
            (selectedCat == "All" || el.category == selectedCat) &&
                (q.isEmpty() || el.name.lowercase(Locale.US).contains(q) || el.symbol.lowercase(Locale.US) == q || el.z.toString() == q)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Periodic Table (118 Elements)", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search name, symbol, or number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cats.forEach { cat ->
                FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        filtered.chunked(4).forEach { rowEls ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowEls.forEach { el ->
                    val accent = categoryAccent(el.category)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { picked = el },
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${el.z}", style = MaterialTheme.typography.labelSmall, color = accent)
                            Text(el.symbol, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                            Text(el.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                repeat(4 - rowEls.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    picked?.let { el ->
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text("${el.z}. ${el.name} (${el.symbol})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Atomic Number: ${el.z}")
                    Text("Atomic Mass: ${el.mass} u")
                    Text("Category: ${el.category}")
                    Text("Protons / Electrons (neutral): ${el.z}")
                }
            },
            confirmButton = { TextButton(onClick = { picked = null }) { Text("Close") } },
        )
    }
}

// 12. Morse Code, Base64 & Caesar Cipher Lab
private val MORSE_CODE = mapOf(
    'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".",
    'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---",
    'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---",
    'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
    'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--",
    'Z' to "--..", '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--",
    '4' to "....-", '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..",
    '9' to "----.", ' ' to "/",
)
private val MORSE_REVERSE = MORSE_CODE.entries.associate { (k, v) -> v to k }

private fun playBeep(durationMs: Int) {
    runCatching {
        val sampleRate = 22050
        val count = (sampleRate * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val angle = 2.0 * PI * i * 750.0 / sampleRate
            buffer[i] = (sin(angle) * 16000).toInt().toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(buffer, 0, buffer.size)
        track.play()
        Thread.sleep(durationMs.toLong() + 20L)
        track.release()
    }
}

@Composable
fun MorseCipherTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) } // 0=Morse, 1=Base64, 2=Caesar
    var encode by remember { mutableStateOf(true) }
    var shift by remember { mutableFloatStateOf(3f) }
    var input by remember { mutableStateOf("HELLO EVERNIA") }

    val output = remember(mode, encode, shift, input) {
        when (mode) {
            0 -> if (encode) {
                input.uppercase(Locale.US).mapNotNull { MORSE_CODE[it] }.joinToString(" ")
            } else {
                input.trim().split(Regex("\\s+")).mapNotNull { MORSE_REVERSE[it] }.joinToString("")
            }
            1 -> runCatching {
                if (encode) Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                else String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8)
            }.getOrElse { "Invalid Base64 text" }
            else -> {
                val s = (if (encode) shift.roundToInt() else -shift.roundToInt())
                input.map { ch ->
                    when {
                        ch in 'A'..'Z' -> ('A' + ((ch - 'A' + s + 260) % 26))
                        ch in 'a'..'z' -> ('a' + ((ch - 'a' + s + 260) % 26))
                        else -> ch
                    }
                }.joinToString("")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Morse, Base64 & Cipher Lab", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Morse", "Base64", "Caesar").forEachIndexed { idx, label ->
                FilterChip(selected = mode == idx, onClick = { mode = idx }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = encode, onClick = { encode = true }, label = { Text("Encode") }, modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = !encode, onClick = { encode = false }, label = { Text("Decode") }, modifier = Modifier.heightIn(min = 48.dp))
        }
        if (mode == 2) {
            Text("Shift: ${shift.roundToInt()}", style = MaterialTheme.typography.labelLarge)
            Slider(value = shift, onValueChange = { shift = it }, valueRange = 1f..25f)
        }
        OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Input Text") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(output.ifBlank { "—" }, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { copyToolText(context, "Output", output) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    if (mode == 0 && encode && output.isNotBlank()) {
                        Button(
                            onClick = {
                                val code = output.take(40)
                                scope.launch(Dispatchers.IO) {
                                    for (ch in code) {
                                        when (ch) {
                                            '.' -> { playBeep(90); delay(70L) }
                                            '-' -> { playBeep(240); delay(70L) }
                                            ' ' -> delay(140L)
                                            '/' -> delay(260L)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play Audio")
                        }
                    }
                }
            }
        }
    }
}

// 13. Fraction Simplifier, HCF/LCM & Prime Factors
private fun gcdVal(a: Long, b: Long): Long {
    var x = abs(a)
    var y = abs(b)
    while (y != 0L) {
        val t = x % y
        x = y
        y = t
    }
    return if (x == 0L) 1L else x
}

private fun primeFactors(n: Long): String {
    if (n <= 1L) return n.toString()
    var rem = n
    val list = mutableListOf<Long>()
    var d = 2L
    while (d * d <= rem && list.size < 40) {
        while (rem % d == 0L) {
            list.add(d)
            rem /= d
        }
        d += if (d == 2L) 1L else 2L
    }
    if (rem > 1L) list.add(rem)
    return list.groupingBy { it }.eachCount().entries.joinToString(" × ") { (p, c) ->
        if (c == 1) "$p" else "$p^$c"
    }
}

@Composable
fun FractionRatioTool() {
    var aStr by remember { mutableStateOf("48") }
    var bStr by remember { mutableStateOf("72") }

    val a = aStr.toLongOrNull()?.takeIf { it > 0 } ?: 1L
    val b = bStr.toLongOrNull()?.takeIf { it > 0 } ?: 1L
    val hcf = gcdVal(a, b)
    val lcm = (a / hcf) * b
    val simpA = a / hcf
    val simpB = b / hcf
    val dec = a.toDouble() / b.toDouble()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Fraction, HCF/LCM & Factors", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = aStr, onValueChange = { aStr = it.filter(Char::isDigit) }, label = { Text("Number A (Numerator)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = bStr, onValueChange = { bStr = it.filter(Char::isDigit) }, label = { Text("Number B (Denominator)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Simplified Ratio / Fraction:  $simpA : $simpB  ($simpA / $simpB)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                Text(String.format(Locale.US, "Decimal: %.6f  •  Percent: %.2f%%", dec, dec * 100.0), style = MaterialTheme.typography.bodyMedium)
                Text("HCF (GCD): $hcf   •   LCM: $lcm", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text("Prime Factors of $a = ${primeFactors(a)}", style = MaterialTheme.typography.bodySmall)
                Text("Prime Factors of $b = ${primeFactors(b)}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// 14. Persistent Multi-Counter & Tally
private data class TallyItem(val name: String, val count: Int)

@Composable
fun MultiCounterTallyTool() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("evernia_tally_prefs", Context.MODE_PRIVATE) }
    val items = remember {
        mutableStateListOf<TallyItem>().apply {
            val raw = prefs.getString("counters_json", null)
            if (!raw.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(TallyItem(o.optString("name", "Counter"), o.optInt("count", 0)))
                    }
                }
            }
            if (isEmpty()) {
                add(TallyItem("Gym Reps", 0))
                add(TallyItem("Water Glasses", 0))
            }
        }
    }
    var newName by remember { mutableStateOf("") }

    fun save() {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("name", it.name).put("count", it.count)) }
        prefs.edit().putString("counters_json", arr.toString()).apply()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Multi-Counter & Tally", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("New counter name") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    val t = newName.trim().ifBlank { "Counter ${items.size + 1}" }
                    items.add(TallyItem(t, 0))
                    newName = ""
                    save()
                },
                modifier = Modifier.heightIn(min = 52.dp),
            ) { Text("Add") }
        }
        items.forEachIndexed { idx, item ->
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${item.count}", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { items[idx] = item.copy(count = (item.count - 1).coerceAtLeast(0)); save() }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                    }
                    IconButton(onClick = { items[idx] = item.copy(count = item.count + 1); save() }) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { items[idx] = item.copy(count = 0); save() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reset")
                    }
                    if (items.size > 1) {
                        IconButton(onClick = { items.removeAt(idx); save() }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }
}

// 15. Sleep Cycle & Optimal Wake-Up Calculator
@Composable
fun SleepCycleCalculatorTool() {
    var mode by remember { mutableIntStateOf(0) } // 0 = Wake Up at, 1 = Sleep Now
    var hour by remember { mutableFloatStateOf(6f) }
    var minute by remember { mutableFloatStateOf(30f) }

    val fmt = remember { DateTimeFormatter.ofPattern("hh:mm a", Locale.US) }
    val selectedTime = LocalTime.of(hour.roundToInt().coerceIn(0, 23), ((minute.roundToInt() / 15) * 15).coerceIn(0, 45))

    val results = remember(mode, hour, minute) {
        val cyclesList = listOf(6, 5, 4, 3)
        cyclesList.map { cycles ->
            val totalMins = cycles * 90 + 14
            val t = if (mode == 0) selectedTime.minusMinutes(totalMins.toLong()) else LocalTime.now().plusMinutes(totalMins.toLong())
            Triple(cycles, t.format(fmt), cycles == 5 || cycles == 6)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Sleep Cycle Calculator", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Text("Wake up refreshed between 90-minute REM cycles (+14 min to fall asleep).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Wake Up At…") }, modifier = Modifier.heightIn(min = 48.dp))
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Sleep Right Now") }, modifier = Modifier.heightIn(min = 48.dp))
        }
        if (mode == 0) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = everniaCardBorder(1.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Target Wake-Up: ${selectedTime.format(fmt)}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    Slider(value = hour, onValueChange = { hour = it }, valueRange = 0f..23f)
                    Slider(value = minute, onValueChange = { minute = it }, valueRange = 0f..45f)
                }
            }
        }
        Text(if (mode == 0) "Suggested Bedtimes:" else "Suggested Wake-Up Times:", style = MaterialTheme.typography.titleMedium)
        results.forEach { (cycles, label, best) ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (best) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(label, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = if (best) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text("$cycles cycles • ${cycles * 1.5} hrs sleep", style = MaterialTheme.typography.bodySmall)
                    }
                    if (best) Text("BEST", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
