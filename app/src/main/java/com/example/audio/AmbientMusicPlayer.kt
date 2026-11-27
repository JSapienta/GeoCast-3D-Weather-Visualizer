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
 * Lightweight, zero-dependency procedural ambient synthesizer using AudioTrack.
 * Generates warm polyphonic synth pads, Rhodes-style chords, and gentle melodies
 * off the main thread without requiring external audio assets or network streams.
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
    private val chunkSamples = 1024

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

                // Warm lush chord progressions (frequencies in Hz)
                val lofiChords = arrayOf(
                    doubleArrayOf(174.61, 220.00, 261.63, 329.63, 392.00), // Fmaj9
                    doubleArrayOf(164.81, 196.00, 246.94, 293.66, 392.00), // Em7
                    doubleArrayOf(146.83, 174.61, 220.00, 261.63, 329.63), // Dm9
                    doubleArrayOf(130.81, 196.00, 246.94, 293.66, 329.63)  // Cmaj9
                )
                val cosmicChords = arrayOf(
                    doubleArrayOf(110.00, 164.81, 220.00, 329.63, 440.00), // A5/9
                    doubleArrayOf(98.00, 146.83, 196.00, 293.66, 392.00),  // Gsus2
                    doubleArrayOf(130.81, 196.00, 261.63, 392.00, 493.88), // Cmaj7
                    doubleArrayOf(123.47, 185.00, 246.94, 369.99, 440.00)  // Bm7
                )
                val sunsetChords = arrayOf(
                    doubleArrayOf(196.00, 246.94, 293.66, 369.99, 440.00), // Gmaj9
                    doubleArrayOf(164.81, 207.65, 246.94, 329.63, 392.00), // Emaj/min
                    doubleArrayOf(174.61, 220.00, 261.63, 349.23, 440.00), // Fmaj7
                    doubleArrayOf(146.83, 220.00, 261.63, 329.63, 392.00)  // Dm11
                )
                val rainyChords = arrayOf(
                    doubleArrayOf(130.81, 155.56, 196.00, 233.08, 293.66), // Cm9
                    doubleArrayOf(103.83, 130.81, 155.56, 196.00, 233.08), // Abmaj9
                    doubleArrayOf(116.54, 146.83, 174.61, 207.65, 261.63), // Bb6/9
                    doubleArrayOf(98.00, 116.54, 146.83, 174.61, 220.00)   // Gm9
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
                        val chordFloatIdx = (t / chordDurationSec)
                        val chordIdx = chordFloatIdx.toInt() % chords.size
                        val nextChordIdx = (chordIdx + 1) % chords.size
                        val chordPhase = (chordFloatIdx - chordFloatIdx.toInt())

                        // Smooth crossfade & gentle breathing envelope across each bar
                        val crossfade = if (chordPhase > 0.85) ((chordPhase - 0.85) / 0.15) else 0.0
                        val barEnvelope = 0.72 + 0.28 * sin(PI * chordPhase)

                        val currentChord = chords[chordIdx]
                        val nextChord = chords[nextChordIdx]

                        var padSample = 0.0
                        for (n in currentChord.indices) {
                            val freqA = currentChord[n]
                            val freqB = nextChord[n]
                            val detune = 1.0 + (n - 2) * 0.0018
                            val waveA = sin(2.0 * PI * freqA * detune * t) +
                                    0.25 * sin(4.0 * PI * freqA * t)
                            val waveB = sin(2.0 * PI * freqB * detune * t) +
                                    0.25 * sin(4.0 * PI * freqB * t)
                            val weight = if (n == 0) 0.34 else 0.165
                            padSample += ((1.0 - crossfade) * waveA + crossfade * waveB) * weight
                        }
                        padSample *= barEnvelope

                        // Gentle plucked melody / bell overtone
                        val stepFloat = t / noteStepSec
                        val stepIdx = stepFloat.toInt()
                        val stepPhase = stepFloat - stepIdx
                        val noteEnv = exp(-stepPhase * 3.8) * (1.0 - exp(-stepPhase * 40.0))
                        val melodySample = when (track) {
                            MusicTrack.LOFI_CHILL -> {
                                val f = lofiMelody[stepIdx % lofiMelody.size]
                                sin(2.0 * PI * f * t) * noteEnv * 0.16
                            }
                            MusicTrack.SUNSET_GROOVE -> {
                                val f = sunsetBell[stepIdx % sunsetBell.size]
                                (sin(2.0 * PI * f * t) + 0.2 * sin(6.0 * PI * f * t)) * noteEnv * 0.14
                            }
                            MusicTrack.COSMIC_DRIFT -> {
                                val lfo = 0.5 + 0.5 * sin(2.0 * PI * 0.12 * t)
                                sin(2.0 * PI * 659.25 * t) * lfo * 0.08
                            }
                            MusicTrack.RAINY_LOUNGE -> {
                                // Soft filtered rain texture + delicate Rhodes ping
                                val white = rng.nextFloat() * 2f - 1f
                                rainFilter = rainFilter * 0.92f + white * 0.08f
                                val ping = if (stepIdx % 2 == 0) {
                                    sin(2.0 * PI * 587.33 * t) * noteEnv * 0.11
                                } else 0.0
                                rainFilter * 0.14 + ping
                            }
                        }

                        // Soft warm limiting & volume smoothing (no clicks/pops)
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
