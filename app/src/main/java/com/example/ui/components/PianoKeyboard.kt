package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.NoteNotation
import com.example.domain.NoteUtils
import com.example.ui.theme.PitchColors
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageTeal

/**
 * Interactive realistic virtual piano keyboard supporting:
 * - Multi-octave white & black keys with 3D shading and glow on press/detection
 * - DO/RE/MI and C/D/E labels
 * - Optional finger numbers (1-5) for chord/bass lessons
 * - Two-hand split indicator
 * - Physical hardware keyboard support (ASDFGHJKLÑ + WETYUIO)
 */
@Composable
fun InteractivePianoKeyboard(
    startOctave: Int,
    octaveCount: Int,
    activePressedMidis: Set<Int>,
    highlightedMidis: Set<Int> = emptySet(),
    fingerLabels: Map<Int, String> = emptyMap(),
    notation: NoteNotation,
    whiteKeysMap: String = "ASDFGHJKLÑ",
    blackKeysMap: String = "WETYUIO",
    showKeyHints: Boolean = true,
    splitTwoHands: Boolean = false,
    onNoteDown: (Int) -> Unit,
    onNoteUp: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val startMidi = (startOctave + 1) * 12 // C of startOctave (e.g. Oct 4 -> 60)
    val totalSemitones = (octaveCount * 12).coerceIn(12, 36)
    val endMidi = startMidi + totalSemitones

    val whiteMidis = (startMidi until endMidi).filter { !NoteUtils.isBlackKey(it) }
    val blackMidisWithWhiteIndex = mutableListOf<Pair<Int, Int>>()
    var whiteIdx = -1
    for (m in startMidi until endMidi) {
        if (!NoteUtils.isBlackKey(m)) {
            whiteIdx++
        } else {
            blackMidisWithWhiteIndex.add(m to whiteIdx)
        }
    }

    // Build physical keyboard lookup table mapped from startMidi
    val keyCharToMidi = buildMap<Char, Int> {
        whiteKeysMap.uppercase().forEachIndexed { idx, ch ->
            if (idx < whiteMidis.size) put(ch, whiteMidis[idx])
        }
        val blackSemis = listOf(1, 3, 6, 8, 10, 13, 15)
        blackKeysMap.uppercase().forEachIndexed { idx, ch ->
            if (idx < blackSemis.size) {
                val m = startMidi + blackSemis[idx]
                if (m < endMidi) put(ch, m)
            }
        }
    }
    val midiToKeyChar = keyCharToMidi.entries.associate { (k, v) -> v to k.toString() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { keyEvent ->
                val ch = keyEvent.utf16CodePoint.toChar().uppercaseChar()
                val mappedMidi = keyCharToMidi[ch]
                if (mappedMidi != null) {
                    when (keyEvent.type) {
                        KeyEventType.KeyDown -> {
                            onNoteDown(mappedMidi)
                            true
                        }
                        KeyEventType.KeyUp -> {
                            onNoteUp(mappedMidi)
                            true
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        val totalWhite = whiteMidis.size.coerceAtLeast(1)
        val whiteKeyWidth = maxWidth / totalWhite
        val blackKeyWidth = whiteKeyWidth * 0.62f
        val blackKeyHeight = maxHeight * 0.58f

        // White Keys Layer
        Row(modifier = Modifier.fillMaxSize()) {
            whiteMidis.forEach { midi ->
                val isPressed = midi in activePressedMidis
                val isHighlighted = midi in highlightedMidis
                val pitchColor = PitchColors[((midi % 12) + 12) % 12]
                val isLeftHandZone = splitTwoHands && midi < 60

                val bgBrush = when {
                    isPressed -> Brush.verticalGradient(listOf(pitchColor.copy(alpha = 0.88f), pitchColor))
                    isHighlighted -> Brush.verticalGradient(listOf(StageTeal.copy(alpha = 0.35f), StageTeal.copy(alpha = 0.65f)))
                    isLeftHandZone -> Brush.verticalGradient(listOf(Color(0xFFF3F0FF), Color(0xFFE0D9FF)))
                    else -> Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEBE7E0)))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 1.dp)
                        .shadow(if (isPressed) 1.dp else 4.dp, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                        .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                        .background(bgBrush)
                        .border(
                            width = if (isPressed || isHighlighted) 1.5.dp else 0.7.dp,
                            color = if (isPressed) pitchColor else if (isHighlighted) StageTeal else Color(0xFF33304A),
                            shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
                        )
                        .testTag("piano_key_$midi")
                        .pointerInput(midi) {
                            detectTapGestures(
                                onPress = {
                                    onNoteDown(midi)
                                    tryAwaitRelease()
                                    onNoteUp(midi)
                                }
                            )
                        },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(bottom = 6.dp, start = 1.dp, end = 1.dp)
                    ) {
                        fingerLabels[midi]?.let { finger ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(StageAmber)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = finger,
                                    color = Color(0xFF1A1200),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                        }

                        if (showKeyHints) {
                            midiToKeyChar[midi]?.let { hint ->
                                Text(
                                    text = hint,
                                    color = if (isPressed) Color.White else Color(0xFF7A7399),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        val shortName = when (notation) {
                            NoteNotation.LATINO -> NoteUtils.noteName(midi, NoteNotation.LATINO)
                            NoteNotation.INTERNATIONAL -> NoteUtils.noteName(midi, NoteNotation.INTERNATIONAL)
                            NoteNotation.BOTH -> "${NoteUtils.noteName(midi, NoteNotation.LATINO)}\n${NoteUtils.noteName(midi, NoteNotation.INTERNATIONAL)}"
                        }
                        Text(
                            text = shortName,
                            color = if (isPressed) Color.White else Color(0xFF1F1C33),
                            fontSize = if (totalWhite > 14) 8.sp else 10.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Black Keys Overlay Layer
        blackMidisWithWhiteIndex.forEach { (midi, leftWhiteIndex) ->
            val isPressed = midi in activePressedMidis
            val isHighlighted = midi in highlightedMidis
            val pitchColor = PitchColors[((midi % 12) + 12) % 12]
            val xOffset = whiteKeyWidth * (leftWhiteIndex + 1) - (blackKeyWidth / 2f)

            val blackBrush = when {
                isPressed -> Brush.verticalGradient(listOf(pitchColor, pitchColor.copy(alpha = 0.8f)))
                isHighlighted -> Brush.verticalGradient(listOf(StageTeal, Color(0xFF0F766E)))
                else -> Brush.verticalGradient(listOf(Color(0xFF2B2742), Color(0xFF110F1D)))
            }

            Box(
                modifier = Modifier
                    .offset(x = xOffset)
                    .width(blackKeyWidth)
                    .height(blackKeyHeight)
                    .shadow(6.dp, RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                    .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                    .background(blackBrush)
                    .border(
                        width = if (isPressed || isHighlighted) 1.5.dp else 0.6.dp,
                        color = if (isPressed) Color.White else if (isHighlighted) StageTeal else Color(0xFF4F4973),
                        shape = RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)
                    )
                    .testTag("piano_key_$midi")
                    .pointerInput(midi) {
                        detectTapGestures(
                            onPress = {
                                onNoteDown(midi)
                                tryAwaitRelease()
                                onNoteUp(midi)
                            }
                        )
                    },
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 5.dp)
                ) {
                    fingerLabels[midi]?.let { finger ->
                        Text(
                            text = finger,
                            color = StageAmber,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (showKeyHints) {
                        midiToKeyChar[midi]?.let { hint ->
                            Text(
                                text = hint,
                                color = Color(0xFFAAA3CC),
                                fontSize = 8.sp
                            )
                        }
                    }
                    Text(
                        text = NoteUtils.noteName(midi, NoteNotation.INTERNATIONAL),
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
