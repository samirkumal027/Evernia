package com.example.ui.components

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.data.AlarmStorage
import com.example.data.EverniaAlarm
import com.example.data.WakeUpAudioSynth
import java.util.Calendar
import java.util.Locale

private val DIALOG_DAY_LABELS = listOf(
    Calendar.SUNDAY to "S",
    Calendar.MONDAY to "M",
    Calendar.TUESDAY to "T",
    Calendar.WEDNESDAY to "W",
    Calendar.THURSDAY to "T",
    Calendar.FRIDAY to "F",
    Calendar.SATURDAY to "S",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleAlarmSheet(
    title: String = "Set Ringing Alarm",
    defaultLabel: String = "Reminder",
    defaultCategory: String = "alarm",
    defaultRepeatDaily: Boolean = false,
    onDismiss: () -> Unit,
    onSaved: (EverniaAlarm, String) -> Unit,
) {
    val context = LocalContext.current
    val nextHour = remember {
        Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
    }
    var hour by remember { mutableIntStateOf(nextHour.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf(defaultLabel) }
    var repeatDays by remember {
        mutableStateOf(
            if (defaultRepeatDaily) {
                setOf(
                    Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY,
                    Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY,
                )
            } else emptySet()
        )
    }
    val featuredTracks = remember {
        listOfNotNull(
            WakeUpAudioSynth.findById("bell_classic_school"),
            WakeUpAudioSynth.findById("fast_turbo_pulse"),
            WakeUpAudioSynth.findById("calm_himalayan_flute"),
            WakeUpAudioSynth.findById("bell_pashupati_dawn"),
            WakeUpAudioSynth.findById("girls_sparkle_pop"),
            WakeUpAudioSynth.findById("boys_stadium_anthem"),
        ).ifEmpty { WakeUpAudioSynth.builtInTracks.take(4) }
    }
    var chosenTrack by remember { mutableStateOf(featuredTracks.first()) }
    val formattedTime = remember(hour, minute) { formatTime12h(hour, minute) }
    val repeatHint = when {
        repeatDays.isEmpty() -> "Once"
        repeatDays.size == 7 -> "Daily"
        else -> "${repeatDays.size}d/wk"
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sticky Header with TOP Save Alarm button (no scrolling needed!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text("$formattedTime • $repeatHint", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Button(
                    onClick = {
                        val newAlarm = EverniaAlarm(
                            id = ((System.currentTimeMillis() % 800_000L) + 10_000L).toInt(),
                            hour = hour,
                            minute = minute,
                            label = label.trim().ifBlank { defaultLabel },
                            enabled = true,
                            soundId = chosenTrack.id,
                            soundTitle = chosenTrack.title,
                            soundUri = "",
                            repeatDays = repeatDays,
                            category = defaultCategory,
                        )
                        AlarmStorage.upsertAndScheduleAlarm(context, newAlarm)
                        onSaved(newAlarm, "$formattedTime • $repeatHint")
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("schedule_alarm_save_button"),
                ) {
                    Icon(Icons.Filled.AlarmAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Alarm")
                }
            }
            HorizontalDivider(modifier = Modifier.padding(top = 6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularClockDialPicker(
                    hour24 = hour,
                    minute = minute,
                    onTimeChange = { h, m -> hour = h; minute = m },
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(50) },
                    label = { Text("Alarm Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_alarm_label_input"),
                )

                Text("Repeat Days", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DIALOG_DAY_LABELS.forEach { (dayConst, letter) ->
                        val selected = dayConst in repeatDays
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    repeatDays = if (selected) repeatDays - dayConst else repeatDays + dayConst
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = letter,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Text("Alarm Sound", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    featuredTracks.forEach { track ->
                        val selected = chosenTrack.id == track.id
                        FilterChip(
                            selected = selected,
                            onClick = { chosenTrack = track },
                            label = { Text(track.title, maxLines = 1) },
                            leadingIcon = if (selected) ({ Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }) else null,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

fun formatTime12h(hour: Int, minute: Int): String {
    val amPm = if (hour < 12) "AM" else "PM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.US, "%02d:%02d %s", h12, minute, amPm)
}
