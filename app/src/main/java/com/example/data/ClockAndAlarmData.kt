package com.example.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.media.audiofx.LoudnessEnhancer
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

val ALARM_REPEAT_INTERVALS_MIN: List<Int> = listOf(2, 5, 10, 15, 30, 60)

data class EverniaAlarm(
    val id: Int,
    val hour: Int, // 0..23
    val minute: Int, // 0..59
    val label: String,
    val enabled: Boolean,
    val soundId: String,
    val soundTitle: String,
    val soundUri: String = "",
    val repeatDays: Set<Int> = emptySet(), // Calendar.MONDAY..Calendar.SUNDAY
    val triggerAtMillis: Long = 0L, // Optional exact one-time timestamp (e.g., Pomodoro / Travel)
    val category: String = "alarm", // "alarm", "study", "travel", "task", "timer"
    val mathMissionCount: Int = 1, // Always >= 1 required question to stop alarm
    val repeatIntervalMinutes: Int = 5, // 2, 5, 10, 15, 30, or 60 min repeat/snooze interval
    val maxSnoozes: Int = 2, // 0..2 limited smart snoozes
    val voiceAnnouncement: Boolean = true, // Loud custom wake-up voice 5s after alarm hits
    val vibrateEnabled: Boolean = true, // Strong repeating vibration
)

data class DeviceSong(
    val id: String,
    val title: String,
    val uri: String,
)

data class WakeUpMathQuestion(
    val prompt: String,
    val answer: Int,
)

