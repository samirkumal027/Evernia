package com.example.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import kotlin.math.tanh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

enum class WakeUpCategory(val label: String) {
    ALL("All"),
    FAST("Fast Wake-Up"),
    BOYS("Boys Vibes"),
    GIRLS("Girls Vibes"),
    CALM("Calm Morning"),
    BELLS("Bells & Temple"),
    DEVICE("Device Songs"),
}

data class WakeUpTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: WakeUpCategory,
    val bpm: Int,
    val baseFreqHz: Double,
    val notesSemitones: List<Int>,
    val style: String, // "edm", "rock", "pop", "hiphop", "flute", "bell", "chime", "siren", "piano", "lofi"
    val durationSec: Int = 8,
    val customUri: String? = null,
)

/**
 * Generates crisp, loopable 16-bit PCM WAV wake-up melodies & alarm songs 100% offline.
 * Zero copyright risk, zero internet dependency, and genuinely distinct musical rhythms!
 */
object WakeUpAudioSynth {

    private const val SAMPLE_RATE = 22050

    val builtInTracks: List<WakeUpTrack> = listOf(
        // FAST WAKE-UP (Heavy sleepers)
        WakeUpTrack("fast_turbo_pulse", "Turbo Pulse Alarm", "High-BPM double kick & bright lead", WakeUpCategory.FAST, 152, 523.25, listOf(0, 7, 12, 7, 5, 12, 7, 4), "siren", 6),
        WakeUpTrack("fast_dawn_siren", "Dawn Breaker Siren", "Rising energetic synth sweep", WakeUpCategory.FAST, 144, 440.0, listOf(0, 3, 7, 12, 10, 7, 3, 7), "siren", 6),
        WakeUpTrack("fast_rocket_drop", "Rocket Drop 6AM", "Punchy bass drop + crisp hi-hat", WakeUpCategory.FAST, 140, 261.63, listOf(0, 0, 12, 7, 3, 3, 10, 7), "edm", 8),
        WakeUpTrack("fast_hyper_beep", "Hyper Rhythm Rush", "Escalating alarm beep groove", WakeUpCategory.FAST, 160, 659.25, listOf(0, 4, 7, 12, 7, 12, 16, 12), "siren", 6),
        WakeUpTrack("fast_morning_charge", "Morning Charge", "Fast marching brass-style pulse", WakeUpCategory.FAST, 138, 392.0, listOf(0, 4, 7, 12, 12, 7, 9, 12), "rock", 8),

        // BOYS VIBES
        WakeUpTrack("boys_bass_king", "Bass King Morning", "Deep hip-hop sub bounce & snap", WakeUpCategory.BOYS, 104, 146.83, listOf(0, 3, 7, 5, 0, 7, 10, 7), "hiphop", 8),
        WakeUpTrack("boys_thunder_riff", "Thunder Guitar Riff", "Driving rock power-chord rhythm", WakeUpCategory.BOYS, 128, 196.0, listOf(0, 0, 5, 7, 3, 3, 10, 7), "rock", 8),
        WakeUpTrack("boys_cyber_synth", "Cyberpunk Sunrise", "Retro synthwave neon arpeggio", WakeUpCategory.BOYS, 118, 220.0, listOf(0, 7, 12, 15, 12, 7, 3, 7), "edm", 8),
        WakeUpTrack("boys_stadium_anthem", "Stadium Anthem", "Heroic rising beat to crush the day", WakeUpCategory.BOYS, 126, 293.66, listOf(0, 4, 7, 12, 9, 12, 14, 12), "edm", 8),
        WakeUpTrack("boys_phonk_wake", "Night Drift Wake", "Hard-hitting phonk cowbell groove", WakeUpCategory.BOYS, 132, 164.81, listOf(0, 0, 6, 7, 3, 0, 7, 10), "hiphop", 8),
        WakeUpTrack("boys_iron_grind", "Gym Grind 5AM", "Heavy motivational pulse & kick", WakeUpCategory.BOYS, 136, 174.61, listOf(0, 7, 5, 3, 0, 7, 12, 7), "rock", 8),

        // GIRLS VIBES
        WakeUpTrack("girls_sparkle_pop", "Sparkle Pop Sunrise", "Cheerful bright pop chords & bells", WakeUpCategory.GIRLS, 122, 523.25, listOf(0, 4, 7, 11, 12, 11, 7, 4), "pop", 8),
        WakeUpTrack("girls_kpop_bounce", "Seoul Morning Bounce", "Upbeat sparkly synth-pop hook", WakeUpCategory.GIRLS, 128, 440.0, listOf(0, 4, 7, 9, 12, 9, 7, 4), "pop", 8),
        WakeUpTrack("girls_peach_lofi", "Peach Latte Lo-Fi", "Cozy warm keys & soft swing", WakeUpCategory.GIRLS, 88, 349.23, listOf(0, 4, 7, 11, 9, 7, 4, 2), "lofi", 8),
        WakeUpTrack("girls_cherry_chime", "Cherry Blossom Chime", "Sweet music-box morning sparkle", WakeUpCategory.GIRLS, 108, 587.33, listOf(0, 2, 4, 7, 9, 12, 9, 7), "chime", 8),
        WakeUpTrack("girls_golden_hour", "Golden Hour Glow", "Dreamy sunlit piano progression", WakeUpCategory.GIRLS, 96, 392.0, listOf(0, 4, 7, 12, 11, 7, 4, 7), "piano", 8),
        WakeUpTrack("girls_happy_dance", "Happy Feet Morning", "Playful upbeat marimba dance", WakeUpCategory.GIRLS, 124, 493.88, listOf(0, 3, 7, 10, 12, 7, 10, 12), "pop", 8),

        // CALM MORNING
        WakeUpTrack("calm_himalayan_flute", "Himalayan Dawn Flute", "Airy bamboo flute over warm drone", WakeUpCategory.CALM, 72, 392.0, listOf(0, 2, 4, 7, 9, 7, 4, 2), "flute", 8),
        WakeUpTrack("calm_pokhara_breeze", "Lakeside Morning Breeze", "Gentle pentatonic acoustic ripples", WakeUpCategory.CALM, 78, 329.63, listOf(0, 2, 5, 7, 9, 12, 9, 5), "flute", 8),
        WakeUpTrack("calm_soft_piano", "Morning Mist Piano", "Slow soothing major-7th arpeggios", WakeUpCategory.CALM, 80, 261.63, listOf(0, 4, 7, 11, 14, 11, 7, 4), "piano", 8),
        WakeUpTrack("calm_crystal_drops", "Crystal Raindrops", "Light shimmering harp-like plucks", WakeUpCategory.CALM, 84, 523.25, listOf(0, 7, 12, 9, 7, 4, 2, 0), "chime", 8),

        // BELLS & TEMPLE
        WakeUpTrack("bell_pashupati_dawn", "Morning Temple Bell", "Resonant bronze bell harmonics", WakeUpCategory.BELLS, 60, 220.0, listOf(0, 12, 7, 12, 0, 7, 12, 19), "bell", 8),
        WakeUpTrack("bell_singing_bowl", "Himalayan Singing Bowl", "Warm shimmering Tibetan bowl pulse", WakeUpCategory.BELLS, 54, 196.0, listOf(0, 7, 12, 7, 0, 12, 7, 0), "bell", 8),
        WakeUpTrack("bell_sunrise_gong", "Golden Sunrise Chime", "Clear resonant sanctuary chimes", WakeUpCategory.BELLS, 66, 329.63, listOf(0, 5, 7, 12, 7, 5, 12, 7), "chime", 8),
        WakeUpTrack("bell_classic_school", "Classic Brass Bell", "Bright unmistakable vintage alarm", WakeUpCategory.BELLS, 148, 880.0, listOf(0, 4, 0, 4, 7, 4, 0, 7), "bell", 6),
    )

