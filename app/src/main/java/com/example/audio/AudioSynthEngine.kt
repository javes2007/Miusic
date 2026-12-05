package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.domain.InstrumentType
import com.example.domain.NoteUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency real-time polyphonic audio synthesizer built on Android AudioTrack.
 * Generates instrument-specific timbres for Piano, Bass, Guitar, Accordion, Drums, and Congas.
 */
class AudioSynthEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var audioTrack: AudioTrack? = null
    private var renderJob: Job? = null

    @Volatile
    var masterVolume: Float = 0.85f

    private data class Voice(
        val id: String,
        val midi: Int,
        val instrument: InstrumentType,
        val freq: Double,
        val startSample: Long,
        var releaseSample: Long? = null,
        val velocity: Float = 0.85f,
        val fixedDurationSamples: Long = -1L
    )

    private val voices = CopyOnWriteArrayList<Voice>()
    @Volatile
    private var sampleCounter: Long = 0L

    fun start() {
        if (renderJob?.isActive == true) return
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val track = AudioTrack.Builder()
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
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        track.play()
        audioTrack = track

        renderJob = scope.launch {
            val chunkSize = 512
            val buffer = ShortArray(chunkSize)
            while (isActive) {
                if (voices.isEmpty()) {
                    delay(12)
                    continue
                }
                for (i in 0 until chunkSize) {
                    val tSample = sampleCounter++
                    var mix = 0.0
                    val iterator = voices.iterator()
                    while (iterator.hasNext()) {
                        val v = iterator.next()
                        val ageSamples = tSample - v.startSample
                        if (ageSamples < 0) continue

                        val tSec = ageSamples.toDouble() / sampleRate
                        val releaseStart = v.releaseSample
                        val relSec = if (releaseStart != null) (tSample - releaseStart).toDouble() / sampleRate else 0.0

                        if (v.fixedDurationSamples > 0 && ageSamples > v.fixedDurationSamples) {
                            voices.remove(v)
                            continue
                        }
                        if (releaseStart != null && relSec > 0.35) {
                            voices.remove(v)
                            continue
                        }
                        if (tSec > 3.5 && v.instrument != InstrumentType.ACCORDION) {
                            voices.remove(v)
                            continue
                        }

                        val sampleVal = synthesizeSample(v, tSec, relSec, releaseStart != null)
                        mix += sampleVal * v.velocity
                    }

                    val scaled = (mix * masterVolume * 0.42).coerceIn(-0.98, 0.98)
                    buffer[i] = (scaled * Short.MAX_VALUE).toInt().toShort()
                }
                track.write(buffer, 0, chunkSize)
            }
        }
    }

    private fun synthesizeSample(
        voice: Voice,
        tSec: Double,
        relSec: Double,
        isReleased: Boolean
    ): Double {
        val releaseEnv = if (isReleased) exp(-relSec * 14.0) else 1.0
        val attackEnv = (tSec / 0.008).coerceIn(0.0, 1.0)
        val f = voice.freq

        return when (voice.instrument) {
            InstrumentType.PIANO -> {
                val decay = exp(-tSec * (1.8 + (voice.midi - 48).coerceAtLeast(0) * 0.03))
                val h1 = sin(2.0 * PI * f * tSec)
                val h2 = 0.45 * sin(2.0 * PI * 2.0 * f * tSec) * exp(-tSec * 2.8)
                val h3 = 0.22 * sin(2.0 * PI * 3.0 * f * tSec) * exp(-tSec * 4.2)
                val h4 = 0.10 * sin(2.0 * PI * 4.0 * f * tSec) * exp(-tSec * 6.0)
                val hammer = 0.08 * sin(2.0 * PI * 5.2 * f * tSec) * exp(-tSec * 35.0)
                (h1 + h2 + h3 + h4 + hammer) * attackEnv * decay * releaseEnv
            }
            InstrumentType.BASS -> {
                val decay = exp(-tSec * 1.4)
                val h1 = sin(2.0 * PI * f * tSec)
                val h2 = 0.55 * sin(2.0 * PI * 2.0 * f * tSec) * exp(-tSec * 3.2)
                val h3 = 0.25 * sin(2.0 * PI * 3.0 * f * tSec) * exp(-tSec * 5.0)
                (h1 + h2 + h3) * attackEnv * decay * releaseEnv * 1.15
            }
            InstrumentType.GUITAR -> {
                val decay = exp(-tSec * 2.1)
                val h1 = sin(2.0 * PI * f * tSec)
                val h2 = 0.62 * sin(2.0 * PI * 2.0 * f * tSec) * exp(-tSec * 2.6)
                val h3 = 0.35 * sin(2.0 * PI * 3.0 * f * tSec) * exp(-tSec * 3.9)
                val h4 = 0.18 * sin(2.0 * PI * 5.0 * f * tSec) * exp(-tSec * 7.0)
                (h1 + h2 + h3 + h4) * attackEnv * decay * releaseEnv
            }
            InstrumentType.ACCORDION -> {
                val reed1 = sin(2.0 * PI * f * tSec)
                val reed2 = 0.65 * sin(2.0 * PI * (f * 1.0035) * tSec)
                val reed3 = 0.35 * sin(2.0 * PI * (f * 2.0) * tSec)
                val reed4 = 0.22 * sin(2.0 * PI * (f * 3.0) * tSec)
                (reed1 + reed2 + reed3 + reed4) * 0.65 * attackEnv * releaseEnv
            }
            InstrumentType.DRUMS -> synthesizeDrum(voice.midi, tSec)
            InstrumentType.CONGAS -> synthesizeConga(voice.midi, tSec)
        }
    }

    private fun synthesizeDrum(midi: Int, tSec: Double): Double {
        return when (midi) {
            36 -> { // Kick
                val pitch = 145.0 * exp(-tSec * 24.0) + 48.0
                sin(2.0 * PI * pitch * tSec) * exp(-tSec * 7.5) * 1.4
            }
            38 -> { // Snare
                val tone = sin(2.0 * PI * 195.0 * tSec) * exp(-tSec * 18.0)
                val noise = (Random.nextDouble() * 2.0 - 1.0) * exp(-tSec * 14.0)
                (tone * 0.55 + noise * 0.75)
            }
            42 -> { // Closed Hi-Hat
                val metallic = sin(2.0 * PI * 5400.0 * tSec) * 0.3 + (Random.nextDouble() * 2.0 - 1.0)
                metallic * exp(-tSec * 38.0) * 0.55
            }
            46, 49 -> { // Open Hi-Hat / Crash
                val metallic = sin(2.0 * PI * 4200.0 * tSec) * 0.35 + (Random.nextDouble() * 2.0 - 1.0)
                metallic * exp(-tSec * if (midi == 49) 2.8 else 7.0) * 0.65
            }
            else -> { // Toms
                val base = when (midi) {
                    45 -> 95.0
                    47 -> 130.0
                    else -> 175.0
                }
                val sweep = base * (1.0 + 0.6 * exp(-tSec * 18.0))
                sin(2.0 * PI * sweep * tSec) * exp(-tSec * 9.0) * 1.1
            }
        }
    }

    private fun synthesizeConga(midi: Int, tSec: Double): Double {
        return when (midi) {
            61, 63 -> { // Seco / Slap
                val tone = sin(2.0 * PI * 320.0 * tSec) * exp(-tSec * 22.0)
                val slap = (Random.nextDouble() * 2.0 - 1.0) * exp(-tSec * 45.0)
                (tone * 0.65 + slap * 0.7) * 1.15
            }
            64 -> { // Tumbadora Grave
                val sweep = 138.0 * (1.0 + 0.45 * exp(-tSec * 20.0))
                sin(2.0 * PI * sweep * tSec) * exp(-tSec * 5.2) * 1.3
            }
            60 -> { // Quinto Abierto
                val sweep = 245.0 * (1.0 + 0.35 * exp(-tSec * 22.0))
                sin(2.0 * PI * sweep * tSec) * exp(-tSec * 6.0) * 1.15
            }
            else -> { // Conga Abierta
                val sweep = 195.0 * (1.0 + 0.38 * exp(-tSec * 22.0))
                sin(2.0 * PI * sweep * tSec) * exp(-tSec * 5.5) * 1.2
            }
        }
    }

    fun noteOn(
        midi: Int,
        instrument: InstrumentType = InstrumentType.PIANO,
        velocity: Float = 0.85f,
        keyId: String = "${instrument.name}_$midi"
    ) {
        start()
        voices.removeAll { it.id == keyId && it.releaseSample == null }
        val fixedSamples = if (instrument == InstrumentType.DRUMS || instrument == InstrumentType.CONGAS) {
            (sampleRate * 0.7).toLong()
        } else {
            -1L
        }
        voices.add(
            Voice(
                id = keyId,
                midi = midi,
                instrument = instrument,
                freq = NoteUtils.midiToFrequency(midi),
                startSample = sampleCounter,
                velocity = velocity,
                fixedDurationSamples = fixedSamples
            )
        )
    }

    fun noteOff(midi: Int, instrument: InstrumentType = InstrumentType.PIANO, keyId: String = "${instrument.name}_$midi") {
        val now = sampleCounter
        voices.forEach { v ->
            if (v.id == keyId && v.releaseSample == null) {
                v.releaseSample = now
            }
        }
    }

    fun playNote(
        midi: Int,
        durationMs: Long = 450L,
        instrument: InstrumentType = InstrumentType.PIANO,
        velocity: Float = 0.85f
    ) {
        start()
        val durSamples = ((durationMs.coerceIn(120L, 3000L) / 1000.0) * sampleRate).toLong()
        voices.add(
            Voice(
                id = "oneshot_${midi}_${System.nanoTime()}",
                midi = midi,
                instrument = instrument,
                freq = NoteUtils.midiToFrequency(midi),
                startSample = sampleCounter,
                velocity = velocity,
                fixedDurationSamples = durSamples
            )
        )
    }

    fun playChord(
        midis: List<Int>,
        durationMs: Long = 800L,
        instrument: InstrumentType = InstrumentType.PIANO
    ) {
        midis.forEachIndexed { idx, midi ->
            scope.launch {
                delay(idx * 18L) // subtle natural arpeggio feel
                playNote(midi, durationMs, instrument, velocity = 0.75f)
            }
        }
    }

    fun stopAll() {
        voices.clear()
    }

    fun release() {
        renderJob?.cancel()
        renderJob = null
        voices.clear()
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
    }
}
