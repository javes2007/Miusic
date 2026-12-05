package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import com.example.domain.InstrumentType
import com.example.domain.MusicalNoteEvent
import com.example.domain.NoteNotation
import com.example.domain.NoteUtils
import com.example.domain.RealTimeDetectionState
import com.example.domain.SongCategory
import com.example.domain.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Digital Signal Processing engine:
 * 1. Radix-2 Cooley-Tukey FFT + Hann windowing + Parabolic interpolation.
 * 2. Polyphonic pitch salience extraction (supports chords + bass separation).
 * 3. Real-time AudioRecord microphone analyzer (phone mic & external USB/BT mics).
 * 4. Audio & MIDI file analyzer (MIDI SMF parser + WAV + MP3/M4A/FLAC via MediaExtractor/MediaCodec).
 */
object AudioDspMath {

    fun fft(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        require(n > 0 && (n and (n - 1)) == 0) { "FFT size must be a power of 2" }

        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang)
            val wLenI = sin(ang)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val tR = real[i + k + len / 2] * wR - imag[i + k + len / 2] * wI
                    val tI = real[i + k + len / 2] * wI + imag[i + k + len / 2] * wR
                    real[i + k] = uR + tR
                    imag[i + k] = uI + tI
                    real[i + k + len / 2] = uR - tR
                    imag[i + k + len / 2] = uI - tI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }

    data class PolyphonicFrameResult(
        val detectedMidis: Set<Int>,
        val primaryMidi: Int?,
        val primaryFreqHz: Float,
        val confidence: Float,
        val spectrumBands: List<Float>,
        val rms: Float,
        val percussiveEnergy: Float
    )

    /**
     * Polyphonic multi-pitch detector using harmonic salience + iterative harmonic cancellation.
     * Separates bass fundamentals (40-220Hz), mid harmony (220-880Hz), and treble (>880Hz).
     */
    fun analyzeFrame(samples: FloatArray, sampleRate: Int): PolyphonicFrameResult {
        val n = samples.size
        val real = DoubleArray(n)
        val imag = DoubleArray(n)
        var sumSq = 0.0

        for (i in 0 until n) {
            val s = samples[i].toDouble()
            sumSq += s * s
            val hann = 0.5 * (1.0 - cos(2.0 * PI * i / (n - 1)))
            real[i] = s * hann
        }

        val rms = sqrt(sumSq / n).toFloat()
        if (rms < 0.008f) {
            return PolyphonicFrameResult(
                detectedMidis = emptySet(),
                primaryMidi = null,
                primaryFreqHz = 0f,
                confidence = 0f,
                spectrumBands = List(32) { 0f },
                rms = rms,
                percussiveEnergy = 0f
            )
        }

        fft(real, imag)

        val halfN = n / 2
        val mag = DoubleArray(halfN)
        var maxMag = 1e-9
        var highFreqEnergy = 0.0
        var totalEnergy = 1e-9

        for (i in 1 until halfN) {
            val m = sqrt(real[i] * real[i] + imag[i] * imag[i])
            mag[i] = m
            if (m > maxMag) maxMag = m
            val freq = i.toDouble() * sampleRate / n
            totalEnergy += m
            if (freq > 1800.0) highFreqEnergy += m
        }

        // Build 32 log-spaced spectrum bands for visualization
        val bands = List(32) { b ->
            val fLow = 45.0 * 2.0.pow(b * 6.5 / 32.0)
            val fHigh = 45.0 * 2.0.pow((b + 1) * 6.5 / 32.0)
            val binLow = (fLow * n / sampleRate).toInt().coerceIn(1, halfN - 1)
            val binHigh = (fHigh * n / sampleRate).toInt().coerceIn(binLow, halfN - 1)
            var peak = 0.0
            for (k in binLow..binHigh) {
                if (mag[k] > peak) peak = mag[k]
            }
            (peak / maxMag).toFloat().coerceIn(0f, 1f)
        }

        fun interpMag(freqHz: Double): Double {
            val exactBin = freqHz * n / sampleRate
            val b0 = exactBin.toInt()
            if (b0 < 1 || b0 + 1 >= halfN) return 0.0
            val frac = exactBin - b0
            return mag[b0] * (1.0 - frac) + mag[b0 + 1] * frac
        }

        // Compute harmonic salience across MIDI notes 28 (E1, 41.2Hz) to 96 (C7, 2093Hz)
        // Gate on fundamental energy (h=1) so phantom subharmonics (e.g. C3 from C4+G4) never trigger.
        val midiSalience = DoubleArray(109)
        for (midi in 28..96) {
            val f0 = NoteUtils.midiToFrequency(midi)
            val f0Peak = interpMag(f0)
            if (f0Peak < maxMag * 0.12) continue

            var salience = f0Peak
            for (h in 2..4) {
                val fh = f0 * h
                if (fh >= sampleRate / 2.0 - 50) break
                val hPeak = interpMag(fh)
                val weight = when (h) {
                    2 -> 0.45
                    3 -> 0.25
                    else -> 0.15
                }
                salience += hPeak * weight
            }
            midiSalience[midi] = salience
        }

        val maxSalience = midiSalience.maxOrNull() ?: 0.0
        if (maxSalience <= 0.0) {
            return PolyphonicFrameResult(emptySet(), null, 0f, 0f, bands, rms, (highFreqEnergy / totalEnergy).toFloat())
        }

        // Pick polyphonic peaks using iterative harmonic suppression
        val remaining = midiSalience.copyOf()
        val pickedMidis = mutableListOf<Int>()
        val threshold = maxSalience * 0.42

        for (pass in 0 until 5) {
            var bestMidi = -1
            var bestVal = 0.0
            for (m in 28..96) {
                if (remaining[m] > bestVal) {
                    bestVal = remaining[m]
                    bestMidi = m
                }
            }
            if (bestMidi == -1 || bestVal < threshold) break

            // Ensure it's a local peak compared to immediate semitone neighbors
            val left = midiSalience.getOrElse(bestMidi - 1) { 0.0 }
            val right = midiSalience.getOrElse(bestMidi + 1) { 0.0 }
            if (midiSalience[bestMidi] >= left && midiSalience[bestMidi] >= right) {
                pickedMidis.add(bestMidi)
            }

            // Suppress neighbors and octaves/harmonics of the picked fundamental so overtones aren't duplicated
            for (d in -1..1) {
                if (bestMidi + d in 28..96) remaining[bestMidi + d] = 0.0
            }
            val octUp = bestMidi + 12
            if (octUp in 28..96) remaining[octUp] *= 0.35
            val twelfthUp = bestMidi + 19
            if (twelfthUp in 28..96) remaining[twelfthUp] *= 0.28
        }

        val primaryMidi = pickedMidis.firstOrNull()
        val refinedFreq = if (primaryMidi != null) {
            val approxBin = (NoteUtils.midiToFrequency(primaryMidi) * n / sampleRate).roundToInt()
                .coerceIn(1, halfN - 2)
            val alpha = mag[approxBin - 1]
            val beta = mag[approxBin]
            val gamma = mag[approxBin + 1]
            val denom = alpha - 2 * beta + gamma
            val p = if (abs(denom) > 1e-12) 0.5 * (alpha - gamma) / denom else 0.0
            ((approxBin + p) * sampleRate / n).toFloat()
        } else 0f

        val snrConfidence = ((maxSalience / (totalEnergy / halfN * 18.0)).coerceIn(0.2, 0.99)).toFloat()

        return PolyphonicFrameResult(
            detectedMidis = pickedMidis.toSet(),
            primaryMidi = primaryMidi,
            primaryFreqHz = refinedFreq,
            confidence = snrConfidence,
            spectrumBands = bands,
            rms = rms,
            percussiveEnergy = (highFreqEnergy / totalEnergy).toFloat()
        )
    }
}