    fun findById(id: String): WakeUpTrack? = builtInTracks.firstOrNull { it.id == id }

    /**
     * Synthesizes a 16-bit mono PCM WAV file into `cacheDir/wakeup_audio/` (cached after first generation).
     */
    suspend fun getOrGenerateWav(context: Context, track: WakeUpTrack): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "wakeup_audio").apply { mkdirs() }
        val file = File(dir, "${track.id}_v2.wav")
        if (file.exists() && file.length() > 1024L) return@withContext file

        val totalSamples = SAMPLE_RATE * track.durationSec
        val pcm = ShortArray(totalSamples)
        val beatSec = 60.0 / track.bpm.coerceAtLeast(45)
        val notes = track.notesSemitones.ifEmpty { listOf(0, 4, 7, 12) }

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val beatPos = t / beatSec
            val beatIndex = beatPos.toInt()
            val beatFrac = beatPos - beatIndex
            val noteSemi = notes[beatIndex % notes.size]
            val freq = track.baseFreqHz * Math.pow(2.0, noteSemi / 12.0)

            var sample = 0.0
            when (track.style) {
                "siren" -> {
                    val sweep = 1.0 + 0.14 * sin(2.0 * PI * 3.5 * t)
                    val env = if (beatFrac < 0.72) exp(-beatFrac * 2.2) else 0.05
                    val lead = 0.55 * sin(2.0 * PI * freq * sweep * t) + 0.25 * sin(4.0 * PI * freq * sweep * t)
                    val kick = if (beatFrac < 0.18) sin(2.0 * PI * (120.0 * exp(-beatFrac * 18.0)) * beatFrac * beatSec) * exp(-beatFrac * 12.0) * 0.55 else 0.0
                    sample = lead * env + kick
                }
                "edm" -> {
                    val env = exp(-beatFrac * 3.5)
                    val lead = 0.45 * sin(2.0 * PI * freq * t) + 0.22 * sin(2.0 * PI * freq * 2.0 * t)
                    val pad = 0.18 * sin(2.0 * PI * (track.baseFreqHz * 0.5) * t)
                    val kick = if (beatFrac < 0.22) sin(2.0 * PI * (140.0 * exp(-beatFrac * 16.0)) * t) * exp(-beatFrac * 14.0) * 0.6 else 0.0
                    val hat = if (beatFrac in 0.48..0.56) ((sin(i * 12.9898) * 43758.5453) % 1.0) * 0.18 else 0.0
                    sample = lead * env + pad + kick + hat
                }
                "rock" -> {
                    val env = exp(-beatFrac * 2.8)
                    val rawGuitar = sin(2.0 * PI * freq * t) + 0.5 * sin(2.0 * PI * freq * 1.498 * t) + 0.25 * sin(2.0 * PI * freq * 2.0 * t)
                    val driven = Math.tanh(rawGuitar * 1.9) * 0.55 * env
                    val kick = if (beatFrac < 0.2) sin(2.0 * PI * 68.0 * t) * exp(-beatFrac * 14.0) * 0.5 else 0.0
                    sample = driven + kick
                }
                "hiphop" -> {
                    val sub = 0.52 * sin(2.0 * PI * (track.baseFreqHz * 0.5) * t) * exp(-(beatFrac % 1.0) * 2.5)
                    val melody = 0.36 * sin(2.0 * PI * freq * 2.0 * t) * exp(-beatFrac * 4.2)
                    val snap = if (beatIndex % 2 == 1 && beatFrac < 0.12) ((sin(i * 78.233) * 19341.0) % 1.0) * exp(-beatFrac * 28.0) * 0.38 else 0.0
                    sample = sub + melody + snap
                }
                "pop" -> {
                    val env = exp(-beatFrac * 3.0)
                    val chord = (sin(2.0 * PI * freq * t) + 0.5 * sin(2.0 * PI * freq * 1.26 * t) + 0.35 * sin(2.0 * PI * freq * 1.5 * t)) * 0.34 * env
                    val bell = 0.26 * sin(2.0 * PI * freq * 2.0 * t) * exp(-beatFrac * 6.0)
                    val kick = if (beatFrac < 0.18) 0.35 * sin(2.0 * PI * 90.0 * t) * exp(-beatFrac * 16.0) else 0.0
                    sample = chord + bell + kick
                }
                "lofi" -> {
                    val wobble = 1.0 + 0.004 * sin(2.0 * PI * 2.2 * t)
                    val env = exp(-beatFrac * 1.6)
                    val keys = (sin(2.0 * PI * freq * wobble * t) + 0.38 * sin(2.0 * PI * freq * 1.26 * wobble * t) + 0.25 * sin(2.0 * PI * freq * 1.88 * wobble * t)) * 0.38 * env
                    sample = Math.tanh(keys * 1.15)
                }
                "piano" -> {
                    val env = (1.0 - exp(-beatFrac * 45.0)) * exp(-beatFrac * 2.2)
                    sample = (0.55 * sin(2.0 * PI * freq * t) + 0.25 * sin(2.0 * PI * freq * 2.0 * t) + 0.12 * sin(2.0 * PI * freq * 3.0 * t)) * env
                }
                "flute" -> {
                    val vib = 1.0 + 0.006 * sin(2.0 * PI * 5.2 * t)
                    val env = sin((beatFrac.coerceIn(0.0, 1.0)) * PI).coerceAtLeast(0.0)
                    val drone = 0.15 * sin(2.0 * PI * (track.baseFreqHz * 0.5) * t)
                    val breath = 0.03 * ((sin(i * 17.3) * 43758.5) % 1.0) * env
                    sample = (0.62 * sin(2.0 * PI * freq * vib * t) + 0.12 * sin(4.0 * PI * freq * vib * t)) * env + drone + breath
                }
                "bell" -> {
                    val env = exp(-beatFrac * 1.7)
                    sample = (
                        0.48 * sin(2.0 * PI * freq * t) +
                            0.28 * sin(2.0 * PI * freq * 2.01 * t) * exp(-beatFrac * 2.4) +
                            0.18 * sin(2.0 * PI * freq * 2.98 * t) * exp(-beatFrac * 4.0) +
                            0.10 * sin(2.0 * PI * freq * 4.16 * t) * exp(-beatFrac * 5.5)
                        ) * env
                }
                else -> { // chime
                    val env = exp(-beatFrac * 3.6)
                    sample = (0.52 * sin(2.0 * PI * freq * t) + 0.28 * sin(2.0 * PI * freq * 2.0 * t) + 0.14 * sin(2.0 * PI * freq * 3.5 * t)) * env
                }
            }

            // Gentle loop fade at start/end to prevent clicks
            val fadeSamples = SAMPLE_RATE / 20
            val fade = when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i > totalSamples - fadeSamples -> (totalSamples - i).toDouble() / fadeSamples
                else -> 1.0
            }
            val driven = tanh(sample * fade * 1.38) * 0.96
            val clipped = driven.coerceIn(-0.98, 0.98)
            pcm[i] = (clipped * Short.MAX_VALUE).toInt().toShort()
        }

        writeWavFile(file, pcm, SAMPLE_RATE)
        file
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val header = ByteArray(44)
        fun putAscii(offset: Int, text: String) {
            text.forEachIndexed { idx, ch -> header[offset + idx] = ch.code.toByte() }
        }
        fun putIntLE(offset: Int, value: Int) {
            header[offset] = (value and 0xFF).toByte()
            header[offset + 1] = ((value shr 8) and 0xFF).toByte()
            header[offset + 2] = ((value shr 16) and 0xFF).toByte()
            header[offset + 3] = ((value shr 24) and 0xFF).toByte()
        }
        fun putShortLE(offset: Int, value: Short) {
            header[offset] = (value.toInt() and 0xFF).toByte()
            header[offset + 1] = ((value.toInt() shr 8) and 0xFF).toByte()
        }
        putAscii(0, "RIFF")
        putIntLE(4, 36 + dataSize)
        putAscii(8, "WAVE")
        putAscii(12, "fmt ")
        putIntLE(16, 16) // PCM chunk size
        putShortLE(20, 1) // PCM format
        putShortLE(22, 1) // mono
        putIntLE(24, sampleRate)
        putIntLE(28, sampleRate * 2) // byte rate
        putShortLE(32, 2) // block align
        putShortLE(34, 16) // bits per sample
        putAscii(36, "data")
        putIntLE(40, dataSize)

        val pcmBytes = ByteArray(dataSize)
        var p = 0
        for (s in pcm) {
            pcmBytes[p++] = (s.toInt() and 0xFF).toByte()
            pcmBytes[p++] = ((s.toInt() shr 8) and 0xFF).toByte()
        }
        FileOutputStream(file).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
    }

    /**
     * Plays a WAV file, device URI, or remote audio preview URL using Android MediaPlayer.
     */
    fun createPreparedPlayer(
        context: Context,
        sourcePathOrUri: String,
        looping: Boolean = false,
        onPrepared: (MediaPlayer) -> Unit,
        onCompletion: () -> Unit = {},
        onError: (String) -> Unit = {},
    ): MediaPlayer {
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setVolume(1.0f, 1.0f)
            isLooping = looping
            setOnPreparedListener { mp ->
                mp.setVolume(1.0f, 1.0f)
                mp.start()
                onPrepared(mp)
            }
            setOnCompletionListener { onCompletion() }
            setOnErrorListener { _, what, extra ->
                onError("Playback error ($what/$extra)")
                true
            }
        }
        try {
            when {
                sourcePathOrUri.startsWith("http://") || sourcePathOrUri.startsWith("https://") -> {
                    player.setDataSource(sourcePathOrUri)
                }
                sourcePathOrUri.startsWith("content://") -> {
                    player.setDataSource(context, Uri.parse(sourcePathOrUri))
                }
                else -> {
                    player.setDataSource(sourcePathOrUri)
                }
            }
            player.prepareAsync()
        } catch (e: Exception) {
            onError(e.message ?: "Unable to open audio.")
        }
        return player
    }

    /**
     * Attaches an Android LoudnessEnhancer audio effect (gain in millibels, e.g. 600 mB = +6 dB).
     * Safely returns null on devices/sessions that do not expose hardware/software LoudnessEnhancer.
     */
    fun attachLoudnessBoost(player: MediaPlayer, gainMb: Int): LoudnessEnhancer? {
        return runCatching {
            val safeGain = gainMb.coerceIn(0, 1500)
            LoudnessEnhancer(player.audioSessionId).apply {
                setTargetGain(safeGain)
                enabled = safeGain > 0
            }
        }.getOrNull()
    }
}
