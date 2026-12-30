package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiStreamState
import com.example.data.CommunityPost
import com.example.data.EverniaCatalog
import com.example.data.ExpenseEntry
import com.example.data.Flashcard
import com.example.data.QuizQuestion
import com.example.data.UiState
import com.example.data.WeatherData
import com.example.data.WorkspaceNote
import com.example.data.WorkspaceTask
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.latexToCleanNotebookText
import com.example.ui.components.ToolPhotoAttachBar
import com.example.ui.theme.EverniaSuccess
import com.example.ui.viewmodel.EverniaViewModel
import java.util.Locale

@Composable
fun AiPromptStudioTool(viewModel: EverniaViewModel, preset: String) {
    val context = LocalContext.current
    val state by viewModel.toolAiState.collectAsStateWithLifecycle()
    val presetMeta = remember(preset) {
        when (preset) {
            "writing" -> Triple("AI Writing Assistant", "Write a clear, engaging draft for: ", "Attach reference photo (optional)")
            "summary" -> Triple("AI Summarizer", "Summarize the key points clearly with bullet highlights: ", "Attach page or note photo")
            "coding" -> Triple(
                "AI Coding Lab",
                "You are an expert senior software engineer. Always wrap every code snippet inside properly tagged Markdown fenced code blocks (like ```kotlin, ```python, ```javascript, ```html, ```java, ```cpp) so the user can copy each block cleanly. Provide clean working code, brief explanation, and edge cases for: ",
                "Attach code screenshot / error photo",
            )
            "brainstorm" -> Triple("AI Brainstorming", "Give 8 creative, practical ideas for: ", "Attach inspiration photo")
            "tutor" -> Triple("AI Tutor", "Teach me step-by-step like a patient expert tutor with an example and mini practice question: ", "Attach homework / question photo")
            "solver" -> Triple(
                "Homework & Exam Photo Solver",
                "Solve this problem completely step-by-step. Show every formula used, intermediate calculations, final boxed answer, and a quick check/tip to avoid common mistakes: ",
                "Snap / Attach Question Photo",
            )
            "mindmap" -> Triple(
                "Mind-Map & Memory Tricks",
                "Turn this topic or note photo into: (1) a clear indented mind-map outline, (2) 5 key definitions, (3) memorable mnemonics/tricks to remember it fast, and (4) 3 rapid-fire recall questions: ",
                "Attach chapter / notes photo",
            )
            "feynman" -> Triple(
                "Feynman Simplifier (ELI10)",
                "Explain this concept so clearly that a 10-year-old understands it instantly. Use a vivid real-life analogy, zero unexplained jargon, then give a 3-bullet 'Exam Ready' technical summary and 2 self-test questions: ",
                "Attach confusing textbook page",
            )
            "essay_grade" -> Triple(
                "Essay & Answer Grader",
                "Grade this essay or exam answer out of 10 with a clear rubric (Clarity, Accuracy, Structure, Grammar). List 3 strengths, specific mistakes to fix, and provide an improved A+ rewrite: ",
                "Attach handwritten answer / essay photo",
            )
            "study_plan" -> Triple(
                "Exam Timetable Builder",
                "Build a realistic, balanced day-by-day study & revision timetable with active recall blocks, short breaks, and weak-subject priority for: ",
                "Attach syllabus / routine photo",
            )
            "story" -> Triple("Story Generator", "Write a short, vivid story about: ", "Attach scene / character photo")
            "caption" -> Triple("Social Caption Ideas", "Create 5 catchy social captions & hashtags for: ", "Attach photo to caption")
            "brand" -> Triple("Brand Name Generator", "Suggest 8 memorable brand names & taglines for: ", "Attach product / logo sketch")
            "poster" -> Triple("Poster & Content Copy", "Write punchy poster headline & layout copy for: ", "Attach poster / product photo")
            "document" -> Triple("AI Document Assistant", "Analyze and extract action items & summary from: ", "Attach document / receipt photo")
            "grammar" -> Triple("Grammar & Rewrite", "Fix grammar and polish the clarity of: ", "Attach text photo to rewrite")
            "email" -> Triple("Email & Message Writer", "Write a polite, concise email about: ", "Attach context screenshot")
            "travel" -> Triple("AI Travel Planner", "Create a 3-day travel itinerary with tips for: ", "Attach destination / map photo")
            "resume" -> Triple("AI Resume & Cover Letter", "Draft a strong resume summary & cover letter for: ", "Attach current CV photo")
            "interview" -> Triple("Interview Practice", "Give 5 interview questions with strong sample answers for: ", "Attach job post screenshot")
            "marketing" -> Triple("Product Description AI", "Write persuasive, honest product copy, bullet highlights & pricing angle for: ", "Attach product photo")
            "shopping" -> Triple("AI Buyer's Guide", "List the key comparison factors to evaluate before buying: ", "Attach product / spec photo")
            else -> Triple("Kumal AI Tool", "Help me with: ", "Attach Photo (Optional)")
        }
    }
    val starterChips = remember(preset) {
        when (preset) {
            "coding" -> listOf("Build a responsive HTML/CSS navbar", "Python script to sort CSV", "Kotlin Jetpack Compose Login UI", "Fix NullPointerException tips")
            "solver" -> listOf("Solve x² - 5x + 6 = 0", "Ohm's Law circuit example", "Balance Fe + O₂ → Fe₂O₃")
            "mindmap" -> listOf("Photosynthesis chapter", "World War II causes", "Nepali unification history")
            "feynman" -> listOf("Quantum computing", "Blockchain & crypto", "Inflation & interest rates")
            "study_plan" -> listOf("SEE exam 30-day plan", "+2 NEB Science 14-day plan", "IELTS 7+ 4-week plan")
            "essay_grade" -> listOf("Sample essay on Climate Change", "Evaluate my answer clarity")
            "marketing" -> listOf("Gaming laptop ad copy", "Handmade handicraft listing")
            "caption" -> listOf("Mountain travel photo", "Coffee shop aesthetic")
            else -> emptyList()
        }
    }
    var userInput by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var copiedMsg by remember { mutableStateOf(false) }

    val canSubmit = (userInput.isNotBlank() || attachedBitmap != null) &&
        state !is AiStreamState.Loading &&
        state !is AiStreamState.Streaming

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(presetMeta.first, style = MaterialTheme.typography.titleLarge)

        ToolPhotoAttachBar(
            bitmap = attachedBitmap,
            onBitmapChanged = { attachedBitmap = it },
            buttonLabel = presetMeta.third,
            attachedHint = "Photo attached — Kumal AI will inspect it too",
            testTagPrefix = "ai_prompt_photo",
        )

        if (starterChips.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                starterChips.forEach { chip ->
                    androidx.compose.material3.AssistChip(
                        onClick = { userInput = chip; copiedMsg = false },
                        label = { Text(chip, maxLines = 1) },
                    )
                }
            }
        }

        OutlinedTextField(
            value = userInput,
            onValueChange = { userInput = it; copiedMsg = false },
            label = { Text(if (attachedBitmap != null) "Add extra instructions (optional)" else "Describe your request") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input"),
        )
        Button(
            onClick = {
                copiedMsg = false
                val fullPrompt = if (userInput.isBlank() && attachedBitmap != null) {
                    "${presetMeta.second}Analyze the attached photo carefully and respond in full detail."
                } else {
                    presetMeta.second + userInput
                }
                viewModel.runToolAiPrompt(fullPrompt, attachedBitmap)
            },
            enabled = canSubmit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("ai_prompt_submit"),
        ) {
            Text(if (attachedBitmap != null) "Analyze Photo & Generate" else "Generate with Kumal AI")
        }

        when (val s = state) {
            is AiStreamState.Loading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Generating response…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is AiStreamState.Streaming -> Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) { FormattedMessageText(s.text, modifier = Modifier.padding(16.dp)) }
            is AiStreamState.Done -> Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FormattedMessageText(s.text)
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(presetMeta.first, latexToCleanNotebookText(s.text)))
                                copiedMsg = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ai_prompt_copy_all"),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedMsg) "Copied!" else "Copy All")
                        }
                    }
                }
            }
            is AiStreamState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            else -> Unit
        }
    }
}

