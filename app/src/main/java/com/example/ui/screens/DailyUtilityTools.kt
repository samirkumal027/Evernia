package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.app.SmartLinkOpener
import com.example.ui.theme.everniaCardBorder
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.floor
import kotlin.math.pow

@Composable
private fun ToolResultRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
            color = if (highlight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun fmt(v: Double, decimals: Int = 2): String =
    String.format(Locale.US, "%,.${decimals}f", v)

// =====================================================================
// 1. Nepali Land & Area Converter (Ropani / Bigha / Sq Ft / Sq M / Acre)
// =====================================================================

@Composable
fun LandConverterTool() {
    val units = listOf("Ropani (Hill)", "Bigha (Terai)", "Sq. Feet", "Sq. Meter", "Acre")
    var selectedUnit by remember { mutableIntStateOf(0) }
    var v1 by remember { mutableStateOf("1") }
    var v2 by remember { mutableStateOf("0") }
    var v3 by remember { mutableStateOf("0") }
    var v4 by remember { mutableStateOf("0") }

    val sqFeet = remember(selectedUnit, v1, v2, v3, v4) {
        val a = v1.toDoubleOrNull() ?: 0.0
        val b = v2.toDoubleOrNull() ?: 0.0
        val c = v3.toDoubleOrNull() ?: 0.0
        val d = v4.toDoubleOrNull() ?: 0.0
        when (selectedUnit) {
            0 -> a * 5476.0 + b * 342.25 + c * 85.5625 + d * 21.390625
            1 -> a * 72900.0 + b * 3645.0 + c * 182.25
            2 -> a
            3 -> a * 10.7639104
            else -> a * 43560.0
        }
    }

    val ropani = floor(sqFeet / 5476.0).toInt()
    val remR = sqFeet - ropani * 5476.0
    val aana = floor(remR / 342.25).toInt()
    val remA = remR - aana * 342.25
    val paisa = floor(remA / 85.5625).toInt()
    val daam = (remA - paisa * 85.5625) / 21.390625

    val bigha = floor(sqFeet / 72900.0).toInt()
    val remB = sqFeet - bigha * 72900.0
    val kattha = floor(remB / 3645.0).toInt()
    val dhur = (remB - kattha * 3645.0) / 182.25

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Nepali Land & Area Converter", style = MaterialTheme.typography.titleLarge)
        Text(
            "Convert instantly between Ropani–Aana–Paisa–Daam, Bigha–Kattha–Dhur, Sq. Feet, Sq. Meter, and Acre (100% offline).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            units.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedUnit == idx,
                    onClick = { selectedUnit = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("land_unit_$idx"),
                )
            }
        }
        when (selectedUnit) {
            0 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(v1, { v1 = it }, label = { Text("Ropani") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(v2, { v2 = it }, label = { Text("Aana") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(v3, { v3 = it }, label = { Text("Paisa") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(v4, { v4 = it }, label = { Text("Daam") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            1 -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(v1, { v1 = it }, label = { Text("Bigha") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(v2, { v2 = it }, label = { Text("Kattha") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(v3, { v3 = it }, label = { Text("Dhur") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            else -> OutlinedTextField(
                v1, { v1 = it },
                label = { Text(units[selectedUnit]) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("land_input_single"),
            )
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolResultRow("Ropani System", "$ropani R · $aana A · $paisa P · ${fmt(daam)} D", highlight = true)
                HorizontalDivider()
                ToolResultRow("Bigha System", "$bigha B · $kattha K · ${fmt(dhur)} Dhur")
                ToolResultRow("Square Feet", "${fmt(sqFeet)} sq.ft")
                ToolResultRow("Square Meter", "${fmt(sqFeet / 10.7639104)} m²")
                ToolResultRow("Acre", "${fmt(sqFeet / 43560.0, 4)} acre")
            }
        }
    }
}

// =====================================================================
// 2. EMI, Loan & SIP Calculator
// =====================================================================

@Composable
fun EmiSipCalculatorTool() {
    var mode by remember { mutableIntStateOf(0) } // 0 = Loan EMI, 1 = SIP Wealth
    var principalStr by remember { mutableStateOf("500000") }
    var rateStr by remember { mutableStateOf("12") }
    var yearsStr by remember { mutableStateOf("5") }

    val p = (principalStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val annualRate = (rateStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val years = (yearsStr.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
    val months = (years * 12.0).toInt().coerceAtLeast(1)
    val r = annualRate / 12.0 / 100.0

    val emi = if (r == 0.0) p / months else p * r * (1 + r).pow(months) / ((1 + r).pow(months) - 1)
    val totalPay = emi * months
    val totalInterest = (totalPay - p).coerceAtLeast(0.0)

    val sipInvested = p * months
    val sipValue = if (r == 0.0) sipInvested else p * (((1 + r).pow(months) - 1) / r) * (1 + r)
    val sipGain = (sipValue - sipInvested).coerceAtLeast(0.0)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("EMI, Loan & SIP Calculator", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0; principalStr = "500000" }, label = { Text("Loan EMI") }, modifier = Modifier.testTag("emi_mode_loan"))
            FilterChip(selected = mode == 1, onClick = { mode = 1; principalStr = "5000" }, label = { Text("SIP Savings") }, modifier = Modifier.testTag("emi_mode_sip"))
        }
        OutlinedTextField(
            value = principalStr,
            onValueChange = { principalStr = it },
            label = { Text(if (mode == 0) "Loan Principal (Rs)" else "Monthly SIP Deposit (Rs)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("emi_principal_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = rateStr,
                onValueChange = { rateStr = it },
                label = { Text("Annual Rate (%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = yearsStr,
                onValueChange = { yearsStr = it },
                label = { Text("Duration (Years)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mode == 0) {
                    val principalShare = if (totalPay > 0) (p / totalPay).toFloat().coerceIn(0f, 1f) else 0f
                    ToolResultRow("Monthly EMI", "Rs ${fmt(emi)}", highlight = true)
                    HorizontalDivider()
                    ToolResultRow("Principal Amount", "Rs ${fmt(p)}")
                    ToolResultRow("Total Interest", "Rs ${fmt(totalInterest)}")
                    ToolResultRow("Total Payable ($months mo)", "Rs ${fmt(totalPay)}")
                    LinearProgressIndicator(
                        progress = { principalShare },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Text(
                        "Principal ${(principalShare * 100).toInt()}% • Interest ${((1f - principalShare) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val investShare = if (sipValue > 0) (sipInvested / sipValue).toFloat().coerceIn(0f, 1f) else 0f
                    ToolResultRow("Estimated Maturity", "Rs ${fmt(sipValue)}", highlight = true)
                    HorizontalDivider()
                    ToolResultRow("Total Invested ($months mo)", "Rs ${fmt(sipInvested)}")
                    ToolResultRow("Estimated Wealth Gain", "Rs ${fmt(sipGain)}")
                    LinearProgressIndicator(
                        progress = { investShare },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Text(
                        "Invested ${(investShare * 100).toInt()}% • Returns ${((1f - investShare) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// =====================================================================
// 3. Tip, Discount & VAT Calculator
// =====================================================================

@Composable
fun TipVatCalculatorTool() {
    var priceStr by remember { mutableStateOf("2500") }
    var discountStr by remember { mutableStateOf("10") }
    var vatStr by remember { mutableStateOf("13") }
    var tipStr by remember { mutableStateOf("0") }
    var peopleStr by remember { mutableStateOf("1") }

    val price = (priceStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val discPct = (discountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val vatPct = (vatStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val tipPct = (tipStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val people = (peopleStr.toIntOrNull() ?: 1).coerceAtLeast(1)

    val saved = price * discPct / 100.0
    val afterDisc = price - saved
    val vatAmt = afterDisc * vatPct / 100.0
    val tipAmt = afterDisc * tipPct / 100.0
    val grandTotal = afterDisc + vatAmt + tipAmt
    val perPerson = grandTotal / people

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tip, Discount & VAT Calculator", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            priceStr, { priceStr = it },
            label = { Text("Original Bill / Price") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("vat_price_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(discountStr, { discountStr = it }, label = { Text("Discount %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(vatStr, { vatStr = it }, label = { Text("VAT/Tax %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(tipStr, { tipStr = it }, label = { Text("Tip %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(peopleStr, { peopleStr = it }, label = { Text("Split People") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolResultRow("Final Total", fmt(grandTotal), highlight = true)
                HorizontalDivider()
                ToolResultRow("Discount Saved", "− ${fmt(saved)}")
                ToolResultRow("After Discount", fmt(afterDisc))
                ToolResultRow("VAT / Tax (${fmt(vatPct, 0)}%)", "+ ${fmt(vatAmt)}")
                ToolResultRow("Tip (${fmt(tipPct, 0)}%)", "+ ${fmt(tipAmt)}")
                if (people > 1) ToolResultRow("Per Person (÷ $people)", fmt(perPerson), highlight = true)
            }
        }
    }
}

// =====================================================================
// 4. Fuel & Trip Cost Calculator
// =====================================================================

@Composable
fun FuelCostCalculatorTool() {
    var distStr by remember { mutableStateOf("120") }
    var mileageStr by remember { mutableStateOf("40") }
    var priceStr by remember { mutableStateOf("165") }
    var ridersStr by remember { mutableStateOf("1") }

    val dist = (distStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val mileage = (mileageStr.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
    val fuelPrice = (priceStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val riders = (ridersStr.toIntOrNull() ?: 1).coerceAtLeast(1)

    val liters = dist / mileage
    val totalCost = liters * fuelPrice
    val perRider = totalCost / riders

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Fuel & Trip Cost Calculator", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(distStr, { distStr = it }, label = { Text("Distance (km)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(mileageStr, { mileageStr = it }, label = { Text("Mileage (km/L)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(priceStr, { priceStr = it }, label = { Text("Fuel Price / L") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(ridersStr, { ridersStr = it }, label = { Text("People Splitting") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolResultRow("One-Way Fuel Cost", "Rs ${fmt(totalCost)}", highlight = true)
                HorizontalDivider()
                ToolResultRow("Fuel Needed", "${fmt(liters)} L")
                ToolResultRow("Round-Trip Cost", "Rs ${fmt(totalCost * 2)}")
                ToolResultRow("Round-Trip Fuel", "${fmt(liters * 2)} L")
                if (riders > 1) ToolResultRow("Per Person (One-Way)", "Rs ${fmt(perRider)}")
            }
        }
    }
}

// =====================================================================
// 5. Electricity Bill Estimator (NEA-style Slab Estimate)
// =====================================================================

@Composable
fun ElectricityBillTool() {
    var unitsStr by remember { mutableStateOf("85") }
    val ampsOptions = listOf("5A" to 30.0, "15A" to 50.0, "30A" to 75.0, "60A" to 125.0)
    var ampIdx by remember { mutableIntStateOf(0) }

    val units = (unitsStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val serviceCharge = ampsOptions[ampIdx].second

    // Approximate tiered energy slab estimate (domestic Nepal NEA-style slabs)
    var rem = units
    var energyCharge = 0.0
    val slabs = listOf(20.0 to 3.0, 10.0 to 6.5, 20.0 to 8.0, 50.0 to 9.5, 50.0 to 9.5, 100.0 to 10.0, 150.0 to 11.0, Double.MAX_VALUE to 12.0)
    val breakdown = mutableListOf<String>()
    var low = 0
    for ((width, rate) in slabs) {
        if (rem <= 0) break
        val used = minOf(rem, width)
        val amt = used * rate
        energyCharge += amt
        val high = if (width == Double.MAX_VALUE) "+" else "–${low + width.toInt()}"
        breakdown.add("$low$high kWh: ${fmt(used, 0)} × Rs ${fmt(rate, 1)} = Rs ${fmt(amt)}")
        low += if (width == Double.MAX_VALUE) 0 else width.toInt()
        rem -= used
    }
    val totalBill = serviceCharge + energyCharge

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Electricity Bill Estimator", style = MaterialTheme.typography.titleLarge)
        Text(
            "Quick domestic slab estimate based on Nepal electricity tariff tiers (actual bill may vary slightly).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ampsOptions.forEachIndexed { i, (label, _) ->
                FilterChip(selected = ampIdx == i, onClick = { ampIdx = i }, label = { Text(label) })
            }
        }
        OutlinedTextField(
            unitsStr, { unitsStr = it },
            label = { Text("Units Consumed (kWh)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("electricity_units_input"),
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolResultRow("Estimated Bill", "Rs ${fmt(totalBill)}", highlight = true)
                HorizontalDivider()
                ToolResultRow("Minimum Service (${ampsOptions[ampIdx].first})", "Rs ${fmt(serviceCharge)}")
                ToolResultRow("Energy Charge", "Rs ${fmt(energyCharge)}")
                if (breakdown.isNotEmpty()) {
                    HorizontalDivider()
                    breakdown.forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// =====================================================================
// 6. QR & Barcode Image Reader (Zero-Permission Photo Picker + ZXing)
// =====================================================================

@Composable
fun QrImageScannerTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var decodedResult by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var isScanning by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isScanning = true
                decodedResult = null
                scanError = null
                val (bmp, text) = withContext(Dispatchers.IO) {
                    val decoded = runCatching {
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                    if (decoded == null) return@withContext null to null
                    val scaled = if (maxOf(decoded.width, decoded.height) > 1200) {
                        val ratio = 1200f / maxOf(decoded.width, decoded.height)
                        android.graphics.Bitmap.createScaledBitmap(
                            decoded,
                            (decoded.width * ratio).toInt().coerceAtLeast(1),
                            (decoded.height * ratio).toInt().coerceAtLeast(1),
                            true,
                        )
                    } else decoded
                    val w = scaled.width
                    val h = scaled.height
                    val pixels = IntArray(w * h)
                    scaled.getPixels(pixels, 0, w, 0, 0, w, h)
                    val source = RGBLuminanceSource(w, h, pixels)
                    val binary = BinaryBitmap(HybridBinarizer(source))
                    val result = runCatching { MultiFormatReader().decode(binary).text }.getOrNull()
                    scaled to result
                }
                previewBitmap = bmp
                decodedResult = text
                if (text == null) scanError = "No QR code or barcode detected in this photo. Try a clearer crop."
                isScanning = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("QR & Barcode Image Reader", style = MaterialTheme.typography.titleLarge)
        Text(
            "Select any screenshot or photo containing a QR code or barcode to decode it offline — no camera permission required.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !isScanning,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("qr_pick_image_button"),
        ) {
            Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isScanning) "Scanning…" else "Pick QR / Barcode Photo")
        }
        previewBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Selected QR image",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        }
        scanError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        decodedResult?.let { result ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Decoded Content", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(result, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("QR Result", result))
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        if (result.startsWith("http://") || result.startsWith("https://")) {
                            Button(
                                onClick = { SmartLinkOpener.openPreferNativeApp(context, result) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Link")
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// 7. Emergency & SOS Quick Dial (Nepal Helplines — Safe ACTION_DIAL)
// =====================================================================

private data class Helpline(val name: String, val number: String, val note: String)

@Composable
fun EmergencySosTool() {
    val context = LocalContext.current
    val helplines = remember {
        listOf(
            Helpline("Nepal Police", "100", "Law enforcement & immediate safety"),
            Helpline("Fire Brigade", "101", "Fire & rescue emergency"),
            Helpline("Ambulance", "102", "Medical emergency dispatch"),
            Helpline("Traffic Police", "103", "Road accidents & traffic help"),
            Helpline("Child Helpline", "1098", "24/7 child protection (CWIN)"),
            Helpline("Tourist Police", "1144", "Assistance for travelers"),
            Helpline("Women Helpline", "1145", "National Women Commission support"),
            Helpline("Disaster Response", "1155", "Earthquake, flood & landslide"),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Emergency & SOS Numbers", style = MaterialTheme.typography.titleLarge)
        Text(
            "One-tap opens your phone dialer safely (never calls automatically) and works offline anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        helplines.forEach { h ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.errorContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.LocalPolice, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${h.name} — ${h.number}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(h.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${h.number}")))
                            }
                        },
                        modifier = Modifier.testTag("sos_dial_${h.number}"),
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = "Dial ${h.name}", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
