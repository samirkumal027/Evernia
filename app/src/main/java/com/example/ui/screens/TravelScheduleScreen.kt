package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AlarmStorage
import com.example.ui.components.ScheduleAlarmSheet
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import org.json.JSONArray
import org.json.JSONObject

data class TravelScheduleEntry(
    val id: String,
    val title: String,
    val category: String, // "Flight/Bus", "Departure", "Hotel", "Sightseeing", "Packing", "Return"
    val dateNote: String,
    val timeLabel: String,
    val alarmId: Int = 0,
    val completed: Boolean = false,
)

private object TravelScheduleStorage {
    private const val PREFS = "evernia_travel_prefs"
    private const val KEY = "travel_schedule_json"

    fun load(context: Context): List<TravelScheduleEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        TravelScheduleEntry(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            category = o.optString("category", "Departure"),
                            dateNote = o.optString("dateNote", ""),
                            timeLabel = o.optString("timeLabel", ""),
                            alarmId = o.optInt("alarmId", 0),
                            completed = o.optBoolean("completed", false),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, list: List<TravelScheduleEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("category", e.category)
                    put("dateNote", e.dateNote)
                    put("timeLabel", e.timeLabel)
                    put("alarmId", e.alarmId)
                    put("completed", e.completed)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

private val TRAVEL_CATEGORIES = listOf("Flight/Bus", "Departure", "Hotel", "Sightseeing", "Packing", "Return")

private val TRAVEL_PRESETS = listOf(
    "Airport Check-In" to "Flight/Bus",
    "Bus Departure" to "Departure",
    "Pack Essentials" to "Packing",
    "Hotel Check-Out" to "Hotel",
)

@Composable
fun TravelScheduleScreen() {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(TravelScheduleStorage.load(context)) }
    var draftTitle by remember { mutableStateOf("") }
    var draftDate by remember { mutableStateOf("") }
    var draftCategory by remember { mutableStateOf("Flight/Bus") }
    var showAlarmSheetForTitle by remember { mutableStateOf<Pair<String, String?>?>(null) } // (label, existingEntryId)
    var statusMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Flight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Travel Time & Alarm Manager", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                Text(
                    "Schedule flights, buses, check-ins, sightseeing, and packing reminders with real ringing alarms so you never miss a departure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        statusMsg?.let { msg ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
        }

        // Quick preset buttons
        Text("Quick Presets", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TRAVEL_PRESETS.forEach { (presetTitle, presetCat) ->
                FilterChip(
                    selected = false,
                    onClick = {
                        draftTitle = presetTitle
                        draftCategory = presetCat
                        showAlarmSheetForTitle = presetTitle to null
                    },
                    label = { Text(presetTitle) },
                    leadingIcon = { Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }

        // Add custom travel event form
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add Trip Event & Alarm", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it.take(70) },
                    label = { Text("Event (e.g., Kathmandu → Pokhara Bus)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("travel_title_input"),
                )
                OutlinedTextField(
                    value = draftDate,
                    onValueChange = { draftDate = it.take(40) },
                    label = { Text("Date / Gate / Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TRAVEL_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = draftCategory == cat,
                            onClick = { draftCategory = cat },
                            label = { Text(cat) },
                        )
                    }
                }
                Button(
                    onClick = {
                        val title = draftTitle.trim().ifBlank { "$draftCategory Reminder" }
                        showAlarmSheetForTitle = title to null
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("travel_add_alarm_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pick Time & Set Travel Alarm")
                }
            }
        }

        // Scheduled trip list
        Text("Scheduled Trip Stops (${entries.size})", style = MaterialTheme.typography.titleMedium)

        if (entries.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.Luggage, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Text("No travel alarms yet", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Tap a quick preset above or add your own departure/check-in time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            entries.forEach { entry ->
                val icon = when (entry.category) {
                    "Flight/Bus" -> Icons.Filled.Flight
                    "Departure" -> Icons.Filled.DirectionsBus
                    "Hotel" -> Icons.Filled.Hotel
                    "Sightseeing" -> Icons.Filled.Place
                    "Packing" -> Icons.Filled.Luggage
                    else -> Icons.Filled.Alarm
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = if (!entry.completed) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) else everniaCardBorder(1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IconButton(
                            onClick = {
                                val next = entries.map { if (it.id == entry.id) it.copy(completed = !it.completed) else it }
                                entries = next
                                TravelScheduleStorage.save(context, next)
                            },
                        ) {
                            Icon(
                                imageVector = if (entry.completed) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                                contentDescription = "Toggle done",
                                tint = if (entry.completed) EverniaSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        entry.category,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (entry.completed) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                            )
                            Text(
                                text = buildString {
                                    append("Alarm: ${entry.timeLabel}")
                                    if (entry.dateNote.isNotBlank()) append(" • ${entry.dateNote}")
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { showAlarmSheetForTitle = entry.title to entry.id }) {
                            Icon(Icons.Filled.Alarm, contentDescription = "Reschedule alarm", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = {
                                if (entry.alarmId != 0) AlarmStorage.cancelAlarm(context, entry.alarmId)
                                val next = entries.filterNot { it.id == entry.id }
                                entries = next
                                TravelScheduleStorage.save(context, next)
                            },
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete travel event", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    showAlarmSheetForTitle?.let { (sheetLabel, existingId) ->
        ScheduleAlarmSheet(
            title = "Travel Alarm Time",
            defaultLabel = sheetLabel,
            defaultCategory = "travel",
            onDismiss = { showAlarmSheetForTitle = null },
            onSaved = { alarm, timeSummary ->
                val updated = if (existingId != null) {
                    entries.map {
                        if (it.id == existingId) {
                            if (it.alarmId != 0 && it.alarmId != alarm.id) AlarmStorage.cancelAlarm(context, it.alarmId)
                            it.copy(title = alarm.label, timeLabel = timeSummary, alarmId = alarm.id)
                        } else it
                    }
                } else {
                    listOf(
                        TravelScheduleEntry(
                            id = "tr_${System.currentTimeMillis()}",
                            title = alarm.label,
                            category = draftCategory,
                            dateNote = draftDate.trim(),
                            timeLabel = timeSummary,
                            alarmId = alarm.id,
                        )
                    ) + entries
                }
                entries = updated
                TravelScheduleStorage.save(context, updated)
                draftTitle = ""
                draftDate = ""
                showAlarmSheetForTitle = null
                statusMsg = "Travel alarm set for \"$timeSummary\" — will ring with sound!"
            },
        )
    }
}
