package com.example.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.random.Random

enum class MusicRepeatMode(val label: String) {
    OFF("Off"),
    ALL("All"),
    ONE("One"),
}

data class MusicPlaybackState(
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 1,
    val boostGainMb: Int = 600,
    val isShuffle: Boolean = true,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.ALL,
    val sleepMinutesSelected: Int = 0,
    val sleepRemainingSec: Int = 0,
    val volumeHint: String? = null,
    val errorMessage: String? = null,
    val favoriteTracks: List<MusicTrack> = emptyList(),
)

object MusicPlayerController {
    private const val PREFS_NAME = "evernia_music_prefs"
    private const val KEY_BOOST_MB = "loudness_boost_mb"
    private const val KEY_FAVORITES = "favorite_tracks_json"
    private const val KEY_SHUFFLE = "auto_shuffle_enabled"

    private val _state = MutableStateFlow(MusicPlaybackState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    @Volatile
    private var initializedPrefs = false

    fun ensurePrefsLoaded(context: Context) {
        if (initializedPrefs) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val boost = prefs.getInt(KEY_BOOST_MB, 600)
        val shuffle = prefs.getBoolean(KEY_SHUFFLE, true)
        val favorites = loadFavorites(context)
        initializedPrefs = true
        _state.update { it.copy(boostGainMb = boost, isShuffle = shuffle, favoriteTracks = favorites) }
    }

    internal fun updateState(transform: (MusicPlaybackState) -> MusicPlaybackState) {
        _state.update(transform)
    }

    fun playFromQueue(context: Context, track: MusicTrack, queue: List<MusicTrack>) {
        ensurePrefsLoaded(context)
        val safeQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        _state.update { it.copy(queue = safeQueue, errorMessage = null) }
        val intent = Intent(context, EverniaMusicService::class.java).apply {
            action = EverniaMusicService.ACTION_PLAY_TRACK
            putExtra(EverniaMusicService.EXTRA_TRACK_ID, track.id)
        }
        startMusicService(context, intent)
    }

    fun togglePlayPause(context: Context) {
        sendAction(context, EverniaMusicService.ACTION_TOGGLE_PLAY)
    }

    fun pauseIfPlaying(context: Context) {
        if (_state.value.isPlaying) {
            sendAction(context, EverniaMusicService.ACTION_TOGGLE_PLAY)
        }
    }

    fun skipNext(context: Context) {
        sendAction(context, EverniaMusicService.ACTION_NEXT)
    }

    fun skipPrevious(context: Context) {
        sendAction(context, EverniaMusicService.ACTION_PREV)
    }

    fun seekTo(context: Context, positionMs: Int) {
        val intent = Intent(context, EverniaMusicService::class.java).apply {
            action = EverniaMusicService.ACTION_SEEK
            putExtra(EverniaMusicService.EXTRA_SEEK_MS, positionMs.coerceAtLeast(0))
        }
        startMusicService(context, intent)
    }

    fun stop(context: Context) {
        sendAction(context, EverniaMusicService.ACTION_STOP)
    }

    fun setBoostGainMb(context: Context, gainMb: Int) {
        val safe = gainMb.coerceIn(0, 1500)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BOOST_MB, safe)
            .apply()
        _state.update { it.copy(boostGainMb = safe) }
        val intent = Intent(context, EverniaMusicService::class.java).apply {
            action = EverniaMusicService.ACTION_APPLY_BOOST
            putExtra(EverniaMusicService.EXTRA_BOOST_MB, safe)
        }
        if (_state.value.currentTrack != null) {
            runCatching { context.startService(intent) }
        }
    }

    fun toggleShuffle(context: Context? = null) {
        val next = !_state.value.isShuffle
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean(KEY_SHUFFLE, next)
            ?.apply()
        _state.update { it.copy(isShuffle = next) }
    }

