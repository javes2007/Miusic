package com.example

import com.example.audio.AudioDspMath
import com.example.domain.NoteNotation
import com.example.domain.NoteUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioDspTest {

    @Test
    fun `FFT detects 440Hz A4 sine wave accurately`() {
        val sampleRate = 44100
        val n = 4096
        val samples = FloatArray(n) { i ->
            (0.6 * sin(2.0 * PI * 440.0 * i / sampleRate)).toFloat()
        }
        val result = AudioDspMath.analyzeFrame(samples, sampleRate)
        assertTrue("Expected A4 (MIDI 69) in ${result.detectedMidis}", 69 in result.detectedMidis)
        assertTrue("Expected freq near 440Hz, got ${result.primaryFreqHz}", result.primaryFreqHz in 436f..444f)
    }

    @Test
    fun `Polyphonic FFT detects C major triad simultaneously`() {
        val sampleRate = 44100
        val n = 4096
        // C4=261.63Hz (MIDI 60), E4=329.63Hz (MIDI 64), G4=392.00Hz (MIDI 67)
        val freqs = listOf(261.63, 329.63, 392.00)
        val samples = FloatArray(n) { i ->
            freqs.sumOf { f -> 0.25 * sin(2.0 * PI * f * i / sampleRate) }.toFloat()
        }
        val result = AudioDspMath.analyzeFrame(samples, sampleRate)
        assertTrue("Expected C4 (60), got ${result.detectedMidis}", 60 in result.detectedMidis)
        assertTrue("Expected E4 (64), got ${result.detectedMidis}", 64 in result.detectedMidis)
        assertTrue("Expected G4 (67), got ${result.detectedMidis}", 67 in result.detectedMidis)
        val chord = NoteUtils.identifyChord(result.detectedMidis, NoteNotation.INTERNATIONAL)
        assertTrue("Expected C Mayor chord, got $chord", chord.startsWith("C Mayor"))
    }

    @Test
    fun `Chord identification recognizes minor, 7th, and slash bass chords`() {
        assertEquals("A Menor", NoteUtils.identifyChord(setOf(69, 72, 76), NoteNotation.INTERNATIONAL))
        assertEquals("G 7", NoteUtils.identifyChord(setOf(67, 71, 74, 77), NoteNotation.INTERNATIONAL))
        assertEquals("DO Mayor / SOL", NoteUtils.identifyChord(setOf(43, 60, 64, 67), NoteNotation.LATINO))
    }
}
