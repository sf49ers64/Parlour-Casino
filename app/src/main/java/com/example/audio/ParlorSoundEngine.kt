package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.*
import kotlin.math.*
import kotlin.random.Random

enum class ParlorSfx {
    CARD_SHUFFLE,
    CARD_DEAL,
    CARD_SNAP,
    CHIP_CLINK,
    CHIP_STACK,
    ROULETTE_SPIN,
    SLOT_SPIN,
    HINT_CHIME,
    UNDO_TAP,
    VICTORY_FANFARE,
    JACKPOT_FANFARE,
    DEFEAT_CADENCE,
    PUSH_CADENCE
}

enum class ParlorMusicTrack(val id: String, val displayName: String, val subtitle: String) {
    EVENING_WALTZ(
        id = "waltz",
        displayName = "Evening Waltz",
        subtitle = "Warm felt-piano chamber 3/4"
    ),
    FIRESIDE_PARLOR(
        id = "parlor",
        displayName = "Fireside Ragtime",
        subtitle = "Breezy vintage Hoyle parlour swing"
    );

    companion object {
        fun fromId(id: String): ParlorMusicTrack = entries.find { it.id == id } ?: EVENING_WALTZ
    }
}

/**
 * Pure-Kotlin procedural audio engine for Parlour Casino.
 * Synthesizes crisp card shuffles, deals, card snaps, clay chip clinks, wheel spins,
 * and looping cozy parlour music using Android AudioTrack with zero external audio assets.
 */
class ParlorSoundEngine {
    private val sampleRate = 22050
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var sfxEnabled: Boolean = true
    @Volatile
    private var musicEnabled: Boolean = true
    @Volatile
    private var musicVolume: Float = 0.45f
    @Volatile
    private var currentTrack: ParlorMusicTrack = ParlorMusicTrack.EVENING_WALTZ
    @Volatile
    private var appInForeground: Boolean = true

    private var musicJob: Job? = null
    private var activeMusicTrack: AudioTrack? = null
    private val sfxCache = HashMap<ParlorSfx, ShortArray>()
    private val trackCache = HashMap<ParlorMusicTrack, ShortArray>()
    private val lock = Any()

    init {
        // Pre-warm casino SFX off the main thread for crisp zero-latency response
        engineScope.launch {
            ParlorSfx.entries.forEach { sfx ->
                synchronized(sfxCache) {
                    if (!sfxCache.containsKey(sfx)) {
                        sfxCache[sfx] = synthesizeSfx(sfx)
                    }
                }
            }
        }
    }

    fun updateSettings(
        sfxEnabled: Boolean,
        musicEnabled: Boolean,
        track: ParlorMusicTrack,
        volume: Float
    ) {
        val trackChanged = this.currentTrack != track
        val musicToggled = this.musicEnabled != musicEnabled
        this.sfxEnabled = sfxEnabled
        this.musicEnabled = musicEnabled
        this.currentTrack = track
        this.musicVolume = volume.coerceIn(0f, 1f)

        synchronized(lock) {
            activeMusicTrack?.setVolume(this.musicVolume)
        }

        if (!musicEnabled || !appInForeground) {
            stopMusicInternal()
        } else if (trackChanged || musicToggled || musicJob?.isActive != true) {
            startMusicInternal()
        }
    }

