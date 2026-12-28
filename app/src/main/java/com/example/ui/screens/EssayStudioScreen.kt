package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiStreamState
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.ToolPhotoAttachBar
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.everniaCardBorder
import com.example.ui.viewmodel.EverniaViewModel

@Composable
fun EssayStudioTool(viewModel: EverniaViewModel) {
    val context = LocalContext.current
    val aiState by viewModel.toolAiState.collectAsStateWithLifecycle()

    var modeTab by remember { mutableIntStateOf(0) } // 0 = Write Essay / Answer, 1 = Grade My Answer
    var topic by remember { mutableStateOf("") }
    var selectedMarks by remember { mutableIntStateOf(10) }
    var selectedLanguage by remember { mutableStateOf("English") }
    var selectedStyle by remember { mutableStateOf("Exam Ready") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var copiedNote by remember { mutableStateOf(false) }

    val markWordGuide = when (selectedMarks) {
        2 -> "~40–60 words (2–3 crisp points)"
        4 -> "~100–130 words (short structured answer)"
        5 -> "~140–170 words (5 key points + brief conclusion)"
        8 -> "~220–280 words (intro, body bullets, conclusion)"
        10 -> "~320–400 words (full exam-ready long essay/answer)"
        12 -> "~420–500 words (detailed headings & examples)"
        16 -> "~600–750 words (in-depth analysis & real examples)"
        else -> "~800–1000 words (comprehensive 20-mark essay)"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Essay & Exam Answer Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            text = if (modeTab == 0) "No sample needed! Just enter a topic and choose your marks to generate a complete answer."
            else "Paste your draft or attach a photo of your handwritten answer for /10 grading & rewrite.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PrimaryTabRow(selectedTabIndex = modeTab) {
            Tab(
                selected = modeTab == 0,
                onClick = { modeTab = 0; copiedNote = false; viewModel.resetToolAi() },
                text = { Text("Write Answer") },
                modifier = Modifier.testTag("essay_tab_write"),
            )
            Tab(
                selected = modeTab == 1,
                onClick = { modeTab = 1; copiedNote = false; viewModel.resetToolAi() },
                text = { Text("Grade My Answer") },
                modifier = Modifier.testTag("essay_tab_grade"),
            )
        }

        if (modeTab == 0) {
            Text("Target Marks", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 4, 5, 8, 10, 12, 16, 20).forEach { m ->
                    FilterChip(
                        selected = selectedMarks == m,
                        onClick = { selectedMarks = m },
                        label = { Text("$m Marks") },
                    )
                }
            }
            Text(markWordGuide, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text("Language", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("English", "नेपाली", "Hindi").forEach { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { selectedLanguage = lang },
                        label = { Text(lang) },
                    )
                }
            }

            Text("Writing Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Exam Ready", "Formal", "Creative", "Argumentative").forEach { st ->
                    FilterChip(
                        selected = selectedStyle == st,
                        onClick = { selectedStyle = st },
                        label = { Text(st) },
                    )
                }
            }
        }

        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = {
                Text(if (modeTab == 0) "Enter Essay Topic or Question (No sample required)" else "Paste Your Essay / Answer")
            },
            placeholder = {
                Text(if (modeTab == 0) "e.g., Importance of Education in Nepal" else "Paste your paragraph or attach photo below…")
            },
            minLines = if (modeTab == 0) 3 else 5,
            modifier = Modifier.fillMaxWidth().testTag("essay_input_field"),
        )

        ToolPhotoAttachBar(
            bitmap = attachedBitmap,
            onBitmapChanged = { attachedBitmap = it },
            buttonLabel = if (modeTab == 0) "Attach Question Photo (Optional)" else "Attach Answer Sheet Photo",
            attachedHint = "Photo attached for Kumal AI",
            maxSide = 1024,
            testTagPrefix = "essay_photo",
        )

        Button(
            onClick = {
                copiedNote = false
                val prompt = if (modeTab == 0) {
                    """
                    Write a complete, well-structured $selectedStyle essay/exam answer in $selectedLanguage strictly calibrated for **$selectedMarks marks** ($markWordGuide).
                    Topic / Question: ${topic.trim().ifBlank { "Read the question from the attached photo carefully." }}
                    Requirements:
                    - Clear Title
                    - Strong Introduction
                    - Well-organized body paragraphs or bullet points appropriate for $selectedMarks marks
                    - Memorable Conclusion
                    - Do NOT ask the user for a sample; produce the finished full-mark answer directly.
                    """.trimIndent()
                } else {
                    """
                    You are a strict, encouraging school/college exam grader. Grade the student's essay/answer (text and/or attached photo) out of 10.
                    Answer text: ${topic.trim().ifBlank { "Read the handwritten answer in the attached photo." }}
                    Provide:
                    1. Score: X / 10 (with brief rubric breakdown: Content, Structure, Grammar, Clarity)
                    2. Key Strengths (2–3 points)
                    3. Specific Fixes Needed (2–4 points)
                    4. Improved A+ Model Rewrite
                    """.trimIndent()
                }
                viewModel.runToolAiPrompt(prompt, attachedBitmap)
            },
            enabled = (topic.isNotBlank() || attachedBitmap != null) &&
                aiState !is AiStreamState.Loading &&
                aiState !is AiStreamState.Streaming,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("essay_generate_button"),
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (modeTab == 0) "Write $selectedMarks-Mark Answer" else "Grade My Answer")
        }

        when (val st = aiState) {
            is AiStreamState.Loading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(if (modeTab == 0) "Writing your $selectedMarks-mark answer…" else "Grading your answer…")
            }
            is AiStreamState.Streaming -> ResultCard(text = st.text, isDone = false, copied = false, onCopy = {})
            is AiStreamState.Done -> ResultCard(
                text = st.text,
                isDone = true,
                copied = copiedNote,
                onCopy = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Essay Studio", st.text))
                    copiedNote = true
                },
            )
            is AiStreamState.Error -> Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(14.dp))
            }
            else -> Unit
        }
    }
}

@Composable
private fun ResultCard(text: String, isDone: Boolean, copied: Boolean, onCopy: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isDone) "Ready Answer" else "Generating…",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (isDone) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = "Copy answer",
                            tint = if (copied) EverniaSuccess else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            FormattedMessageText(text = text, textColor = MaterialTheme.colorScheme.onSurface)
            if (copied) {
                Text("Copied to clipboard!", style = MaterialTheme.typography.labelSmall, color = EverniaSuccess)
            }
        }
    }
}
