package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AlarmStorage
import com.example.data.EverniaAlarm
import com.example.ui.components.CircularClockDialPicker
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

data class StudyTimeBlock(
    val id: String,
    val subject: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val repeatDays: Set<Int>,
    val enabled: Boolean,
    val startAlarmId: Int,
    val endAlarmId: Int,
)

private object StudyScheduleStorage {
    private const val PREFS = "evernia_study_schedule_prefs"
    private const val KEY = "blocks_json"

    fun load(context: Context): List<StudyTimeBlock> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val daysArr = o.optJSONArray("days") ?: JSONArray()
                    val days = buildSet {
                        for (j in 0 until daysArr.length()) add(daysArr.optInt(j))
                    }
                    add(
                        StudyTimeBlock(
                            id = o.optString("id"),
                            subject = o.optString("subject"),
                            startHour = o.optInt("sh", 6),
                            startMinute = o.optInt("sm", 0),
                            endHour = o.optInt("eh", 7),
                            endMinute = o.optInt("em", 0),
                            repeatDays = days,
                            enabled = o.optBoolean("enabled", true),
                            startAlarmId = o.optInt("sAid"),
                            endAlarmId = o.optInt("eAid"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, blocks: List<StudyTimeBlock>) {
        val arr = JSONArray()
        blocks.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("subject", b.subject)
                    put("sh", b.startHour)
                    put("sm", b.startMinute)
                    put("eh", b.endHour)
                    put("em", b.endMinute)
                    put("days", JSONArray().apply { b.repeatDays.forEach { put(it) } })
                    put("enabled", b.enabled)
                    put("sAid", b.startAlarmId)
                    put("eAid", b.endAlarmId)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

private val STUDY_DAYS = listOf(
    Calendar.SUNDAY to "S",
    Calendar.MONDAY to "M",
    Calendar.TUESDAY to "T",
    Calendar.WEDNESDAY to "W",
    Calendar.THURSDAY to "T",
    Calendar.FRIDAY to "F",
    Calendar.SATURDAY to "S",
)

private fun fmtStudyTime(h24: Int, m: Int): String {
    val ampm = if (h24 < 12) "AM" else "PM"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return String.format(Locale.US, "%d:%02d %s", h12, m, ampm)
}

private fun armBlockAlarms(context: Context, block: StudyTimeBlock) {
    val existing = AlarmStorage.loadAlarms(context)
        .filterNot { it.id == block.startAlarmId || it.id == block.endAlarmId }

    val startAlarm = EverniaAlarm(
        id = block.startAlarmId,
        hour = block.startHour,
        minute = block.startMinute,
        label = "Start Study: ${block.subject}",
        enabled = block.enabled,
        soundId = "bell_classic_school",
        soundTitle = "Classic School Bell",
        repeatDays = block.repeatDays,
        category = "study",
    )
    val endAlarm = EverniaAlarm(
        id = block.endAlarmId,
        hour = block.endHour,
        minute = block.endMinute,
        label = "End Study / Break: ${block.subject}",
        enabled = block.enabled,
        soundId = "bell_temple_peace",
        soundTitle = "Temple Peace Bell",
        repeatDays = block.repeatDays,
        category = "study",
    )
    if (block.enabled) {
        AlarmStorage.scheduleAlarm(context, startAlarm)
        AlarmStorage.scheduleAlarm(context, endAlarm)
    } else {
        AlarmStorage.cancelAlarm(context, block.startAlarmId)
        AlarmStorage.cancelAlarm(context, block.endAlarmId)
    }
    AlarmStorage.saveAlarms(context, listOf(startAlarm, endAlarm) + existing)
}

private fun removeBlockAlarms(context: Context, block: StudyTimeBlock) {
    AlarmStorage.cancelAlarm(context, block.startAlarmId)
    AlarmStorage.cancelAlarm(context, block.endAlarmId)
    val filtered = AlarmStorage.loadAlarms(context)
        .filterNot { it.id == block.startAlarmId || it.id == block.endAlarmId }
    AlarmStorage.saveAlarms(context, filtered)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScheduleTool() {
    val context = LocalContext.current
    var blocks by remember { mutableStateOf(StudyScheduleStorage.load(context)) }
    var showAddSheet by remember { mutableStateOf(false) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Daily Study Timetable", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Set From Time → To Time for every subject. Each block arms TWO real ringing alarms: Start Study and End / Break!",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = { showAddSheet = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("study_add_block_button"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Study Time Block")
        }

        statusNote?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = EverniaSuccess)
        }

        if (blocks.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Text("No study blocks yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Example: Math 6:00 AM → 7:30 AM, Science 7:45 AM → 9:00 AM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            blocks.sortedBy { it.startHour * 60 + it.startMinute }.forEach { block ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = everniaCardBorder(1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(block.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${fmtStudyTime(block.startHour, block.startMinute)} → ${fmtStudyTime(block.endHour, block.endMinute)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Switch(
                                checked = block.enabled,
                                onCheckedChange = { checked ->
                                    val updated = block.copy(enabled = checked)
                                    val next = blocks.map { if (it.id == block.id) updated else it }
                                    blocks = next
                                    StudyScheduleStorage.save(context, next)
                                    armBlockAlarms(context, updated)
                                    statusNote = if (checked) "Start & End alarms armed for ${block.subject}." else "Paused ${block.subject} alarms."
                                },
                            )
                            IconButton(onClick = {
                                removeBlockAlarms(context, block)
                                val next = blocks.filterNot { it.id == block.id }
                                blocks = next
                                StudyScheduleStorage.save(context, next)
                                statusNote = "Deleted ${block.subject} and cancelled both alarms."
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete block", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Text(
                            text = if (block.repeatDays.size == 7) "Every day • 2 alarms active (Start + End)"
                            else if (block.repeatDays.isEmpty()) "One time • 2 alarms active"
                            else "${block.repeatDays.size} days/week • 2 alarms active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        var subject by remember { mutableStateOf("Mathematics") }
        var editingEnd by remember { mutableStateOf(false) }
        var startHour by remember { mutableIntStateOf(6) }
        var startMin by remember { mutableIntStateOf(0) }
        var endHour by remember { mutableIntStateOf(7) }
        var endMin by remember { mutableIntStateOf(0) }
        var repeatDays by remember { mutableStateOf(STUDY_DAYS.map { it.first }.toSet()) }

        ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
            val saveBlock = {
                val baseId = ((System.currentTimeMillis() / 10) % 400_000).toInt() + 50_000
                val newBlock = StudyTimeBlock(
                    id = "st_${System.currentTimeMillis()}",
                    subject = subject.trim().ifBlank { "Study Session" },
                    startHour = startHour,
                    startMinute = startMin,
                    endHour = endHour,
                    endMinute = endMin,
                    repeatDays = repeatDays,
                    enabled = true,
                    startAlarmId = baseId,
                    endAlarmId = baseId + 1,
                )
                val next = listOf(newBlock) + blocks
                blocks = next
                StudyScheduleStorage.save(context, next)
                armBlockAlarms(context, newBlock)
                statusNote = "Armed Start (${fmtStudyTime(startHour, startMin)}) & End (${fmtStudyTime(endHour, endMin)}) alarms for ${newBlock.subject}!"
                showAddSheet = false
            }

            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp)) {
                // Sticky top Save button
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("New Study Block", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${fmtStudyTime(startHour, startMin)} → ${fmtStudyTime(endHour, endMin)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Button(
                        onClick = saveBlock,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("study_save_block_top"),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Block")
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))

                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it.take(40) },
                        label = { Text("Subject / Topic") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = !editingEnd,
                            onClick = { editingEnd = false },
                            label = { Text("From: ${fmtStudyTime(startHour, startMin)}") },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = editingEnd,
                            onClick = { editingEnd = true },
                            label = { Text("To: ${fmtStudyTime(endHour, endMin)}") },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    CircularClockDialPicker(
                        hour24 = if (!editingEnd) startHour else endHour,
                        minute = if (!editingEnd) startMin else endMin,
                        onTimeChange = { h, m ->
                            if (!editingEnd) {
                                startHour = h
                                startMin = m
                            } else {
                                endHour = h
                                endMin = m
                            }
                        },
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        STUDY_DAYS.forEach { (dayConst, letter) ->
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
                                        letter,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
