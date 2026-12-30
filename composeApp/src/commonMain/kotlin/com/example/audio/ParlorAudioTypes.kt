package com.example.audio

import kotlinx.coroutines.flow.StateFlow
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

enum class ParlorMusicScene {
    MAIN_MENU,
    GAMEPLAY
}

enum class ParlorMusicTrack(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val fileBaseName: String,
    val isMenuOnly: Boolean = false
) {
    GRAND_OVERTURE(
        id = "overture",
        displayName = "Grand Parlour Overture",
        subtitle = "Welcoming chamber theme for the Parlour Hall",
        fileBaseName = "music_menu_grand_overture",
        isMenuOnly = true
    ),
    BACH_GOLDBERG_ARIA(
        id = "bach_goldberg_aria",
        displayName = "Goldberg Variations: Aria",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_01_goldberg_aria"
    ),
    BACH_GOLDBERG_VAR13(
        id = "bach_goldberg_var13",
        displayName = "Goldberg Variations: Variation 13",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_02_goldberg_var13"
    ),
    BACH_PRELUDE_C(
        id = "bach_prelude_c",
        displayName = "Prelude in C Major, BWV 846",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_03_bach_prelude_c"
    ),
    BACH_PRELUDE_E_FLAT_MINOR(
        id = "bach_prelude_eflat_minor",
        displayName = "Prelude in E-flat Minor, BWV 853",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_04_bach_prelude_eflat_minor"
    ),
    BACH_PRELUDE_B_FLAT_MINOR(
        id = "bach_prelude_bflat_minor",
        displayName = "Prelude in B-flat Minor, BWV 867",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_05_bach_prelude_bflat_minor"
    ),
    BACH_PRELUDE_B_MINOR(
        id = "bach_prelude_b_minor",
        displayName = "Prelude in B Minor, BWV 869",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_06_bach_prelude_b_minor"
    ),
    BACH_PRELUDE_C_SHARP_MINOR(
        id = "bach_prelude_csharp_minor",
        displayName = "Prelude in C-sharp Minor, BWV 849",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_07_bach_prelude_csharp_minor"
    ),
    SCHUBERT_SONATA_D664_ANDANTE(
        id = "schubert_d664_andante",
        displayName = "Sonata in A Major, D. 664: Andante",
        subtitle = "Franz Schubert — solo piano",
        fileBaseName = "music_piano_08_schubert_d664"
    ),
    SCHUBERT_SONATA_D568_ANDANTE(
        id = "schubert_d568_andante",
        displayName = "Sonata in E-flat, D. 568: Andante molto",
        subtitle = "Franz Schubert — solo piano",
        fileBaseName = "music_piano_09_schubert_d568"
    ),
    LISZT_CONSOLATION_3(
        id = "liszt_consolation_3",
        displayName = "Consolation No. 3",
        subtitle = "Franz Liszt — solo piano",
        fileBaseName = "music_piano_10_liszt_consolation3"
    ),
    CHOPIN_NOCTURNE_C_MINOR(
        id = "chopin_nocturne_c_minor",
        displayName = "Nocturne in C Minor, B. 108",
        subtitle = "Frédéric Chopin — solo piano",
        fileBaseName = "music_piano_11_chopin_nocturne_c_minor"
    ),
    CHOPIN_NOCTURNE_G_MAJOR(
        id = "chopin_nocturne_g_major",
        displayName = "Nocturne in G Major, Op. 37 No. 2",
        subtitle = "Frédéric Chopin — Olga Gurevich, piano",
        fileBaseName = "music_piano_12_chopin_nocturne_g"
    );

    companion object {
        val gameplayTracks: List<ParlorMusicTrack> = entries.filterNot { it.isMenuOnly }
    }
}

/**
 * Equal-power gain curves for smooth musical fades without abrupt volume jumps.
 */
object MusicFadeCurves {
    private const val HALF_PI = (PI / 2.0)

    fun fadeOutGain(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f).toDouble()
        return cos(t * HALF_PI).toFloat().coerceIn(0f, 1f)
    }

    fun fadeInGain(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f).toDouble()
        return sin(t * HALF_PI).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Shuffle-bag queue that plays every gameplay track in random order before repeating
 * and avoids back-to-back repeats across shuffle cycles.
 */
class GameplayShuffleBag(
    private val tracks: List<ParlorMusicTrack> = ParlorMusicTrack.gameplayTracks,
    private val shuffler: (List<ParlorMusicTrack>) -> List<ParlorMusicTrack> = { it.shuffled() }
) {
    private val queue = ArrayDeque<ParlorMusicTrack>()
    var lastTrack: ParlorMusicTrack? = null
        private set

    fun next(): ParlorMusicTrack {
        require(tracks.isNotEmpty()) { "Gameplay music list must not be empty" }
        if (queue.isEmpty()) {
            queue.addAll(shuffler(tracks))
        }
        if (queue.size > 1 && queue.first() == lastTrack) {
            queue.addLast(queue.removeFirst())
        }
        val next = queue.removeFirst()
        lastTrack = next
        return next
    }
}

interface ParlorAudioEngine {
    val nowPlayingTrack: StateFlow<ParlorMusicTrack>
    fun updateSettings(sfxEnabled: Boolean, musicEnabled: Boolean, volume: Float)
    fun setScene(scene: ParlorMusicScene, pickFreshGameplayTrack: Boolean = false)
    fun onForegroundChanged(inForeground: Boolean)
    fun playSfx(sfx: ParlorSfx)
    fun release()
}

/**
 * Pure-Kotlin procedural audio synthesizer shared across Android (AudioTrack) and Web (Web Audio API).
 */
object ParlorPcmSynthesizer {
    const val SAMPLE_RATE: Int = 22050
    private const val sampleRate: Int = SAMPLE_RATE

    fun synthesizeSfxFloat(sfx: ParlorSfx): FloatArray {
        val pcm = synthesizeSfx(sfx)
        return FloatArray(pcm.size) { i -> pcm[i] / 32768f }
    }

    fun synthesizeSfx(sfx: ParlorSfx): ShortArray = when (sfx) {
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

    // --- DSP BUILDING BLOCKS FOR CARD SHUFFLES, DEALS, SNAPS & CHIPS ---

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
