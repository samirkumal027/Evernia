package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Decodes and downscales a picked image URI on [Dispatchers.IO] to keep the UI thread responsive
 * and multimodal uploads fast and lightweight.
 */
suspend fun decodeScaledBitmapAsync(
    context: Context,
    uri: Uri,
    maxSide: Int = 768,
): Bitmap? = withContext(Dispatchers.IO) {
    val appCtx = context.applicationContext
    try {
        val raw: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(appCtx.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = maxOf(w, h)
                if (largest > maxSide && maxSide > 0) {
                    val scale = maxSide.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * scale).toInt().coerceAtLeast(1),
                        (h * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            appCtx.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
        if (raw == null) return@withContext null
        val largest = maxOf(raw.width, raw.height)
        if (largest > maxSide && maxSide > 0) {
            val scale = maxSide.toFloat() / largest.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true,
            )
            if (scaled !== raw && !raw.isRecycled) raw.recycle()
            scaled
        } else {
            raw
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Saves a [Bitmap] as a high-quality PNG in `Pictures/Evernia World` via MediaStore.
 */
fun saveBitmapPngToGallery(
    context: Context,
    bitmap: Bitmap,
    filenamePrefix: String = "evernia_world",
): Result<Uri> = runCatching {
    val safePrefix = filenamePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "evernia_world" }
    val filename = "${safePrefix}_${System.currentTimeMillis()}.png"
    val resolver = context.applicationContext.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Evernia World")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Could not create Gallery entry.")
    try {
        val out = resolver.openOutputStream(uri) ?: error("Could not open image output stream.")
        out.use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                error("Could not encode PNG image.")
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
    } catch (e: Exception) {
        resolver.delete(uri, null, null)
        throw e
    }
    uri
}

/**
 * Saves a PNG to Gallery via MediaStore and opens the system Share sheet for that image URI.
 */
fun shareBitmapImage(
    context: Context,
    bitmap: Bitmap,
    shareTitle: String = "Share from EVERNIA WORLD",
    filenamePrefix: String = "evernia_share",
): Result<Uri> = saveBitmapPngToGallery(context, bitmap, filenamePrefix).onSuccess { uri ->
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, shareTitle))
}

/**
 * Zero-permission photo attachment bar for AI, business, creative, and study tools.
 */
@Composable
fun ToolPhotoAttachBar(
    bitmap: Bitmap?,
    onBitmapChanged: (Bitmap?) -> Unit,
    modifier: Modifier = Modifier,
    buttonLabel: String = "Attach Photo (Optional)",
    attachedHint: String = "Photo attached — ready for visual analysis",
    maxSide: Int = 768,
    testTagPrefix: String = "tool_photo",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDecoding by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isDecoding = true
                val decoded = decodeScaledBitmapAsync(context, uri, maxSide = maxSide)
                isDecoding = false
                if (decoded != null) {
                    onBitmapChanged(decoded)
                }
            }
        }
    }

    if (bitmap == null) {
        OutlinedButton(
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            enabled = !isDecoding,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("${testTagPrefix}_attach_button"),
        ) {
            if (isDecoding) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Loading photo…")
            } else {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(buttonLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    } else {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Attached photo preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = attachedHint,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${bitmap.width}×${bitmap.height} px",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_replace_button"),
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Change photo", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(
                    onClick = { onBitmapChanged(null) },
                    modifier = Modifier.testTag("${testTagPrefix}_remove_button"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
