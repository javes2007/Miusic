package com.example.domain

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

enum class InstrumentType(
    val displayName: String,
    val subtitle: String,
    val minMidi: Int,
    val maxMidi: Int
) {
    PIANO("Piano y Teclado", "Teclas, melodías, acordes y lectura", 36, 84),
    BASS("Bajo Eléctrico", "Cuerdas, trastes, líneas y groove", 28, 55),
    GUITAR("Guitarra", "Acordes, punteos, escalas y rasgueo", 40, 76),
    ACCORDION("Acordeón", "Botones, bajos, fuelles y melodía", 48, 84),
    DRUMS("Batería", "Bombo, caja, platillos y ritmos", 35, 51),
    CONGAS("Congas y Percusión", "Abierto, seco, bajo y tumbadoras", 55, 67)
}

enum class NoteNotation(val label: String) {
    LATINO("DO RE MI"),
    INTERNATIONAL("C D E"),
    BOTH("Ambos (DO / C)")
}

enum class HandMode(val label: String) {
    RIGHT("Mano Derecha"),
    LEFT("Mano Izquierda"),
    BOTH("Ambas Manos")
}

enum class SongPart(val label: String) {
    MELODY("Melodía principal"),
    ARPEGGIO("Punteo"),
    CHORDS("Acordes"),
    BASS("Bajos"),
    FIGURES("Figuras y acompañamiento"),
    RIGHT_HAND("Mano derecha"),
    LEFT_HAND("Mano izquierda"),
    FULL_SONG("Canción completa")
}

enum class SongCategory(val label: String) {
    ACADEMIA("Academia"),
    CRISTIANA("Música Cristiana"),
    ANALIZADA("Analizada"),
    PERSONAL("Repertorio Propio")
}

data class MusicalNoteEvent(
    val id: String = "",
    val midi: Int = 60,
    val startMs: Long = 0L,
    val durationMs: Long = 500L,
    val hand: String = "RIGHT", // RIGHT, LEFT, BASS, PERCUSSION
    val role: String = "MELODY", // MELODY, ARPEGGIO, CHORD, BASS, FIGURE, RHYTHM
    val confidence: Float = 1.0f,
    val labelOverride: String? = null
)

data class SongItem(
    val id: String = "",
    val title: String = "",
    val artist: String = "",
    val category: SongCategory = SongCategory.ACADEMIA,
    val instrument: InstrumentType = InstrumentType.PIANO,
    val bpm: Int = 90,
    val keySignature: String = "C Mayor",
    val difficulty: String = "Principiante",
    val unlockLevel: Int = 1,
    val confidenceSummary: String = "Partitura verificada",
    val chords: List<String> = emptyList(),
    val sections: List<String> = listOf("Intro", "Estrofa", "Coro"),
    val notes: List<MusicalNoteEvent> = emptyList(),
    val bestScore: Int = 0,
    val isLocalBuiltin: Boolean = false
)

data class RealTimeDetectionState(
    val isListening: Boolean = false,
    val detectedMidis: Set<Int> = emptySet(),
    val primaryMidi: Int? = null,
    val primaryFrequencyHz: Float = 0f,
    val primaryOctave: Int = 4,
    val detectedNoteName: String = "--",
    val identifiedChord: String = "--",
    val identifiedBass: String = "--",
    val registerLabel: String = "--", // Grave, Media, Aguda
    val confidence: Float = 0f,
    val stability: Float = 0f,
    val musicalFigure: String = "Silencio",
    val spectrumBands: List<Float> = List(32) { 0f },
    val audioInputDeviceName: String = "Micrófono del dispositivo",
    val errorMessage: String? = null
)

