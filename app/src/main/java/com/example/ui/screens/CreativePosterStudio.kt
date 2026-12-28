package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.ui.components.ToolPhotoAttachBar
import com.example.ui.components.saveBitmapPngToGallery
import com.example.ui.components.shareBitmapImage
import com.example.ui.theme.EverniaSuccess
import com.example.ui.viewmodel.EverniaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

private data class PosterTheme(
    val id: String,
    val label: String,
    val bgStart: Int,
    val bgEnd: Int,
    val accent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val badgeBg: Int,
    val badgeText: Int,
)

private val POSTER_THEMES = listOf(
    PosterTheme("midnight", "Midnight", 0xFF0E1326.toInt(), 0xFF201540.toInt(), 0xFF38BDF8.toInt(), AColor.WHITE, 0xFFD0D8F0.toInt(), 0xFF22D3EE.toInt(), 0xFF061523.toInt()),
    PosterTheme("sunset", "Sunset", 0xFF3B122A.toInt(), 0xFF9A3412.toInt(), 0xFFFBBF24.toInt(), AColor.WHITE, 0xFFFEEAD3.toInt(), 0xFFF59E0B.toInt(), 0xFF2C1300.toInt()),
    PosterTheme("emerald", "Emerald", 0xFF052E2B.toInt(), 0xFF065F46.toInt(), 0xFF34D399.toInt(), AColor.WHITE, 0xFFD1FAE5.toInt(), 0xFF10B981.toInt(), 0xFF04261B.toInt()),
    PosterTheme("ivory", "Ivory", 0xFFFFFBF5.toInt(), 0xFFEFE4D6.toInt(), 0xFF0F766E.toInt(), 0xFF1C1917.toInt(), 0xFF57534E.toInt(), 0xFF0F766E.toInt(), AColor.WHITE),
    PosterTheme("crimson", "Sale Red", 0xFF450A0A.toInt(), 0xFF991B1B.toInt(), 0xFFFDE047.toInt(), AColor.WHITE, 0xFFFEE2E2.toInt(), 0xFFFACC15.toInt(), 0xFF422006.toInt()),
    PosterTheme("ocean", "Ocean", 0xFF0C2340.toInt(), 0xFF0284C7.toInt(), 0xFFBAE6FD.toInt(), AColor.WHITE, 0xFFE0F2FE.toInt(), 0xFF38BDF8.toInt(), 0xFF082F49.toInt()),
)