data class ActiveRingingAlarm(
    val id: Int,
    val label: String,
    val soundTitle: String,
    val soundId: String,
    val soundUri: String,
    val category: String,
    val mathMissionCount: Int = 1,
    val repeatIntervalMinutes: Int = 5,
    val maxSnoozes: Int = 2,
    val snoozesUsed: Int = 0,
    val voiceAnnouncement: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val startedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Generates randomized wake-up arithmetic questions that are engaging enough
 * to wake up a sleepy owner while remaining solvable mentally without a calculator.
 */
fun generateWakeUpMathMission(count: Int, rng: Random = Random.Default): List<WakeUpMathQuestion> {
    val safeCount = count.coerceIn(0, 5)
    return List(safeCount) { idx ->
        when (idx % 3) {
            0 -> {
                val a = rng.nextInt(14, 49)
                val b = rng.nextInt(12, 39)
                WakeUpMathQuestion("$a + $b = ?", a + b)
            }
            1 -> {
                val a = rng.nextInt(45, 99)
                val b = rng.nextInt(12, 41)
                WakeUpMathQuestion("$a − $b = ?", a - b)
            }
            else -> {
                val a = rng.nextInt(4, 13)
                val b = rng.nextInt(3, 12)
                val c = rng.nextInt(2, 15)
                WakeUpMathQuestion("($a × $b) + $c = ?", a * b + c)
            }
        }
    }
}

/**
 * Returns the repeat/snooze delay in minutes (from 2, 5, 10, 15, 30, 60 min),
 * or null if the owner has exhausted their allowed snoozes.
 */
fun smartSnoozeMinutes(
    snoozesUsed: Int,
    maxSnoozes: Int,
    repeatIntervalMinutes: Int = 5,
): Int? {
    if (maxSnoozes <= 0 || snoozesUsed >= maxSnoozes) return null
    return repeatIntervalMinutes.takeIf { it in ALARM_REPEAT_INTERVALS_MIN } ?: 5
}

object AlarmRinger {
    private const val AUTO_STOP_MS = 180_000L // 3 minutes; real alarms auto-repeat if unsolved
    const val VOICE_INITIAL_DELAY_MS = 5_000L // Speak exactly 5 seconds after alarm time hits
    private const val VOICE_REPEAT_GAP_MS = 10_000L
    const val WAKE_UP_SPEECH_TEXT =
        "Wake up! Your scheduled wake-up time has arrived! It's time to get out of bed and start your day. To stop this alarm, you must correctly solve the mathematical challenge displayed on your screen. No correct answer, no stopping the alarm. Think fast, solve it, and wake up. Your new day starts now."

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _activeAlarm = MutableStateFlow<ActiveRingingAlarm?>(null)
    val activeAlarm: StateFlow<ActiveRingingAlarm?> = _activeAlarm.asStateFlow()

    private val _isVoicePlaying = MutableStateFlow(false)
    val isVoicePlaying: StateFlow<Boolean> = _isVoicePlaying.asStateFlow()

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var loudnessEnhancer: LoudnessEnhancer? = null

    @Volatile
    private var voicePlayer: MediaPlayer? = null

    @Volatile
    private var voiceEnhancer: LoudnessEnhancer? = null

    @Volatile
    private var previewVoicePlayer: MediaPlayer? = null

    @Volatile
    private var vibrator: Vibrator? = null

    @Volatile
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady: Boolean = false

    @Volatile
    private var ringSessionId: Long = 0L

    private val autoRepeatOrStopRunnable = Runnable {
        val ctx = appContextRef
        val active = _activeAlarm.value
        if (ctx != null && active != null && active.id != 99999) {
            // Unsolved real alarm: automatically re-ring after the chosen repeat interval
            scheduleAutoRepeat(ctx, active)
        } else if (ctx != null) {
            stop(ctx)
        } else {
            stopInternal()
        }
    }

    private val voiceStartRunnable = Runnable {
        val active = _activeAlarm.value ?: return@Runnable
        val ctx = appContextRef ?: return@Runnable
        if (active.voiceAnnouncement) {
            playBundledVoiceAnnouncement(ctx, active.id, ringSessionId)
        }
    }

    @Volatile
    private var appContextRef: Context? = null

    fun startRinging(
        context: Context,
        alarmId: Int,
        label: String,
        soundId: String,
        soundTitle: String,
        soundUri: String,
        category: String = "alarm",
        mathMissionCount: Int = 1,
        repeatIntervalMinutes: Int = 5,
        maxSnoozes: Int = 2,
        snoozesUsed: Int = 0,
        voiceAnnouncement: Boolean = true,
        vibrateEnabled: Boolean = true,
    ) {
        val appCtx = context.applicationContext
        appContextRef = appCtx

        stopVoicePreview()
        stopInternal()
        val sessionId = ringSessionId

        val safeInterval = repeatIntervalMinutes.takeIf { it in ALARM_REPEAT_INTERVALS_MIN } ?: 5
        val safeMathCount = mathMissionCount.coerceIn(1, 5)

        _activeAlarm.value = ActiveRingingAlarm(
            id = alarmId,
            label = label,
            soundTitle = soundTitle,
            soundId = soundId,
            soundUri = soundUri,
            category = category,
            mathMissionCount = safeMathCount,
            repeatIntervalMinutes = safeInterval,
            maxSnoozes = maxSnoozes.coerceIn(0, 3),
            snoozesUsed = snoozesUsed.coerceAtLeast(0),
            voiceAnnouncement = voiceAnnouncement,
            vibrateEnabled = vibrateEnabled,
        )

        // Acquire wake lock so audio, voice announcement, and vibration start reliably
        runCatching {
            val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "evernia:alarm_ringer",
            )?.apply {
                setReferenceCounted(false)
                acquire(AUTO_STOP_MS + 15_000L)
            }
        }

        // Start strong repeating vibration when enabled
        if (vibrateEnabled) {
            runCatching {
                val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vibrator = vib
                val pattern = longArrayOf(0, 800, 250, 800, 250, 1000, 300)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val amps = intArrayOf(0, 255, 0, 255, 0, 255, 0)
                    vib?.vibrate(VibrationEffect.createWaveform(pattern, amps, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vib?.vibrate(pattern, 0)
                }
            }
        }

        // Schedule custom loud voice announcement EXACTLY 5 seconds after alarm time hits
        if (voiceAnnouncement) {
            mainHandler.removeCallbacks(voiceStartRunnable)
            mainHandler.postDelayed(voiceStartRunnable, VOICE_INITIAL_DELAY_MS)
        }

        // Start real alarm-stream audio playback immediately at t = 0s
        ioScope.launch {
            val resolvedSource: String? = when {
                soundUri.isNotBlank() -> soundUri
                else -> {
                    val track = WakeUpAudioSynth.findById(soundId)
                    if (track != null) {
                        runCatching { WakeUpAudioSynth.getOrGenerateWav(appCtx, track).absolutePath }.getOrNull()
                    } else null
                }
            }
            mainHandler.post {
                if (ringSessionId != sessionId || _activeAlarm.value?.id != alarmId) return@post
                startMediaPlayer(appCtx, resolvedSource)
            }
        }

        mainHandler.removeCallbacks(autoRepeatOrStopRunnable)
        mainHandler.postDelayed(autoRepeatOrStopRunnable, AUTO_STOP_MS)
    }

    private fun playBundledVoiceAnnouncement(context: Context, alarmId: Int, sessionId: Long) {
        if (ringSessionId != sessionId || _activeAlarm.value?.id != alarmId) return
        stopVoicePlayer()

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val startedRaw = runCatching {
            val afd = context.resources.openRawResourceFd(R.raw.alarm_wake_up_voice)
                ?: return@runCatching false
            val vp = MediaPlayer()
            vp.setAudioAttributes(attrs)
            afd.use {
                vp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            val onDone = {
                mainHandler.post {
                    onVoiceAnnouncementFinished(alarmId, sessionId)
                }
            }
            vp.setOnCompletionListener { onDone() }
            vp.setOnErrorListener { _, _, _ -> onDone(); true }
            vp.prepare()
            if (ringSessionId != sessionId || _activeAlarm.value?.id != alarmId) {
                vp.release()
                return@runCatching false
            }
            vp.setVolume(1.0f, 1.0f)
            runCatching { mediaPlayer?.setVolume(0.20f, 0.20f) }
            vp.start()
            voicePlayer = vp
            voiceEnhancer = WakeUpAudioSynth.attachLoudnessBoost(vp, 900)
            _isVoicePlaying.value = true
            true
        }.getOrDefault(false)

        if (!startedRaw) {
            startTtsFallback(context, alarmId, sessionId)
        }
    }

    private fun onVoiceAnnouncementFinished(alarmId: Int, sessionId: Long) {
        stopVoicePlayer()
        runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
        if (ringSessionId == sessionId && _activeAlarm.value?.id == alarmId && _activeAlarm.value?.voiceAnnouncement == true) {
            mainHandler.removeCallbacks(voiceStartRunnable)
            mainHandler.postDelayed(voiceStartRunnable, VOICE_REPEAT_GAP_MS)
        }
    }

    private fun startTtsFallback(context: Context, alarmId: Int, sessionId: Long) {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            ttsReady = false
            tts = TextToSpeech(context) { status ->
                if (ringSessionId != sessionId || _activeAlarm.value?.id != alarmId) return@TextToSpeech
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    runCatching {
                        engine.setAudioAttributes(attrs)
                        engine.language = Locale.US
                        engine.setSpeechRate(0.95f)
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                mainHandler.post {
                                    _isVoicePlaying.value = true
                                    runCatching { mediaPlayer?.setVolume(0.20f, 0.20f) }
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                mainHandler.post { onVoiceAnnouncementFinished(alarmId, sessionId) }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                mainHandler.post { onVoiceAnnouncementFinished(alarmId, sessionId) }
                            }
                        })
                        ttsReady = true
                        val params = android.os.Bundle().apply {
                            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                        }
                        engine.speak(
                            WAKE_UP_SPEECH_TEXT,
                            TextToSpeech.QUEUE_FLUSH,
                            params,
                            "evernia_wake_${System.currentTimeMillis()}",
                        )
                    }
                }
            }
        }
    }

    fun previewVoiceAnnouncement(context: Context) {
        stopVoicePreview()
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val afd = context.resources.openRawResourceFd(R.raw.alarm_wake_up_voice) ?: return
            val vp = MediaPlayer()
            vp.setAudioAttributes(attrs)
            afd.use {
                vp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            vp.setOnCompletionListener { stopVoicePreview() }
            vp.setOnErrorListener { _, _, _ -> stopVoicePreview(); true }
            vp.prepare()
            vp.setVolume(1.0f, 1.0f)
            vp.start()
            previewVoicePlayer = vp
        }
    }

    fun stopVoicePreview() {
        runCatching {
            previewVoicePlayer?.stop()
            previewVoicePlayer?.release()
        }
        previewVoicePlayer = null
    }

    private fun startMediaPlayer(context: Context, sourcePathOrUri: String?) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val tryPlay: (Any) -> Boolean = { source ->
            runCatching {
                val mp = MediaPlayer()
                mp.setAudioAttributes(attrs)
                when (source) {
                    is Uri -> mp.setDataSource(context, source)
                    is String -> {
                        if (source.startsWith("content://") || source.startsWith("file://")) {
                            mp.setDataSource(context, Uri.parse(source))
                        } else {
                            val f = File(source)
                            if (!f.exists()) return@runCatching false
                            mp.setDataSource(source)
                        }
                    }
                    else -> return@runCatching false
                }
                mp.isLooping = true
                mp.prepare()
                val vol = if (_isVoicePlaying.value) 0.20f else 1.0f
                mp.setVolume(vol, vol)
                mp.start()
                mediaPlayer = mp
                loudnessEnhancer = WakeUpAudioSynth.attachLoudnessBoost(mp, 800)
                true
            }.getOrDefault(false)
        }

        val playedPrimary = if (!sourcePathOrUri.isNullOrBlank()) tryPlay(sourcePathOrUri) else false
        if (!playedPrimary) {
            val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            if (defaultUri != null) {
                tryPlay(defaultUri)
            }
        }
    }

    fun stop(context: Context) {
        val activeId = _activeAlarm.value?.id
        stopInternal()
        if (activeId != null) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.cancel(activeId)
            }
        }
    }

    fun stopIfMatching(context: Context, alarmId: Int) {
        val activeId = _activeAlarm.value?.id ?: return
        val snoozeId = (alarmId + 50_000).coerceAtMost(999_999)
        val repeatId = (alarmId + 60_000).coerceAtMost(999_999)
        if (activeId == alarmId || activeId == snoozeId || activeId == repeatId) {
            stop(context)
        }
    }

    private fun scheduleAutoRepeat(context: Context, active: ActiveRingingAlarm) {
        stop(context)
        val delayMin = active.repeatIntervalMinutes.takeIf { it in ALARM_REPEAT_INTERVALS_MIN } ?: 5
        val rootId = active.id.let {
            when {
                it == 99999 -> 99999
                it >= 60_000 -> it - 60_000
                it >= 50_000 -> it - 50_000
                else -> it
            }
        }
        val repeatAlarm = EverniaAlarm(
            id = (rootId + 60_000).coerceAtMost(999_999),
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            minute = Calendar.getInstance().get(Calendar.MINUTE),
            label = "${active.label.substringBefore(" (Repeat")} (Repeat ${delayMin}m)",
            enabled = true,
            soundId = active.soundId,
            soundTitle = active.soundTitle,
            soundUri = active.soundUri,
            repeatDays = emptySet(),
            triggerAtMillis = System.currentTimeMillis() + delayMin.toLong() * 60_000L,
            category = active.category,
            mathMissionCount = active.mathMissionCount.coerceAtLeast(1),
            repeatIntervalMinutes = delayMin,
            maxSnoozes = active.maxSnoozes,
            voiceAnnouncement = active.voiceAnnouncement,
            vibrateEnabled = active.vibrateEnabled,
        )
        AlarmStorage.scheduleAlarm(
            context = context,
            alarm = repeatAlarm,
            snoozesUsed = active.snoozesUsed,
            parentAlarmId = rootId,
        )
    }

    fun smartSnooze(context: Context, overrideMinutes: Int? = null): Boolean {
        val active = _activeAlarm.value ?: return false
        val chosenMin = overrideMinutes?.takeIf { it in ALARM_REPEAT_INTERVALS_MIN } ?: active.repeatIntervalMinutes
        val delayMin = smartSnoozeMinutes(active.snoozesUsed, active.maxSnoozes, chosenMin) ?: return false
        val nextUsed = active.snoozesUsed + 1
        val rootId = active.id.let {
            when {
                it == 99999 -> 99999
                it >= 60_000 -> it - 60_000
                it >= 50_000 -> it - 50_000
                else -> it
            }
        }
        stop(context)
        val snoozeAlarm = EverniaAlarm(
            id = (rootId + 50_000).coerceAtMost(999_999),
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            minute = Calendar.getInstance().get(Calendar.MINUTE),
            label = "${active.label.substringBefore(" (Snooze").substringBefore(" (Repeat")} (Snooze ${delayMin}m • $nextUsed/${active.maxSnoozes})",
            enabled = true,
            soundId = active.soundId,
            soundTitle = active.soundTitle,
            soundUri = active.soundUri,
            repeatDays = emptySet(),
            triggerAtMillis = System.currentTimeMillis() + delayMin.toLong() * 60_000L,
            category = active.category,
            mathMissionCount = active.mathMissionCount.coerceAtLeast(1),
            repeatIntervalMinutes = chosenMin,
            maxSnoozes = active.maxSnoozes,
            voiceAnnouncement = active.voiceAnnouncement,
            vibrateEnabled = active.vibrateEnabled,
        )
        AlarmStorage.scheduleAlarm(
            context = context,
            alarm = snoozeAlarm,
            snoozesUsed = nextUsed,
            parentAlarmId = rootId,
        )
        return true
    }

    private fun stopVoicePlayer() {
        runCatching {
            voiceEnhancer?.enabled = false
            voiceEnhancer?.release()
        }
        voiceEnhancer = null
        runCatching {
            voicePlayer?.stop()
            voicePlayer?.release()
        }
        voicePlayer = null
        _isVoicePlaying.value = false
    }

    private fun stopInternal() {
        ringSessionId++
        mainHandler.removeCallbacks(autoRepeatOrStopRunnable)
        mainHandler.removeCallbacks(voiceStartRunnable)
        stopVoicePlayer()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        _activeAlarm.value = null
    }
}

object AlarmStorage {
    private const val PREFS = "evernia_clock_prefs"
    private const val KEY_ALARMS = "alarms_json"
    private const val KEY_DEVICE_SONGS = "device_songs_json"

    const val ACTION_STOP_ALARM = "com.example.EVERNIA_ACTION_STOP_ALARM"
    const val ACTION_SNOOZE_ALARM = "com.example.EVERNIA_ACTION_SNOOZE_ALARM"
    const val CHANNEL_ID = "evernia_alarms_v2"

    fun loadAlarms(context: Context): List<EverniaAlarm> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ALARMS, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val daysArr = o.optJSONArray("repeatDays")
                    val days = buildSet {
                        if (daysArr != null) {
                            for (j in 0 until daysArr.length()) add(daysArr.optInt(j))
                        }
                    }
                    val savedInterval = o.optInt("repeatIntervalMinutes", 5)
                    add(
                        EverniaAlarm(
                            id = o.optInt("id"),
                            hour = o.optInt("hour", 6).coerceIn(0, 23),
                            minute = o.optInt("minute", 0).coerceIn(0, 59),
                            label = o.optString("label", "Alarm"),
                            enabled = o.optBoolean("enabled", true),
                            soundId = o.optString("soundId", WakeUpAudioSynth.builtInTracks.first().id),
                            soundTitle = o.optString("soundTitle", WakeUpAudioSynth.builtInTracks.first().title),
                            soundUri = o.optString("soundUri", ""),
                            repeatDays = days,
                            triggerAtMillis = o.optLong("triggerAtMillis", 0L),
                            category = o.optString("category", "alarm"),
                            mathMissionCount = o.optInt("mathMissionCount", 1).coerceIn(1, 5),
                            repeatIntervalMinutes = savedInterval.takeIf { it in ALARM_REPEAT_INTERVALS_MIN } ?: 5,
                            maxSnoozes = o.optInt("maxSnoozes", 2).coerceIn(0, 3),
                            voiceAnnouncement = o.optBoolean("voiceAnnouncement", true),
                            vibrateEnabled = o.optBoolean("vibrateEnabled", true),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAlarms(context: Context, alarms: List<EverniaAlarm>) {
        val arr = JSONArray()
        alarms.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("label", a.label)
                    put("enabled", a.enabled)
                    put("soundId", a.soundId)
                    put("soundTitle", a.soundTitle)
                    put("soundUri", a.soundUri)
                    put("repeatDays", JSONArray(a.repeatDays.toList()))
                    put("triggerAtMillis", a.triggerAtMillis)
                    put("category", a.category)
                    put("mathMissionCount", a.mathMissionCount.coerceAtLeast(1))
                    put("repeatIntervalMinutes", a.repeatIntervalMinutes)
                    put("maxSnoozes", a.maxSnoozes)
                    put("voiceAnnouncement", a.voiceAnnouncement)
                    put("vibrateEnabled", a.vibrateEnabled)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ALARMS, arr.toString()).apply()
    }

    fun upsertAndScheduleAlarm(context: Context, alarm: EverniaAlarm): List<EverniaAlarm> {
        val current = loadAlarms(context).filterNot { it.id == alarm.id }
        val updated = listOf(alarm) + current
        saveAlarms(context, updated)
        scheduleAlarm(context, alarm)
        return updated
    }

    fun loadDeviceSongs(context: Context): List<DeviceSong> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_DEVICE_SONGS, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uri = o.optString("uri")
                    if (uri.isNotBlank()) {
                        add(DeviceSong(o.optString("id"), o.optString("title", "Device Song"), uri))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveDeviceSongs(context: Context, songs: List<DeviceSong>) {
        val arr = JSONArray()
        songs.take(150).forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("uri", s.uri)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_DEVICE_SONGS, arr.toString()).apply()
    }

    /**
     * Computes the exact next trigger timestamp in epoch milliseconds.
     * Supports: one-time `triggerAtMillis`, weekly `repeatDays`, and next-occurrence daily fallback.
     */
    fun computeNextTriggerMillis(
        alarm: EverniaAlarm,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        if (alarm.triggerAtMillis > nowMs + 1_000L && alarm.repeatDays.isEmpty()) {
            return alarm.triggerAtMillis
        }
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, alarm.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, alarm.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (alarm.repeatDays.isEmpty()) {
            if (cal.timeInMillis <= nowMs) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }
        // Look ahead 0..7 days for the earliest matching weekday strictly in the future
        for (offset in 0..7) {
            val candidate = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val dayOfWeek = candidate.get(Calendar.DAY_OF_WEEK)
            if (dayOfWeek in alarm.repeatDays && candidate.timeInMillis > nowMs) {
                return candidate.timeInMillis
            }
        }
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return am.canScheduleExactAlarms()
    }

    fun scheduleAlarm(
        context: Context,
        alarm: EverniaAlarm,
        snoozesUsed: Int = 0,
        parentAlarmId: Int? = null,
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        if (!alarm.enabled) {
            cancelAlarm(context, alarm.id)
            return
        }
        val intent = Intent(context, EverniaAlarmReceiver::class.java).apply {
            putExtra("alarm_id", alarm.id)
            putExtra("alarm_label", alarm.label)
            putExtra("sound_id", alarm.soundId)
            putExtra("sound_title", alarm.soundTitle)
            putExtra("sound_uri", alarm.soundUri)
            putExtra("category", alarm.category)
            putExtra("math_mission_count", alarm.mathMissionCount.coerceAtLeast(1))
            putExtra("repeat_interval_min", alarm.repeatIntervalMinutes)
            putExtra("max_snoozes", alarm.maxSnoozes)
            putExtra("snoozes_used", snoozesUsed)
            putExtra("voice_announcement", alarm.voiceAnnouncement)
            putExtra("vibrate_enabled", alarm.vibrateEnabled)
            if (parentAlarmId != null) putExtra("parent_alarm_id", parentAlarmId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarm.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = computeNextTriggerMillis(alarm)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val showPi = PendingIntent.getActivity(
            context,
            alarm.id + 10_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                // setAlarmClock has the highest wake priority in Android, bypasses Doze, and displays the system status-bar alarm icon next to battery
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showPi), pi)
            }
        }
    }

    fun scheduleQuickCountdownAlarm(
        context: Context,
        alarmId: Int,
        delayMillis: Long,
        label: String,
        soundId: String = "bell_classic_school",
        category: String = "timer",
    ) {
        val track = WakeUpAudioSynth.findById(soundId) ?: WakeUpAudioSynth.builtInTracks.first()
        val trigger = System.currentTimeMillis() + delayMillis.coerceAtLeast(1_000L)
        val cal = Calendar.getInstance().apply { timeInMillis = trigger }
        val alarm = EverniaAlarm(
            id = alarmId,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            label = label,
            enabled = true,
            soundId = track.id,
            soundTitle = track.title,
            soundUri = "",
            repeatDays = emptySet(),
            triggerAtMillis = trigger,
            category = category,
            mathMissionCount = 1,
            repeatIntervalMinutes = 5,
            maxSnoozes = 2,
            voiceAnnouncement = true,
            vibrateEnabled = true,
        )
        scheduleAlarm(context, alarm)
    }

    fun cancelAlarm(context: Context, alarmId: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val snoozeId = (alarmId + 50_000).coerceAtMost(999_999)
        val repeatId = (alarmId + 60_000).coerceAtMost(999_999)
        val idsToClear = listOf(alarmId, snoozeId, repeatId).distinct()

        // Cancel scheduled broadcast intents, showPi intents, and active notifications
        idsToClear.forEach { reqId ->
            runCatching {
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqId,
                    Intent(context, EverniaAlarmReceiver::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pi != null) {
                    am?.cancel(pi)
                    pi.cancel()
                }
            }
            runCatching {
                val showPi = PendingIntent.getActivity(
                    context,
                    reqId + 10_000,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (showPi != null) {
                    am?.cancel(showPi)
                    showPi.cancel()
                }
            }
            runCatching { nm?.cancel(reqId) }
        }
        // Also clear legacy showPi requestCode == alarmId
        runCatching {
            val legacyShowPi = PendingIntent.getActivity(
                context,
                alarmId,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (legacyShowPi != null) {
                am?.cancel(legacyShowPi)
                legacyShowPi.cancel()
            }
        }

        // Immediately silence sound, voice, vibration, and wake lock if this alarm (or its snooze/repeat) is ringing
        AlarmRinger.stopIfMatching(context, alarmId)
    }

    fun rescheduleAllSavedAlarms(context: Context) {
        val now = System.currentTimeMillis()
        loadAlarms(context).forEach { alarm ->
            if (alarm.enabled) {
                if (alarm.repeatDays.isNotEmpty() || alarm.triggerAtMillis == 0L || alarm.triggerAtMillis > now) {
                    scheduleAlarm(context, alarm)
                }
            } else {
                cancelAlarm(context, alarm.id)
            }
        }
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Clock, Study & Travel Alarms",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "High-priority ringing alarms for wake-up, study sessions, tasks, and travel schedules."
                enableVibration(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                setSound(null, null) // AlarmRinger plays audio & custom voice directly on USAGE_ALARM stream
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun postRingingNotification(
        context: Context,
        alarmId: Int,
        label: String,
        soundTitle: String,
        category: String,
        mathMissionCount: Int = 1,
        repeatIntervalMinutes: Int = 5,
        maxSnoozes: Int = 2,
        snoozesUsed: Int = 0,
    ) {
        ensureNotificationChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("alarm_ringing", true)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            alarmId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val safeMath = mathMissionCount.coerceAtLeast(1)
        val contentText = "Solve $safeMath math problem${if (safeMath > 1) "s" else ""} to stop • $soundTitle"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(label)
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(contentPi)
            .setFullScreenIntent(contentPi, true)
            .addAction(0, "Solve to Stop", contentPi)

        val nextSnoozeMin = smartSnoozeMinutes(snoozesUsed, maxSnoozes, repeatIntervalMinutes)
        if (nextSnoozeMin != null) {
            val snoozeIntent = Intent(context, EverniaAlarmActionReceiver::class.java).apply {
                action = ACTION_SNOOZE_ALARM
                putExtra("alarm_id", alarmId)
            }
            val snoozePi = PendingIntent.getBroadcast(
                context,
                alarmId + 20_000,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Snooze ${nextSnoozeMin}m", snoozePi)
        }

        runCatching { nm.notify(alarmId, builder.build()) }
    }
}

class EverniaAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra("alarm_id", 1001)
        val parentAlarmId = if (intent.hasExtra("parent_alarm_id")) intent.getIntExtra("parent_alarm_id", -1) else -1
        val stored = AlarmStorage.loadAlarms(context)

        // Guard: if a saved alarm or its snooze/repeat parent was deleted or turned off, never ring
        if (parentAlarmId != -1 && parentAlarmId != 99999) {
            val parent = stored.firstOrNull { it.id == parentAlarmId }
            if (parent == null || !parent.enabled) {
                AlarmStorage.cancelAlarm(context, alarmId)
                return
            }
        } else {
            val matchCheck = stored.firstOrNull { it.id == alarmId }
            if (matchCheck != null && !matchCheck.enabled) {
                AlarmStorage.cancelAlarm(context, alarmId)
                return
            }
        }

        val label = intent.getStringExtra("alarm_label") ?: "Wake Up Alarm"
        val soundId = intent.getStringExtra("sound_id") ?: WakeUpAudioSynth.builtInTracks.first().id
        val soundTitle = intent.getStringExtra("sound_title") ?: "Morning Chime"
        val soundUri = intent.getStringExtra("sound_uri").orEmpty()
        val category = intent.getStringExtra("category") ?: "alarm"
        val mathMissionCount = intent.getIntExtra("math_mission_count", 1).coerceAtLeast(1)
        val repeatIntervalMin = intent.getIntExtra("repeat_interval_min", 5)
            .takeIf { it in ALARM_REPEAT_INTERVALS_MIN } ?: 5
        val maxSnoozes = intent.getIntExtra("max_snoozes", 2)
        val snoozesUsed = intent.getIntExtra("snoozes_used", 0)
        val voiceAnnouncement = intent.getBooleanExtra("voice_announcement", true)
        val vibrateEnabled = intent.getBooleanExtra("vibrate_enabled", true)

        // Ring immediately with loud sound + vibration + wake lock; custom voice fires after 5 seconds
        AlarmRinger.startRinging(
            context = context,
            alarmId = alarmId,
            label = label,
            soundId = soundId,
            soundTitle = soundTitle,
            soundUri = soundUri,
            category = category,
            mathMissionCount = mathMissionCount,
            repeatIntervalMinutes = repeatIntervalMin,
            maxSnoozes = maxSnoozes,
            snoozesUsed = snoozesUsed,
            voiceAnnouncement = voiceAnnouncement,
            vibrateEnabled = vibrateEnabled,
        )

        // Post full-screen high-priority notification enforcing Math Mission & chosen repeat interval
        AlarmStorage.postRingingNotification(
            context = context,
            alarmId = alarmId,
            label = label,
            soundTitle = soundTitle,
            category = category,
            mathMissionCount = mathMissionCount,
            repeatIntervalMinutes = repeatIntervalMin,
            maxSnoozes = maxSnoozes,
            snoozesUsed = snoozesUsed,
        )

        // Bring MainActivity straight to the foreground so the Math Mission appears immediately
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("alarm_ringing", true)
        }
        runCatching { context.startActivity(launchIntent) }

        // Reschedule repeating alarms or disable completed one-time alarms
        val match = stored.firstOrNull { it.id == alarmId }
        if (match != null) {
            if (match.repeatDays.isNotEmpty()) {
                AlarmStorage.scheduleAlarm(context, match)
            } else {
                val updated = stored.map { if (it.id == alarmId) it.copy(enabled = false) else it }
                AlarmStorage.saveAlarms(context, updated)
            }
        }
    }
}

class EverniaAlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AlarmStorage.ACTION_STOP_ALARM -> {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("alarm_ringing", true)
                }
                runCatching { context.startActivity(openIntent) }
            }
            AlarmStorage.ACTION_SNOOZE_ALARM -> AlarmRinger.smartSnooze(context)
        }
    }
}

class EverniaBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            AlarmStorage.rescheduleAllSavedAlarms(context)
        }
    }
}