object NoteUtils {
    private val latinoNames = arrayOf("DO", "DO#", "RE", "RE#", "MI", "FA", "FA#", "SOL", "SOL#", "LA", "LA#", "SI")
    private val intlNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun midiToFrequency(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    fun frequencyToMidiDouble(freqHz: Double): Double = 69.0 + 12.0 * (ln(freqHz / 440.0) / ln(2.0))

    fun frequencyToMidi(freqHz: Double): Int = frequencyToMidiDouble(freqHz).roundToInt().coerceIn(21, 108)

    fun midiToOctave(midi: Int): Int = (midi / 12) - 1

    fun noteName(midi: Int, notation: NoteNotation, includeOctave: Boolean = false): String {
        val pc = ((midi % 12) + 12) % 12
        val oct = midiToOctave(midi)
        val base = when (notation) {
            NoteNotation.LATINO -> latinoNames[pc]
            NoteNotation.INTERNATIONAL -> intlNames[pc]
            NoteNotation.BOTH -> "${latinoNames[pc]}/${intlNames[pc]}"
        }
        return if (includeOctave) "$base$oct" else base
    }

    fun isBlackKey(midi: Int): Boolean {
        val pc = ((midi % 12) + 12) % 12
        return pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10
    }

    fun registerOf(midi: Int): String = when {
        midi < 48 -> "Grave (Bajos)"
        midi < 72 -> "Media (Armonía)"
        else -> "Aguda (Melodía)"
    }

    fun durationToFigure(durationMs: Long, bpm: Int): String {
        if (durationMs <= 0L) return "Silencio"
        val beatMs = 60_000f / bpm.coerceIn(40, 220)
        val beats = durationMs / beatMs
        return when {
            beats >= 3.2f -> "Redonda"
            beats >= 1.6f -> "Blanca"
            beats >= 0.75f -> "Negra"
            beats >= 0.35f -> "Corchea"
            else -> "Semicorchea"
        }
    }

    fun identifyBassNote(midis: Set<Int>, notation: NoteNotation): String {
        val lowest = midis.minOrNull() ?: return "--"
        return if (lowest <= 59) noteName(lowest, notation, includeOctave = true) else "--"
    }

    /**
     * Identifies triads, 7th chords, sus chords, power chords, and slash bass chords
     * from any set of simultaneously active MIDI notes.
     */
    fun identifyChord(midis: Set<Int>, notation: NoteNotation): String {
        if (midis.isEmpty()) return "--"
        if (midis.size == 1) {
            val m = midis.first()
            return "Nota ${noteName(m, notation, includeOctave = true)}"
        }
        val sorted = midis.sorted()
        val lowestMidi = sorted.first()
        val bassPc = ((lowestMidi % 12) + 12) % 12
        val pitchClasses = sorted.map { ((it % 12) + 12) % 12 }.distinct()
        if (pitchClasses.size == 1) {
            return "Octava ${noteName(lowestMidi, notation, includeOctave = false)}"
        }
        if (pitchClasses.size == 2) {
            val interval = (pitchClasses[1] - pitchClasses[0] + 12) % 12
            if (interval == 7) {
                return "${noteName(sorted.first(), notation)}5 (Quinta)"
            }
            return "${noteName(sorted.first(), notation)} + ${noteName(sorted[1], notation)}"
        }

        val templates = listOf(
            listOf(0, 4, 7) to "Mayor",
            listOf(0, 3, 7) to "Menor",
            listOf(0, 4, 7, 11) to "Maj7",
            listOf(0, 4, 7, 10) to "7",
            listOf(0, 3, 7, 10) to "m7",
            listOf(0, 5, 7) to "sus4",
            listOf(0, 2, 7) to "sus2",
            listOf(0, 3, 6) to "Disminuido",
            listOf(0, 4, 8) to "Aumentado",
            listOf(0, 4, 7, 9) to "6"
        )

        var bestLabel: String? = null
        var bestScore = -1
        for (root in pitchClasses) {
            val normalized = pitchClasses.map { (it - root + 12) % 12 }.toSet()
            for ((pattern, suffix) in templates) {
                val matches = pattern.count { it in normalized }
                val extra = (normalized - pattern.toSet()).size
                val score = matches * 3 - extra
                if (matches >= 3 && score > bestScore) {
                    bestScore = score
                    val rootName = noteName(root + 60, notation)
                    val slash = if (bassPc != root && lowestMidi < 60) {
                        " / ${noteName(bassPc + 48, notation)}"
                    } else ""
                    bestLabel = "$rootName $suffix$slash"
                }
            }
        }
        return bestLabel ?: sorted.take(4).joinToString(" - ") { noteName(it, notation) }
    }

    fun buildChordMidis(rootMidi: Int, quality: String): List<Int> = when (quality) {
        "Mayor" -> listOf(rootMidi, rootMidi + 4, rootMidi + 7)
        "Menor" -> listOf(rootMidi, rootMidi + 3, rootMidi + 7)
        "7" -> listOf(rootMidi, rootMidi + 4, rootMidi + 7, rootMidi + 10)
        "Maj7" -> listOf(rootMidi, rootMidi + 4, rootMidi + 7, rootMidi + 11)
        "m7" -> listOf(rootMidi, rootMidi + 3, rootMidi + 7, rootMidi + 10)
        "sus4" -> listOf(rootMidi, rootMidi + 5, rootMidi + 7)
        "sus2" -> listOf(rootMidi, rootMidi + 2, rootMidi + 7)
        else -> listOf(rootMidi, rootMidi + 4, rootMidi + 7)
    }

    fun drumPadName(midi: Int): String = when (midi) {
        36 -> "Bombo"
        38 -> "Caja"
        42 -> "Hi-Hat Cerrado"
        46 -> "Hi-Hat Abierto"
        49 -> "Crash"
        45 -> "Tom Grave"
        47 -> "Tom Medio"
        50 -> "Tom Agudo"
        else -> "Percusión"
    }

    fun congaPadName(midi: Int): String = when (midi) {
        60 -> "Quinto Agudo (Abierto)"
        61 -> "Quinto Seco (Tapado)"
        62 -> "Conga Abierta"
        63 -> "Conga Slap"
        64 -> "Tumbadora Grave"
        else -> "Conga"
    }
}