@Composable
fun AiTranslatorTool(viewModel: EverniaViewModel) {
    val context = LocalContext.current
    val state by viewModel.toolAiState.collectAsStateWithLifecycle()
    val languages = listOf(
        "Auto Detect", "English", "Nepali", "Hindi", "Spanish", "French",
        "German", "Arabic", "Japanese", "Korean", "Chinese", "Bengali",
        "Portuguese", "Russian", "Turkish", "Indonesian", "Vietnamese",
    )
    var source by remember { mutableStateOf("Auto Detect") }
    var target by remember { mutableStateOf("Nepali") }
    var text by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var copiedMsg by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("From", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            languages.forEach { lang ->
                FilterChip(selected = source == lang, onClick = { source = lang }, label = { Text(lang) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("To", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            IconButton(
                onClick = {
                    if (source != "Auto Detect") {
                        val tmp = source
                        source = target
                        target = tmp
                    }
                },
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap languages", tint = MaterialTheme.colorScheme.primary)
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            languages.filter { it != "Auto Detect" }.forEach { lang ->
                FilterChip(selected = target == lang, onClick = { target = lang }, label = { Text(lang) })
            }
        }

        ToolPhotoAttachBar(
            bitmap = attachedBitmap,
            onBitmapChanged = { attachedBitmap = it },
            buttonLabel = "Translate from Photo (Sign, Menu, Doc)",
            attachedHint = "Photo attached — visible text will be translated",
            testTagPrefix = "translator_photo",
        )

        OutlinedTextField(
            value = text,
            onValueChange = { text = it; copiedMsg = false },
            label = { Text(if (attachedBitmap != null) "Extra text or note (optional)" else "Enter text to translate") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                copiedMsg = false
                val fromClause = if (source == "Auto Detect") "the detected language" else source
                val prompt = if (attachedBitmap != null && text.isBlank()) {
                    "Read all visible text in the attached image and translate it accurately and naturally from $fromClause into $target. Output only the clean final translation."
                } else if (attachedBitmap != null) {
                    "Read the text in the attached image and consider this note: \"$text\". Translate everything accurately and naturally from $fromClause into $target. Output only the final translation."
                } else {
                    "Translate the following text accurately and naturally from $fromClause into $target. Output only the final translation with no extra commentary:\n\n$text"
                }
                viewModel.runToolAiPrompt(prompt, attachedBitmap)
            },
            enabled = (text.isNotBlank() || attachedBitmap != null) &&
                state !is AiStreamState.Loading &&
                state !is AiStreamState.Streaming,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) { Text("Translate to $target") }

        when (val s = state) {
            is AiStreamState.Loading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Translating…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is AiStreamState.Streaming -> FormattedMessageText(s.text)
            is AiStreamState.Done -> Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Translation", s.text))
                                copiedMsg = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedMsg) "Copied!" else "Copy")
                        }
                    }
                }
            }
            is AiStreamState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error)
            else -> Unit
        }
    }
}

