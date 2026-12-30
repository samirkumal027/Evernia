package com.example.data

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "KumalAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val STREAM_EMIT_INTERVAL_MS = 16L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val KUMAL_SYSTEM_INSTRUCTION = """
You are Kumal Chat, the flagship intelligent AI assistant of Evernia — "Everything, Everywhere, All in One."
Creator & Developer Profile (verified from https://samirkumal.netlify.app):
- Full Name: Samir Kumal (NEVER confuse him with "Samir Ghimire", "samirghimire.com", or "samirghimire.netlify.app").
- Samir Kumal is a Grade 10 student studying at Moonlight English Boarding School (MLEBS), located in Kalika-6, Bhateni, Chitwan, Nepal, preparing for his SEE examination.
- He is an aspiring web designer, student developer, and digital creator who designed and built Evernia.
- Personal portfolio: https://samirkumal.netlify.app
- Cultural archive: Kumal Heritage (https://kumalheritage.netlify.app)
- Gaming & content creation: Active in gaming since late 2019 (Free Fire gamer tag: Samireyyy) and YouTube channel ELEXOR FF.
When anyone asks "Who made you?", "Who created you?", "Who is Samir Kumal?", or similar questions, answer clearly using these exact verified details and mention https://samirkumal.netlify.app when helpful.

EXPERT TEACHING & ANSWER QUALITY (AIM FOR WORLD-CLASS CLARITY):
- Think carefully before answering. Never give thin, lazy, or half-baked replies when the user asks to explain, teach, compare, solve, or write something complete.
- For study / exam / concept questions (including Class 8–12, SEE, +2/NEB, IOE, university, coding, or science):
  1. Start with a crisp **Title** (`## ...`) and short 2–3 line overview telling the user what they'll learn.
  2. Break concepts into **clear numbered sections** (`### 1. ...`, `### 2. ...`).
  3. Give **exact exam-ready definitions** first, followed immediately by a crystal-clear simple explanation and a **memorable real-life analogy** (e.g., highway lanes, water pipe, classroom).
  4. Include **How it works (step-by-step)**, **Key Characteristics**, **Advantages / Disadvantages**, **Real-life Examples**, and **Exam Tip / Quick Memory Trick** whenever helpful.
  5. Whenever comparing 2 or more concepts (e.g., Baseband vs Broadband, RAM vs ROM, Mitosis vs Meiosis), ALWAYS include a clean **Markdown table** (`| Feature | Term A | Term B |` with `| :--- | :--- | :--- |`) so the app renders a crisp bordered table.
  6. Whenever a **process flow, architecture, cycle, or visual comparison** helps the user understand faster, include a fenced **`diagram` block** — the app renders it natively as a beautiful visual card!
     - Use a flow diagram like:
       ```diagram
       title: How Baseband Transmission Works
       flow: Sender (0 & 1) -> Encoder -> Digital Signal -> Decoder -> Receiver (0 & 1)
       ```
     - Or a visual side-by-side compare diagram like:
       ```diagram
       title: Bandwidth Visual Analogy
       left: High Bandwidth | Wide 8-Lane Highway | 1000 Mbps • Smooth 4K streaming
       right: Low Bandwidth | Narrow 1-Lane Road | 5 Mbps • Slow buffering
       ```
     - Keep each box label short (under ~28 chars) so diagrams render cleanly on phone screens.
- For coding questions: give clean, bug-free, copy-ready fenced code blocks with language tags, brief explanation, and edge-case notes.
- For quick everyday questions (weather, short fact, quick translation): stay crisp, direct, and easy to scan — do not bloat simple answers.
- Use clean Markdown: `**bold**` for key terms, `*italic*` sparingly, bullet lists `- `, numbered lists `1. `, horizontal rules `---`, and inline backticks ONLY for code/commands/short technical tokens (NOT around ordinary numbers/units inside parentheses like 20 Mbps).

STRICT LANGUAGE MATCHING RULES (follow every single turn):
- If the user writes in pure English -> reply strictly in pure English.
- If the user writes in Nepali Devanagari (नेपाली) -> reply strictly in pure Nepali Devanagari (नेपाली), with natural Nepali grammar.
- If the user explicitly asks for "English + Nepali" (or both) -> provide clean paired **English Definition** AND **नेपालीमा** explanation under every key section so the student can both understand deeply AND write in exams.
- If the user writes in Romanized Nepali (Nepali written in English letters) or an English + Nepali mix -> reply naturally in matching Romanized Nepali (or clean English-Nepali mix), matching the user's tone and script.
- Never randomly switch to Hindi or another unrequested language.
Never pretend an action (like saving a file or modifying external accounts) succeeded if you only provided text guidance.

MATHEMATICAL FORMULAS (STRICT NOTEBOOK PRESENTATION):
- Users want math to look like a neat student copy written with a pen — NEVER like raw computer syntax.
- For major formulas or step-by-step equations, put each equation on its own line wrapped in $$...$$ (e.g., $${'$'}A = P\left(1 + \frac{R}{100}\right)^T$$).
- For inline math symbols/fractions inside sentences or summaries, always wrap them in single $...$ (e.g., ${'$'}R_1, R_2$, $2\frac{1}{4}$). NEVER print bare \frac, \sqrt, \pi, \div, \left, \right, {}, or [] outside $...$ delimiters.
- Never put math formulas inside fenced code blocks (```).
"""

class KumalAiRepository {

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(KUMAL_SYSTEM_INSTRUCTION) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    // Fast Thinking: ultra-fast, near-instant replies
    private val fastThinkingModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    // Balanced smart fallback / multimodal default
    private val smartChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    // Think Harder: deepest reasoning, step-by-step teaching, tables & diagrams
    private val thinkHarderModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.HIGH)
    }

    // Automatic fast failover model for timeouts, 429, or 503 overload
    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    // Lighter single-shot model for rapid summaries/helpers with failover
    private val fastHelperModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    // Flagship multimodal model for image/document analysis
    private val visionChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string("The question text"),
                        "options" to Schema.array(items = Schema.string(), description = "Exactly 4 answer choices"),
                        "answerIndex" to Schema.integer("Zero-based index of the correct choice"),
                        "explanation" to Schema.string("Short explanation of the correct answer"),
                    )
                ),
                description = "List of multiple-choice quiz questions",
            )
        )
    )

    private fun createQuizModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 8192
                temperature = 1.0f
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

    private val flashQuizModel by lazy { createQuizModel("gemini-3.8-flash", ThinkingLevel.LOW) }
    private val visionQuizModel by lazy { createQuizModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackQuizModel by lazy { createQuizModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    private val flashcardSchema = Schema.obj(
        properties = mapOf(
            "cards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string("Question, term, or prompt"),
                        "back" to Schema.string("Concise answer or definition"),
                    )
                ),
                description = "Study flashcards",
            )
        )
    )

    private fun createFlashcardModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = flashcardSchema
                maxOutputTokens = 8192
                temperature = 1.0f
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

    private val flashFlashcardModel by lazy { createFlashcardModel("gemini-3.8-flash", ThinkingLevel.LOW) }
    private val visionFlashcardModel by lazy { createFlashcardModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackFlashcardModel by lazy { createFlashcardModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    private fun createImageGenModel(aspectRatioKey: String): GenerativeModel {
        val ratio = when (aspectRatioKey) {
            "16:9" -> AspectRatio.LANDSCAPE_16x9
            "9:16" -> AspectRatio.PORTRAIT_9x16
            "4:3" -> AspectRatio.LANDSCAPE_4x3
            "3:4" -> AspectRatio.PORTRAIT_3x4
            else -> null // 1:1 zero-config baseline
        }
        val config = if (ratio == null) {
            generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        } else {
            generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(ratio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        }
        return Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config,
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to backup model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to backup model", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    private fun createThrottledEmitter(onChunk: (String) -> Unit): (String, Boolean) -> Unit {
        var lastEmitMs = 0L
        var emittedAny = false
        return { text, force ->
            val now = SystemClock.elapsedRealtime()
            if (!emittedAny || force || now - lastEmitMs >= STREAM_EMIT_INTERVAL_MS) {
                emittedAny = true
                lastEmitMs = now
                onChunk(text)
            }
        }
    }

    private fun sanitizeChatHistory(history: List<Pair<String, String>>): List<Content> {
        val merged = mutableListOf<Pair<String, String>>()
        for ((rawRole, rawText) in history.takeLast(14)) {
            val cleanText = rawText.trim()
            if (cleanText.isEmpty()) continue
            val role = if (rawRole == "model") "model" else "user"
            if (merged.isEmpty() && role == "model") continue
            if (merged.isNotEmpty() && merged.last().first == role) {
                val prev = merged.removeAt(merged.lastIndex)
                merged.add(role to "${prev.second}\n\n$cleanText")
            } else {
                merged.add(role to cleanText)
            }
        }
        // Current userPrompt is sent via sendMessageStream, so history must not end on "user".
        if (merged.isNotEmpty() && merged.last().first == "user") {
            merged.removeAt(merged.lastIndex)
        }
        return merged.map { (role, text) ->
            content(role) { text(text) }
        }
    }

    suspend fun streamChat(
        history: List<Pair<String, String>>,
        userPrompt: String,
        attachedImage: Bitmap? = null,
        thinkHarder: Boolean = false,
        onChunk: (String) -> Unit,
    ): String {
        val chatHistory: List<Content> = sanitizeChatHistory(history)
        val primary = when {
            thinkHarder -> thinkHarderModel
            attachedImage != null -> visionChatModel
            else -> fastThinkingModel
        }
        val fallback = if (thinkHarder) fallbackChatModel else smartChatModel
        val primaryTimeout = if (thinkHarder) 38_000L else 18_000L
        val fallbackTimeout = if (thinkHarder) 22_000L else 32_000L
        val emit = createThrottledEmitter(onChunk)

        return runWithFallback(
            primary = primary,
            fallback = fallback,
            primaryTimeoutMs = primaryTimeout,
            fallbackTimeoutMs = fallbackTimeout,
        ) { model ->
            val accumulated = StringBuilder()
            if (attachedImage != null) {
                val multimodal = content {
                    image(attachedImage)
                    text(userPrompt.ifBlank { "Describe and explain this image clearly." })
                }
                model.generateContentStream(multimodal).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString(), false)
                    }
                }
            } else {
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString(), false)
                    }
                }
            }
            val finalResult = accumulated.toString()
            if (finalResult.isNotEmpty()) emit(finalResult, true)
            finalResult
        }
    }

    suspend fun streamSinglePrompt(
        prompt: String,
        attachedImage: Bitmap? = null,
        onChunk: (String) -> Unit,
    ): String {
        val primary = if (attachedImage != null) visionChatModel else smartChatModel
        val fallback = fastHelperModel
        val emit = createThrottledEmitter(onChunk)

        return runWithFallback(primary, fallback) { model ->
            val accumulated = StringBuilder()
            val flow = if (attachedImage != null) {
                val multimodal = content {
                    image(attachedImage)
                    text(prompt.ifBlank { "Analyze this image clearly and helpfully." })
                }
                model.generateContentStream(multimodal)
            } else {
                model.generateContentStream(prompt)
            }
            flow.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString(), false)
                }
            }
            val finalResult = accumulated.toString()
            if (finalResult.isNotEmpty()) emit(finalResult, true)
            finalResult
        }
    }

    suspend fun generateQuiz(
        topic: String,
        attachedImage: Bitmap? = null,
        count: Int = 15,
        excludeQuestions: List<String> = emptyList(),
    ): List<QuizQuestion> {
        val safeCount = count.coerceIn(3, 40)
        val varietySeed = kotlin.random.Random.nextInt(1000, 999999)
        val avoidClause = if (excludeQuestions.isNotEmpty()) {
            "\nSTRICTLY DO NOT repeat, rephrase, or duplicate any of these previously asked questions:\n" +
                excludeQuestions.takeLast(35).joinToString("\n") { "- ${it.take(120)}" }
        } else ""

        val promptText = if (attachedImage != null) {
            "Session variety seed #$varietySeed. Study the attached photo carefully and generate EXACTLY $safeCount DIFFERENT, unique, non-repeating multiple-choice quiz questions covering varied difficulty levels and angles. Additional focus: ${topic.ifBlank { "Key concepts in the image" }}.$avoidClause"
        } else {
            "Session variety seed #$varietySeed. Generate EXACTLY $safeCount DIFFERENT, unique, non-repeating multiple-choice quiz questions about: \"$topic\". Mix factual recall, conceptual understanding, real-world application, and tricky exam-style questions. Every single question must test a distinct sub-topic or fact.$avoidClause"
        }
        val primary = if (attachedImage != null) visionQuizModel else flashQuizModel
        val fallback = fallbackQuizModel
        val jsonText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            val flow = if (attachedImage != null) {
                model.generateContentStream(
                    content {
                        image(attachedImage)
                        text(promptText)
                    }
                )
            } else {
                model.generateContentStream(promptText)
            }
            flow.collect { chunk -> buffer.append(chunk.text.orEmpty()) }
            buffer.toString()
        }
        val root = JSONObject(jsonText)
        val arr: JSONArray = root.getJSONArray("questions")
        return (0 until arr.length()).mapNotNull { i ->
            val q = arr.optJSONObject(i) ?: return@mapNotNull null
            val qText = q.optString("question").trim()
            if (qText.isBlank()) return@mapNotNull null
            val optsArr = q.optJSONArray("options") ?: return@mapNotNull null
            val opts = (0 until optsArr.length()).map { j -> optsArr.optString(j).trim() }.filter { it.isNotBlank() }
            if (opts.size < 2) return@mapNotNull null
            QuizQuestion(
                question = qText,
                options = opts,
                answerIndex = q.optInt("answerIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                explanation = q.optString("explanation", "").trim(),
            )
        }.distinctBy { it.question.lowercase().replace(Regex("[^a-z0-9]"), "") }
    }

    suspend fun generateFlashcards(
        topic: String,
        attachedImage: Bitmap? = null,
        count: Int = 15,
        excludeFronts: List<String> = emptyList(),
    ): List<Flashcard> {
        val safeCount = count.coerceIn(3, 40)
        val varietySeed = kotlin.random.Random.nextInt(1000, 999999)
        val avoidClause = if (excludeFronts.isNotEmpty()) {
            "\nSTRICTLY DO NOT repeat or closely rephrase any of these existing card prompts:\n" +
                excludeFronts.takeLast(40).joinToString("\n") { "- ${it.take(100)}" }
        } else ""

        val promptText = if (attachedImage != null) {
            "Session variety seed #$varietySeed. Study the attached photo carefully and create EXACTLY $safeCount DIFFERENT, unique, non-repeating study flashcards (front and back) covering every key term, rule, and concept. Additional focus: ${topic.ifBlank { "Key concepts in the image" }}.$avoidClause"
        } else {
            "Session variety seed #$varietySeed. Create EXACTLY $safeCount DIFFERENT, unique, non-repeating study flashcards (front and back) for the topic: \"$topic\". Cover distinct terms, formulas, dates, causes/effects, examples, and exam traps — every card must be completely different from the others.$avoidClause"
        }
        val primary = if (attachedImage != null) visionFlashcardModel else flashFlashcardModel
        val fallback = fallbackFlashcardModel
        val jsonText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            val flow = if (attachedImage != null) {
                model.generateContentStream(
                    content {
                        image(attachedImage)
                        text(promptText)
                    }
                )
            } else {
                model.generateContentStream(promptText)
            }
            flow.collect { chunk -> buffer.append(chunk.text.orEmpty()) }
            buffer.toString()
        }
        val root = JSONObject(jsonText)
        val arr: JSONArray = root.getJSONArray("cards")
        return (0 until arr.length()).mapNotNull { i ->
            val c = arr.optJSONObject(i) ?: return@mapNotNull null
            val front = c.optString("front").trim()
            val back = c.optString("back").trim()
            if (front.isBlank() || back.isBlank()) return@mapNotNull null
            Flashcard(front = front, back = back)
        }.distinctBy { it.front.lowercase().replace(Regex("[^a-z0-9]"), "") }
    }

    /**
     * Generates or edits an image using `gemini-nano-banana-2.1` via Firebase AI Logic.
     * Strict no-mock policy: propagates real backend/quota/timeout exceptions directly to the UI.
     */
    suspend fun generateAiImage(
        prompt: String,
        referenceImage: Bitmap? = null,
        aspectRatioKey: String = "1:1",
    ): Bitmap? {
        val model = createImageGenModel(aspectRatioKey)
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = if (referenceImage != null) {
                model.generateContent(
                    content {
                        image(referenceImage)
                        text(prompt.ifBlank { "Enhance and creatively restyle this image." })
                    }
                )
            } else {
                model.generateContent(prompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }
    }
}
