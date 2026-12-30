package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ALARM_REPEAT_INTERVALS_MIN
import com.example.data.ActiveRingingAlarm
import com.example.data.AlarmRinger
import com.example.data.generateWakeUpMathMission
import com.example.data.smartSnoozeMinutes
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

/**
 * Non-dismissible full-screen alarm wake-up guard.
 * Always displays at least 1 math problem right when the alarm rings,
 * shows the 5-second countdown to the custom voice announcement,
 * and supports 2 / 5 / 10 / 15 / 30 / 60 min limited Smart Snooze intervals.
 */
@Composable
fun WakeUpAlarmGuardDialog(
    alarm: ActiveRingingAlarm,
    onStop: () -> Unit,
    onSmartSnooze: (Int) -> Unit,
) {
    val requiredCount = remember(alarm.mathMissionCount) { alarm.mathMissionCount.coerceAtLeast(1) }
    val questions = remember(alarm.id, alarm.startedAtMs, requiredCount) {
        generateWakeUpMathMission(requiredCount)
    }
    val isVoicePlaying by AlarmRinger.isVoicePlaying.collectAsStateWithLifecycle()

    var currentIndex by remember(alarm.id, alarm.startedAtMs) { mutableIntStateOf(0) }
    var answerInput by remember(alarm.id, alarm.startedAtMs, currentIndex) { mutableStateOf("") }
    var wrongFeedback by remember(alarm.id, alarm.startedAtMs, currentIndex) { mutableStateOf<String?>(null) }
    var selectedSnoozeMin by remember(alarm.id, alarm.startedAtMs, alarm.repeatIntervalMinutes) {
        mutableIntStateOf(alarm.repeatIntervalMinutes.takeIf { it in ALARM_REPEAT_INTERVALS_MIN } ?: 5)
    }
    var secondsUntilVoice by remember(alarm.id, alarm.startedAtMs) { mutableIntStateOf(5) }

    LaunchedEffect(alarm.id, alarm.startedAtMs, alarm.voiceAnnouncement) {
        if (!alarm.voiceAnnouncement) {
            secondsUntilVoice = 0
            return@LaunchedEffect
        }
        while (secondsUntilVoice > 0) {
            delay(1_000L)
            secondsUntilVoice--
        }
    }

    val nextSnoozeMin = remember(alarm.snoozesUsed, alarm.maxSnoozes, selectedSnoozeMin) {
        smartSnoozeMinutes(alarm.snoozesUsed, alarm.maxSnoozes, selectedSnoozeMin)
    }
    val snoozesLeft = (alarm.maxSnoozes - alarm.snoozesUsed).coerceAtLeast(0)

    val submitAnswer: () -> Unit = {
        val currentQ = questions.getOrNull(currentIndex)
        if (currentQ != null) {
            val parsed = answerInput.trim().toIntOrNull()
            if (parsed == currentQ.answer) {
                wrongFeedback = null
                answerInput = ""
                if (currentIndex + 1 >= questions.size) {
                    onStop()
                } else {
                    currentIndex++
                }
            } else {
                wrongFeedback = "Wrong answer — no stopping the alarm! Try again."
                answerInput = ""
            }
        }
    }

    Dialog(
        onDismissRequest = { /* Locked: must solve math problem or use limited snooze */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("wake_up_guard_dialog"),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(76.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AlarmOn,
                            contentDescription = "Alarm ringing",
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }

                Text(
                    text = alarm.label,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = alarm.soundTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )

                // Active wake-up guard status pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (alarm.voiceAnnouncement) {
                        val voiceStatus = when {
                            isVoicePlaying -> "Voice Playing!"
                            secondsUntilVoice > 0 -> "Voice in ${secondsUntilVoice}s…"
                            else -> "Voice Ready"
                        }
                        GuardStatusBadge(
                            icon = { Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onError) },
                            text = voiceStatus,
                        )
                    }
                    if (alarm.vibrateEnabled) {
                        GuardStatusBadge(
                            icon = { Icon(Icons.Filled.Vibration, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onError) },
                            text = "Vibrate ON",
                        )
                    }
                }

                // Mandatory Math Mission Card (always at least 1 question at alarm time)
                val q = questions[currentIndex]
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Calculate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = "Solve to Stop • Q ${currentIndex + 1} of ${questions.size}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { currentIndex.toFloat() / questions.size.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.error,
                        )

                        Text(
                            text = q.prompt,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp).testTag("wake_up_math_question"),
                        )

                        OutlinedTextField(
                            value = answerInput,
                            onValueChange = { raw ->
                                if (raw.length <= 6 && raw.all { it.isDigit() || it == '-' }) {
                                    answerInput = raw
                                    wrongFeedback = null
                                }
                            },
                            label = { Text("Enter exact answer") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitAnswer() }),
                            modifier = Modifier.fillMaxWidth().testTag("wake_up_math_input"),
                        )

                        wrongFeedback?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                        }

                        Button(
                            onClick = submitAnswer,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("wake_up_math_submit"),
                        ) {
                            Text(
                                text = if (currentIndex + 1 >= questions.size) "Unlock & Stop Alarm" else "Check & Next",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (alarm.id == 99999) {
                            OutlinedButton(
                                onClick = onStop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("wake_up_stop_test_button"),
                            ) {
                                Text("Stop Test Alarm Immediately", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                if (nextSnoozeMin != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Repeat / Snooze interval ($snoozesLeft left)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ALARM_REPEAT_INTERVALS_MIN.forEach { min ->
                                FilterChip(
                                    selected = selectedSnoozeMin == min,
                                    onClick = { selectedSnoozeMin = min },
                                    label = { Text("${min}m") },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onSmartSnooze(selectedSnoozeMin) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("alarm_banner_snooze_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Snooze,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Repeat in ${selectedSnoozeMin}m ($snoozesLeft left)",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth().testTag("wake_up_no_snooze_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "No snoozes left — solve the math to wake up!",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuardStatusBadge(
    icon: @Composable () -> Unit,
    text: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.error,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            icon()
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onError,
            )
        }
    }
}
