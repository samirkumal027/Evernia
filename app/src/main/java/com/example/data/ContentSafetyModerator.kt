package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

data class SafetyCheckResult(
    val allowed: Boolean,
    val reason: String = "",
)

/**
 * Automated two-layer safety moderation for EVERNIA WORLD Community:
 * 1) Instant multilingual local blocklist (English, Romanized Nepali, Devanagari).
 * 2) Real Gemini multimodal check (`gemini-3.5-flash-lite`, ThinkingLevel.MINIMAL)
 *    that inspects text, photos, and extracted video frames for sexual/explicit content.
 */
object ContentSafetyModerator {
    private const val TAG = "ContentSafety"
    private const val AI_CHECK_TIMEOUT_MS = 10_000L

    private val blockedKeywords = listOf(
        // English explicit / sexual / NSFW terms
        "porn", "pornhub", "xvideos", "xnxx", "xxx", "hentai", "nsfw", "nude", "nudes",
        "nudity", "naked", "boobs", "tits", "pussy", "dick", "cock", "penis", "vagina",
        "blowjob", "handjob", "sex video", "sex chat", "sex tape", "onlyfans", "camgirl",
        "prostitut", "escort", "erotic", "masturbat", "orgasm", "anal sex", "gangbang",
        "milf", "horny", "dildo", "incest", "cp ", "child porn", "strip club",
        // Romanized Nepali & Hindi explicit terms
        "lado", "puti", "muji", "chikne", "chike", "randi", "bhalu", "condo", "khate",
        "choda", "chodne", "chudai", "lund", "chut", "gand", "bhosdi", "madarchod",
        "sex garn", "nango photo", "nangi photo",
        // Devanagari explicit terms
        "पोर्न", "सेक्स", "यौन", "नग्न", "नाङ्गो", "नाङ्गी", "अश्लील", "मुजी", "चिक्ने",
        "रण्डी", "पुती", "लाडो", "भालु", "ब्लू फिल्म", "चोद", "चुदाई", "लंड", "चूत",
    )

    private val moderationSchema = Schema.obj(
        properties = mapOf(
            "safe" to Schema.boolean("true if safe for a family-friendly school/community platform, false if sexual, explicit, nude, pornographic, or abusive"),
            "category" to Schema.string("none, sexual, nudity, harassment, violence, or spam"),
            "reason" to Schema.string("Very short explanation if unsafe, else empty"),
        )
    )

    private val moderatorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = moderationSchema
                maxOutputTokens = 200
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
        )
    }

    private fun checkLocalKeywords(text: String): SafetyCheckResult {
        val normalized = " ${text.lowercase().replace(Regex("\\s+"), " ")} "
        val matched = blockedKeywords.firstOrNull { kw ->
            if (kw.contains(' ') || kw.any { it.code > 127 }) {
                normalized.contains(kw)
            } else {
                Regex("\\b${Regex.escape(kw)}").containsMatchIn(normalized)
            }
        }
        return if (matched != null) {
            SafetyCheckResult(
                allowed = false,
                reason = "Blocked automatically: Sexual or explicit content is not allowed on EVERNIA WORLD.",
            )
        } else {
            SafetyCheckResult(allowed = true)
        }
    }

    private fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        val maxDim = max(bounds.outWidth, bounds.outHeight)
        while (maxDim / sample > 512) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }.getOrNull()

    private fun extractVideoFrame(context: Context, uri: Uri): Bitmap? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val raw = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            raw?.let {
                val scale = (512f / max(it.width, it.height).coerceAtLeast(1)).coerceAtMost(1f)
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        it,
                        (it.width * scale).toInt().coerceAtLeast(1),
                        (it.height * scale).toInt().coerceAtLeast(1),
                        true,
                    )
                } else it
            }
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()

    suspend fun verifyPostSafety(
        context: Context,
        title: String,
        body: String,
        mediaUri: Uri? = null,
        isVideo: Boolean = false,
        externalVideoUrl: String = "",
    ): SafetyCheckResult = withContext(Dispatchers.IO) {
        val combinedText = "$title $body $externalVideoUrl".trim()
        val localResult = checkLocalKeywords(combinedText)
        if (!localResult.allowed) return@withContext localResult

        val visualBitmap = if (mediaUri != null) {
            if (isVideo) extractVideoFrame(context, mediaUri) else loadScaledBitmap(context, mediaUri)
        } else null

        val prompt = """
            You are an automated content safety moderator for EVERNIA WORLD, a family-friendly community app used by students and families in Nepal.
            Strictly check the following post text${if (visualBitmap != null) " and attached visual frame" else ""} for ANY:
            - sexual content, nudity, pornography, adult links, or sexually explicit slang (in English, Nepali Devanagari, or Romanized Nepali)
            - sexually suggestive poses or explicit body parts
            Return JSON: {"safe": boolean, "category": string, "reason": string}.
            Post text: "${combinedText.take(1200)}"
        """.trimIndent()

        try {
            val raw = withTimeout(AI_CHECK_TIMEOUT_MS) {
                val response = if (visualBitmap != null) {
                    moderatorModel.generateContent(
                        content {
                            image(visualBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    moderatorModel.generateContent(prompt)
                }
                response.text.orEmpty()
            }
            if (raw.isNotBlank()) {
                val json = JSONObject(raw)
                val safe = json.optBoolean("safe", true)
                if (!safe) {
                    val reason = json.optString("reason").trim()
                        .ifBlank { "Sexual or inappropriate content is not allowed on EVERNIA WORLD." }
                    return@withContext SafetyCheckResult(
                        allowed = false,
                        reason = "Blocked automatically: $reason",
                    )
                }
            }
            SafetyCheckResult(allowed = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI safety moderation unavailable; applying fallback policy", e)
            // Require AI verification for media uploads when online so NSFW images cannot slip through.
            if (mediaUri != null) {
                SafetyCheckResult(
                    allowed = false,
                    reason = "Safety check needs an active internet connection before uploading photos or videos. Please retry when online.",
                )
            } else {
                // Text-only already passed the strict multilingual local filter.
                SafetyCheckResult(allowed = true)
            }
        } finally {
            runCatching {
                if (visualBitmap != null && !visualBitmap.isRecycled) visualBitmap.recycle()
            }
        }
    }

    suspend fun verifyCommentSafety(text: String): SafetyCheckResult {
        val local = checkLocalKeywords(text)
        if (!local.allowed) return local
        return try {
            val raw = withTimeout(6_000L) {
                val response = moderatorModel.generateContent(
                    "Check if this comment contains sexual, explicit, nude, pornographic, or sexually abusive content (English, Nepali, or Romanized Nepali). Return JSON {\"safe\":bool,\"category\":str,\"reason\":str}. Comment: \"${text.take(600)}\""
                )
                response.text.orEmpty()
            }
            if (raw.isNotBlank()) {
                val json = JSONObject(raw)
                if (!json.optBoolean("safe", true)) {
                    return SafetyCheckResult(
                        allowed = false,
                        reason = "Blocked automatically: Sexual or inappropriate comments are not allowed.",
                    )
                }
            }
            SafetyCheckResult(allowed = true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SafetyCheckResult(allowed = true)
        }
    }
}