private fun renderPosterBitmap(
    photo: Bitmap?,
    theme: PosterTheme,
    ratioKey: String,
    headline: String,
    tagline: String,
    badge: String,
    footer: String,
): Bitmap {
    val (width, height) = when (ratioKey) {
        "4:5" -> 1080 to 1350
        "4:3" -> 1280 to 960
        "16:9" -> 1280 to 720
        else -> 1080 to 1080
    }
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)

    // 1. Background gradient
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            theme.bgStart, theme.bgEnd, Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    val pad = (width * 0.065f)

    // 2. Decorative subtle glow accents when no photo fills the frame
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.accent
        alpha = 40
    }
    canvas.drawCircle(width * 0.88f, height * 0.16f, width * 0.30f, glowPaint)
    glowPaint.alpha = 24
    canvas.drawCircle(width * 0.10f, height * 0.86f, width * 0.28f, glowPaint)

    // 3. Draw attached photo with rounded framing (or full-bleed dark-scrim for banners)
    val isBanner = ratioKey == "16:9"
    if (photo != null && !photo.isRecycled) {
        val frameRect = if (isBanner) {
            RectF(width * 0.52f, pad, width - pad, height - pad)
        } else {
            RectF(pad, pad, width - pad, height * 0.56f)
        }
        val radius = 36f
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(frameRect, radius, radius, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        // Center-crop scale
        val scale = max(frameRect.width() / photo.width.toFloat(), frameRect.height() / photo.height.toFloat())
        val drawW = photo.width * scale
        val drawH = photo.height * scale
        val left = frameRect.centerX() - drawW / 2f
        val top = frameRect.centerY() - drawH / 2f
        val srcRect = Rect(0, 0, photo.width, photo.height)
        val dstRect = RectF(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(photo, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))

        // Subtle vignette for polish
        val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, frameRect.top, 0f, frameRect.bottom,
                intArrayOf(AColor.TRANSPARENT, AColor.argb(90, 0, 0, 0)),
                floatArrayOf(0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(frameRect, scrim)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = theme.accent
            alpha = 140
        }
        canvas.drawRoundRect(frameRect, radius, radius, borderPaint)
    } else if (!isBanner) {
        // Sleek geometric graphic artwork placeholder inside the top visual area (offline editorial design!)
        val frameRect = RectF(pad, pad, width - pad, height * 0.52f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accent
            alpha = 26
        }
        canvas.drawRoundRect(frameRect, 40f, 40f, cardPaint)
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            color = theme.accent
            alpha = 120
        }
        canvas.drawCircle(frameRect.centerX(), frameRect.centerY(), frameRect.height() * 0.28f, ringPaint)
        ringPaint.strokeWidth = 3f
        ringPaint.alpha = 80
        canvas.drawCircle(frameRect.centerX(), frameRect.centerY(), frameRect.height() * 0.39f, ringPaint)
    }

    // 4. Optional badge pill (price / offer / tag)
    val cleanBadge = badge.trim()
    val textAreaLeft = pad
    val textAreaWidth = if (isBanner && photo != null) (width * 0.43f).toInt() else (width - pad * 2).toInt()
    var cursorY = if (isBanner) pad + 26f else height * 0.60f

    if (cleanBadge.isNotEmpty()) {
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.badgeText
            textSize = if (isBanner) 30f else 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tw = badgeTextPaint.measureText(cleanBadge.uppercase())
        val pillH = if (isBanner) 54f else 66f
        val pillPadH = 28f
        val pillRect = RectF(textAreaLeft, cursorY, (textAreaLeft + tw + pillPadH * 2f).coerceAtMost(textAreaLeft + textAreaWidth), cursorY + pillH)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.badgeBg }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillPaint)
        val fm = badgeTextPaint.fontMetrics
        val baseline = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(cleanBadge.uppercase(), pillRect.left + pillPadH, baseline, badgeTextPaint)
        cursorY = pillRect.bottom + (if (isBanner) 24f else 30f)
    }

    // 5. Headline (auto-wrapped via StaticLayout)
    val cleanHead = headline.trim().ifBlank { "EVERNIA WORLD" }
    val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.textPrimary
        textSize = when {
            isBanner && cleanHead.length > 26 -> 44f
            isBanner -> 56f
            cleanHead.length > 32 -> 56f
            cleanHead.length > 18 -> 68f
            else -> 80f
        }
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val headLayout = StaticLayout.Builder.obtain(cleanHead, 0, cleanHead.length, headPaint, textAreaWidth.coerceAtLeast(100))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(6f, 1.05f)
        .setMaxLines(3)
        .build()
    canvas.save()
    canvas.translate(textAreaLeft, cursorY)
    headLayout.draw(canvas)
    canvas.restore()
    cursorY += headLayout.height + 18f

    // 6. Tagline / subtitle
    val cleanTag = tagline.trim()
    if (cleanTag.isNotEmpty()) {
        val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textSecondary
            textSize = if (isBanner) 28f else 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val tagLayout = StaticLayout.Builder.obtain(cleanTag, 0, cleanTag.length, tagPaint, textAreaWidth.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .setMaxLines(3)
            .build()
        canvas.save()
        canvas.translate(textAreaLeft, cursorY)
        tagLayout.draw(canvas)
        canvas.restore()
    }

    // 7. Divider + Footer brand / contact bar
    val footerY = height - pad - 44f
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.accent
        alpha = 140
        strokeWidth = 3f
    }
    canvas.drawLine(textAreaLeft, footerY - 22f, textAreaLeft + textAreaWidth, footerY - 22f, linePaint)

    val footerText = footer.trim().ifBlank { "EVERNIA WORLD" }
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = theme.accent
        textSize = if (isBanner) 24f else 29f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(footerText, textAreaLeft, footerY + 12f, footerPaint)

    return out
}

@Composable
fun CreativePosterStudioTool(
    viewModel: EverniaViewModel,
    initialTab: Int = 0,
    presetMode: String = "poster",
) {
    VisualPosterDesignerTab(presetMode = presetMode)
}