/**
 * Real-time microphone listener using AudioRecord for Real Instrument Mode.
 * Supports built-in phone mics and external USB/Bluetooth audio input devices.
 */
class RealInstrumentListener(private val context: Context) {
    private val sampleRate = 44100
    private val fftSize = 4096
    private var audioRecord: AudioRecord? = null
    private var listenJob: Job? = null

    private val _state = MutableStateFlow(RealTimeDetectionState())
    val state: StateFlow<RealTimeDetectionState> = _state.asStateFlow()

    fun getAvailableInputDevices(): List<Pair<Int, String>> {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return am.getDevices(AudioManager.GET_DEVICES_INPUTS).map { dev ->
            val label = buildString {
                append(dev.productName?.toString()?.ifBlank { null } ?: "Micrófono")
                when (dev.type) {
                    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> append(" (USB)")
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET -> append(" (Bluetooth)")
                    AudioDeviceInfo.TYPE_WIRED_HEADSET -> append(" (Cable)")
                    AudioDeviceInfo.TYPE_BUILTIN_MIC -> append(" (Integrado)")
                }
            }
            dev.id to label
        }
    }

    @SuppressLint("MissingPermission")
    fun startListening(
        scope: CoroutineScope,
        notation: NoteNotation,
        instrument: InstrumentType,
        preferredDeviceId: Int? = null
    ) {
        stopListening()
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(fftSize * 2)

        try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )

