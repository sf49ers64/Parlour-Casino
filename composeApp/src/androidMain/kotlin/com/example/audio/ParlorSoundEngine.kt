package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.*

/**
 * Android AudioTrack implementation of [ParlorAudioEngine] powered by the shared
 * pure-Kotlin [ParlorPcmSynthesizer].
 */
class ParlorSoundEngine : ParlorAudioEngine {
    private val sampleRate = ParlorPcmSynthesizer.SAMPLE_RATE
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
        engineScope.launch {
            ParlorSfx.entries.forEach { sfx ->
                synchronized(sfxCache) {
                    if (!sfxCache.containsKey(sfx)) {
                        sfxCache[sfx] = ParlorPcmSynthesizer.synthesizeSfx(sfx)
                    }
                }
            }
        }
    }

    override fun updateSettings(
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
            restartMusicInternal()
        }
    }

    override fun onForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        if (!inForeground) {
            stopMusicInternal()
        } else if (musicEnabled) {
            restartMusicInternal()
        }
    }

    override fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled || !appInForeground) return
        engineScope.launch {
            val pcm = synchronized(sfxCache) {
                sfxCache.getOrPut(sfx) { ParlorPcmSynthesizer.synthesizeSfx(sfx) }
            }
            playOneShotPcm(pcm, gain = 0.88f)
        }
    }

    override fun release() {
        stopMusicInternal()
        engineScope.cancel()
    }

    private fun restartMusicInternal() {
        stopMusicInternal()
        val chosen = currentTrack
        musicJob = engineScope.launch {
            val loopPcm = synchronized(trackCache) {
                trackCache.getOrPut(chosen) { ParlorPcmSynthesizer.synthesizeMusicLoop(chosen) }
            }
            if (!isActive || !musicEnabled || !appInForeground) return@launch

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = runCatching {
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
            }.getOrNull() ?: return@launch

            synchronized(lock) {
                activeMusicTrack = track
            }

            try {
                track.setVolume(musicVolume)
                track.play()
                val chunk = 2048
                var offset = 0
                while (isActive && musicEnabled && appInForeground) {
                    val count = minOf(chunk, loopPcm.size - offset)
                    val written = track.write(loopPcm, offset, count)
                    if (written <= 0) break
                    offset += written
                    if (offset >= loopPcm.size) offset = 0
                }
            } catch (_: Throwable) {
                // Gracefully ignore audio teardown exceptions on pause/stop
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.stop()
                    track.release()
                }
                synchronized(lock) {
                    if (activeMusicTrack === track) activeMusicTrack = null
                }
            }
        }
    }

    private fun stopMusicInternal() {
        musicJob?.cancel()
        musicJob = null
        synchronized(lock) {
            val t = activeMusicTrack
            activeMusicTrack = null
            runCatching {
                t?.pause()
                t?.flush()
                t?.stop()
                t?.release()
            }
        }
    }

    private fun playOneShotPcm(pcm: ShortArray, gain: Float) {
        val byteLen = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val track = runCatching {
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
                .setBufferSizeInBytes(maxOf(byteLen, minBuf))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return

        try {
            track.write(pcm, 0, pcm.size)
            track.setVolume(gain)
            track.play()
            val durationMs = (pcm.size * 1000L / sampleRate) + 90L
            engineScope.launch {
                delay(durationMs)
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        } catch (_: Throwable) {
            runCatching { track.release() }
        }
    }
}