@Composable
fun AiQuizTool(viewModel: EverniaViewModel) {
    val state by viewModel.quizState.collectAsStateWithLifecycle()
    var topic by remember { mutableStateOf("History of Nepal") }
    var attachedBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var questionCount by remember { mutableIntStateOf(15) }
    var timerMinutes by remember { mutableIntStateOf(10) } // 0 = No Limit
    var answers by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    var quizSubmitted by remember { mutableStateOf(false) }

    val countOptions = remember { listOf(5, 10, 15, 20, 25, 30, 40) }
    val timerOptions = remember { listOf(0 to "No Limit", 2 to "2 min", 5 to "5 min", 10 to "10 min", 15 to "15 min", 20 to "20 min") }

    // Reset timer whenever a new quiz loads
    val successQuestions = (state as? UiState.Success<List<QuizQuestion>>)?.data
    androidx.compose.runtime.LaunchedEffect(successQuestions) {
        if (successQuestions != null) {
            answers = emptyMap()
            quizSubmitted = false
            remainingSeconds = timerMinutes * 60
        }
    }

    // Live countdown timer when quiz is active and timer > 0
    androidx.compose.runtime.LaunchedEffect(successQuestions, timerMinutes, quizSubmitted) {
        if (successQuestions != null && timerMinutes > 0 && !quizSubmitted) {
            while (remainingSeconds > 0 && !quizSubmitted) {
                kotlinx.coroutines.delay(1000L)
                remainingSeconds--
            }
            if (remainingSeconds == 0 && !quizSubmitted) {
                quizSubmitted = true
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Quiz Generator", style = MaterialTheme.typography.titleLarge)
        ToolPhotoAttachBar(
            bitmap = attachedBitmap,
            onBitmapChanged = { attachedBitmap = it },
            buttonLabel = "Attach Notes / Textbook Photo",
            attachedHint = "Photo attached — unique quiz will be built from it",
            testTagPrefix = "quiz_photo",
        )
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text(if (attachedBitmap != null) "Focus topic (optional)" else "Quiz topic") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("quiz_topic_input"),
        )

        // How many questions?
        Text("How many questions?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            countOptions.forEach { n ->
                FilterChip(
                    selected = questionCount == n,
                    onClick = { questionCount = n },
                    label = { Text("$n Qs") },
                    modifier = Modifier.testTag("quiz_count_$n"),
                )
            }
        }

        // How much time?
        Text("Time limit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            timerOptions.forEach { (mins, label) ->
                FilterChip(
                    selected = timerMinutes == mins,
                    onClick = { timerMinutes = mins },
                    label = { Text(label) },
                )
            }
        }

        Button(
            onClick = {
                answers = emptyMap()
                quizSubmitted = false
                viewModel.generateQuiz(topic, attachedBitmap, count = questionCount)
            },
            enabled = (topic.isNotBlank() || attachedBitmap != null) && state !is UiState.Loading,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("quiz_generate_button"),
        ) {
            Text(
                if (successQuestions != null) "Generate $questionCount New Different Questions"
                else "Generate $questionCount Questions"
            )
        }

        when (val s = state) {
            is UiState.Loading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Creating $questionCount unique questions…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is UiState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success<List<QuizQuestion>> -> {
                val questions = s.data
                val correctCount = questions.indices.count { i -> answers[i] == questions[i].answerIndex }
                val total = questions.size
                val answeredCount = answers.size
                val minsLeft = remainingSeconds / 60
                val secsLeft = remainingSeconds % 60

                // Live status & timer bar
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (quizSubmitted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = if (quizSubmitted) "Final Score: $correctCount / $total (${if (total > 0) (correctCount * 100 / total) else 0}%)"
                                else "Answered: $answeredCount / $total  •  Correct: $correctCount",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            if (timerMinutes > 0) {
                                Text(
                                    text = if (quizSubmitted && remainingSeconds == 0) "Time's up — auto submitted!"
                                    else "Time left: ${String.format(Locale.US, "%02d:%02d", minsLeft, secsLeft)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (remainingSeconds in 1..30) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (!quizSubmitted) {
                            OutlinedButton(
                                onClick = { quizSubmitted = true },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Finish") }
                        }
                    }
                }

                questions.forEachIndexed { idx, q ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FormattedMessageText(
                                text = "${idx + 1}. ${q.question}",
                                textColor = MaterialTheme.colorScheme.onSurface,
                            )
                            q.options.forEachIndexed { optIdx, opt ->
                                val picked = answers[idx] == optIdx
                                val reveal = answers.containsKey(idx) || quizSubmitted
                                val isRight = reveal && optIdx == q.answerIndex
                                val isWrong = picked && optIdx != q.answerIndex
                                OutlinedButton(
                                    onClick = {
                                        if (!quizSubmitted) answers = answers + (idx to optIdx)
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = "${if (isRight) "✓ " else if (isWrong) "✗ " else ""}${latexToCleanNotebookText(opt)}",
                                        color = when {
                                            isRight -> EverniaSuccess
                                            isWrong -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            if ((answers.containsKey(idx) || quizSubmitted) && q.explanation.isNotBlank()) {
                                FormattedMessageText(
                                    text = q.explanation,
                                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
fun AiFlashcardsTool(viewModel: EverniaViewModel) {
    val state by viewModel.flashcardState.collectAsStateWithLifecycle()
    var topic by remember { mutableStateOf("World Civilizations") }
    var attachedBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var cardCount by remember { mutableIntStateOf(15) }
    var deckMode by remember { mutableStateOf(true) }
    var activeIndex by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var knownSet by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var displayOrder by remember { mutableStateOf<List<Int>>(emptyList()) }

    val countOptions = remember { listOf(5, 10, 15, 20, 25, 30, 40) }
    val successCards = (state as? UiState.Success<List<Flashcard>>)?.data

    androidx.compose.runtime.LaunchedEffect(successCards) {
        if (successCards != null) {
            activeIndex = 0
            flipped = emptySet()
            knownSet = emptySet()
            displayOrder = successCards.indices.toList()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Flashcard Creator", style = MaterialTheme.typography.titleLarge)
        ToolPhotoAttachBar(
            bitmap = attachedBitmap,
            onBitmapChanged = { attachedBitmap = it },
            buttonLabel = "Attach Study Page Photo",
            attachedHint = "Photo attached — unique flashcards will match it",
            testTagPrefix = "flashcards_photo",
        )
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text(if (attachedBitmap != null) "Focus topic (optional)" else "Flashcard topic") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("flashcards_topic_input"),
        )

        Text("How many flashcards?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            countOptions.forEach { n ->
                FilterChip(
                    selected = cardCount == n,
                    onClick = { cardCount = n },
                    label = { Text("$n Cards") },
                    modifier = Modifier.testTag("flashcard_count_$n"),
                )
            }
        }

        Button(
            onClick = {
                flipped = emptySet()
                knownSet = emptySet()
                activeIndex = 0
                viewModel.generateFlashcards(topic, attachedBitmap, count = cardCount)
            },
            enabled = (topic.isNotBlank() || attachedBitmap != null) && state !is UiState.Loading,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("flashcard_generate_button"),
        ) {
            Text(
                if (successCards != null) "Generate $cardCount New Different Cards"
                else "Generate $cardCount Flashcards"
            )
        }

        when (val s = state) {
            is UiState.Loading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Creating $cardCount unique flashcards…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is UiState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success<List<Flashcard>> -> {
                val cards = s.data
                val order = if (displayOrder.size == cards.size) displayOrder else cards.indices.toList()
                if (cards.isEmpty()) {
                    Text("No flashcards returned. Please try again.")
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = deckMode,
                            onClick = { deckMode = true },
                            label = { Text("Flip Deck") },
                        )
                        FilterChip(
                            selected = !deckMode,
                            onClick = { deckMode = false },
                            label = { Text("All (${cards.size})") },
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                displayOrder = order.shuffled()
                                activeIndex = 0
                                flipped = emptySet()
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Shuffle") }
                    }

                    Text(
                        text = "Mastered: ${knownSet.size} / ${cards.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EverniaSuccess,
                    )

                    if (deckMode) {
                        val safePos = activeIndex.coerceIn(0, order.lastIndex)
                        val realIdx = order[safePos]
                        val card = cards[realIdx]
                        val showBack = realIdx in flipped
                        val isKnown = realIdx in knownSet

                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = when {
                                showBack -> MaterialTheme.colorScheme.primaryContainer
                                isKnown -> EverniaSuccess.copy(alpha = 0.14f)
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(1.5.dp, if (showBack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 210.dp)
                                .clickable { flipped = if (showBack) flipped - realIdx else flipped + realIdx }
                                .testTag("flashcard_deck_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "CARD ${safePos + 1} / ${cards.size} • ${if (showBack) "ANSWER" else "QUESTION"}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (isKnown) {
                                        Text("✓ Known", style = MaterialTheme.typography.labelSmall, color = EverniaSuccess)
                                    }
                                }
                                Spacer(Modifier.height(20.dp))
                                FormattedMessageText(
                                    text = if (showBack) card.back else card.front,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(20.dp))
                                Text(
                                    text = "Tap card to flip",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { activeIndex = if (safePos > 0) safePos - 1 else order.lastIndex },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text("Previous") }
                            OutlinedButton(
                                onClick = { knownSet = if (isKnown) knownSet - realIdx else knownSet + realIdx },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text(if (isKnown) "Unmark" else "Got It ✓") }
                            Button(
                                onClick = { activeIndex = if (safePos < order.lastIndex) safePos + 1 else 0 },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text("Next") }
                        }
                    } else {
                        order.forEachIndexed { pos, realIdx ->
                            val card = cards[realIdx]
                            val showBack = realIdx in flipped
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = if (showBack) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { flipped = if (showBack) flipped - realIdx else flipped + realIdx },
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "${pos + 1}. ${if (showBack) "ANSWER" else "PROMPT (TAP TO FLIP)"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    FormattedMessageText(
                                        text = if (showBack) card.back else card.front,
                                        textColor = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@SuppressLint("MissingPermission")
private fun locateAndFetchWeather(context: Context, viewModel: EverniaViewModel, onError: (String) -> Unit) {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    if (lm == null) {
        onError("Location service is unavailable on this device.")
        return
    }
    val bestLocation = runCatching {
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        providers.mapNotNull { provider ->
            runCatching {
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            }.getOrNull()
        }.maxByOrNull { it.time }
    }.getOrNull()

    if (bestLocation == null) {
        onError("Could not detect current GPS location. Make sure Location is turned on, or search a city name.")
        return
    }
    val cityLabel = runCatching {
        @Suppress("DEPRECATION")
        Geocoder(context, Locale.getDefault()).getFromLocation(bestLocation.latitude, bestLocation.longitude, 1)
            ?.firstOrNull()
            ?.let { addr ->
                listOfNotNull(
                    addr.locality ?: addr.subAdminArea ?: addr.adminArea,
                    addr.countryName,
                ).joinToString(", ")
            }
    }.getOrNull()
    viewModel.searchWeatherByCoords(bestLocation.latitude, bestLocation.longitude, cityLabel)
}

@Composable
fun WeatherTool(viewModel: EverniaViewModel) {
    val context = LocalContext.current
    val state by viewModel.weatherState.collectAsStateWithLifecycle()
    var city by remember { mutableStateOf("Kathmandu") }
    var locError by remember { mutableStateOf<String?>(null) }

    val locPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            locError = null
            locateAndFetchWeather(context, viewModel) { locError = it }
        } else {
            locError = "Location permission denied. You can still search any city below."
        }
    }

    fun requestCurrentLocationWeather() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            locError = null
            locateAndFetchWeather(context, viewModel) { locError = it }
        } else {
            locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = ::requestCurrentLocationWeather,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("weather_locate_button"),
        ) {
            Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Use My Current Location (GPS)")
        }

        locError?.let { err ->
            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        OutlinedTextField(
            value = city,
            onValueChange = { city = it },
            label = { Text("Or search city worldwide") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = { locError = null; viewModel.searchWeather(city) },
            enabled = city.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Get Full Weather Forecast") }

        when (val s = state) {
            is UiState.Loading -> CircularProgressIndicator()
            is UiState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success<WeatherData> -> {
                val w = s.data
                Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(w.city, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${w.temperatureC}°C", style = MaterialTheme.typography.displayLarge)
                        Text("${w.conditionLabel} • Feels like ${w.feelsLikeC}°C", style = MaterialTheme.typography.bodyMedium)
                        Text("Humidity ${w.humidity}% • Wind ${w.windKmh} km/h", style = MaterialTheme.typography.bodySmall)
                    }
                }
                // Extra full atmospheric details
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Pressure", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("${w.pressureHpa} hPa", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Rain / UV", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("${w.precipitationMm} mm • UV ${String.format(Locale.US, "%.1f", w.uvIndexMax)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (w.sunrise.isNotBlank() || w.sunset.isNotBlank()) {
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sunrise: ${w.sunrise}", style = MaterialTheme.typography.bodyMedium)
                            Text("Sunset: ${w.sunset}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Text("7-Day Forecast", style = MaterialTheme.typography.titleMedium)
                w.dailyDays.forEachIndexed { idx, day ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(day, style = MaterialTheme.typography.titleSmall)
                            Text("High ${w.dailyHighs.getOrNull(idx)}°C  /  Low ${w.dailyLows.getOrNull(idx)}°C", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
fun TriviaArenaTool() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("evernia_trivia_prefs", Context.MODE_PRIVATE) }
    var mode by remember { mutableIntStateOf(0) } // 0 = Quiz Arena, 1 = Riddles & Teasers
    var selectedCategory by remember { mutableStateOf("All") }
    var seenQuestionIds by remember { mutableStateOf(prefs.getStringSet("seen_q_ids", emptySet())?.toSet().orEmpty()) }
    var bestScore by remember { mutableIntStateOf(prefs.getInt("best_score", 0)) }
    var roundKey by remember { mutableIntStateOf(0) }

    val pool = remember(selectedCategory) {
        if (selectedCategory == "All") com.example.data.TriviaArenaData.questions
        else com.example.data.TriviaArenaData.questions.filter { it.category == selectedCategory }
    }

    val deck = remember(selectedCategory, roundKey) {
        val unseen = pool.filter { it.id !in seenQuestionIds }
        val base = if (unseen.isNotEmpty()) unseen else pool
        base.shuffled()
    }

    var qIdx by remember(selectedCategory, roundKey) { mutableIntStateOf(0) }
    var picked by remember(selectedCategory, roundKey, qIdx) { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var answered by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }

    // Riddles state
    var riddleOrder by remember(roundKey) { mutableStateOf(com.example.data.TriviaArenaData.riddles.shuffled()) }
    var riddleIdx by remember(roundKey) { mutableIntStateOf(0) }
    var revealRiddle by remember(roundKey, riddleIdx) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Mode switcher
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                label = { Text("Quiz Arena (${com.example.data.TriviaArenaData.questions.size})") },
                modifier = Modifier.testTag("trivia_mode_quiz"),
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                label = { Text("Riddles (${com.example.data.TriviaArenaData.riddles.size})") },
                modifier = Modifier.testTag("trivia_mode_riddles"),
            )
        }

        if (mode == 0) {
            // Category filter chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                com.example.data.TriviaArenaData.categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = cat
                            roundKey++
                        },
                        label = { Text(cat, maxLines = 1) },
                    )
                }
            }

            // Live Scoreboard
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Score: $score/$answered  •  Streak: $streak",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        "Best: $bestScore",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            val item = deck.getOrNull(qIdx)
            if (item == null) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Deck Complete!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("You answered every unique question in this category with zero repeats. Score: $score / $answered.")
                        Button(
                            onClick = {
                                val cleared = seenQuestionIds - pool.map { it.id }.toSet()
                                seenQuestionIds = cleared
                                prefs.edit().putStringSet("seen_q_ids", cleared).apply()
                                score = 0
                                answered = 0
                                streak = 0
                                roundKey++
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("New Fresh Round")
                        }
                    }
                }
            } else {
                // Shuffle options deterministically per question card so answers aren't always in the same slot
                val shuffledPairs = remember(item.id, roundKey) {
                    item.options.mapIndexed { idx, opt -> idx to opt }.shuffled()
                }
                val correctDisplayIdx = shuffledPairs.indexOfFirst { it.first == item.answerIndex }

                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                item.category.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "New Q ${qIdx + 1}/${deck.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(item.question, style = MaterialTheme.typography.titleLarge)
                        shuffledPairs.forEachIndexed { displayIdx, (_, optText) ->
                            val isCorrect = displayIdx == correctDisplayIdx
                            val isPicked = picked == displayIdx
                            val borderColor = when {
                                picked != null && isCorrect -> EverniaSuccess
                                isPicked && !isCorrect -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            val textColor = when {
                                picked != null && isCorrect -> EverniaSuccess
                                isPicked && !isCorrect -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            OutlinedButton(
                                onClick = {
                                    if (picked == null) {
                                        picked = displayIdx
                                        answered++
                                        val nextSeen = seenQuestionIds + item.id
                                        seenQuestionIds = nextSeen
                                        prefs.edit().putStringSet("seen_q_ids", nextSeen).apply()
                                        if (isCorrect) {
                                            score++
                                            streak++
                                            if (score > bestScore) {
                                                bestScore = score
                                                prefs.edit().putInt("best_score", score).apply()
                                            }
                                        } else {
                                            streak = 0
                                        }
                                    }
                                },
                                border = BorderStroke(if (picked != null && (isCorrect || isPicked)) 2.dp else 1.dp, borderColor),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                val prefix = when {
                                    picked != null && isCorrect -> "✓ "
                                    isPicked && !isCorrect -> "✗ "
                                    else -> ""
                                }
                                Text("$prefix$optText", color = textColor)
                            }
                        }
                        if (picked != null) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    item.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                            Button(
                                onClick = { qIdx++ },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("trivia_next_button"),
                            ) {
                                Text(if (qIdx + 1 < deck.size) "Next Unique Question" else "Finish Round")
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val cleared = seenQuestionIds - pool.map { it.id }.toSet()
                    seenQuestionIds = cleared
                    prefs.edit().putStringSet("seen_q_ids", cleared).apply()
                    score = 0
                    answered = 0
                    streak = 0
                    roundKey++
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reset Seen History & Shuffle Fresh")
            }
        } else {
            // Riddles & Brain Teasers mode
            val riddle = riddleOrder.getOrNull(riddleIdx % riddleOrder.size.coerceAtLeast(1))
            if (riddle != null) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "BRAIN TEASER ${(riddleIdx % riddleOrder.size) + 1} / ${riddleOrder.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(riddle.riddle, style = MaterialTheme.typography.titleLarge)
                        if (revealRiddle) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "Answer: ${riddle.answer}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                            Button(
                                onClick = {
                                    if (riddleIdx + 1 >= riddleOrder.size) {
                                        riddleOrder = com.example.data.TriviaArenaData.riddles.shuffled()
                                        riddleIdx = 0
                                    } else {
                                        riddleIdx++
                                    }
                                    revealRiddle = false
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                            ) {
                                Text("Next Riddle")
                            }
                        } else {
                            Button(
                                onClick = { revealRiddle = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                            ) {
                                Text("Reveal Answer")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DiscoverDirectoryTool(filterCategory: String, onOpenUrl: (String) -> Unit) {
    val links = if (filterCategory.isBlank()) EverniaCatalog.discoverLinks
    else EverniaCatalog.discoverLinks.filter { it.category.contains(filterCategory, ignoreCase = true) }
        .ifEmpty { EverniaCatalog.discoverLinks }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(links, key = { it.url }) { link ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(link.url) },
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(link.category.uppercase(Locale.US), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(link.title, style = MaterialTheme.typography.titleMedium)
                    Text(link.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun NotesManagerTool(viewModel: EverniaViewModel, isGuest: Boolean) {
    val state by viewModel.notesState.collectAsStateWithLifecycle()
    val notes = (state as? UiState.Success<List<WorkspaceNote>>)?.data.orEmpty()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            if (isGuest) Text("Sign in with Google from the Portal tab to save notes to the cloud.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            OutlinedTextField(title, { title = it }, label = { Text("Note title") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(body, { body = it }, label = { Text("Write your note…") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { viewModel.addNote(title, body, "Personal"); title = ""; body = "" },
                enabled = !isGuest && title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Save Note") }
        }
        items(notes, key = { it.id }) { note ->
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(note.title, style = MaterialTheme.typography.titleSmall)
                        Text(note.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { viewModel.deleteNote(note.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun TasksManagerTool(viewModel: EverniaViewModel, isGuest: Boolean, kind: String) {
    val state by viewModel.tasksState.collectAsStateWithLifecycle()
    val allTasks = (state as? UiState.Success<List<WorkspaceTask>>)?.data.orEmpty()
    val filtered = allTasks.filter { it.kind == kind }
    var draft by remember { mutableStateOf("") }
    var draftDueTime by remember { mutableStateOf("") }
    var alarmTargetLabel by remember { mutableStateOf<String?>(null) }
    var alarmTargetIsNew by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            if (isGuest) Text("Sign in with Google from the Portal tab to sync your ${kind}s.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Add new $kind…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        alarmTargetIsNew = true
                        alarmTargetLabel = draft.trim().ifBlank { "${kind.replaceFirstChar { it.uppercase() }} Reminder" }
                    },
                    modifier = Modifier.testTag("task_draft_alarm_button"),
                ) {
                    Icon(
                        imageVector = if (draftDueTime.isNotBlank()) Icons.Filled.Alarm else Icons.Filled.AlarmAdd,
                        contentDescription = "Set alarm time",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Button(
                    onClick = {
                        viewModel.addTask(draft, kind.replaceFirstChar { it.uppercase() }, kind, draftDueTime)
                        draft = ""
                        draftDueTime = ""
                    },
                    enabled = !isGuest && draft.isNotBlank(),
                    modifier = Modifier.height(52.dp),
                ) { Icon(Icons.Filled.Add, contentDescription = "Add") }
            }
            if (draftDueTime.isNotBlank()) {
                Text(
                    text = "Alarm armed: $draftDueTime (will ring with sound!)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (filtered.isEmpty()) {
            item { Text("No ${kind}s yet. Add your first item above and tap the bell icon to set a ringing alarm.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(filtered, key = { it.id }) { task ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.toggleTask(task) }) {
                        Icon(
                            if (task.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = "Toggle done",
                            tint = if (task.completed) EverniaSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            task.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                            ),
                        )
                        if (task.dueDate.isNotBlank()) {
                            Text("⏰ ${task.dueDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        if (task.kind == "habit" && task.streakCount > 0) {
                            Text("Streak: ${task.streakCount} days", style = MaterialTheme.typography.labelSmall, color = EverniaSuccess)
                        }
                    }
                    IconButton(
                        onClick = {
                            alarmTargetIsNew = false
                            alarmTargetLabel = task.title
                        },
                    ) {
                        Icon(Icons.Filled.AlarmAdd, contentDescription = "Schedule ringing alarm", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    alarmTargetLabel?.let { label ->
        com.example.ui.components.ScheduleAlarmSheet(
            title = "Set ${kind.replaceFirstChar { it.uppercase() }} Alarm",
            defaultLabel = label,
            defaultCategory = "task",
            defaultRepeatDaily = kind == "habit",
            onDismiss = { alarmTargetLabel = null },
            onSaved = { _, timeSummary ->
                if (alarmTargetIsNew) {
                    draftDueTime = timeSummary
                }
                alarmTargetLabel = null
                viewModel.showBanner("Alarm set for $timeSummary — will ring with sound!")
            },
        )
    }
}

@Composable
fun MoneyLedgerTool(viewModel: EverniaViewModel, isGuest: Boolean) {
    val state by viewModel.expensesState.collectAsStateWithLifecycle()
    val entries = (state as? UiState.Success<List<ExpenseEntry>>)?.data.orEmpty()
    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var entryType by remember { mutableStateOf("expense") }

    val totalIncome = entries.filter { it.entryType == "income" }.sumOf { it.amount }
    val totalExpense = entries.filter { it.entryType == "expense" }.sumOf { it.amount }
    val totalSavings = entries.filter { it.entryType == "savings" }.sumOf { it.amount }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Net Balance (Planning Tool Only)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(String.format(Locale.US, "%.2f", totalIncome - totalExpense), style = MaterialTheme.typography.headlineMedium)
                    Text("Income: ${String.format(Locale.US, "%.2f", totalIncome)} • Expense: ${String.format(Locale.US, "%.2f", totalExpense)} • Savings: ${String.format(Locale.US, "%.2f", totalSavings)}", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("expense", "income", "savings").forEach { t ->
                    FilterChip(selected = entryType == t, onClick = { entryType = t }, label = { Text(t.replaceFirstChar { it.uppercase() }) })
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(title, { title = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(amountStr, { amountStr = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && amt > 0) {
                        viewModel.addExpense(title, amt, entryType, "General", "Today")
                        title = ""; amountStr = ""
                    }
                },
                enabled = !isGuest && title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Record Entry") }
        }
        items(entries, key = { it.id }) { e ->
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(e.title, style = MaterialTheme.typography.titleSmall)
                        Text("${e.entryType.uppercase()} • ${e.dateLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(String.format(Locale.US, "%.2f", e.amount), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    IconButton(onClick = { viewModel.deleteExpense(e.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

