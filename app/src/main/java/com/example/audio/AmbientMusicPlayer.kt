package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.model.MusicTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ultra-lightweight procedural ambient synthesizer using a precomputed sine wavetable
 * and AudioTrack on a background dispatcher so UI rendering remains completely fluid.
 */
class AmbientMusicPlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    @Volatile
    private var isPlayingRequested: Boolean = false

    @Volatile
    private var isForegrounded: Boolean = true

    @Volatile
    private var currentTrack: MusicTrack = MusicTrack.LOFI_CHILL

    @Volatile
    private var targetVolume: Float = 0.55f

    private val sampleRate = 22050
    private val chunkSamples = 2048

    companion object {
        private const val TABLE_SIZE = 2048
        private const val TABLE_MASK = TABLE_SIZE - 1
        private val SIN_TABLE = DoubleArray(TABLE_SIZE) { idx ->
            sin(2.0 * PI * idx / TABLE_SIZE)
        }

        private fun fastSin(cycles: Double): Double {
            val idx = ((cycles * TABLE_SIZE).toLong() and TABLE_MASK.toLong()).toInt()
            return SIN_TABLE[idx]
        }
    }

    fun setTrack(track: MusicTrack) {
        currentTrack = track
    }

    fun setVolume(volume: Float) {
        targetVolume = volume.coerceIn(0f, 1f)
    }

    fun setPlaying(play: Boolean) {
        isPlayingRequested = play
        updatePlaybackState()
    }

    fun onForegroundChanged(inForeground: Boolean) {
        isForegrounded = inForeground
        updatePlaybackState()
    }

    private fun updatePlaybackState() {
        val shouldPlay = isPlayingRequested && isForegrounded
        if (shouldPlay && playbackJob?.isActive != true) {
            startSynthLoop()
        } else if (!shouldPlay && playbackJob?.isActive == true) {
            stopSynthLoop()
        }
    }

    private fun startSynthLoop() {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            var audioTrack: AudioTrack? = null
            try {
                val minBufBytes = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(chunkSamples * 2 * 2)

                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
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
                    .setBufferSizeInBytes(minBufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack.play()

                val pcmBuffer = ShortArray(chunkSamples)
                var sampleIndex = 0L
                var smoothGain = 0f
                var rainFilter = 0f
                val rng = Random(42)

                val lofiChords = arrayOf(
                    doubleArrayOf(174.61, 220.00, 261.63, 329.63, 392.00),
                    doubleArrayOf(164.81, 196.00, 246.94, 293.66, 392.00),
                    doubleArrayOf(146.83, 174.61, 220.00, 261.63, 329.63),
                    doubleArrayOf(130.81, 196.00, 246.94, 293.66, 329.63)
                )
                val cosmicChords = arrayOf(
                    doubleArrayOf(110.00, 164.81, 220.00, 329.63, 440.00),
                    doubleArrayOf(98.00, 146.83, 196.00, 293.66, 392.00),
                    doubleArrayOf(130.81, 196.00, 261.63, 392.00, 493.88),
                    doubleArrayOf(123.47, 185.00, 246.94, 369.99, 440.00)
                )
                val sunsetChords = arrayOf(
                    doubleArrayOf(196.00, 246.94, 293.66, 369.99, 440.00),
                    doubleArrayOf(164.81, 207.65, 246.94, 329.63, 392.00),
                    doubleArrayOf(174.61, 220.00, 261.63, 349.23, 440.00),
                    doubleArrayOf(146.83, 220.00, 261.63, 329.63, 392.00)
                )
                val rainyChords = arrayOf(
                    doubleArrayOf(130.81, 155.56, 196.00, 233.08, 293.66),
                    doubleArrayOf(103.83, 130.81, 155.56, 196.00, 233.08),
                    doubleArrayOf(116.54, 146.83, 174.61, 207.65, 261.63),
                    doubleArrayOf(98.00, 116.54, 146.83, 174.61, 220.00)
                )

                val lofiMelody = doubleArrayOf(523.25, 659.25, 587.33, 440.00, 493.88, 659.25, 783.99, 587.33)
                val sunsetBell = doubleArrayOf(587.33, 739.99, 880.00, 659.25, 587.33, 493.88, 659.25, 783.99)

                while (isActive && isPlayingRequested && isForegrounded) {
                    val track = currentTrack
                    val chords = when (track) {
                        MusicTrack.LOFI_CHILL -> lofiChords
                        MusicTrack.COSMIC_DRIFT -> cosmicChords
                        MusicTrack.SUNSET_GROOVE -> sunsetChords
                        MusicTrack.RAINY_LOUNGE -> rainyChords
                    }
                    val chordDurationSec = when (track) {
                        MusicTrack.COSMIC_DRIFT -> 6.0
                        MusicTrack.RAINY_LOUNGE -> 4.8
                        else -> 3.6
                    }
                    val noteStepSec = if (track == MusicTrack.SUNSET_GROOVE) 0.45 else 0.9

                    for (i in 0 until chunkSamples) {
                        val t = sampleIndex.toDouble() / sampleRate
                        val chordFloatIdx = t / chordDurationSec
                        val chordIdx = chordFloatIdx.toInt() % chords.size
                        val nextChordIdx = (chordIdx + 1) % chords.size
                        val chordPhase = chordFloatIdx - chordFloatIdx.toInt()

                        val crossfade = if (chordPhase > 0.85) ((chordPhase - 0.85) / 0.15) else 0.0
                        val barEnvelope = 0.72 + 0.28 * fastSin(chordPhase * 0.5)

                        val currentChord = chords[chordIdx]
                        val nextChord = chords[nextChordIdx]

                        var padSample = 0.0
                        for (n in currentChord.indices) {
                            val freqA = currentChord[n]
                            val freqB = nextChord[n]
                            val detune = 1.0 + (n - 2) * 0.0018
                            val cycA = freqA * detune * t
                            val cycB = freqB * detune * t
                            val waveA = fastSin(cycA) + 0.25 * fastSin(freqA * 2.0 * t)
                            val waveB = fastSin(cycB) + 0.25 * fastSin(freqB * 2.0 * t)
                            val weight = if (n == 0) 0.34 else 0.165
                            padSample += ((1.0 - crossfade) * waveA + crossfade * waveB) * weight
                        }
                        padSample *= barEnvelope

                        val stepFloat = t / noteStepSec
                        val stepIdx = stepFloat.toInt()
                        val stepPhase = stepFloat - stepIdx
                        val noteEnv = exp(-stepPhase * 3.8) * (1.0 - exp(-stepPhase * 40.0))
                        val melodySample = when (track) {
                            MusicTrack.LOFI_CHILL -> {
                                val f = lofiMelody[stepIdx % lofiMelody.size]
                                fastSin(f * t) * noteEnv * 0.16
                            }
                            MusicTrack.SUNSET_GROOVE -> {
                                val f = sunsetBell[stepIdx % sunsetBell.size]
                                (fastSin(f * t) + 0.2 * fastSin(3.0 * f * t)) * noteEnv * 0.14
                            }
                            MusicTrack.COSMIC_DRIFT -> {
                                val lfo = 0.5 + 0.5 * fastSin(0.12 * t)
                                fastSin(659.25 * t) * lfo * 0.08
                            }
                            MusicTrack.RAINY_LOUNGE -> {
                                val white = rng.nextFloat() * 2f - 1f
                                rainFilter = rainFilter * 0.92f + white * 0.08f
                                val ping = if (stepIdx % 2 == 0) {
                                    fastSin(587.33 * t) * noteEnv * 0.11
                                } else 0.0
                                rainFilter * 0.14 + ping
                            }
                        }

                        smoothGain += (targetVolume - smoothGain) * 0.002f
                        val mixed = (padSample + melodySample) * smoothGain * 0.42
                        val clamped = mixed.coerceIn(-0.95, 0.95)
                        pcmBuffer[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                        sampleIndex++
                    }

                    if (isActive && isPlayingRequested && isForegrounded) {
                        audioTrack.write(pcmBuffer, 0, chunkSamples)
                    }
                }
            } catch (e: Exception) {
                Log.w("AmbientMusicPlayer", "Audio playback stopped: ${e.message}")
            } finally {
                try {
                    audioTrack?.pause()
                    audioTrack?.flush()
                    audioTrack?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun stopSynthLoop() {
        playbackJob?.cancel()
        playbackJob = null
    }

    fun release() {
        isPlayingRequested = false
        stopSynthLoop()
        scope.cancel()
    }
}