            var activeDeviceLabel = "Micrófono del dispositivo"
            if (preferredDeviceId != null) {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val dev = am.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.id == preferredDeviceId }
                if (dev != null) {
                    recorder.setPreferredDevice(dev)
                    activeDeviceLabel = dev.productName?.toString().orEmpty().ifBlank { "Micrófono externo" }
                }
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                _state.value = _state.value.copy(
                    isListening = false,
                    errorMessage = "No se pudo inicializar el micrófono."
                )
                return
            }

            recorder.startRecording()
            audioRecord = recorder
            _state.value = _state.value.copy(
                isListening = true,
                errorMessage = null,
                audioInputDeviceName = activeDeviceLabel
            )

            listenJob = scope.launch(Dispatchers.Default) {
                val pcm = ShortArray(fftSize / 2)
                val ring = FloatArray(fftSize)
                var lastPrimaryMidi: Int? = null
                var stableCount = 0
                var activeHoldStartMs = 0L

                while (isActive && audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val read = recorder.read(pcm, 0, pcm.size)
                    if (read <= 0) continue

                    // Shift ring buffer by 2048 samples (50% overlap for smooth real-time response)
                    System.arraycopy(ring, read, ring, 0, fftSize - read)
                    for (i in 0 until read) {
                        ring[fftSize - read + i] = pcm[i] / 32768f
                    }

                    val analysis = AudioDspMath.analyzeFrame(ring, sampleRate)
                    val now = System.currentTimeMillis()
                    val filteredMidis = analysis.detectedMidis.filter { midi ->
                        when (instrument) {
                            InstrumentType.BASS -> midi in 28..60
                            InstrumentType.GUITAR -> midi in 40..84
                            else -> midi in 28..96
                        }
                    }.toSet()

                    val primary = analysis.primaryMidi
                    if (primary != null && primary == lastPrimaryMidi) {
                        stableCount = (stableCount + 1).coerceAtMost(12)
                    } else {
                        if (primary != null) activeHoldStartMs = now
                        lastPrimaryMidi = primary
                        stableCount = if (primary != null) 1 else 0
                    }

                    val stability = (stableCount / 8f).coerceIn(0f, 1f)
                    val holdDurationMs = if (primary != null && activeHoldStartMs > 0) now - activeHoldStartMs else 0L

                    val figureLabel = when {
                        instrument == InstrumentType.DRUMS && analysis.percussiveEnergy > 0.35f -> "Golpe rítmico"
                        instrument == InstrumentType.CONGAS && analysis.rms > 0.04f ->
                            if ((analysis.primaryFreqHz) > 220f) "Golpe Seco / Quinto" else "Golpe Abierto / Grave"
                        primary != null -> NoteUtils.durationToFigure(holdDurationMs.coerceAtLeast(250L), 90)
                        else -> "Silencio"
                    }

                    _state.value = _state.value.copy(
                        isListening = true,
                        detectedMidis = filteredMidis,
                        primaryMidi = primary,
                        primaryFrequencyHz = analysis.primaryFreqHz,
                        primaryOctave = primary?.let { NoteUtils.midiToOctave(it) } ?: 4,
                        detectedNoteName = if (filteredMidis.isEmpty()) "--" else filteredMidis.sorted().joinToString(" · ") {
                            NoteUtils.noteName(it, notation, includeOctave = true)
                        },
                        identifiedChord = NoteUtils.identifyChord(filteredMidis, notation),
                        identifiedBass = NoteUtils.identifyBassNote(filteredMidis, notation),
                        registerLabel = primary?.let { NoteUtils.registerOf(it) } ?: "--",
                        confidence = analysis.confidence,
                        stability = stability,
                        musicalFigure = figureLabel,
                        spectrumBands = analysis.spectrumBands,
                        audioInputDeviceName = activeDeviceLabel,
                        errorMessage = null
                    )
                }
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = e.localizedMessage ?: "Error al acceder al micrófono."
            )
        }
    }

    fun stopListening() {
        listenJob?.cancel()
        listenJob = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null
        _state.value = _state.value.copy(isListening = false)
    }
}