    fun onForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        if (inForeground && musicEnabled) {
            startMusicInternal()
        } else {
            stopMusicInternal()
        }
    }

    fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled) return
        engineScope.launch {
            val pcm = synchronized(sfxCache) {
                sfxCache.getOrPut(sfx) { synthesizeSfx(sfx) }
            }
            playOneShotPcm(pcm, volume = 0.84f)
        }
    }

    fun release() {
        stopMusicInternal()
        engineScope.cancel()
    }

    private fun startMusicInternal() {
        stopMusicInternal()
        val trackToPlay = currentTrack
        musicJob = engineScope.launch {
            val loopPcm = synchronized(trackCache) {
                trackCache.getOrPut(trackToPlay) { synthesizeMusicLoop(trackToPlay) }
            }
            if (!isActive || !musicEnabled || !appInForeground) return@launch

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val audioTrack = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                return@launch
            }

            synchronized(lock) {
                activeMusicTrack = audioTrack
            }

            try {
                audioTrack.setVolume(musicVolume)
                audioTrack.play()
                val chunkSize = 2048
                var offset = 0
                while (isActive && musicEnabled && appInForeground) {
                    val count = minOf(chunkSize, loopPcm.size - offset)
                    val written = audioTrack.write(loopPcm, offset, count)
                    if (written <= 0) break
                    offset += count
                    if (offset >= loopPcm.size) offset = 0
                }
            } catch (_: Throwable) {
                // Gracefully ignore audio teardown exceptions on background/emulator
            } finally {
                try {
                    audioTrack.pause()
                    audioTrack.flush()
                    audioTrack.stop()
                    audioTrack.release()
                } catch (_: Throwable) {
                }
                synchronized(lock) {
                    if (activeMusicTrack === audioTrack) activeMusicTrack = null
                }
            }
        }
    }

    private fun stopMusicInternal() {
        musicJob?.cancel()
        musicJob = null
        synchronized(lock) {
            activeMusicTrack?.let { track ->
                try {
                    track.pause()
                    track.flush()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun playOneShotPcm(pcm: ShortArray, volume: Float) {
        val byteSize = (pcm.size * 2).coerceAtLeast(
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        )
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: Throwable) {
            return
        }

        try {
            track.write(pcm, 0, pcm.size)
            track.setVolume(volume)
            track.play()
            val durationMs = ((pcm.size.toLong() * 1000L) / sampleRate) + 45L
            Thread.sleep(durationMs)
        } catch (_: Throwable) {
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    // --- PROCEDURAL CASINO CARD, CHIP & WHEEL SOUND EFFECTS ---

    private fun synthesizeSfx(sfx: ParlorSfx): ShortArray = when (sfx) {
        ParlorSfx.CARD_SHUFFLE -> renderBuffer(0.54f) { buf ->
            // Authentic riffle shuffle: 14 interleaved cardstock flutters + bridge cascade
            val rng = Random(4207)
            var t = 0.01f
            for (i in 0 until 14) {
                val amp = 0.34f + 0.14f * sin(i / 13f * PI.toFloat())
                addCardFlutter(buf, startSec = t, duration = 0.022f, amp = amp, brightness = 0.65f + (i % 3) * 0.1f, rng = rng)
                t += 0.020f + (if (i < 4) 0.006f else 0.001f)
            }
            // Soft bridge snap settling the shuffled deck onto baize
            addCardSnapTransient(buf, startSec = 0.37f, amp = 0.44f, freq = 1150f, rng = rng)
            addCardSlideNoise(buf, startSec = 0.39f, duration = 0.09f, amp = 0.24f, rng = rng)
        }
        ParlorSfx.CARD_DEAL -> renderBuffer(0.14f) { buf ->
            // Crisp cardstock flick off the shoe + linen glide across green baize
            val rng = Random(1903)
            addCardSlideNoise(buf, startSec = 0.00f, duration = 0.065f, amp = 0.46f, rng = rng)
            addCardSnapTransient(buf, startSec = 0.032f, amp = 0.56f, freq = 1420f, rng = rng)
        }
        ParlorSfx.CARD_SNAP -> renderBuffer(0.11f) { buf ->
            // Snappy playing-card flip / HOLD slap on felt
            val rng = Random(7711)
            addCardSnapTransient(buf, startSec = 0.00f, amp = 0.72f, freq = 1680f, rng = rng)
            addCardFlutter(buf, startSec = 0.014f, duration = 0.035f, amp = 0.32f, brightness = 0.85f, rng = rng)
        }
        ParlorSfx.CHIP_CLINK -> renderBuffer(0.15f) { buf ->
            // Authentic clay casino chip dual-partial click
            addChipTone(buf, startSec = 0.00f, freq = 2280f, amp = 0.42f, decay = 58f)
            addChipTone(buf, startSec = 0.018f, freq = 2590f, amp = 0.34f, decay = 64f)
        }
        ParlorSfx.CHIP_STACK -> renderBuffer(0.38f) { buf ->
            // Payout stack of clay chips cascading into the player's bankroll
            addChipTone(buf, startSec = 0.00f, freq = 2120f, amp = 0.40f, decay = 54f)
            addChipTone(buf, startSec = 0.055f, freq = 2420f, amp = 0.38f, decay = 56f)
            addChipTone(buf, startSec = 0.105f, freq = 2680f, amp = 0.36f, decay = 58f)
            addChipTone(buf, startSec = 0.160f, freq = 2940f, amp = 0.34f, decay = 62f)
            addChipTone(buf, startSec = 0.215f, freq = 3180f, amp = 0.30f, decay = 65f)
        }
        ParlorSfx.ROULETTE_SPIN -> renderBuffer(0.88f) { buf ->
            // Decelerating ivory roulette ball clicking over brass frets
            val clickTimes = listOf(0.02f, 0.06f, 0.105f, 0.155f, 0.21f, 0.275f, 0.35f, 0.435f, 0.535f, 0.65f, 0.78f)
            clickTimes.forEachIndexed { idx, time ->
                val freq = 1650f + (idx % 3) * 140f
                val amp = (0.42f - idx * 0.018f).coerceAtLeast(0.18f)
                addChipTone(buf, startSec = time, freq = freq, amp = amp, decay = 95f)
            }
        }
        ParlorSfx.SLOT_SPIN -> renderBuffer(0.56f) { buf ->
            // Vintage mechanical brass reel clicks + crisp stop chime
            val times = listOf(0.00f, 0.045f, 0.09f, 0.135f, 0.18f, 0.23f, 0.29f, 0.36f, 0.44f)
            times.forEachIndexed { i, t ->
                addChipTone(buf, startSec = t, freq = 920f + i * 75f, amp = 0.36f, decay = 85f)
            }
            addFeltNote(buf, 0.45f, 880f, 0.10f, 0.24f)
        }
        ParlorSfx.HINT_CHIME -> renderBuffer(0.32f) { buf ->
            addGlassClink(buf, 0.00f, 987.77f, 0.28f)
            addFeltNote(buf, 0.06f, 1318.51f, 0.24f, 0.26f)
        }
        ParlorSfx.UNDO_TAP -> renderBuffer(0.13f) { buf ->
            val rng = Random(3105)
            addCardSlideNoise(buf, startSec = 0.00f, duration = 0.07f, amp = 0.32f, rng = rng)
            addChipTone(buf, startSec = 0.03f, freq = 1720f, amp = 0.24f, decay = 70f)
        }
        ParlorSfx.VICTORY_FANFARE -> renderBuffer(1.05f) { buf ->
            // Warm triumphant parlour brass/harp cadence + chip clink
            addChipTone(buf, 0.00f, 2400f, 0.24f, 60f)
            addFeltNote(buf, 0.00f, 349.23f, 0.24f, 0.34f)
            addFeltNote(buf, 0.12f, 440.00f, 0.24f, 0.36f)
            addFeltNote(buf, 0.24f, 523.25f, 0.28f, 0.38f)
            addFeltNote(buf, 0.36f, 698.46f, 0.64f, 0.42f)
            addFeltNote(buf, 0.36f, 523.25f, 0.64f, 0.26f)
            addFeltNote(buf, 0.36f, 440.00f, 0.64f, 0.22f)
            addFeltNote(buf, 0.36f, 174.61f, 0.64f, 0.26f)
        }
        ParlorSfx.JACKPOT_FANFARE -> renderBuffer(1.30f) { buf ->
            // Glittering Blackjack / Royal Flush / 777 brass bell cascade
            val notes = listOf(523.25f, 659.25f, 783.99f, 1046.50f, 1318.51f, 1567.98f)
            notes.forEachIndexed { idx, freq ->
                val t = idx * 0.09f
                addFeltNote(buf, t, freq, 0.42f, 0.34f)
                addGlassClink(buf, t + 0.01f, freq * 2f, 0.16f)
                addChipTone(buf, t + 0.03f, 2300f + idx * 140f, 0.22f, 65f)
            }
            addFeltNote(buf, 0.58f, 1046.50f, 0.68f, 0.36f)
            addFeltNote(buf, 0.58f, 783.99f, 0.68f, 0.26f)
            addFeltNote(buf, 0.58f, 523.25f, 0.68f, 0.28f)
        }
        ParlorSfx.DEFEAT_CADENCE -> renderBuffer(0.85f) { buf ->
            addFeltNote(buf, 0.00f, 440.00f, 0.26f, 0.30f)
            addFeltNote(buf, 0.18f, 392.00f, 0.26f, 0.28f)
            addFeltNote(buf, 0.36f, 349.23f, 0.46f, 0.32f)
            addFeltNote(buf, 0.36f, 293.66f, 0.46f, 0.24f)
            addFeltNote(buf, 0.36f, 220.00f, 0.46f, 0.22f)
        }
        ParlorSfx.PUSH_CADENCE -> renderBuffer(0.55f) { buf ->
            addFeltNote(buf, 0.00f, 392.00f, 0.26f, 0.30f)
            addFeltNote(buf, 0.16f, 440.00f, 0.36f, 0.30f)
            addFeltNote(buf, 0.16f, 329.63f, 0.36f, 0.22f)
        }
    }

    // --- PROCEDURAL PARLOR BACKGROUND MUSIC LOOPS (PRESERVED) ---

    private fun synthesizeMusicLoop(track: ParlorMusicTrack): ShortArray = when (track) {
        ParlorMusicTrack.EVENING_WALTZ -> synthesizeEveningWaltz()
        ParlorMusicTrack.FIRESIDE_PARLOR -> synthesizeFiresideParlor()
    }

    /**
     * Cozy 16-bar 3/4 chamber felt-piano waltz in F major / D minor (seamless loop ~23.2s).
     */
    private fun synthesizeEveningWaltz(): ShortArray {
        val beatSec = 0.485f
        val bars = 16
        val totalSec = bars * 3 * beatSec
        val buf = FloatArray((totalSec * sampleRate).toInt())

        val chords = listOf(
            53 to listOf(60, 65, 69),
            53 to listOf(60, 65, 69),
            50 to listOf(57, 62, 65),
            50 to listOf(57, 62, 65),
            46 to listOf(58, 62, 65),
            48 to listOf(60, 64, 67),
            53 to listOf(60, 65, 69),
            48 to listOf(60, 64, 70),
            50 to listOf(57, 62, 65),
            45 to listOf(57, 60, 64),
            46 to listOf(58, 62, 65),
            53 to listOf(60, 65, 69),
            55 to listOf(62, 67, 70),
            48 to listOf(60, 64, 67),
            53 to listOf(60, 65, 69),
            48 to listOf(60, 64, 67)
        )

        chords.forEachIndexed { barIdx, (bassMidi, triad) ->
            val barStart = barIdx * 3 * beatSec
            addWarmBass(buf, barStart, midiToFreq(bassMidi - 12), beatSec * 1.4f, 0.20f)
            triad.forEach { note ->
                addFeltNote(buf, barStart + beatSec, midiToFreq(note), beatSec * 0.85f, 0.095f)
                addFeltNote(buf, barStart + beatSec * 2f, midiToFreq(note), beatSec * 0.80f, 0.080f)
            }
        }

        val melody = listOf(
            Quad(0, 0f, 72, 2f), Quad(0, 2f, 74, 1f),
            Quad(1, 0f, 77, 2f), Quad(1, 2f, 76, 1f),
            Quad(2, 0f, 74, 2f), Quad(2, 2f, 72, 1f),
            Quad(3, 0f, 69, 3f),
            Quad(4, 0f, 70, 2f), Quad(4, 2f, 74, 1f),
            Quad(5, 0f, 72, 2f), Quad(5, 2f, 67, 1f),
            Quad(6, 0f, 69, 3f),
            Quad(7, 0f, 67, 2f), Quad(7, 2f, 70, 1f),
            Quad(8, 0f, 74, 2f), Quad(8, 2f, 77, 1f),
            Quad(9, 0f, 76, 2f), Quad(9, 2f, 72, 1f),
            Quad(10, 0f, 74, 2f), Quad(10, 2f, 70, 1f),
            Quad(11, 0f, 69, 2f), Quad(11, 2f, 72, 1f),
            Quad(12, 0f, 70, 1.5f), Quad(12, 1.5f, 74, 1.5f),
            Quad(13, 0f, 72, 2f), Quad(13, 2f, 67, 1f),
            Quad(14, 0f, 65, 2.5f), Quad(14, 2.5f, 69, 0.5f),
            Quad(15, 0f, 72, 2f), Quad(15, 2f, 70, 1f)
        )

        melody.forEach { (bar, beat, midi, durBeats) ->
            val start = (bar * 3f + beat) * beatSec
            addFeltNote(buf, start, midiToFreq(midi), durBeats * beatSec * 0.95f, 0.16f)
        }

        return normalizeAndCrossfadeLoop(buf)
    }

    /**
     * Playful, breezy 16-bar vintage Hoyle parlour ragtime/stride groove in C major (~21s loop).
     */
    private fun synthesizeFiresideParlor(): ShortArray {
        val beatSec = 0.34f
        val bars = 16
        val totalSec = bars * 4 * beatSec
        val buf = FloatArray((totalSec * sampleRate).toInt())

        val progression = listOf(
            48 to listOf(60, 64, 67),
            48 to listOf(60, 64, 67),
            53 to listOf(60, 65, 69),
            53 to listOf(60, 65, 69),
            55 to listOf(59, 62, 67),
            55 to listOf(59, 62, 65),
            48 to listOf(60, 64, 67),
            45 to listOf(57, 60, 64),
            50 to listOf(57, 62, 65),
            55 to listOf(59, 62, 67),
            48 to listOf(60, 64, 67),
            45 to listOf(57, 60, 64),
            53 to listOf(60, 65, 69),
            55 to listOf(59, 62, 67),
            48 to listOf(60, 64, 67),
            55 to listOf(59, 62, 67)
        )

        progression.forEachIndexed { barIdx, (bassMidi, triad) ->
            val barStart = barIdx * 4 * beatSec
            addWarmBass(buf, barStart, midiToFreq(bassMidi - 12), beatSec * 0.9f, 0.20f)
            addWarmBass(buf, barStart + beatSec * 2f, midiToFreq(bassMidi - 5), beatSec * 0.9f, 0.17f)
            triad.forEach { n ->
                addFeltNote(buf, barStart + beatSec, midiToFreq(n), beatSec * 0.65f, 0.085f)
                addFeltNote(buf, barStart + beatSec * 3f, midiToFreq(n), beatSec * 0.65f, 0.085f)
            }
        }

        val melody = listOf(
            Quad(0, 0f, 72, 1f), Quad(0, 1f, 76, 0.5f), Quad(0, 1.5f, 79, 1.5f), Quad(0, 3f, 76, 1f),
            Quad(1, 0f, 74, 1f), Quad(1, 1f, 72, 2f), Quad(1, 3f, 67, 1f),
            Quad(2, 0f, 69, 1f), Quad(2, 1f, 72, 0.5f), Quad(2, 1.5f, 77, 1.5f), Quad(2, 3f, 76, 1f),
            Quad(3, 0f, 74, 1f), Quad(3, 1f, 72, 2.5f),
            Quad(4, 0f, 71, 1f), Quad(4, 1f, 74, 0.5f), Quad(4, 1.5f, 79, 1.5f), Quad(4, 3f, 77, 1f),
            Quad(5, 0f, 74, 1f), Quad(5, 1f, 71, 2f), Quad(5, 3f, 74, 1f),
            Quad(6, 0f, 76, 1.5f), Quad(6, 1.5f, 72, 1.5f), Quad(6, 3f, 76, 1f),
            Quad(7, 0f, 72, 2.5f), Quad(7, 3f, 69, 1f),
            Quad(8, 0f, 74, 1f), Quad(8, 1f, 77, 1f), Quad(8, 2f, 76, 1f), Quad(8, 3f, 74, 1f),
            Quad(9, 0f, 71, 1.5f), Quad(9, 1.5f, 74, 1.5f), Quad(9, 3f, 79, 1f),
            Quad(10, 0f, 76, 1f), Quad(10, 1f, 72, 1f), Quad(10, 2f, 74, 1f), Quad(10, 3f, 76, 1f),
            Quad(11, 0f, 72, 2f), Quad(11, 2f, 69, 2f),
            Quad(12, 0f, 77, 1.5f), Quad(12, 1.5f, 76, 1f), Quad(12, 2.5f, 74, 1.5f),
            Quad(13, 0f, 71, 1f), Quad(13, 1f, 74, 1f), Quad(13, 2f, 77, 1f), Quad(13, 3f, 74, 1f),
            Quad(14, 0f, 72, 3f), Quad(14, 3f, 76, 1f),
            Quad(15, 0f, 74, 1.5f), Quad(15, 1.5f, 71, 1.5f), Quad(15, 3f, 67, 1f)
        )

        melody.forEach { (bar, beat, midi, durBeats) ->
            val start = (bar * 4f + beat) * beatSec
            addFeltNote(buf, start, midiToFreq(midi), durBeats * beatSec * 0.88f, 0.15f)
        }

        return normalizeAndCrossfadeLoop(buf)
    }

    // --- DSP BUILDING BLOCKS FOR CARD SHUFFLES, DEALS, SNAPS & CHIPS ---

    private data class Quad(val bar: Int, val beat: Float, val midi: Int, val dur: Float)

    private fun renderBuffer(durationSec: Float, block: (FloatArray) -> Unit): ShortArray {
        val buf = FloatArray((durationSec * sampleRate).toInt().coerceAtLeast(1))
        block(buf)
        return floatToPcm16(buf)
    }

    /**
     * Synthesizes a single crisp linen-paper cardstock flutter used in riffle shuffles.
     */
    private fun addCardFlutter(
        buf: FloatArray,
        startSec: Float,
        duration: Float,
        amp: Float,
        brightness: Float,
        rng: Random
    ) {
        val start = (startSec * sampleRate).toInt()
        val len = (duration * sampleRate).toInt().coerceAtLeast(1)
        var lp = 0f
        var prev = 0f
        val alpha = brightness.coerceIn(0.25f, 0.92f)
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / len
            val env = sin(t * PI).toFloat().pow(1.4f)
            val white = rng.nextFloat() * 2f - 1f
            // Simple band-pass: high-pass to remove mud, low-pass for paper texture
            val hp = white - prev * 0.68f
            prev = white
            lp += alpha * (hp - lp)
            buf[idx] += lp * env * amp
        }
    }

    /**
     * Synthesizes a playing card sliding swiftly across wool baize felt.
     */
    private fun addCardSlideNoise(
        buf: FloatArray,
        startSec: Float,
        duration: Float,
        amp: Float,
        rng: Random
    ) {
        val start = (startSec * sampleRate).toInt()
        val len = (duration * sampleRate).toInt().coerceAtLeast(1)
        var prev1 = 0f
        var prev2 = 0f
        var lp = 0f
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val frac = i.toFloat() / len
            val env = (minOf(1f, frac * 6f) * exp(-frac * 3.8f))
            val white = rng.nextFloat() * 2f - 1f
            val hp = white - 0.85f * prev1 + 0.15f * prev2
            prev2 = prev1
            prev1 = white
            lp += 0.42f * (hp - lp)
            buf[idx] += lp * env * amp
        }
    }

    /**
     * Synthesizes a snappy playing-card flick / slap transient.
     */
    private fun addCardSnapTransient(
        buf: FloatArray,
        startSec: Float,
        amp: Float,
        freq: Float,
        rng: Random
    ) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.045f * sampleRate).toInt()
        var prev = 0f
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val clickEnv = exp(-t * 175f) * minOf(1f, t * 2200f)
            val noiseEnv = exp(-t * 95f)
            val white = rng.nextFloat() * 2f - 1f
            val hpNoise = (white - prev * 0.78f) * 0.55f
            prev = white
            val snapTone = sin(2.0 * PI * (freq * (1f + 0.4f * exp(-t * 180f))) * t).toFloat() * 0.45f
            buf[idx] += (snapTone * clickEnv + hpNoise * noiseEnv) * amp
        }
    }

    /**
     * Synthesizes a clay/ceramic casino chip clink with two crisp high-Q partials.
     */
    private fun addChipTone(buf: FloatArray, startSec: Float, freq: Float, amp: Float, decay: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.095f * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay) * minOf(1f, t * 1800f)
            val body = sin(2.0 * PI * freq * t) +
                0.52 * sin(2.0 * PI * freq * 1.618 * t) +
                0.24 * sin(2.0 * PI * freq * 2.83 * t)
            buf[idx] += (body * env * amp).toFloat()
        }
    }

    private fun addGlassClink(buf: FloatArray, startSec: Float, freq: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.10f * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 42f) * minOf(1f, t * 1400f)
            val tone = sin(2.0 * PI * freq * t) + 0.45 * sin(2.0 * PI * freq * 2.71 * t)
            buf[idx] += (tone * env * amp).toFloat()
        }
    }

    private fun addFeltNote(buf: FloatArray, startSec: Float, freq: Float, duration: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = ((duration + 0.08f) * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val attack = minOf(1f, t / 0.014f)
            val release = if (t > duration) maxOf(0f, 1f - (t - duration) / 0.08f) else 1f
            val decay = exp(-t * 2.8f)
            val env = attack * release * decay
            val wave = sin(2.0 * PI * freq * t) +
                0.24 * sin(2.0 * PI * freq * 2.0 * t) * exp(-t * 4.5) +
                0.08 * sin(2.0 * PI * freq * 3.0 * t) * exp(-t * 8.0)
            buf[idx] += (wave * env * amp).toFloat()
        }
    }

    private fun addWarmBass(buf: FloatArray, startSec: Float, freq: Float, duration: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = ((duration + 0.08f) * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val attack = minOf(1f, t / 0.018f)
            val release = if (t > duration) maxOf(0f, 1f - (t - duration) / 0.08f) else 1f
            val env = attack * release * exp(-t * 2.1f)
            val wave = sin(2.0 * PI * freq * t) + 0.28 * sin(2.0 * PI * freq * 2.0 * t)
            buf[idx] += (wave * env * amp).toFloat()
        }
    }

    private fun normalizeAndCrossfadeLoop(buf: FloatArray): ShortArray {
        val fadeSamples = (0.04f * sampleRate).toInt().coerceAtMost(buf.size / 10)
        for (i in 0 until fadeSamples) {
            val g = i.toFloat() / fadeSamples
            buf[i] *= g
            buf[buf.size - 1 - i] *= g
        }
        var peak = 0.001f
        for (v in buf) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val gain = (0.78f / peak).coerceAtMost(1.2f)
        for (i in buf.indices) {
            buf[i] *= gain
        }
        return floatToPcm16(buf)
    }

    private fun floatToPcm16(buf: FloatArray): ShortArray {
        val out = ShortArray(buf.size)
        for (i in buf.indices) {
            val shaped = tanh(buf[i].toDouble()).toFloat()
            out[i] = (shaped * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun midiToFreq(midi: Int): Float = (440.0 * 2.0.pow((midi - 69) / 12.0)).toFloat()
}
