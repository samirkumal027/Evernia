package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AlarmRinger
import com.example.data.AlarmStorage
import com.example.data.DeviceSong
import com.example.ui.components.CircularClockDialPicker
import com.example.data.EverniaAlarm
import com.example.data.WakeUpAudioSynth
import com.example.data.WakeUpCategory
import com.example.data.WakeUpTrack
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val WORLD_CLOCK_ZONES = listOf(
    "Kathmandu" to "Asia/Kathmandu",
    "New Delhi" to "Asia/Kolkata",
    "Dubai" to "Asia/Dubai",
    "Doha" to "Asia/Qatar",
    "Tokyo" to "Asia/Tokyo",
    "Seoul" to "Asia/Seoul",
    "London" to "Europe/London",
    "New York" to "America/New_York",
    "Sydney" to "Australia/Sydney",
)

private val DAY_LABELS = listOf(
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
fun ClockAlarmTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var alarms by remember { mutableStateOf(AlarmStorage.loadAlarms(context)) }
    var deviceSongs by remember { mutableStateOf(AlarmStorage.loadDeviceSongs(context)) }
    var activePreviewId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var audioNote by remember { mutableStateOf<String?>(null) }

    fun stopAudio() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        activePreviewId = null
    }

    fun previewTrack(track: WakeUpTrack) {
        if (activePreviewId == track.id) {
            stopAudio()
            return
        }
        stopAudio()
        scope.launch {
            audioNote = null
            activePreviewId = track.id
            val source = if (!track.customUri.isNullOrBlank()) {
                track.customUri
            } else {
                WakeUpAudioSynth.getOrGenerateWav(context, track).absolutePath
            }
            mediaPlayer = WakeUpAudioSynth.createPreparedPlayer(
                context = context,
                sourcePathOrUri = source,
                looping = true,
                onPrepared = {},
                onError = { err ->
                    audioNote = err
                    stopAudio()
                },
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopAudio() }
    }

    val songPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val displayTitle = queryAudioTitle(context, uri)
            val newSong = DeviceSong(
                id = "dev_${System.currentTimeMillis()}",
                title = displayTitle,
                uri = uri.toString(),
            )
            val updated = listOf(newSong) + deviceSongs.filterNot { it.uri == uri.toString() }
            deviceSongs = updated
            AlarmStorage.saveDeviceSongs(context, updated)
            audioNote = "Added \"$displayTitle\" to Alarm Songs!"
        }
    }

    val allDeviceAsTracks = remember(deviceSongs) {
        deviceSongs.map { song ->
            WakeUpTrack(
                id = song.id,
                title = song.title,
                subtitle = "From your device storage",
                category = WakeUpCategory.DEVICE,
                bpm = 0,
                baseFreqHz = 0.0,
                notesSemitones = emptyList(),
                style = "device",
                customUri = song.uri,
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Clock", maxLines = 1) },
                icon = { Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("clock_tab_clock"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Alarms", maxLines = 1) },
                icon = { Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("clock_tab_alarms"),
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Songs", maxLines = 1) },
                icon = { Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("clock_tab_songs"),
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Timer", maxLines = 1) },
                icon = { Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("clock_tab_timer"),
            )
        }

        audioNote?.let { note ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        when (selectedTab) {
            0 -> LiveClockSection()
            1 -> AlarmsSection(
                alarms = alarms,
                deviceTracks = allDeviceAsTracks,
                activePreviewId = activePreviewId,
                onTogglePreview = ::previewTrack,
                onStopPreview = ::stopAudio,
                onPickDeviceSong = { songPicker.launch(arrayOf("audio/*")) },
                onSaveAlarms = { updated ->
                    alarms = updated
                    AlarmStorage.saveAlarms(context, updated)
                },
                onSchedule = { alarm -> AlarmStorage.scheduleAlarm(context, alarm) },
                onCancel = { id -> AlarmStorage.cancelAlarm(context, id) },
                onOpenSystemClock = { alarm ->
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, alarm.hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, alarm.minute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, alarm.label)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    }
                    runCatching { context.startActivity(intent) }
                },
            )
            2 -> WakeUpSongsLibrarySection(
                deviceTracks = allDeviceAsTracks,
                activePreviewId = activePreviewId,
                onTogglePreview = ::previewTrack,
                onPickDeviceSong = { songPicker.launch(arrayOf("audio/*")) },
                onDeleteDeviceSong = { id ->
                    if (activePreviewId == id) stopAudio()
                    val updated = deviceSongs.filterNot { it.id == id }
                    deviceSongs = updated
                    AlarmStorage.saveDeviceSongs(context, updated)
                },
            )
            3 -> StopwatchAndTimerSection(
                onTimerFinishSound = {
                    val bell = WakeUpAudioSynth.findById("bell_classic_school") ?: WakeUpAudioSynth.builtInTracks.first()
                    previewTrack(bell)
                },
                onStopSound = ::stopAudio,
                isRinging = activePreviewId != null,
            )
        }
    }
}

@Composable
private fun LiveClockSection() {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var use24Hour by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
    }

    val cal = remember(nowMs) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceLine = MaterialTheme.colorScheme.outlineVariant
    val handColor = MaterialTheme.colorScheme.onSurface
    val errorColor = MaterialTheme.colorScheme.error

    val timeFmt = remember(use24Hour) {
        SimpleDateFormat(if (use24Hour) "HH:mm:ss" else "hh:mm:ss a", Locale.US)
    }
    val dateFmt = remember { SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Canvas(modifier = Modifier.size(190.dp)) {
                    val radius = size.minDimension / 2f - 8.dp.toPx()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    drawCircle(color = surfaceLine, radius = radius, style = Stroke(width = 3.dp.toPx()))
                    for (i in 0 until 60) {
                        val angle = (i * 6.0 - 90.0) * PI / 180.0
                        val isHour = i % 5 == 0
                        val inner = if (isHour) radius - 14.dp.toPx() else radius - 6.dp.toPx()
                        drawLine(
                            color = if (isHour) primaryColor else surfaceLine,
                            start = Offset(cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner),
                            end = Offset(cx + cos(angle).toFloat() * radius, cy + sin(angle).toFloat() * radius),
                            strokeWidth = if (isHour) 3.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    val sec = cal.get(Calendar.SECOND)
                    val min = cal.get(Calendar.MINUTE)
                    val hr = cal.get(Calendar.HOUR)
                    val hrAngle = ((hr + min / 60.0) * 30.0 - 90.0) * PI / 180.0
                    val minAngle = ((min + sec / 60.0) * 6.0 - 90.0) * PI / 180.0
                    val secAngle = (sec * 6.0 - 90.0) * PI / 180.0
                    drawLine(
                        color = handColor,
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(hrAngle).toFloat() * radius * 0.52f, cy + sin(hrAngle).toFloat() * radius * 0.52f),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = primaryColor,
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(minAngle).toFloat() * radius * 0.74f, cy + sin(minAngle).toFloat() * radius * 0.74f),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = errorColor,
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(secAngle).toFloat() * radius * 0.84f, cy + sin(secAngle).toFloat() * radius * 0.84f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(color = primaryColor, radius = 6.dp.toPx(), center = Offset(cx, cy))
                }

                Text(
                    text = timeFmt.format(Date(nowMs)),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = dateFmt.format(Date(nowMs)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilterChip(
                    selected = use24Hour,
                    onClick = { use24Hour = !use24Hour },
                    label = { Text(if (use24Hour) "24-Hour Format" else "12-Hour Format (AM/PM)") },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("World Clocks", style = MaterialTheme.typography.titleMedium)
        }
        WORLD_CLOCK_ZONES.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (city, zoneId) ->
                    val zFmt = SimpleDateFormat(if (use24Hour) "HH:mm" else "hh:mm a", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone(zoneId)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = everniaCardBorder(1.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(city, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = zFmt.format(Date(nowMs)),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmsSection(
    alarms: List<EverniaAlarm>,
    deviceTracks: List<WakeUpTrack>,
    activePreviewId: String?,
    onTogglePreview: (WakeUpTrack) -> Unit,
    onStopPreview: () -> Unit,
    onPickDeviceSong: () -> Unit,
    onSaveAlarms: (List<EverniaAlarm>) -> Unit,
    onSchedule: (EverniaAlarm) -> Unit,
    onCancel: (Int) -> Unit,
    onOpenSystemClock: (EverniaAlarm) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activeRinging by AlarmRinger.activeAlarm.collectAsStateWithLifecycle()
    var showCreateSheet by remember { mutableStateOf(false) }
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    var exactAllowed by remember { mutableStateOf(AlarmStorage.canScheduleExactAlarms(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted
    }

    // Re-check permissions every time the user returns from Android Settings & immediately reschedule alarms for the status-bar icon
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                val nowExact = AlarmStorage.canScheduleExactAlarms(context)
                notifGranted = nowNotif
                val flippedToAllowed = !exactAllowed && nowExact
                exactAllowed = nowExact
                if (flippedToAllowed || nowExact) {
                    AlarmStorage.rescheduleAllSavedAlarms(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasEnabledAlarm = remember(alarms) { alarms.any { it.enabled } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Permission readiness card so alarms ring reliably & show the system alarm clock icon next to battery
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (notifGranted && exactAllowed) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f),
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth().testTag("alarm_readiness_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (notifGranted && exactAllowed) "Alarm Engine & Status Icon Ready" else "Enable Alarm Icon & Reliable Ringing",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = when {
                        !exactAllowed -> "Android hides the battery-side alarm icon & delays alarms until you turn ON \"Alarms & reminders\" for EVERNIA WORLD."
                        hasEnabledAlarm -> "Exact Alarm ON — Android shows the alarm clock icon next to your battery for active alarms."
                        else -> "Exact Alarm ON — add & enable an alarm to show the alarm clock icon next to your battery."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton(
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Allow Alerts", maxLines = 1)
                        }
                    }
                    if (!exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("alarm_enable_exact_button"),
                        ) {
                            Text("Allow Alarm Icon", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (activeRinging != null) {
                                AlarmStorage.cancelAlarm(context, activeRinging!!.id)
                                AlarmRinger.stop(context)
                                return@OutlinedButton
                            }
                            exactAllowed = AlarmStorage.canScheduleExactAlarms(context)
                            val track = WakeUpAudioSynth.findById("fast_turbo_pulse") ?: WakeUpAudioSynth.builtInTracks.first()
                            AlarmRinger.startRinging(
                                context = context,
                                alarmId = 99999,
                                label = "Test Wake-Up Guard",
                                soundId = track.id,
                                soundTitle = track.title,
                                soundUri = "",
                                category = "alarm",
                                mathMissionCount = 1,
                                repeatIntervalMinutes = 2,
                                maxSnoozes = 2,
                                snoozesUsed = 0,
                                voiceAnnouncement = true,
                                vibrateEnabled = true,
                            )
                            AlarmStorage.postRingingNotification(
                                context = context,
                                alarmId = 99999,
                                label = "Test Wake-Up Guard",
                                soundTitle = track.title,
                                category = "alarm",
                                mathMissionCount = 1,
                                repeatIntervalMinutes = 2,
                                maxSnoozes = 2,
                                snoozesUsed = 0,
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("alarm_test_ring_button"),
                    ) {
                        Icon(
                            if (activeRinging != null) Icons.Filled.Stop else Icons.Filled.Alarm,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (activeRinging != null) "Stop Ring" else "Test Ring", maxLines = 1)
                    }
                }
            }
        }

        Button(
            onClick = { showCreateSheet = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("clock_add_alarm_button"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add New Alarm")
        }

        if (alarms.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                    Text("No alarms yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Create morning, study, travel, or task alarms with Fast Wake-Up, Boys Vibes, Girls Vibes, Calm Morning, Temple Bells, or your own device songs!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            alarms.forEach { alarm ->
                val displayTime = formatAlarmTime(alarm.hour, alarm.minute)
                val matchingTrack = deviceTracks.firstOrNull { it.id == alarm.soundId }
                    ?: WakeUpAudioSynth.findById(alarm.soundId)
                    ?: WakeUpAudioSynth.builtInTracks.first()
                val playingThis = activePreviewId == matchingTrack.id
                val repeatSummary = remember(alarm.repeatDays) { formatRepeatDaysSummary(alarm.repeatDays) }
                val categoryBadge = when (alarm.category) {
                    "study" -> "STUDY"
                    "travel" -> "TRAVEL"
                    "task" -> "TASK"
                    "timer" -> "TIMER"
                    else -> "ALARM"
                }

                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = if (alarm.enabled) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else everniaCardBorder(1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = displayTime,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = if (alarm.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = categoryBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(alarm.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Switch(
                                checked = alarm.enabled,
                                onCheckedChange = { checked ->
                                    val next = alarm.copy(enabled = checked)
                                    val updated = alarms.map { if (it.id == alarm.id) next else it }
                                    onSaveAlarms(updated)
                                    if (checked) {
                                        onSchedule(next)
                                    } else {
                                        onCancel(alarm.id)
                                    }
                                },
                            )
                        }
                        val guardSummary = buildList {
                            add("Math ×${alarm.mathMissionCount.coerceAtLeast(1)}")
                            add("Repeat ${alarm.repeatIntervalMinutes}m")
                            if (alarm.voiceAnnouncement) add("Voice (5s)")
                            if (alarm.vibrateEnabled) add("Vibrate")
                            if (alarm.maxSnoozes > 0) add("Max ${alarm.maxSnoozes} snooze${if (alarm.maxSnoozes > 1) "s" else ""}")
                            else add("No snooze")
                        }.joinToString(" • ")
                        Text(
                            text = "$repeatSummary • ${alarm.soundTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = guardSummary,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onTogglePreview(matchingTrack) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(if (playingThis) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (playingThis) "Stop" else "Preview")
                            }
                            OutlinedButton(
                                onClick = { onOpenSystemClock(alarm) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("System Alarm")
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    onCancel(alarm.id)
                                    onSaveAlarms(alarms.filterNot { it.id == alarm.id })
                                },
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete alarm", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        var hour by remember { mutableIntStateOf(6) }
        var minute by remember { mutableIntStateOf(0) }
        var label by remember { mutableStateOf("Morning Wake-Up") }
        var repeatDays by remember { mutableStateOf(setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)) }
        var chosenCategory by remember { mutableStateOf(WakeUpCategory.ALL) }
        var chosenTrack by remember { mutableStateOf(WakeUpAudioSynth.builtInTracks.first()) }
        var mathMissionCount by remember { mutableIntStateOf(1) }
        var repeatIntervalMinutes by remember { mutableIntStateOf(5) }
        var maxSnoozes by remember { mutableIntStateOf(2) }
        var voiceAnnouncement by remember { mutableStateOf(true) }
        var vibrateEnabled by remember { mutableStateOf(true) }

        val allTracks = remember(deviceTracks) { deviceTracks + WakeUpAudioSynth.builtInTracks }
        val filteredTracks = remember(chosenCategory, allTracks) {
            if (chosenCategory == WakeUpCategory.ALL) allTracks else allTracks.filter { it.category == chosenCategory }
        }

        ModalBottomSheet(onDismissRequest = { onStopPreview(); AlarmRinger.stopVoicePreview(); showCreateSheet = false }) {
            val saveAction = {
                onStopPreview()
                AlarmRinger.stopVoicePreview()
                val newAlarm = EverniaAlarm(
                    id = (System.currentTimeMillis() % 1_000_000).toInt(),
                    hour = hour,
                    minute = minute,
                    label = label.trim().ifBlank { "Alarm" },
                    enabled = true,
                    soundId = chosenTrack.id,
                    soundTitle = chosenTrack.title,
                    soundUri = chosenTrack.customUri.orEmpty(),
                    repeatDays = repeatDays,
                    mathMissionCount = mathMissionCount.coerceAtLeast(1),
                    repeatIntervalMinutes = repeatIntervalMinutes,
                    maxSnoozes = maxSnoozes,
                    voiceAnnouncement = voiceAnnouncement,
                    vibrateEnabled = vibrateEnabled,
                )
                val updated = listOf(newAlarm) + alarms
                onSaveAlarms(updated)
                onSchedule(newAlarm)
                showCreateSheet = false
            }

            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp),
            ) {
                // Sticky Top Bar with Save Alarm immediately reachable (no scrolling needed!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Set New Alarm", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${formatAlarmTime(hour, minute)} • ${formatRepeatDaysSummary(repeatDays)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = saveAction,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("clock_save_alarm_top"),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Alarm")
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        CircularClockDialPicker(
                            hour24 = hour,
                            minute = minute,
                            onTimeChange = { h, m -> hour = h; minute = m },
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it.take(50) },
                            label = { Text("Alarm Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            DAY_LABELS.forEach { (dayConst, letter) ->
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
                    }
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = everniaCardBorder(1.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Wake-Up Guard",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "Math Mission (required to stop alarm)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1 to "1 Q", 2 to "2 Q", 3 to "3 Q").forEach { (count, txt) ->
                                        FilterChip(
                                            selected = mathMissionCount == count,
                                            onClick = { mathMissionCount = count },
                                            label = { Text(txt) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "Repeat / Snooze Interval",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    com.example.data.ALARM_REPEAT_INTERVALS_MIN.forEach { min ->
                                        FilterChip(
                                            selected = repeatIntervalMinutes == min,
                                            onClick = { repeatIntervalMinutes = min },
                                            label = { Text("${min}m") },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "Smart Snooze Limit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0 to "None", 1 to "Max 1", 2 to "Max 2").forEach { (limit, txt) ->
                                        FilterChip(
                                            selected = maxSnoozes == limit,
                                            onClick = { maxSnoozes = limit },
                                            label = { Text(txt) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Voice Announcement (after 5s)", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "Plays custom wake-up voice loudly",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onStopPreview()
                                            AlarmRinger.previewVoiceAnnouncement(context)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Hear")
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = voiceAnnouncement,
                                        onCheckedChange = { voiceAnnouncement = it },
                                        modifier = Modifier.testTag("alarm_voice_switch"),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Strong Vibration", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = vibrateEnabled,
                                        onCheckedChange = { vibrateEnabled = it },
                                        modifier = Modifier.testTag("alarm_vibrate_switch"),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Wake-Up Song", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick = onPickDeviceSong, modifier = Modifier.heightIn(min = 48.dp)) {
                                Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("From Device")
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WakeUpCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = chosenCategory == cat,
                                    onClick = { chosenCategory = cat },
                                    label = { Text(cat.label) },
                                )
                            }
                        }
                    }
                    items(filteredTracks, key = { it.id }) { track ->
                        val isSelected = chosenTrack.id == track.id
                        val isPlaying = activePreviewId == track.id
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().clickable { chosenTrack = track },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { onTogglePreview(track) }) {
                                    Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Preview song")
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isSelected) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

private fun formatRepeatDaysSummary(days: Set<Int>): String {
    if (days.isEmpty()) return "One time"
    if (days.size == 7) return "Every day"
    val weekdays = setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
    if (days == weekdays) return "Mon–Fri"
    val order = listOf(
        Calendar.SUNDAY to "Sun",
        Calendar.MONDAY to "Mon",
        Calendar.TUESDAY to "Tue",
        Calendar.WEDNESDAY to "Wed",
        Calendar.THURSDAY to "Thu",
        Calendar.FRIDAY to "Fri",
        Calendar.SATURDAY to "Sat",
    )
    return order.filter { it.first in days }.joinToString(", ") { it.second }
}

@Composable
private fun WakeUpSongsLibrarySection(
    deviceTracks: List<WakeUpTrack>,
    activePreviewId: String?,
    onTogglePreview: (WakeUpTrack) -> Unit,
    onPickDeviceSong: () -> Unit,
    onDeleteDeviceSong: (String) -> Unit,
) {
    var category by remember { mutableStateOf(WakeUpCategory.ALL) }
    val allTracks = remember(deviceTracks) { deviceTracks + WakeUpAudioSynth.builtInTracks }
    val filtered = remember(category, allTracks) {
        if (category == WakeUpCategory.ALL) allTracks else allTracks.filter { it.category == category }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Wake-Up Songs Library (${allTracks.size} Tracks)", style = MaterialTheme.typography.titleLarge)
        Text(
            "Fast wake-up beats, Boys Vibes, Girls Vibes, Calm Morning flutes, Temple Bells — plus import any song from your phone!",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = onPickDeviceSong,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("clock_import_device_song"),
        ) {
            Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add Song from My Device (MP3 / M4A / WAV)")
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WakeUpCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.label) },
                )
            }
        }

        filtered.forEach { track ->
            val playing = activePreviewId == track.id
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (playing) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth().clickable { onTogglePreview(track) },
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playing) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${track.category.label} • ${track.subtitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (track.category == WakeUpCategory.DEVICE) {
                        IconButton(onClick = { onDeleteDeviceSong(track.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove song", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchAndTimerSection(
    onTimerFinishSound: () -> Unit,
    onStopSound: () -> Unit,
    isRinging: Boolean,
) {
    var swRunning by remember { mutableStateOf(false) }
    var swElapsedMs by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf<List<Long>>(emptyList()) }

    var timerTotalSec by remember { mutableIntStateOf(300) }
    var timerLeftSec by remember { mutableIntStateOf(300) }
    var timerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(swRunning) {
        var last = System.currentTimeMillis()
        while (swRunning) {
            delay(50L)
            val now = System.currentTimeMillis()
            swElapsedMs += (now - last)
            last = now
        }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning && timerLeftSec > 0) {
            delay(1000L)
            timerLeftSec--
        }
        if (timerRunning && timerLeftSec == 0) {
            timerRunning = false
            onTimerFinishSound()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Countdown Timer
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Countdown Timer", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = String.format(Locale.US, "%02d:%02d", timerLeftSec / 60, timerLeftSec % 60),
                    style = MaterialTheme.typography.displayMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = if (timerLeftSec == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(60 to "1m", 180 to "3m", 300 to "5m", 600 to "10m", 900 to "15m", 1800 to "30m", 3600 to "1h").forEach { (sec, label) ->
                        FilterChip(
                            selected = timerTotalSec == sec && !timerRunning,
                            onClick = {
                                timerRunning = false
                                onStopSound()
                                timerTotalSec = sec
                                timerLeftSec = sec
                            },
                            label = { Text(label) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (isRinging) onStopSound()
                            else if (timerLeftSec > 0) timerRunning = !timerRunning
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text(if (isRinging) "Stop Alert" else if (timerRunning) "Pause" else "Start")
                    }
                    OutlinedButton(
                        onClick = {
                            timerRunning = false
                            onStopSound()
                            timerLeftSec = timerTotalSec
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }
        }

        // Stopwatch
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Stopwatch", style = MaterialTheme.typography.titleMedium)
                val swSec = swElapsedMs / 1000
                val swCs = (swElapsedMs % 1000) / 10
                Text(
                    text = String.format(Locale.US, "%02d:%02d.%02d", swSec / 60, swSec % 60, swCs),
                    style = MaterialTheme.typography.displayMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { swRunning = !swRunning }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(if (swRunning) "Pause" else "Start")
                    }
                    OutlinedButton(
                        onClick = { if (swRunning) laps = listOf(swElapsedMs) + laps else { swElapsedMs = 0L; laps = emptyList() } },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        if (swRunning) {
                            Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lap")
                        } else Text("Reset")
                    }
                }
                if (laps.isNotEmpty()) {
                    laps.take(15).forEachIndexed { idx, lapMs ->
                        val ls = lapMs / 1000
                        val lc = (lapMs % 1000) / 10
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Lap ${laps.size - idx}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(String.format(Locale.US, "%02d:%02d.%02d", ls / 60, ls % 60, lc), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                    }
                }
            }
        }
    }
}

private fun formatAlarmTime(hour: Int, minute: Int): String {
    val amPm = if (hour < 12) "AM" else "PM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.US, "%02d:%02d %s", h12, minute, amPm)
}

private fun queryAudioTitle(context: android.content.Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name.substringBeforeLast('.')
                }
            }
        }
    }
    return "My Alarm Song"
}