/**
 * Song file analyzer supporting MIDI (.mid), WAV (.wav), and compressed audio (MP3, M4A, FLAC)
 * via Android MediaExtractor + MediaCodec PCM decoding and spectral polyphonic transcription.
 */
object SongFileAnalyzer {

    data class AnalysisResult(
        val song: SongItem,
        val highConfidenceCount: Int,
        val estimatedCount: Int,
        val rhythmPatternSummary: String,
        val separatedLayersSummary: String
    )

    suspend fun analyzeUri(
        context: Context,
        uri: Uri,
        displayName: String,
        targetInstrument: InstrumentType
    ): Result<AnalysisResult> = withContext(Dispatchers.Default) {
        try {
            val lowerName = displayName.lowercase()
            if (lowerName.endsWith(".mid") || lowerName.endsWith(".midi")) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("No se pudo abrir el archivo MIDI.")
                return@withContext Result.success(parseMidiFile(bytes, displayName, targetInstrument))
            }

            val pcmData = if (lowerName.endsWith(".wav")) {
                context.contentResolver.openInputStream(uri)?.use { decodeWav(it) }
                    ?: error("No se pudo leer el archivo WAV.")
            } else {
                decodeCompressedAudio(context, uri)
            }

            if (pcmData.samples.isEmpty()) {
                error("El archivo de audio no contiene muestras válidas.")
            }

            Result.success(analyzePcmAudio(pcmData.samples, pcmData.sampleRate, displayName, targetInstrument))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Result.failure(e)
        }
    }

    private data class PcmBuffer(val samples: FloatArray, val sampleRate: Int)

    private fun decodeWav(stream: InputStream): PcmBuffer {
        val dis = DataInputStream(BufferedInputStream(stream))
        val header = ByteArray(44)
        dis.readFully(header)
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val channels = bb.getShort(22).toInt().coerceAtLeast(1)
        val sampleRate = bb.getInt(24).coerceAtLeast(8000)
        val bitsPerSample = bb.getShort(34).toInt().coerceAtLeast(16)
        val raw = dis.readBytes()
        val sampleCount = min(raw.size / (channels * (bitsPerSample / 8)), sampleRate * 90) // cap at 90s for fast low-end perf
        val out = FloatArray(sampleCount)
        val dataBb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            var sum = 0f
            for (c in 0 until channels) {
                val idx = (i * channels + c) * 2
                if (idx + 1 < raw.size) {
                    sum += dataBb.getShort(idx) / 32768f
                }
            }
            out[i] = sum / channels
        }
        return PcmBuffer(out, sampleRate)
    }

    private fun decodeCompressedAudio(context: Context, uri: Uri): PcmBuffer {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = fmt
                break
            }
        }
        require(trackIndex >= 0 && format != null) { "No se encontró pista de audio en el archivo." }
        extractor.selectTrack(trackIndex)

        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val maxSamples = sampleRate * 75 // Analyze up to 75 seconds cleanly on any phone
        val floatList = ArrayList<Float>(min(maxSamples, sampleRate * 20))
        val info = MediaCodec.BufferInfo()
        var sawInputEOS = false
        var sawOutputEOS = false

        try {
            while (!sawOutputEOS && floatList.size < maxSamples) {
                if (!sawInputEOS) {
                    val inIdx = codec.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEOS = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 5000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val temp = ShortArray(shortBuf.remaining())
                        shortBuf.get(temp)
                        var idx = 0
                        while (idx + channels <= temp.size && floatList.size < maxSamples) {
                            var sum = 0f
                            for (c in 0 until channels) sum += temp[idx + c] / 32768f
                            floatList.add(sum / channels)
                            idx += channels
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEOS = true
                    }
                }
            }
        } finally {
            codec.stop()
            codec.release()
            extractor.release()
        }
        return PcmBuffer(floatList.toFloatArray(), sampleRate)
    }

    private fun analyzePcmAudio(
        samples: FloatArray,
        sampleRate: Int,
        displayName: String,
        targetInstrument: InstrumentType
    ): AnalysisResult {
        val windowSize = 4096
        val hopSize = sampleRate / 6 // ~166ms analysis frames for balanced accuracy & low-end speed
        val notes = mutableListOf<MusicalNoteEvent>()
        val energyEnvelope = mutableListOf<Float>()
        val chordHistogram = mutableListOf<String>()
        val pcCounts = IntArray(12)
        var percussiveFrames = 0

        var pos = 0
        while (pos + windowSize < samples.size && notes.size < 360) {
            val frame = FloatArray(windowSize)
            System.arraycopy(samples, pos, frame, 0, windowSize)
            val result = AudioDspMath.analyzeFrame(frame, sampleRate)
            energyEnvelope.add(result.rms)
            if (result.percussiveEnergy > 0.35f) percussiveFrames++

            val timeMs = (pos * 1000L) / sampleRate
            if (result.detectedMidis.isNotEmpty()) {
                val sorted = result.detectedMidis.sorted()
                sorted.forEach { m -> pcCounts[((m % 12) + 12) % 12]++ }

                val lowest = sorted.first()
                val highest = sorted.last()

                // Assign musical roles based on frequency register
                sorted.forEach { midi ->
                    val role = when {
                        midi < 52 && midi == lowest -> "BASS"
                        midi == highest && midi >= 60 -> "MELODY"
                        else -> "CHORD"
                    }
                    val hand = if (midi < 60) "LEFT" else "RIGHT"
                    notes.add(
                        MusicalNoteEvent(
                            id = "n_${timeMs}_$midi",
                            midi = midi,
                            startMs = timeMs,
                            durationMs = 340L,
                            hand = hand,
                            role = role,
                            confidence = result.confidence
                        )
                    )
                }

                if (sorted.size >= 2) {
                    val ch = NoteUtils.identifyChord(result.detectedMidis, NoteNotation.INTERNATIONAL)
                    if (!ch.startsWith("Nota") && chordHistogram.lastOrNull() != ch) {
                        chordHistogram.add(ch)
                    }
                }
            }
            pos += hopSize
        }

        // Estimate BPM via onset autocorrelation on energyEnvelope (6 frames/sec)
        val estimatedBpm = estimateBpm(energyEnvelope, framesPerSec = 6f)
        val rootPc = pcCounts.indices.maxByOrNull { pcCounts[it] } ?: 0
        val keyGuess = "${NoteUtils.noteName(rootPc + 60, NoteNotation.BOTH)} Mayor (estimado)"

        val highConf = notes.count { it.confidence >= 0.68f }
        val estConf = notes.size - highConf
        val confidenceText = "$highConf notas confirmadas · $estConf estimaciones espectrales"

        val cleanTitle = displayName.substringBeforeLast(".").ifBlank { "Canción Analizada" }
        val song = SongItem(
            id = "analyzed_${System.currentTimeMillis()}",
            title = cleanTitle,
            artist = "Análisis Espectral Local",
            category = SongCategory.ANALIZADA,
            instrument = targetInstrument,
            bpm = estimatedBpm,
            keySignature = keyGuess,
            difficulty = if (notes.size > 120) "Intermedio" else "Principiante",
            confidenceSummary = confidenceText,
            chords = chordHistogram.distinct().take(16),
            sections = listOf("Intro", "Desarrollo", "Clímax"),
            notes = notes,
            isLocalBuiltin = false
        )

        val rhythmSummary = if (percussiveFrames > energyEnvelope.size / 4) {
            "Pulso percusivo marcado (~$estimatedBpm BPM, compás 4/4)"
        } else {
            "Pulso melódico/armónico fluido (~$estimatedBpm BPM)"
        }

        val melodyCount = notes.count { it.role == "MELODY" }
        val bassCount = notes.count { it.role == "BASS" }
        val chordCount = notes.count { it.role == "CHORD" }
        val layersSummary = "Melodía: $melodyCount · Bajos: $bassCount · Armonía: $chordCount"

        return AnalysisResult(song, highConf, estConf, rhythmSummary, layersSummary)
    }

    private fun estimateBpm(envelope: List<Float>, framesPerSec: Float): Int {
        if (envelope.size < 12) return 96
        val onset = FloatArray(envelope.size)
        for (i in 1 until envelope.size) {
            onset[i] = max(0f, envelope[i] - envelope[i - 1])
        }
        var bestBpm = 96
        var bestCorr = -1.0
        for (bpm in 60..160 step 2) {
            val lag = ((60f / bpm) * framesPerSec).roundToInt().coerceAtLeast(1)
            var corr = 0.0
            for (i in 0 until onset.size - lag) {
                corr += onset[i] * onset[i + lag]
            }
            if (corr > bestCorr) {
                bestCorr = corr
                bestBpm = bpm
            }
        }
        return bestBpm
    }

    /**
     * Standard MIDI File (.mid) parser extracting exact notes, tracks, BPM, and chords with 1.0f confidence.
     */
    private fun parseMidiFile(bytes: ByteArray, displayName: String, targetInstrument: InstrumentType): AnalysisResult {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        if (bytes.size < 14 || String(bytes, 0, 4) != "MThd") {
            error("El archivo MIDI no tiene una cabecera MThd válida.")
        }
        bb.position(8)
        bb.short // format
        val numTracks = bb.short.toInt() and 0xFFFF
        val division = bb.short.toInt() and 0xFFFF
        val ticksPerQuarter = if ((division and 0x8000) == 0) division.coerceAtLeast(1) else 480

        var tempoMicrosPerQuarter = 500_000L // 120 BPM default
        val extracted = mutableListOf<MusicalNoteEvent>()

        for (t in 0 until numTracks) {
            if (bb.remaining() < 8) break
            val tag = ByteArray(4)
            bb.get(tag)
            val trackLen = bb.int
            val trackEnd = (bb.position() + trackLen).coerceAtMost(bytes.size)
            if (String(tag) != "MTrk") {
                bb.position(trackEnd)
                continue
            }

            var currentTick = 0L
            var runningStatus = 0
            val activeNotes = HashMap<Int, Pair<Long, Int>>() // (channel<<8)|note -> (startTick, velocity)

            while (bb.position() < trackEnd) {
                val delta = readVarLen(bb)
                currentTick += delta
                if (bb.position() >= trackEnd) break

                var status = bb.get().toInt() and 0xFF
                if (status < 0x80) {
                    bb.position(bb.position() - 1)
                    status = runningStatus
                } else if (status < 0xF0) {
                    runningStatus = status
                }

                when {
                    status == 0xFF -> {
                        if (bb.position() + 1 >= trackEnd) break
                        val metaType = bb.get().toInt() and 0xFF
                        val len = readVarLen(bb).toInt()
                        if (metaType == 0x51 && len == 3 && bb.position() + 3 <= trackEnd) {
                            val b0 = bb.get().toInt() and 0xFF
                            val b1 = bb.get().toInt() and 0xFF
                            val b2 = bb.get().toInt() and 0xFF
                            tempoMicrosPerQuarter = ((b0 shl 16) or (b1 shl 8) or b2).toLong().coerceAtLeast(100_000L)
                        } else {
                            bb.position((bb.position() + len).coerceAtMost(trackEnd))
                        }
                    }
                    status == 0xF0 || status == 0xF7 -> {
                        val len = readVarLen(bb).toInt()
                        bb.position((bb.position() + len).coerceAtMost(trackEnd))
                    }
                    (status and 0xF0) == 0x90 -> {
                        if (bb.position() + 2 > trackEnd) break
                        val ch = status and 0x0F
                        val note = bb.get().toInt() and 0x7F
                        val vel = bb.get().toInt() and 0x7F
                        val key = (ch shl 8) or note
                        if (vel > 0) {
                            activeNotes[key] = currentTick to vel
                        } else {
                            activeNotes.remove(key)?.let { (startTick, _) ->
                                addMidiNote(extracted, ch, note, startTick, currentTick, ticksPerQuarter, tempoMicrosPerQuarter)
                            }
                        }
                    }
                    (status and 0xF0) == 0x80 -> {
                        if (bb.position() + 2 > trackEnd) break
                        val ch = status and 0x0F
                        val note = bb.get().toInt() and 0x7F
                        bb.get()
                        val key = (ch shl 8) or note
                        activeNotes.remove(key)?.let { (startTick, _) ->
                            addMidiNote(extracted, ch, note, startTick, currentTick, ticksPerQuarter, tempoMicrosPerQuarter)
                        }
                    }
                    (status and 0xF0) == 0xC0 || (status and 0xF0) == 0xD0 -> {
                        if (bb.position() < trackEnd) bb.get()
                    }
                    else -> {
                        if (bb.position() + 2 <= trackEnd) { bb.get(); bb.get() }
                    }
                }
            }
            bb.position(trackEnd)
        }

        val sortedNotes = extracted.sortedBy { it.startMs }.take(400)
        val bpm = (60_000_000L / tempoMicrosPerQuarter).toInt().coerceIn(40, 220)
        val cleanTitle = displayName.substringBeforeLast(".").ifBlank { "Archivo MIDI" }

        // Group simultaneous MIDI notes into chords
        val chords = sortedNotes.groupBy { it.startMs / 250L }.values
            .filter { it.size >= 2 }
            .map { group -> NoteUtils.identifyChord(group.map { it.midi }.toSet(), NoteNotation.INTERNATIONAL) }
            .filter { !it.startsWith("Nota") }
            .distinct()
            .take(16)

        val song = SongItem(
            id = "midi_${System.currentTimeMillis()}",
            title = cleanTitle,
            artist = "Transcripción MIDI Exacta",
            category = SongCategory.ANALIZADA,
            instrument = targetInstrument,
            bpm = bpm,
            keySignature = "Detectada del MIDI",
            confidenceSummary = "${sortedNotes.size} notas exactas (100% confianza MIDI)",
            chords = chords,
            sections = listOf("Inicio", "Parte A", "Parte B"),
            notes = sortedNotes,
            isLocalBuiltin = false
        )

        val melodyCount = sortedNotes.count { it.role == "MELODY" }
        val bassCount = sortedNotes.count { it.role == "BASS" }
        return AnalysisResult(
            song = song,
            highConfidenceCount = sortedNotes.size,
            estimatedCount = 0,
            rhythmPatternSummary = "Tempo MIDI exacto: $bpm BPM",
            separatedLayersSummary = "Melodía: $melodyCount · Bajos: $bassCount · Total: ${sortedNotes.size}"
        )
    }

    private fun addMidiNote(
        out: MutableList<MusicalNoteEvent>,
        channel: Int,
        midi: Int,
        startTick: Long,
        endTick: Long,
        tpq: Int,
        tempoMicros: Long
    ) {
        if (channel == 9) return // Skip GM drum channel 10 for pitched transcription
        val usPerTick = tempoMicros.toDouble() / tpq
        val startMs = ((startTick * usPerTick) / 1000.0).toLong()
        val durMs = (((endTick - startTick).coerceAtLeast(1) * usPerTick) / 1000.0).toLong().coerceIn(120L, 4000L)
        val hand = if (midi < 60) "LEFT" else "RIGHT"
        val role = when {
            midi < 52 -> "BASS"
            midi >= 64 -> "MELODY"
            else -> "CHORD"
        }
        out.add(
            MusicalNoteEvent(
                id = "m_${startMs}_${midi}_${out.size}",
                midi = midi,
                startMs = startMs,
                durationMs = durMs,
                hand = hand,
                role = role,
                confidence = 1.0f
            )
        )
    }

    private fun readVarLen(bb: ByteBuffer): Long {
        var value = 0L
        for (i in 0 until 4) {
            if (!bb.hasRemaining()) break
            val b = bb.get().toInt() and 0xFF
            value = (value shl 7) or (b and 0x7F).toLong()
            if ((b and 0x80) == 0) break
        }
        return value
    }
}
