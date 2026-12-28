package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.QrCodeEngine
import com.example.data.QrEcLevel
import com.example.data.QrPayloadType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import kotlin.math.roundToInt

private data class QrColorPreset(val label: String, val color: Color, val hex: String)

private val QrFgPresets = listOf(
    QrColorPreset("Black", Color(0xFF000000), "#000000"),
    QrColorPreset("Navy", Color(0xFF0F172A), "#0F172A"),
    QrColorPreset("Indigo", Color(0xFF312E81), "#312E81"),
    QrColorPreset("Emerald", Color(0xFF065F46), "#065F46"),
    QrColorPreset("Crimson", Color(0xFF991B1B), "#991B1B"),
)

private val QrBgPresets = listOf(
    QrColorPreset("White", Color(0xFFFFFFFF), "#FFFFFF"),
    QrColorPreset("Cream", Color(0xFFFFFBEB), "#FFFBEB"),
    QrColorPreset("Ice", Color(0xFFF0F9FF), "#F0F9FF"),
    QrColorPreset("Mint", Color(0xFFECFDF5), "#ECFDF5"),
)

private fun saveQrPngToMediaStore(context: Context, bitmap: Bitmap, filename: String): Result<Uri> = runCatching {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Evernia World")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Unable to create image entry in gallery.")
    resolver.openOutputStream(uri)?.use { out ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
            error("Failed to compress QR PNG.")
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
fun QrStudioTool() {
    val context = LocalContext.current
    var payloadType by remember { mutableStateOf(QrPayloadType.URL) }
    var primaryInput by remember { mutableStateOf("https://samirkumal.netlify.app") }
    var secondaryInput by remember { mutableStateOf("") }
    var tertiaryInput by remember { mutableStateOf("WPA") }
    var quaternaryInput by remember { mutableStateOf("") }
    var sizePxFloat by remember { mutableFloatStateOf(512f) }
    var ecLevel by remember { mutableStateOf(QrEcLevel.M) }
    var fgPreset by remember { mutableStateOf(QrFgPresets.first()) }
    var bgPreset by remember { mutableStateOf(QrBgPresets.first()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var verifyResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val payload = remember(payloadType, primaryInput, secondaryInput, tertiaryInput, quaternaryInput) {
        QrCodeEngine.buildPayload(payloadType, primaryInput, secondaryInput, tertiaryInput, quaternaryInput)
    }
    val sizePx = (sizePxFloat / 64f).roundToInt() * 64

    val encoded = remember(payload, sizePx, ecLevel, fgPreset, bgPreset) {
        if (payload.isEmpty()) null
        else runCatching {
            val matrix = QrCodeEngine.encodeMatrix(payload, sizePx = sizePx, ecLevel = ecLevel, margin = 2)
            val pixels = QrCodeEngine.renderArgbPixels(matrix, fgPreset.color.toArgb(), bgPreset.color.toArgb())
            val bmp = Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            Triple(matrix, pixels, bmp)
        }
    }

    val savePngWithPerm: (Bitmap) -> Unit = { bmp ->
        val fname = "evernia_world_qr_${System.currentTimeMillis()}.png"
        saveQrPngToMediaStore(context, bmp, fname)
            .onSuccess { statusMessage = "Saved $fname to Pictures/Evernia World" }
            .onFailure { statusMessage = it.localizedMessage ?: "Save failed" }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            encoded?.getOrNull()?.third?.let(savePngWithPerm)
        } else {
            statusMessage = "Storage permission denied. Use 'Save As File' to choose a folder."
        }
    }

    val savePngSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        val bmp = encoded?.getOrNull()?.third
        if (uri != null && bmp != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) error("PNG encode failed.")
                } ?: error("Unable to open chosen file.")
            }.onSuccess {
                statusMessage = "QR PNG saved to your selected location."
            }.onFailure {
                statusMessage = it.localizedMessage ?: "Save failed."
            }
        }
    }

    val saveSvgSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/svg+xml"),
    ) { uri ->
        val matrix = encoded?.getOrNull()?.first
        if (uri != null && matrix != null) {
            runCatching {
                val svg = QrCodeEngine.matrixToSvg(matrix, fgPreset.hex, bgPreset.hex)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(svg.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open chosen file.")
            }.onSuccess {
                statusMessage = "QR SVG saved to your selected location."
            }.onFailure {
                statusMessage = it.localizedMessage ?: "Save failed."
            }
        }
    }

    fun requestGallerySave(bmp: Bitmap) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) savePngWithPerm(bmp)
            else storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            savePngWithPerm(bmp)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Payload Type Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QrPayloadType.entries.forEach { t ->
                FilterChip(
                    selected = payloadType == t,
                    onClick = {
                        payloadType = t
                        verifyResult = null
                        statusMessage = null
                        when (t) {
                            QrPayloadType.URL -> if (!primaryInput.startsWith("http")) primaryInput = "https://samirkumal.netlify.app"
                            QrPayloadType.EMAIL -> if (!primaryInput.contains("@")) primaryInput = "hello@example.com"
                            QrPayloadType.WIFI -> tertiaryInput = "WPA"
                            else -> Unit
                        }
                    },
                    label = { Text(t.label) },
                )
            }
        }

        // Context-aware Inputs
        when (payloadType) {
            QrPayloadType.URL -> {
                OutlinedTextField(
                    value = primaryInput,
                    onValueChange = { primaryInput = it; verifyResult = null },
                    label = { Text("Website URL (exact link preserved)") },
                    placeholder = { Text("https://example.com/page?ref=everniaworld") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("qr_payload_input"),
                )
            }
            QrPayloadType.TEXT -> {
                OutlinedTextField(
                    value = primaryInput,
                    onValueChange = { primaryInput = it; verifyResult = null },
                    label = { Text("Plain Text (supports Unicode / नेपाली)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("qr_payload_input"),
                )
            }
            QrPayloadType.EMAIL -> {
                OutlinedTextField(primaryInput, { primaryInput = it; verifyResult = null }, label = { Text("Recipient Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(secondaryInput, { secondaryInput = it; verifyResult = null }, label = { Text("Subject (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tertiaryInput.takeIf { it != "WPA" }.orEmpty(), { tertiaryInput = it; verifyResult = null }, label = { Text("Message (Optional)") }, modifier = Modifier.fillMaxWidth())
            }
            QrPayloadType.PHONE -> {
                OutlinedTextField(primaryInput, { primaryInput = it; verifyResult = null }, label = { Text("Phone Number") }, placeholder = { Text("+9779800000000") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            QrPayloadType.WIFI -> {
                OutlinedTextField(primaryInput, { primaryInput = it; verifyResult = null }, label = { Text("Wi-Fi Network Name (SSID)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(secondaryInput, { secondaryInput = it; verifyResult = null }, label = { Text("Wi-Fi Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("WPA", "WEP", "nopass").forEach { sec ->
                        FilterChip(selected = tertiaryInput.equals(sec, true), onClick = { tertiaryInput = sec; verifyResult = null }, label = { Text(sec.uppercase()) })
                    }
                }
            }
            QrPayloadType.VCARD -> {
                OutlinedTextField(primaryInput, { primaryInput = it; verifyResult = null }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(secondaryInput, { secondaryInput = it; verifyResult = null }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tertiaryInput.takeIf { it != "WPA" }.orEmpty(), { tertiaryInput = it; verifyResult = null }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(quaternaryInput, { quaternaryInput = it; verifyResult = null }, label = { Text("Organization / Role") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }

        // Live Scannable QR Preview
        Surface(
            shape = MaterialTheme.shapes.large,
            color = bgPreset.color,
            border = everniaCardBorder(1.5.dp),
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            val bmp = encoded?.getOrNull()?.third
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Scannable ZXing QR Code",
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .size(230.dp)
                        .padding(10.dp)
                        .testTag("qr_preview_image"),
                )
            } else {
                Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (payload.isEmpty()) "Enter content to generate a real QR code" else "Could not encode payload",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.DarkGray,
                    )
                }
            }
        }

        // Decoded Payload Verification Badge
        verifyResult?.let { (ok, decoded) ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (ok) Color(0xFF064E3B).copy(alpha = 0.25f) else MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = if (ok) Color(0xFF10B981) else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (ok) "Verified Scannable (Exact Match)" else "Verification Warning",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (ok) Color(0xFF10B981) else MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = decoded,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        statusMessage?.let { msg ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(10.dp))
            }
        }

        // Action Buttons (Verify / Save Gallery / Save As PNG / Save SVG / Share)
        val triple = encoded?.getOrNull()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (triple != null) {
                        val decoded = runCatching {
                            QrCodeEngine.decodeArgbPixels(triple.second, triple.first.width, triple.first.height)
                        }
                        verifyResult = decoded.fold(
                            onSuccess = { text -> (text == payload) to text },
                            onFailure = { err -> false to (err.localizedMessage ?: "Decode failed") },
                        )
                    }
                },
                enabled = triple != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("qr_verify_button"),
            ) {
                Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Verify QR")
            }
            OutlinedButton(
                onClick = { triple?.third?.let(::requestGallerySave) },
                enabled = triple != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("qr_save_png_button"),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Gallery")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { savePngSafLauncher.launch("evernia_world_qr_${System.currentTimeMillis()}.png") },
                enabled = triple != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("qr_save_png_saf_button"),
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save PNG File")
            }
            OutlinedButton(
                onClick = { saveSvgSafLauncher.launch("evernia_world_qr_${System.currentTimeMillis()}.svg") },
                enabled = triple != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("qr_save_svg_saf_button"),
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save SVG File")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    if (triple != null) {
                        val fname = "evernia_world_qr_${System.currentTimeMillis()}.png"
                        saveQrPngToMediaStore(context, triple.third, fname)
                            .onSuccess { uri ->
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_TEXT, payload)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share QR PNG"))
                            }
                            .onFailure { statusMessage = it.localizedMessage ?: "Share unavailable" }
                    }
                },
                enabled = triple != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share PNG")
            }
            OutlinedButton(
                onClick = {
                    if (triple != null) {
                        val svg = QrCodeEngine.matrixToSvg(triple.first, fgPreset.hex, bgPreset.hex)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("EVERNIA WORLD QR SVG", svg))
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, svg)
                            putExtra(Intent.EXTRA_TITLE, "evernia_world_qr.svg")
                        }
                        context.startActivity(Intent.createChooser(share, "Export QR SVG"))
                        statusMessage = "SVG copied to clipboard & opened share sheet."
                    }
                },
                enabled = triple != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text("Share SVG")
            }
        }

        // Customization Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Resolution: $sizePx × $sizePx px", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        onClick = {
                            payloadType = QrPayloadType.URL
                            primaryInput = "https://samirkumal.netlify.app"
                            secondaryInput = ""
                            tertiaryInput = "WPA"
                            quaternaryInput = ""
                            sizePxFloat = 512f
                            ecLevel = QrEcLevel.M
                            fgPreset = QrFgPresets.first()
                            bgPreset = QrBgPresets.first()
                            verifyResult = null
                            statusMessage = "Reset to defaults."
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
                Slider(value = sizePxFloat, onValueChange = { sizePxFloat = it }, valueRange = 256f..1024f)

                Text("Error Correction", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QrEcLevel.entries.forEach { lvl ->
                        FilterChip(selected = ecLevel == lvl, onClick = { ecLevel = lvl; verifyResult = null }, label = { Text(lvl.label) })
                    }
                }

                Text("Foreground Color", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QrFgPresets.forEach { p ->
                        val selected = fgPreset == p
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { fgPreset = p; verifyResult = null },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(p.color)
                                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                            )
                        }
                    }
                }

                Text("Background Color", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QrBgPresets.forEach { p ->
                        val selected = bgPreset == p
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { bgPreset = p; verifyResult = null },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(p.color)
                                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Generated using ZXing standard ISO/IEC 18004 QR encoding. Encodes exact payload: ${payload.take(120)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
