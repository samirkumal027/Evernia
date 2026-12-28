package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AlarmStorage
import com.example.ui.components.ScheduleAlarmSheet
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.random.Random

@Composable
fun FormulaVaultTool(onExplainWithAi: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("evernia_formula_prefs", Context.MODE_PRIVATE) }
    val lessons = com.example.data.MathFormulaVaultData.lessons
    val allFormulas = com.example.data.MathFormulaVaultData.all
    var selectedLesson by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var masteredKeys by remember {
        mutableStateOf(prefs.getStringSet("mastered_keys", emptySet())?.toSet().orEmpty())
    }
    var showStudyAlarmSheet by remember { mutableStateOf(false) }
    var alarmStatus by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = selectedLesson != null && search.isBlank()) {
        selectedLesson = null
    }

    LaunchedEffect(copiedKey) {
        if (copiedKey != null) {
            delay(1800L)
            copiedKey = null
        }
    }

    val showingDirectory = selectedLesson == null && search.isBlank()

    val filtered = remember(selectedLesson, search) {
        val q = search.trim()
        if (selectedLesson == null && q.isBlank()) return@remember emptyList()
        allFormulas.filter { item ->
            val lessonOk = q.isNotBlank() || item.lesson == selectedLesson
            val qOk = q.isBlank() ||
                item.title.contains(q, ignoreCase = true) ||
                item.lesson.contains(q, ignoreCase = true) ||
                item.expression.contains(q, ignoreCase = true) ||
                item.note.contains(q, ignoreCase = true)
            lessonOk && qOk
        }
    }

    val totalCount = allFormulas.size.coerceAtLeast(1)
    val masteredProgress = masteredKeys.size.toFloat() / totalCount.toFloat()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (!showingDirectory) {
                IconButton(
                    onClick = { selectedLesson = null; search = "" },
                    modifier = Modifier.testTag("formula_back_to_chapters"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chapters")
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (showingDirectory) "Formula & Theorem Vault" else (selectedLesson ?: "Search Results"),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = if (showingDirectory) "Syllabus chapter directory — tap any chapter to open formulas." else "${filtered.size} clean textbook formulas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { showStudyAlarmSheet = true },
                modifier = Modifier.testTag("formula_study_alarm_button"),
            ) {
                Icon(Icons.Filled.AlarmAdd, contentDescription = "Set Daily Study Alarm", tint = MaterialTheme.colorScheme.primary)
            }
        }

        alarmStatus?.let { note ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        // Mastery Progress Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Study Mastery Progress",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        "${masteredKeys.size} / ${allFormulas.size} Mastered",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                LinearProgressIndicator(
                    progress = { masteredProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = EverniaSuccess,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            label = { Text("Search chapter, formula, or theorem…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("formula_search_input"),
        )

        if (showingDirectory) {
            // Unlisted HTML <ul>-style Disc-Bullet Syllabus Directory (no 1/2/3/4 numbering!)
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    lessons.forEach { lesson ->
                        val count = allFormulas.count { it.lesson == lesson }
                        val doneCount = allFormulas.count { it.lesson == lesson && "${it.lesson}::${it.title}" in masteredKeys }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable { selectedLesson = lesson }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                                .testTag("formula_chapter_${lesson.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lesson,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "$doneCount/$count mastered",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open $lesson",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        } else {
            if (filtered.isEmpty()) {
                Text(
                    "No matching formula found. Try another chapter or keyword.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        filtered.forEachIndexed { index, item ->
            val key = "${item.lesson}::${item.title}"
            val isCopied = copiedKey == key
            val isMastered = key in masteredKeys

            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = if (isMastered) BorderStroke(1.5.dp, EverniaSuccess.copy(alpha = 0.6f)) else everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Header row: Lesson pill + Number + Actions
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${item.lesson.uppercase(Locale.US)}  #${index + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                val next = if (isMastered) masteredKeys - key else masteredKeys + key
                                masteredKeys = next
                                prefs.edit().putStringSet("mastered_keys", next).apply()
                            },
                        ) {
                            Icon(
                                imageVector = if (isMastered) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = if (isMastered) "Mastered" else "Mark mastered",
                                tint = if (isMastered) EverniaSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(item.title, "${item.title}\n${item.expression}\n${item.note}"))
                                copiedKey = key
                            },
                        ) {
                            Icon(
                                if (isCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = "Copy formula",
                                tint = if (isCopied) EverniaSuccess else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    // Formula Title
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    // High-contrast Chalkboard Formula Box with left accent stripe + horizontal scroll
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .heightIn(min = 58.dp)
                                    .background(if (isMastered) EverniaSuccess else MaterialTheme.colorScheme.primary),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    text = item.expression,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        lineHeight = 26.sp,
                                        letterSpacing = 0.3.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    // Structured Key / Exam Note box
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "KEY & EXAM NOTE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                            )
                            Text(
                                text = item.note,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                onExplainWithAi("Explain ${item.lesson} — ${item.title} (${item.expression}) clearly with step-by-step variable meanings, 2 solved examples, and a quick exam tip.")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Explain with AI", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val next = if (isMastered) masteredKeys - key else masteredKeys + key
                                masteredKeys = next
                                prefs.edit().putStringSet("mastered_keys", next).apply()
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(if (isMastered) "Mastered ✓" else "Mark Done", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showStudyAlarmSheet) {
        ScheduleAlarmSheet(
            title = "Daily Study & Revision Alarm",
            defaultLabel = "Study ${selectedLesson ?: "Math"} Formulas",
            defaultCategory = "study",
            defaultRepeatDaily = true,
            onDismiss = { showStudyAlarmSheet = false },
            onSaved = { _, timeSummary ->
                showStudyAlarmSheet = false
                alarmStatus = "Study alarm scheduled for $timeSummary — will ring with sound!"
            },
        )
    }
}

private const val POMODORO_ALARM_ID = 77701

@Composable
fun PomodoroStudyTimerTool() {
    val context = LocalContext.current
    data class TimerPreset(val label: String, val focusMin: Int, val breakMin: Int)
    val presets = remember {
        listOf(
            TimerPreset("25/5 Classic", 25, 5),
            TimerPreset("50/10 Deep", 50, 10),
            TimerPreset("15/3 Sprint", 15, 3),
        )
    }

    var activePreset by remember { mutableStateOf(presets[0]) }
    var isBreak by remember { mutableStateOf(false) }
    var totalSeconds by remember { mutableIntStateOf(presets[0].focusMin * 60) }
    var remainingSeconds by remember { mutableIntStateOf(presets[0].focusMin * 60) }
    var running by remember { mutableStateOf(false) }
    var sessionsDone by remember { mutableIntStateOf(0) }
    var statusNote by remember { mutableStateOf("Ready to focus — alarm rings loudly when timer ends!") }
    var showDailyAlarmSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            // Keep scheduled background alarm alive if timer is actively running so it rings even if user leaves screen
        }
    }

    LaunchedEffect(running, isBreak, activePreset) {
        while (running && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        if (running && remainingSeconds == 0) {
            running = false
            if (!isBreak) {
                sessionsDone++
                isBreak = true
                totalSeconds = activePreset.breakMin * 60
                remainingSeconds = totalSeconds
                statusNote = "Session complete! Alarm ringing — take a ${activePreset.breakMin}-minute break."
            } else {
                isBreak = false
                totalSeconds = activePreset.focusMin * 60
                remainingSeconds = totalSeconds
                statusNote = "Break finished! Alarm ringing — ready for your next focus session."
            }
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val progress = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds.toFloat() else 0f

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Pomodoro Focus Timer", style = MaterialTheme.typography.titleLarge)
            Text(
                "Beat procrastination with timed study blocks and real ringing background alarms.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { preset ->
                FilterChip(
                    selected = activePreset == preset,
                    onClick = {
                        running = false
                        AlarmStorage.cancelAlarm(context, POMODORO_ALARM_ID)
                        activePreset = preset
                        isBreak = false
                        totalSeconds = preset.focusMin * 60
                        remainingSeconds = totalSeconds
                        statusNote = "Mode set to ${preset.label}."
                    },
                    label = { Text(preset.label) },
                )
            }
        }

        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = if (isBreak) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(28.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (isBreak) "BREAK TIME" else "FOCUS MODE",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp),
                    color = if (isBreak) EverniaSuccess else MaterialTheme.colorScheme.primary,
                )

                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp)) {
                    CircularProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.size(190.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        strokeWidth = 10.dp,
                    )
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(190.dp),
                        color = if (isBreak) EverniaSuccess else MaterialTheme.colorScheme.primary,
                        strokeWidth = 10.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", mins, secs),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            Icons.Filled.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Text(
                    text = statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            running = !running
                            if (running) {
                                val alarmLabel = if (isBreak) "Break Over — Back to Study!" else "Focus Session Complete!"
                                AlarmStorage.scheduleQuickCountdownAlarm(
                                    context = context,
                                    alarmId = POMODORO_ALARM_ID,
                                    delayMillis = remainingSeconds * 1000L,
                                    label = alarmLabel,
                                    soundId = "bell_classic_school",
                                    category = "study",
                                )
                                statusNote = if (isBreak) "Break timer running (alarm armed)." else "Deep focus running (alarm armed)…"
                            } else {
                                AlarmStorage.cancelAlarm(context, POMODORO_ALARM_ID)
                                statusNote = "Paused — finish alarm cancelled."
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("pomodoro_toggle_button"),
                    ) {
                        Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (running) "Pause" else "Start")
                    }
                    OutlinedButton(
                        onClick = {
                            running = false
                            AlarmStorage.cancelAlarm(context, POMODORO_ALARM_ID)
                            isBreak = false
                            totalSeconds = activePreset.focusMin * 60
                            remainingSeconds = totalSeconds
                            statusNote = "Timer reset."
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reset")
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { showDailyAlarmSheet = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("pomodoro_daily_alarm_button"),
        ) {
            Icon(Icons.Filled.AlarmAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Set Daily Study Alarm")
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Completed Focus Sessions", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "$sessionsDone",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }

    if (showDailyAlarmSheet) {
        ScheduleAlarmSheet(
            title = "Daily Study Alarm",
            defaultLabel = "Daily Study Time",
            defaultCategory = "study",
            defaultRepeatDaily = true,
            onDismiss = { showDailyAlarmSheet = false },
            onSaved = { _, timeSummary ->
                showDailyAlarmSheet = false
                statusNote = "Daily study alarm set for $timeSummary — will ring with sound!"
            },
        )
    }
}

data class MathChallenge(val prompt: String, val answer: Int, val choices: List<Int>)

internal fun generateMathChallenge(level: Int, rng: Random = Random.Default): MathChallenge {
    val prompt: String
    val answer: Int
    val useBodmas = level >= 1 && rng.nextFloat() < (if (level == 1) 0.35f else 0.55f)
    if (useBodmas) {
        when (rng.nextInt(4)) {
            0 -> {
                val a = rng.nextInt(2, 12 + level * 4)
                val b = rng.nextInt(2, 10)
                val c = rng.nextInt(2, 10)
                prompt = "$a + $b × $c = ?"
                answer = a + b * c
            }
            1 -> {
                val a = rng.nextInt(2, 10)
                val b = rng.nextInt(2, 10)
                val c = rng.nextInt(2, 10)
                prompt = "($a + $b) × $c = ?"
                answer = (a + b) * c
            }
            2 -> {
                val divisor = rng.nextInt(2, 10)
                val q = rng.nextInt(2, 12)
                val a = divisor * q
                val b = rng.nextInt(1, 15 + level * 5)
                prompt = "$a ÷ $divisor + $b = ?"
                answer = q + b
            }
            else -> {
                val x = rng.nextInt(2, 10)
                val y = rng.nextInt(2, 9)
                val m = rng.nextInt(2, 6)
                val big = x * y + rng.nextInt(2, 20)
                prompt = "$big − $x × $y + $m = ?"
                answer = big - x * y + m
            }
        }
    } else {
        val maxVal = when (level) {
            0 -> 15
            1 -> 30
            2 -> 60
            else -> 120
        }
        val ops = if (level == 0) listOf("+", "−", "÷") else listOf("+", "−", "×", "÷")
        when (val op = ops[rng.nextInt(ops.size)]) {
            "+" -> {
                val a = rng.nextInt(2, maxVal)
                val b = rng.nextInt(2, maxVal)
                prompt = "$a + $b = ?"
                answer = a + b
            }
            "−" -> {
                val a = rng.nextInt(6, maxVal + 6)
                val b = rng.nextInt(2, a)
                prompt = "$a − $b = ?"
                answer = a - b
            }
            "÷" -> {
                val dMax = if (level == 0) 9 else 12
                val divisor = rng.nextInt(2, dMax)
                val q = rng.nextInt(2, dMax + level * 2)
                val dividend = divisor * q
                prompt = "$dividend ÷ $divisor = ?"
                answer = q
            }
            else -> {
                val mMax = if (level <= 1) 12 else if (level == 2) 15 else 20
                val a = rng.nextInt(2, mMax)
                val b = rng.nextInt(2, mMax)
                prompt = "$a × $b = ?"
                answer = a * b
            }
        }
    }

    val distractors = mutableSetOf(answer)
    while (distractors.size < 4) {
        val offset = rng.nextInt(-10, 11).let { if (it == 0) 3 else it }
        distractors.add((answer + offset).coerceAtLeast(0))
    }
    return MathChallenge(prompt, answer, distractors.shuffled(rng))
}

private data class LeaderboardEntry(
    val id: String,
    val displayName: String,
    val score: Int,
    val level: String,
)

@Composable
fun SpeedMathArenaTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val levels = listOf("Easy", "Medium", "Hard", "Genius")
    val prefs = remember(context) { context.getSharedPreferences("evernia_math_arena", Context.MODE_PRIVATE) }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Play, 1 = Online Leaderboard
    var level by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(60) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var bestScore by remember { mutableIntStateOf(prefs.getInt("best_score", 0)) }
    var challenge by remember { mutableStateOf(generateMathChallenge(0)) }
    var feedback by remember { mutableStateOf<String?>(null) }

    var leaderboard by remember { mutableStateOf<List<LeaderboardEntry>>(emptyList()) }
    var loadingBoard by remember { mutableStateOf(false) }
    var boardNote by remember { mutableStateOf<String?>(null) }

    fun loadLeaderboard() {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            boardNote = "Sign in with Google to view and compete on the Global Leaderboard."
            return
        }
        loadingBoard = true
        boardNote = null
        scope.launch {
            runCatching {
                val db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
                val snap = db.collection("leaderboard")
                    .orderBy("score", Query.Direction.DESCENDING)
                    .limit(25)
                    .get()
                    .await()
                snap.documents.mapNotNull { doc ->
                    val name = doc.getString("displayName") ?: return@mapNotNull null
                    val sc = doc.getLong("score")?.toInt() ?: return@mapNotNull null
                    val lvl = doc.getString("level") ?: "Easy"
                    LeaderboardEntry(doc.id, name, sc, lvl)
                }
            }.onSuccess { list ->
                leaderboard = list
                if (list.isEmpty()) boardNote = "No scores posted yet — be the first champion!"
            }.onFailure {
                boardNote = "Unable to load leaderboard right now."
            }
            loadingBoard = false
        }
    }

    fun submitOnlineScore(finalScore: Int, lvlName: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        if (finalScore <= 0) return
        val name = (user.displayName ?: user.email?.substringBefore('@') ?: "Player").take(45)
        scope.launch {
            runCatching {
                val db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
                val docRef = db.collection("leaderboard").document(user.uid)
                val existing = docRef.get().await().getLong("score")?.toInt() ?: -1
                if (finalScore > existing) {
                    docRef.set(
                        mapOf(
                            "userId" to user.uid,
                            "displayName" to name,
                            "score" to finalScore,
                            "level" to lvlName,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    feedback = "New Global High Score submitted: $finalScore!"
                }
            }
        }
    }

    LaunchedEffect(activeTab) {
        if (activeTab == 1) loadLeaderboard()
    }

    LaunchedEffect(playing) {
        while (playing && secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
        if (playing && secondsLeft == 0) {
            playing = false
            if (score > bestScore) {
                bestScore = score
                prefs.edit().putInt("best_score", bestScore).apply()
            }
            feedback = "Time's up! Final score: $score"
            submitOnlineScore(score, levels[level])
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Speed Mental Math Arena", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Train +, −, ×, ÷ and multi-step BODMAS expressions with online global rankings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PrimaryTabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Play Sprint") })
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("Leaderboard") },
                icon = { Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
        }

        if (activeTab == 0) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                levels.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = level == idx,
                        onClick = {
                            level = idx
                            challenge = generateMathChallenge(idx)
                        },
                        label = { Text(label) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatMiniCard("Time", "${secondsLeft}s", Modifier.weight(1f))
                StatMiniCard("Score", "$score", Modifier.weight(1f))
                StatMiniCard("Streak", "×$streak", Modifier.weight(1f))
                StatMiniCard("Best", "$bestScore", Modifier.weight(1f))
            }

            if (!playing) {
                Button(
                    onClick = {
                        score = 0
                        streak = 0
                        secondsLeft = 60
                        challenge = generateMathChallenge(level)
                        feedback = null
                        playing = true
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("math_arena_start"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (secondsLeft == 0) "Play Again (60s)" else "Start 60-Second Sprint")
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = everniaCardBorder(1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = challenge.prompt,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                        challenge.choices.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { option ->
                                    Button(
                                        onClick = {
                                            if (option == challenge.answer) {
                                                streak++
                                                val pts = 10 + (streak.coerceAtMost(5) * 2)
                                                score += pts
                                                if (score > bestScore) {
                                                    bestScore = score
                                                    prefs.edit().putInt("best_score", bestScore).apply()
                                                }
                                                feedback = "Correct! +$pts pts"
                                            } else {
                                                streak = 0
                                                feedback = "Oops! ${challenge.prompt.dropLast(1)} ${challenge.answer}"
                                            }
                                            challenge = generateMathChallenge(level)
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                                    ) {
                                        Text(
                                            text = "$option",
                                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            feedback?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (it.startsWith("Correct") || it.startsWith("New Global")) EverniaSuccess else MaterialTheme.colorScheme.primary,
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Global Top Scores", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { loadLeaderboard() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh")
                }
            }
            if (loadingBoard) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Loading global rankings…", style = MaterialTheme.typography.bodySmall)
                }
            }
            boardNote?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            leaderboard.forEachIndexed { idx, entry ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (idx == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainer,
                    border = everniaCardBorder(1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "#${idx + 1}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(38.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Level: ${entry.level}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "${entry.score} pts",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                            color = EverniaSuccess,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        }
    }
}