    fun cycleRepeatMode() {
        _state.update {
            val next = when (it.repeatMode) {
                MusicRepeatMode.OFF -> MusicRepeatMode.ALL
                MusicRepeatMode.ALL -> MusicRepeatMode.ONE
                MusicRepeatMode.ONE -> MusicRepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun setSleepTimer(context: Context, minutes: Int) {
        val safe = minutes.coerceIn(0, 180)
        _state.update {
            it.copy(
                sleepMinutesSelected = safe,
                sleepRemainingSec = safe * 60,
            )
        }
        if (_state.value.currentTrack != null) {
            val intent = Intent(context, EverniaMusicService::class.java).apply {
                action = EverniaMusicService.ACTION_SET_SLEEP
                putExtra(EverniaMusicService.EXTRA_SLEEP_MIN, safe)
            }
            runCatching { context.startService(intent) }
        }
    }

    fun toggleFavorite(context: Context, track: MusicTrack) {
        ensurePrefsLoaded(context)
        val current = _state.value.favoriteTracks
        val exists = current.any { it.id == track.id }
        val updated = if (exists) current.filterNot { it.id == track.id } else listOf(track) + current
        saveFavorites(context, updated)
        _state.update { it.copy(favoriteTracks = updated) }
    }

    fun isFavorite(trackId: String): Boolean = _state.value.favoriteTracks.any { it.id == trackId }

    private fun sendAction(context: Context, action: String) {
        if (_state.value.currentTrack == null && action != EverniaMusicService.ACTION_PLAY_TRACK) return
        val intent = Intent(context, EverniaMusicService::class.java).apply { this.action = action }
        startMusicService(context, intent)
    }

    private fun startMusicService(context: Context, intent: Intent) {
        runCatching {
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }.onFailure {
            runCatching { context.applicationContext.startService(intent) }
        }
    }

    private fun loadFavorites(context: Context): List<MusicTrack> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_FAVORITES, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val title = o.optString("title")
                    if (id.isBlank() || title.isBlank()) continue
                    add(
                        MusicTrack(
                            id = id,
                            title = title,
                            artist = o.optString("artist"),
                            album = o.optString("album"),
                            artworkUrl = o.optString("artworkUrl"),
                            previewUrl = o.optString("previewUrl"),
                            localPath = o.optString("localPath"),
                            durationMs = o.optLong("durationMs", 0L),
                            source = o.optString("source", "online"),
                            isFullTrack = o.optBoolean("isFullTrack", true),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveFavorites(context: Context, tracks: List<MusicTrack>) {
        val arr = JSONArray()
        tracks.take(200).forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("artworkUrl", t.artworkUrl)
                    put("previewUrl", t.previewUrl)
                    put("localPath", t.localPath)
                    put("durationMs", t.durationMs)
                    put("source", t.source)
                    put("isFullTrack", t.isFullTrack)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITES, arr.toString())
            .apply()
    }
}

class EverniaMusicService : Service() {

    companion object {
        const val CHANNEL_ID = "evernia_music_playback_channel"
        const val NOTIFICATION_ID = 4401

        const val ACTION_PLAY_TRACK = "com.example.music.PLAY_TRACK"
        const val ACTION_TOGGLE_PLAY = "com.example.music.TOGGLE_PLAY"
        const val ACTION_NEXT = "com.example.music.NEXT"
        const val ACTION_PREV = "com.example.music.PREV"
        const val ACTION_SEEK = "com.example.music.SEEK"
        const val ACTION_STOP = "com.example.music.STOP"
        const val ACTION_APPLY_BOOST = "com.example.music.APPLY_BOOST"
        const val ACTION_SET_SLEEP = "com.example.music.SET_SLEEP"

        const val EXTRA_TRACK_ID = "extra_track_id"
        const val EXTRA_SEEK_MS = "extra_seek_ms"
        const val EXTRA_BOOST_MB = "extra_boost_mb"
        const val EXTRA_SLEEP_MIN = "extra_sleep_min"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var mediaSession: MediaSession? = null
    private var progressJob: Job? = null
    private var sleepJob: Job? = null
    private var artworkJob: Job? = null
    private var currentArtworkBitmap: Bitmap? = null
    private var currentArtworkUrl: String = ""

    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false
    private var resumeOnFocusGain: Boolean = false
    private var noisyReceiverRegistered: Boolean = false

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && MusicPlayerController.state.value.isPlaying) {
                pausePlayback(fromFocusLoss = false)
            }
        }
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                resumeOnFocusGain = false
                if (MusicPlayerController.state.value.isPlaying) {
                    pausePlayback(fromFocusLoss = true)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                if (MusicPlayerController.state.value.isPlaying) {
                    resumeOnFocusGain = true
                    pausePlayback(fromFocusLoss = true)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.22f, 0.22f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    resumePlayback()
                }
            }
        }
    }

    private fun requestMusicAudioFocus(): Boolean {
        val am = audioManager ?: (getSystemService(Context.AUDIO_SERVICE) as? AudioManager).also { audioManager = it }
            ?: return true
        val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
                .also { audioFocusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }
        hasAudioFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        return hasAudioFocus
    }

    private fun abandonMusicAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }
        hasAudioFocus = false
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        MusicPlayerController.ensurePrefsLoaded(this)
        createNotificationChannel()
        initMediaSession()
        runCatching {
            registerReceiver(becomingNoisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            noisyReceiverRegistered = true
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Ensure foreground notification is posted quickly on Android 8+
        postForegroundNotification()

        when (intent?.action) {
            ACTION_PLAY_TRACK -> {
                val trackId = intent.getStringExtra(EXTRA_TRACK_ID)
                val s = MusicPlayerController.state.value
                val track = s.queue.firstOrNull { it.id == trackId } ?: s.currentTrack
                if (track != null) {
                    if (s.currentTrack?.id == track.id && mediaPlayer != null) {
                        togglePlayPause()
                    } else {
                        startTrack(track)
                    }
                }
            }
            ACTION_TOGGLE_PLAY -> togglePlayPause()
            ACTION_NEXT -> playNextTrack()
            ACTION_PREV -> playPreviousTrack()
            ACTION_SEEK -> {
                val ms = intent.getIntExtra(EXTRA_SEEK_MS, 0)
                runCatching { mediaPlayer?.seekTo(ms) }
                MusicPlayerController.updateState { it.copy(positionMs = ms) }
                updateMediaSessionPlaybackState()
            }
            ACTION_APPLY_BOOST -> {
                val mb = intent.getIntExtra(EXTRA_BOOST_MB, MusicPlayerController.state.value.boostGainMb)
                applyLoudness(mb)
            }
            ACTION_SET_SLEEP -> {
                val mins = intent.getIntExtra(EXTRA_SLEEP_MIN, 0)
                startSleepCountdown(mins)
            }
            ACTION_STOP -> {
                stopAndReleaseAll()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun initMediaSession() {
        mediaSession = MediaSession(this, "EverniaMusicSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    resumePlayback()
                }

                override fun onPause() {
                    pausePlayback()
                }

                override fun onSkipToNext() {
                    playNextTrack()
                }

                override fun onSkipToPrevious() {
                    playPreviousTrack()
                }

                override fun onStop() {
                    stopAndReleaseAll()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }

                override fun onSeekTo(pos: Long) {
                    val target = pos.toInt().coerceAtLeast(0)
                    runCatching { mediaPlayer?.seekTo(target) }
                    MusicPlayerController.updateState { it.copy(positionMs = target) }
                    updateMediaSessionPlaybackState()
                }
            })
            isActive = true
        }
    }

    private fun startTrack(track: MusicTrack) {
        checkMediaVolumeHint()
        releasePlayerOnly()
        MusicPlayerController.updateState {
            it.copy(
                currentTrack = track,
                isPlaying = false,
                isBuffering = true,
                positionMs = 0,
                durationMs = track.durationMs.toInt().coerceAtLeast(1),
                errorMessage = null,
            )
        }
        loadArtworkAsync(track.artworkUrl)
        postForegroundNotification()
        updateMediaSessionMetadata(track, track.durationMs)
        updateMediaSessionPlaybackState()

        serviceScope.launch {
            val offlineTracks = MusicCatalogService.loadOfflineTracks(this@EverniaMusicService)
            val source = when {
                track.source == "offline" && track.localPath.isNotBlank() -> track.localPath
                track.source == "device" && track.localPath.isNotBlank() -> track.localPath
                track.source == "builtin" -> {
                    val wake = WakeUpAudioSynth.findById(track.id) ?: run {
                        MusicPlayerController.updateState { it.copy(isBuffering = false, errorMessage = "Built-in track not found.") }
                        return@launch
                    }
                    WakeUpAudioSynth.getOrGenerateWav(this@EverniaMusicService, wake).absolutePath
                }
                else -> {
                    val cached = offlineTracks.firstOrNull { it.id == track.id }
                    if (cached != null && cached.localPath.isNotBlank()) cached.localPath else track.previewUrl
                }
            }

            mediaPlayer = WakeUpAudioSynth.createPreparedPlayer(
                context = this@EverniaMusicService,
                sourcePathOrUri = source,
                looping = track.source == "builtin" || MusicPlayerController.state.value.repeatMode == MusicRepeatMode.ONE,
                onPrepared = { mp ->
                    val granted = requestMusicAudioFocus()
                    val boost = MusicPlayerController.state.value.boostGainMb
                    runCatching { loudnessEnhancer?.release() }
                    loudnessEnhancer = WakeUpAudioSynth.attachLoudnessBoost(mp, boost)
                    val dur = mp.duration.coerceAtLeast(1)
                    if (!granted) {
                        runCatching { mp.pause() }
                        MusicPlayerController.updateState {
                            it.copy(isPlaying = false, isBuffering = false, durationMs = dur, errorMessage = null)
                        }
                    } else {
                        MusicPlayerController.updateState {
                            it.copy(isPlaying = true, isBuffering = false, durationMs = dur, errorMessage = null)
                        }
                        startProgressLoop()
                    }
                    updateMediaSessionMetadata(track, dur.toLong())
                    updateMediaSessionPlaybackState()
                    val sleepMin = MusicPlayerController.state.value.sleepMinutesSelected
                    if (sleepMin > 0 && sleepJob == null) {
                        startSleepCountdown(sleepMin)
                    }
                    postForegroundNotification()
                },
                onCompletion = {
                    val st = MusicPlayerController.state.value
                    when {
                        track.source == "builtin" -> Unit
                        st.repeatMode == MusicRepeatMode.ONE -> startTrack(track)
                        st.queue.size > 1 && (st.repeatMode == MusicRepeatMode.ALL || st.isShuffle || st.queue.indexOfFirst { it.id == track.id } < st.queue.lastIndex) -> {
                            playNextTrack()
                        }
                        else -> {
                            MusicPlayerController.updateState { it.copy(isPlaying = false, positionMs = 0) }
                            updateMediaSessionPlaybackState()
                            postForegroundNotification()
                        }
                    }
                },
                onError = { err ->
                    MusicPlayerController.updateState {
                        it.copy(isPlaying = false, isBuffering = false, errorMessage = err)
                    }
                    updateMediaSessionPlaybackState()
                    postForegroundNotification()
                },
            )
        }
    }

    private fun togglePlayPause() {
        if (MusicPlayerController.state.value.isPlaying) pausePlayback() else resumePlayback()
    }

    private fun pausePlayback(fromFocusLoss: Boolean = false) {
        if (!fromFocusLoss) {
            resumeOnFocusGain = false
            abandonMusicAudioFocus()
        }
        runCatching { mediaPlayer?.pause() }
        MusicPlayerController.updateState { it.copy(isPlaying = false) }
        updateMediaSessionPlaybackState()
        postForegroundNotification()
    }

    private fun resumePlayback() {
        checkMediaVolumeHint()
        if (!requestMusicAudioFocus()) return
        resumeOnFocusGain = false
        val mp = mediaPlayer
        if (mp != null) {
            runCatching {
                mp.setVolume(1.0f, 1.0f)
                mp.start()
            }
            MusicPlayerController.updateState { it.copy(isPlaying = true, errorMessage = null) }
            updateMediaSessionPlaybackState()
            startProgressLoop()
            postForegroundNotification()
        } else {
            MusicPlayerController.state.value.currentTrack?.let { startTrack(it) }
        }
    }

    private fun playNextTrack() {
        val st = MusicPlayerController.state.value
        val q = st.queue
        if (q.isEmpty()) return
        val currentIdx = q.indexOfFirst { it.id == st.currentTrack?.id }
        val next = when {
            st.isShuffle && q.size > 1 -> {
                val others = q.filterNot { it.id == st.currentTrack?.id }
                others[Random.nextInt(others.size)]
            }
            currentIdx >= 0 && currentIdx < q.lastIndex -> q[currentIdx + 1]
            else -> q.first()
        }
        startTrack(next)
    }

    private fun playPreviousTrack() {
        val st = MusicPlayerController.state.value
        if (st.positionMs > 4000 && mediaPlayer != null) {
            runCatching { mediaPlayer?.seekTo(0) }
            MusicPlayerController.updateState { it.copy(positionMs = 0) }
            updateMediaSessionPlaybackState()
            return
        }
        val q = st.queue
        if (q.isEmpty()) return
        val currentIdx = q.indexOfFirst { it.id == st.currentTrack?.id }
        val prev = if (currentIdx > 0) q[currentIdx - 1] else q.last()
        startTrack(prev)
    }

    private fun applyLoudness(gainMb: Int) {
        loudnessEnhancer?.let { enh ->
            runCatching {
                enh.setTargetGain(gainMb.coerceIn(0, 1500))
                enh.enabled = gainMb > 0
            }
        }
    }

    private fun checkMediaVolumeHint() {
        runCatching {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val hint = when {
                cur == 0 -> "Device media volume is muted — turn up your volume button."
                cur * 100 / max < 30 -> "Device media volume is low (${cur * 100 / max}%) — turn up for louder sound."
                else -> null
            }
            MusicPlayerController.updateState { it.copy(volumeHint = hint) }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = serviceScope.launch {
            while (true) {
                if (MusicPlayerController.state.value.isPlaying) {
                    runCatching {
                        mediaPlayer?.let { mp ->
                            MusicPlayerController.updateState {
                                it.copy(
                                    positionMs = mp.currentPosition.coerceAtLeast(0),
                                    durationMs = mp.duration.coerceAtLeast(1),
                                )
                            }
                        }
                    }
                }
                delay(400L)
            }
        }
    }

    private fun startSleepCountdown(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            MusicPlayerController.updateState { it.copy(sleepMinutesSelected = 0, sleepRemainingSec = 0) }
            return
        }
        var remaining = minutes * 60
        MusicPlayerController.updateState { it.copy(sleepMinutesSelected = minutes, sleepRemainingSec = remaining) }
        sleepJob = serviceScope.launch {
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                MusicPlayerController.updateState { it.copy(sleepRemainingSec = remaining) }
            }
            pausePlayback()
            MusicPlayerController.updateState { it.copy(sleepMinutesSelected = 0, sleepRemainingSec = 0) }
        }
    }

