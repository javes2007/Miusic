package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSynthEngine
import com.example.data.UserSettings
import com.example.domain.InstrumentType
import com.example.domain.MusicalNoteEvent
import com.example.domain.NoteUtils
import com.example.domain.SongCategory
import com.example.domain.SongItem
import com.example.domain.SongPart
import com.example.ui.AnalyzerUiState
import com.example.ui.components.InteractivePianoKeyboard
import com.example.ui.theme.PitchColors
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageCoral
import com.example.ui.theme.StageTeal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongAnalyzerScreen(
    analyzerState: AnalyzerUiState,
    settings: UserSettings,
    isPlayingPreview: Boolean,
    filterPart: (List<MusicalNoteEvent>, SongPart) -> List<MusicalNoteEvent>,
    onAnalyzeUri: (Uri, String) -> Unit,
    onToggleSlowPreview: (List<MusicalNoteEvent>, Float) -> Unit,
    onPracticeInFallingNotes: (SongItem) -> Unit,
    onOpenEditor: (SongItem) -> Unit,
    onSaveSong: (SongItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedPart by remember { mutableStateOf(SongPart.FULL_SONG) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var displayName = "Cancion.mp3"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
            onAnalyzeUri(uri, displayName)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Analizar Canción", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Sube un archivo MP3, WAV, M4A, FLAC o MIDI de tu dispositivo. El motor local extraerá tempo, tonalidad, melodía, acordes, bajos y patrones rítmicos.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = {
                filePicker.launch(
                    arrayOf("audio/*", "audio/midi", "audio/x-midi", "application/octet-stream")
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = StageAmber, contentColor = Color.Black),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag("pick_audio_file_button")
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Seleccionar Audio o MIDI", style = MaterialTheme.typography.titleMedium)
        }

        when (analyzerState) {
            is AnalyzerUiState.Idle -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = StageTeal)
                            Spacer(Modifier.width(10.dp))
                            Text("Formatos compatibles", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("• MIDI (.mid): Extracción exacta de pistas, notas y tempo (100% confianza).", style = MaterialTheme.typography.bodyMedium)
                        Text("• WAV / MP3 / M4A / FLAC: Análisis espectral FFT + separación por banda de bajos, armonía y melodía.", style = MaterialTheme.typography.bodyMedium)
                        Text("• Distinción transparente entre notas confirmadas y estimaciones espectrales.", style = MaterialTheme.typography.bodyMedium, color = StageAmber)
                    }
                }
            }
            is AnalyzerUiState.Loading -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = StageTeal)
                        Column {
                            Text("Analizando ${analyzerState.fileName}...", style = MaterialTheme.typography.titleMedium)
                            Text("Extrayendo tempo, frecuencias fundamentales y acordes", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            is AnalyzerUiState.Error -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(analyzerState.message, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            is AnalyzerUiState.Success -> {
                val res = analyzerState.result
                val song = res.song
                val partNotes = remember(song, selectedPart) { filterPart(song.notes, selectedPart) }

                // Summary & Confidence Separation Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(song.title, style = MaterialTheme.typography.titleLarge, color = StageAmber)
                        Text("Tempo: ${song.bpm} BPM · Tonalidad: ${song.keySignature}", style = MaterialTheme.typography.labelLarge)
                        Text(res.rhythmPatternSummary, style = MaterialTheme.typography.bodyMedium)
                        Text(res.separatedLayersSummary, style = MaterialTheme.typography.bodyMedium, color = StageTeal)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConfidencePill("Confirmadas: ${res.highConfidenceCount}", StageTeal)
                            ConfidencePill("Estimaciones: ${res.estimatedCount}", StageCoral)
                        }
                        if (song.chords.isNotEmpty()) {
                            Text("Acordes: ${song.chords.joinToString(" → ")}", style = MaterialTheme.typography.labelMedium, color = StageAmber)
                        }
                    }
                }

                // Part Selector (8 requested parts!)
                Text("¿Qué parte quieres estudiar?", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SongPart.entries.forEach { part ->
                        FilterChip(
                            selected = selectedPart == part,
                            onClick = { selectedPart = part },
                            label = { Text(part.label, fontSize = 12.sp) }
                        )
                    }
                }

                // Musical Timeline Canvas
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0B0918)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Línea de tiempo · ${selectedPart.label} (${partNotes.size} eventos)", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                            val maxT = (partNotes.maxOfOrNull { it.startMs + it.durationMs } ?: 4000L).coerceAtLeast(2000L).toFloat()
                            partNotes.forEach { n ->
                                val x = (n.startMs / maxT) * size.width
                                val w = ((n.durationMs / maxT) * size.width).coerceAtLeast(6f)
                                val norm = ((n.midi - 36).coerceIn(0, 48)) / 48f
                                val y = size.height - norm * (size.height - 14f) - 10f
                                val baseCol = PitchColors[((n.midi % 12) + 12) % 12]
                                val col = if (n.confidence >= 0.68f) baseCol else baseCol.copy(alpha = 0.52f)
                                drawRoundRect(
                                    color = col,
                                    topLeft = Offset(x, y),
                                    size = Size(w, 8f),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                        Text(
                            text = partNotes.take(12).joinToString(" · ") {
                                val confMark = if (it.confidence >= 0.68f) "" else "~"
                                "$confMark${NoteUtils.noteName(it.midi, settings.notation, true)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = StageTeal
                        )
                    }
                }

                // Action Buttons: Slow Playback, Falling Notes, Editor, Save
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onToggleSlowPreview(partNotes, 0.65f) },
                        colors = ButtonDefaults.buttonColors(containerColor = StageTeal, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(if (isPlayingPreview) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPlayingPreview) "Detener" else "Oír Lento (0.65x)")
                    }
                    Button(
                        onClick = { onPracticeInFallingNotes(song) },
                        colors = ButtonDefaults.buttonColors(containerColor = StageAmber, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Practicar")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onOpenEditor(song) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Abrir en Editor")
                    }
                    OutlinedButton(
                        onClick = { onSaveSong(song.copy(category = SongCategory.ANALIZADA)) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Guardar")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfidencePill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

private data class TheoryLesson(
    val id: String,
    val title: String,
    val summary: String,
    val tip: String,
    val targetMidis: List<Int>,
    val fingerMap: Map<Int, String>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChordsAndBassScreen(
    settings: UserSettings,
    synthEngine: AudioSynthEngine,
    onPracticeSuccess: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lessons = remember {
        listOf(
            TheoryLesson(
                id = "melodia",
                title = "1. Cómo tocar melodías",
                summary = "Una melodía es la línea cantable principal, tocada nota por nota con la mano derecha.",
                tip = "Escala base de DO Mayor: DO(1) - RE(2) - MI(3) - FA(4) - SOL(5). Toca las teclas iluminadas.",
                targetMidis = listOf(60, 62, 64, 65, 67),
                fingerMap = mapOf(60 to "1", 62 to "2", 64 to "3", 65 to "4", 67 to "5")
            ),
            TheoryLesson(
                id = "punteo",
                title = "2. Cómo realizar punteos (Arpegios)",
                summary = "Un punteo descompone un acorde tocando sus notas de forma sucesiva en lugar de simultánea.",
                tip = "Punteo de DO Mayor: DO(1) → MI(2) → SOL(3) → DO agudo(5).",
                targetMidis = listOf(60, 64, 67, 72),
                fingerMap = mapOf(60 to "1", 64 to "2", 67 to "3", 72 to "5")
            ),
            TheoryLesson(
                id = "acordes_may_men",
                title = "3. Acordes Mayores y Menores",
                summary = "Acorde Mayor = Tónica + 4 semitonos + 3 semitonos. Acorde Menor = Tónica + 3 + 4 semitonos.",
                tip = "Prueba DO Mayor (DO-MI-SOL) vs LA Menor (LA-DO-MI) usando dedos 1-3-5.",
                targetMidis = listOf(60, 64, 67),
                fingerMap = mapOf(60 to "1", 64 to "3", 67 to "5")
            ),
            TheoryLesson(
                id = "dos_manos",
                title = "4. Acordes con ambas manos",
                summary = "La mano izquierda aporta profundidad con la nota raíz y quinta, mientras la derecha forma el acorde.",
                tip = "Izquierda: DO3(5) + SOL3(1). Derecha: DO4(1) + MI4(3) + SOL4(5).",
                targetMidis = listOf(48, 55, 60, 64, 67),
                fingerMap = mapOf(48 to "5", 55 to "1", 60 to "1", 64 to "3", 67 to "5")
            ),
            TheoryLesson(
                id = "bajos",
                title = "5. Cómo ejecutar bajos y combinarlos",
                summary = "El bajo marca la raíz armónica del acorde en el registro grave (octava 2 y 3).",
                tip = "Alterna bajo DO3(5) con acorde MI4-SOL4-DO5 en la mano derecha.",
                targetMidis = listOf(48, 64, 67, 72),
                fingerMap = mapOf(48 to "5", 64 to "1", 67 to "3", 72 to "5")
            ),
            TheoryLesson(
                id = "progresion",
                title = "6. Figuras y Progresiones Armónicas",
                summary = "Las progresiones conectan acordes en secuencia (como I–V–vi–IV: C - G - Am - F).",
                tip = "Toca el acorde SOL Mayor en inversión cercana: SI3(1) - RE4(2) - SOL4(5).",
                targetMidis = listOf(59, 62, 67),
                fingerMap = mapOf(59 to "1", 62 to "2", 67 to "5")
            )
        )
    }

    var selectedLesson by remember { mutableStateOf(lessons.first()) }
    var pressedMidis by remember { mutableStateOf(emptySet<Int>()) }
    var hitTargetMidis by remember { mutableStateOf(emptySet<Int>()) }
    var completedFeedback by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Punteo, Acordes y Bajos", style = MaterialTheme.typography.headlineMedium)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lessons.forEach { lesson ->
                FilterChip(
                    selected = lesson.id == selectedLesson.id,
                    onClick = {
                        selectedLesson = lesson
                        hitTargetMidis = emptySet()
                        completedFeedback = null
                    },
                    label = { Text(lesson.title.substringBefore("."), fontSize = 12.sp) }
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(selectedLesson.title, style = MaterialTheme.typography.titleLarge, color = StageAmber)
                Text(selectedLesson.summary, style = MaterialTheme.typography.bodyMedium)
                Text(selectedLesson.tip, style = MaterialTheme.typography.bodyMedium, color = StageTeal)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            synthEngine.playChord(selectedLesson.targetMidis, 900L, InstrumentType.PIANO)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StageTeal, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Escuchar Ejemplo")
                    }
                    OutlinedButton(
                        onClick = {
                            hitTargetMidis = emptySet()
                            completedFeedback = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Reiniciar Ejercicio")
                    }
                }

                if (completedFeedback != null) {
                    Text(completedFeedback!!, style = MaterialTheme.typography.labelLarge, color = StageAmber)
                }
            }
        }

        Text("Toca las teclas marcadas con su número de dedo (1 = Pulgar · 5 = Meñique):", style = MaterialTheme.typography.labelLarge)

        InteractivePianoKeyboard(
            startOctave = 3,
            octaveCount = 2,
            activePressedMidis = pressedMidis,
            highlightedMidis = selectedLesson.targetMidis.toSet() - hitTargetMidis,
            fingerLabels = selectedLesson.fingerMap,
            notation = settings.notation,
            whiteKeysMap = settings.whiteKeysMap,
            blackKeysMap = settings.blackKeysMap,
            splitTwoHands = true,
            onNoteDown = { midi ->
                pressedMidis = pressedMidis + midi
                synthEngine.noteOn(midi, InstrumentType.PIANO)
                if (midi in selectedLesson.targetMidis) {
                    hitTargetMidis = hitTargetMidis + midi
                    if (hitTargetMidis.containsAll(selectedLesson.targetMidis)) {
                        completedFeedback = "¡Excelente! Completaste ${selectedLesson.title}."
                        onPracticeSuccess(selectedLesson.title)
                    }
                }
            },
            onNoteUp = { midi ->
                pressedMidis = pressedMidis - midi
                synthEngine.noteOff(midi, InstrumentType.PIANO)
            },
            modifier = Modifier.height(210.dp)
        )
    }
}