@Composable
private fun VisualPosterDesignerTab(presetMode: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBusiness = presetMode == "business"

    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var ratioKey by remember { mutableStateOf("1:1") }
    var theme by remember { mutableStateOf(if (isBusiness) POSTER_THEMES[4] else POSTER_THEMES[0]) }
    var headline by remember {
        mutableStateOf(if (isBusiness) "Special Offer Today" else "Welcome to EVERNIA WORLD")
    }
    var tagline by remember {
        mutableStateOf(if (isBusiness) "Fresh stock available with fast delivery across Nepal." else "Create, share, and inspire with bold visuals.")
    }
    var badge by remember { mutableStateOf(if (isBusiness) "20% OFF" else "FEATURED") }
    var footer by remember { mutableStateOf(if (isBusiness) "Your Shop • +977 98XXXXXXXX" else "Designed on EVERNIA WORLD") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val previewBitmap = remember(photo, theme, ratioKey, headline, tagline, badge, footer) {
        renderPosterBitmap(photo, theme, ratioKey, headline, tagline, badge, footer)
    }

    val previewRatio = when (ratioKey) {
        "4:5" -> 0.8f
        "4:3" -> 4f / 3f
        "16:9" -> 16f / 9f
        else -> 1f
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isBusiness) "Product Ad & Poster Maker" else "Visual Poster & Card Designer",
            style = MaterialTheme.typography.titleLarge,
        )

        // Live WYSIWYG Preview
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Poster live preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(previewRatio)
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
        }

        // Photo Picker
        ToolPhotoAttachBar(
            bitmap = photo,
            onBitmapChanged = { photo = it; feedback = null },
            buttonLabel = if (isBusiness) "Add Product Photo" else "Add Photo to Design",
            attachedHint = "Photo applied to poster layout",
            maxSide = 1280,
            testTagPrefix = "poster_photo",
        )

        // Format Ratio
        Text("Format", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("1:1" to "1:1 Post", "4:5" to "4:5 Flyer", "4:3" to "4:3 Standard", "16:9" to "16:9 Banner").forEach { (key, label) ->
                FilterChip(
                    selected = ratioKey == key,
                    onClick = { ratioKey = key },
                    label = { Text(label) },
                )
            }
        }

        // Color Theme Swatches
        Text("Theme Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            POSTER_THEMES.forEach { t ->
                val selected = theme.id == t.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(t.bgStart),
                    border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { theme = t },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(t.accent)),
                        )
                        Text(
                            text = t.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(t.textPrimary),
                        )
                    }
                }
            }
        }

        // Text Controls
        OutlinedTextField(
            value = headline,
            onValueChange = { headline = it.take(140) },
            label = { Text("Headline") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("poster_headline_input"),
        )
        OutlinedTextField(
            value = tagline,
            onValueChange = { tagline = it.take(320) },
            label = { Text("Tagline / Details") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = badge,
                onValueChange = { badge = it.take(40) },
                label = { Text("Badge / Price") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = footer,
                onValueChange = { footer = it.take(90) },
                label = { Text("Brand / Contact") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        // Save / Share HD PNG Actions
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    scope.launch {
                        isSaving = true
                        val res = withContext(Dispatchers.IO) {
                            saveBitmapPngToGallery(context, previewBitmap, if (isBusiness) "evernia_ad" else "evernia_poster")
                        }
                        isSaving = false
                        feedback = res.fold(
                            onSuccess = { "Saved HD PNG to Gallery (Pictures/Evernia World)." },
                            onFailure = { it.message ?: "Could not save poster." },
                        )
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("poster_save_button"),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isSaving) "Saving…" else "Save PNG")
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        isSaving = true
                        val res = withContext(Dispatchers.IO) {
                            shareBitmapImage(context, previewBitmap, "Share Poster", "evernia_poster")
                        }
                        isSaving = false
                        res.onFailure { feedback = it.message ?: "Could not share poster." }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("poster_share_button"),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share")
            }
        }

        feedback?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = if (it.startsWith("Saved")) EverniaSuccess else MaterialTheme.colorScheme.error,
            )
        }
    }
}
