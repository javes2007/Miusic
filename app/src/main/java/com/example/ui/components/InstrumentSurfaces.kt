package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.InstrumentType
import com.example.domain.NoteNotation
import com.example.domain.NoteUtils
import com.example.ui.theme.NoteColorDo
import com.example.ui.theme.NoteColorFa
import com.example.ui.theme.NoteColorLa
import com.example.ui.theme.NoteColorMi
import com.example.ui.theme.NoteColorRe
import com.example.ui.theme.NoteColorSi
import com.example.ui.theme.NoteColorSol
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageCoral
import com.example.ui.theme.StageTeal

/**
 * Interactive 4-string Electric Bass fretboard (E1-A1-D2-G2) with scale & groove highlight.
 */
@Composable
fun BassFretboardSurface(
    notation: NoteNotation,
    activeMidis: Set<Int>,
    onPlayNote: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = listOf("G" to 43, "D" to 38, "A" to 33, "E" to 28) // Standard 4-string bass
    var lastNoteLabel by remember { mutableStateOf("Toca cualquier traste del mástil") }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Mástil de Bajo Eléctrico (4 Cuerdas · $lastNoteLabel)",
            style = MaterialTheme.typography.titleMedium,
            color = StageTeal
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                strings.forEach { (strName, openMidi) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strName,
                            modifier = Modifier.width(22.dp),
                            fontWeight = FontWeight.Bold,
                            color = StageAmber
                        )
                        for (fret in 0..7) {
                            val midi = openMidi + fret
                            val highlighted = midi in activeMidis
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (highlighted) StageTeal
                                        else if (fret == 0) MaterialTheme.colorScheme.surfaceContainerHigh
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .border(
                                        1.dp,
                                        if (highlighted) Color.White else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .testTag("bass_fret_${openMidi}_$fret")
                                    .clickable {
                                        lastNoteLabel = NoteUtils.noteName(midi, notation, includeOctave = true)
                                        onPlayNote(midi)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = NoteUtils.noteName(midi, notation),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (highlighted) Color.Black else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive 6-string Guitar chord & plucking board with popular chords & rasgueo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuitarChordSurface(
    notation: NoteNotation,
    onPlayChord: (List<Int>) -> Unit,
    onPlayNote: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val chords = remember {
        listOf(
            "DO Mayor (C)" to listOf(48, 52, 55, 60, 64),
            "SOL Mayor (G)" to listOf(43, 47, 50, 55, 59, 67),
            "LA Menor (Am)" to listOf(45, 52, 57, 60, 64),
            "FA Mayor (F)" to listOf(41, 48, 53, 57, 60),
            "RE Mayor (D)" to listOf(50, 57, 62, 66),
            "MI Menor (Em)" to listOf(40, 47, 52, 55, 59, 64)
        )
    }
    var selectedChord by remember { mutableStateOf(chords.first()) }
    val strings = listOf("e" to 64, "B" to 59, "G" to 55, "D" to 50, "A" to 45, "E" to 40)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Acordes y Rasgueo de Guitarra", style = MaterialTheme.typography.titleMedium, color = StageAmber)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chords.forEach { chord ->
                val isSel = chord.first == selectedChord.first
                Button(
                    onClick = {
                        selectedChord = chord
                        onPlayChord(chord.second)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSel) StageAmber else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (isSel) Color.Black else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(chord.first, fontWeight = FontWeight.Bold)
                }
            }
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Punteo por cuerda (toca una cuerda o desliza)", style = MaterialTheme.typography.bodyMedium)
                strings.forEach { (name, openMidi) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(name, modifier = Modifier.width(20.dp), fontWeight = FontWeight.Bold, color = StageTeal)
                        for (fret in 0..5) {
                            val midi = openMidi + fret
                            val inSelected = midi in selectedChord.second
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (inSelected) StageAmber.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .clickable { onPlayNote(midi) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(NoteUtils.noteName(midi, notation), fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive Accordion button layout (Stradella bass/chords + melodic treble buttons).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccordionSurface(
    notation: NoteNotation,
    onPlayChord: (List<Int>) -> Unit,
    onPlayNote: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val bassButtons = listOf(
        "DO Bajo" to listOf(48),
        "DO Mayor" to listOf(60, 64, 67),
        "FA Bajo" to listOf(41),
        "FA Mayor" to listOf(53, 57, 60),
        "SOL Bajo" to listOf(43),
        "SOL7" to listOf(55, 59, 62, 65)
    )
    val trebleButtons = (60..76).filter { !NoteUtils.isBlackKey(it) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Bajos y Acordes Stradella (Mano Izquierda)", style = MaterialTheme.typography.titleMedium, color = StageAmber)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            bassButtons.forEach { (label, midis) ->
                Box(
                    modifier = Modifier
                        .size(width = 104.dp, height = 56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.5.dp, StageAmber, RoundedCornerShape(28.dp))
                        .clickable { onPlayChord(midis) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        }
        Text("Botones de Melodía (Mano Derecha)", style = MaterialTheme.typography.titleMedium, color = StageTeal)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            trebleButtons.forEachIndexed { idx, midi ->
                val color = listOf(NoteColorDo, NoteColorRe, NoteColorMi, NoteColorFa, NoteColorSol, NoteColorLa, NoteColorSi)[idx % 7]
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.25f))
                        .border(2.dp, color, CircleShape)
                        .clickable { onPlayNote(midi) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(NoteUtils.noteName(midi, notation), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}

/**
 * Interactive Drum Kit Pads with real synthesized kick, snare, hats, crash, and toms.
 */
@Composable
fun DrumsPadSurface(
    onHitDrum: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pads = listOf(
        Triple(49, "Crash", StageCoral),
        Triple(46, "Hi-Hat Abierto", StageAmber),
        Triple(42, "Hi-Hat Cerrado", StageAmber),
        Triple(50, "Tom Agudo", StageTeal),
        Triple(47, "Tom Medio", StageTeal),
        Triple(45, "Tom Grave", NoteColorSol),
        Triple(38, "Caja / Redoblante", NoteColorMi),
        Triple(36, "Bombo", NoteColorFa)
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Set de Batería Interactivo", style = MaterialTheme.typography.titleMedium, color = StageAmber)
        pads.chunked(2).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (midi, label, color) ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(84.dp)
                            .border(1.5.dp, color, RoundedCornerShape(18.dp))
                            .testTag("drum_pad_$midi")
                            .clickable { onHitDrum(midi) }
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.Center) {
                            Text(label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive Congas & Percussion surface with Open, Slap/Seco, and Bass hits.
 */
@Composable
fun CongasSurface(
    onHitConga: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pads = listOf(
        Triple(60, "Quinto\nGolpe Abierto", NoteColorDo),
        Triple(61, "Quinto\nGolpe Seco", NoteColorRe),
        Triple(62, "Conga\nAbierta", StageTeal),
        Triple(63, "Conga\nSlap", StageCoral),
        Triple(64, "Tumbadora\nGolpe Grave", NoteColorFa)
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Congas y Percusión Latina", style = MaterialTheme.typography.titleMedium, color = StageTeal)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pads.take(3).forEach { (midi, label, color) ->
                CongaDrumCircle(midi, label, color, onHitConga, Modifier.weight(1f))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pads.drop(3).forEach { (midi, label, color) ->
                CongaDrumCircle(midi, label, color, onHitConga, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CongaDrumCircle(
    midi: Int,
    label: String,
    color: Color,
    onHit: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.22f)),
        shape = CircleShape,
        modifier = modifier
            .height(110.dp)
            .border(2.dp, color, CircleShape)
            .testTag("conga_pad_$midi")
            .clickable { onHit(midi) }
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
        }
    }
}