    private fun loadArtworkAsync(url: String) {
        if (url == currentArtworkUrl && currentArtworkBitmap != null) return
        currentArtworkUrl = url
        currentArtworkBitmap = null
        artworkJob?.cancel()
        if (url.isBlank() || !url.startsWith("https://")) return
        artworkJob = serviceScope.launch(Dispatchers.IO) {
            val bmp = runCatching {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    resp.body?.byteStream()?.use { stream -> BitmapFactory.decodeStream(stream) }
                }
            }.getOrNull()
            if (bmp != null) {
                withContext(Dispatchers.Main) {
                    if (currentArtworkUrl == url) {
                        currentArtworkBitmap = bmp
                        MusicPlayerController.state.value.currentTrack?.let { t ->
                            updateMediaSessionMetadata(t, MusicPlayerController.state.value.durationMs.toLong())
                        }
                        postForegroundNotification()
                    }
                }
            }
        }
    }

    private fun updateMediaSessionMetadata(track: MusicTrack, durationMs: Long) {
        val meta = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album.ifBlank { "EVERNIA Music" })
            .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs.coerceAtLeast(1L))
            .apply {
                currentArtworkBitmap?.let { putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) }
            }
            .build()
        mediaSession?.setMetadata(meta)
    }

    private fun updateMediaSessionPlaybackState() {
        val st = MusicPlayerController.state.value
        val stateCode = when {
            st.isBuffering -> PlaybackState.STATE_BUFFERING
            st.isPlaying -> PlaybackState.STATE_PLAYING
            st.currentTrack != null -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_STOPPED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP
        mediaSession?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .setState(stateCode, st.positionMs.toLong(), if (st.isPlaying) 1.0f else 0.0f)
                .build()
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "EVERNIA Music Playback",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Background music player controls"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val i = Intent(this, EverniaMusicService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun postForegroundNotification() {
        val st = MusicPlayerController.state.value
        val track = st.currentTrack
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val largeIcon = currentArtworkBitmap ?: runCatching {
            BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
        }.getOrNull()

        val playPauseIcon = if (st.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseTitle = if (st.isPlaying) "Pause" else "Play"

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(mediaSession?.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        val notif = builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track?.title ?: "EVERNIA Music")
            .setContentText(
                when {
                    st.isBuffering -> "Loading full song…"
                    track != null -> track.artist
                    else -> "Ready to play"
                }
            )
            .setSubText(if (st.boostGainMb > 0) "Boost +${st.boostGainMb / 100}dB" else "EVERNIA")
            .setContentIntent(openAppIntent)
            .setOngoing(st.isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setStyle(mediaStyle)
            .apply {
                if (largeIcon != null) setLargeIcon(largeIcon)
                addAction(Notification.Action.Builder(android.R.drawable.ic_media_previous, "Previous", actionPendingIntent(ACTION_PREV, 1)).build())
                addAction(Notification.Action.Builder(playPauseIcon, playPauseTitle, actionPendingIntent(ACTION_TOGGLE_PLAY, 2)).build())
                addAction(Notification.Action.Builder(android.R.drawable.ic_media_next, "Next", actionPendingIntent(ACTION_NEXT, 3)).build())
                addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", actionPendingIntent(ACTION_STOP, 4)).build())
            }
            .build()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
        }
    }

    private fun releasePlayerOnly() {
        progressJob?.cancel()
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
    }

    private fun stopAndReleaseAll() {
        sleepJob?.cancel()
        artworkJob?.cancel()
        resumeOnFocusGain = false
        abandonMusicAudioFocus()
        releasePlayerOnly()
        MusicPlayerController.updateState {
            it.copy(
                currentTrack = null,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0,
                durationMs = 1,
                sleepMinutesSelected = 0,
                sleepRemainingSec = 0,
                volumeHint = null,
            )
        }
        updateMediaSessionPlaybackState()
    }

    override fun onDestroy() {
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(becomingNoisyReceiver) }
            noisyReceiverRegistered = false
        }
        stopAndReleaseAll()
        runCatching { mediaSession?.release() }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }
}
