package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSynthEngine
import com.example.data.UserSettings
import com.example.domain.HandMode
import com.example.domain.InstrumentType
import com.example.domain.MusicalNoteEvent
import com.example.domain.NoteUtils
import com.example.domain.SongCategory
import com.example.domain.SongItem
import com.example.ui.components.InteractivePianoKeyboard
import com.example.ui.theme.PitchColors
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageCoral
import com.example.ui.theme.StageTeal
import kotlin.math.abs
import kotlin.math.roundToInt

enum class FallingPracticeMode(val label: String) {
    LENTO("Modo Lento"),
    PRACTICA("Modo Práctica"),
    EVALUACION("Modo Evaluación")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FallingNotesScreen(
    activeSong: SongItem,
    allSongs: List<SongItem>,
    settings: UserSettings,
    synthEngine: AudioSynthEngine,
    onSelectSong: (SongItem) -> Unit,
    onRecordSession: (String, String, Int, Float, Int, Int, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var handMode by remember { mutableStateOf(HandMode.BOTH) }
    var practiceMode by remember { mutableStateOf(FallingPracticeMode.PRACTICA) }
    var speedMultiplier by remember { mutableFloatStateOf(1.0f) }
    var loopSection by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var songMenuOpen by remember { mutableStateOf(false) }

    var songTimeMs by remember { mutableLongStateOf(0L) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var maxStreak by remember { mutableIntStateOf(0) }
    var hits by remember { mutableIntStateOf(0) }
    var misses by remember { mutableIntStateOf(0) }
    var pressedMidis by remember { mutableStateOf(emptySet<Int>()) }
    var hitNoteIds by remember { mutableStateOf(emptySet<String>()) }
    var missedNoteIds by remember { mutableStateOf(emptySet<String>()) }

    val startOctave = if (handMode == HandMode.LEFT) 3 else 3
    val octaveCount = 2
    val minVisibleMidi = (startOctave + 1) * 12 // C3=48
    val maxVisibleMidi = minVisibleMidi + octaveCount * 12 - 1 // B4=71

    val filteredNotes = remember(activeSong, handMode) {
        activeSong.notes.filter { note ->
            when (handMode) {
                HandMode.RIGHT -> note.hand == "RIGHT" || note.midi >= 60
                HandMode.LEFT -> note.hand == "LEFT" || note.midi < 60
                HandMode.BOTH -> true
            }
        }.map { note ->
            // Fit any out-of-range octave smoothly into the 2-octave lane view
            var m = note.midi
            while (m < minVisibleMidi) m += 12
            while (m > maxVisibleMidi) m -= 12
            note.copy(midi = m)
        }.sortedBy { it.startMs }
    }

    val totalSongDurationMs = remember(filteredNotes) {
        (filteredNotes.maxOfOrNull { it.startMs + it.durationMs } ?: 4000L) + 1500L
    }

    fun resetRun() {
        isPlaying = false
        songTimeMs = 0L
        score = 0
        streak = 0
        maxStreak = 0
        hits = 0
        misses = 0
        hitNoteIds = emptySet()
        missedNoteIds = emptySet()
    }

    // Effective speed
    val effectiveSpeed = if (practiceMode == FallingPracticeMode.LENTO) 0.6f else speedMultiplier

    LaunchedEffect(isPlaying, effectiveSpeed, loopSection, totalSongDurationMs) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (isPlaying) {
            val nowNanos = withFrameNanos { it }
            val dtMs = ((nowNanos - lastNanos) / 1_000_000L).coerceIn(0L, 60L)
            lastNanos = nowNanos
            songTimeMs += (dtMs * effectiveSpeed).roundToInt()

            // Count missed notes that passed hit window (> +260ms past startMs without being hit)
            val newlyMissed = filteredNotes.filter {
                it.id !in hitNoteIds && it.id !in missedNoteIds && songTimeMs > it.startMs + 280L
            }
            if (newlyMissed.isNotEmpty()) {
                missedNoteIds = missedNoteIds + newlyMissed.map { it.id }
                if (practiceMode == FallingPracticeMode.PRACTICA) {
                    // Gently play reference tone in practice mode
                    newlyMissed.forEach { synthEngine.playNote(it.midi, 260L, InstrumentType.PIANO, 0.35f) }
                }
                misses += newlyMissed.size
                streak = 0
            }

            if (songTimeMs >= totalSongDurationMs) {
                if (loopSection) {
                    songTimeMs = 0L
                    hitNoteIds = emptySet()
                    missedNoteIds = emptySet()
                } else {
                    isPlaying = false
                    val total = (hits + misses).coerceAtLeast(1)
                    val acc = (hits * 100f) / total
                    onRecordSession(
                        activeSong.title,
                        "NOTAS_DESCENDENTES",
                        score,
                        acc,
                        maxStreak,
                        hits,
                        misses,
                        (totalSongDurationMs / 1000L).toInt()
                    )
                }
            }
        }
    }

    fun handleKeyDown(midi: Int) {
        pressedMidis = pressedMidis + midi
        synthEngine.noteOn(midi, InstrumentType.PIANO)
        if (!isPlaying) return

        val candidate = filteredNotes.firstOrNull { note ->
            note.midi == midi &&
                note.id !in hitNoteIds &&
                abs(note.startMs - songTimeMs) <= 320L
        }
        if (candidate != null) {
            hitNoteIds = hitNoteIds + candidate.id
            hits++
            streak++
            if (streak > maxStreak) maxStreak = streak
            val timingBonus = if (abs(candidate.startMs - songTimeMs) <= 120L) 100 else 65
            score += timingBonus + (streak * 5)
        } else if (practiceMode == FallingPracticeMode.EVALUACION) {
            misses++
            streak = 0
        }
    }

    val totalAttempts = (hits + misses).coerceAtLeast(1)
    val accuracyPct = (hits * 100f) / totalAttempts

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top HUD: Song picker + Score / Accuracy / Streak
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { songMenuOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(activeSong.title, maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                        DropdownMenu(expanded = songMenuOpen, onDismissRequest = { songMenuOpen = false }) {
                            allSongs.forEach { song ->
                                DropdownMenuItem(
                                    text = { Text("${song.title} · ${song.bpm} BPM") },
                                    onClick = {
                                        onSelectSong(song)
                                        songMenuOpen = false
                                        resetRun()
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { isPlaying = !isPlaying },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isPlaying) StageCoral else StageTeal)
                                .testTag("falling_play_pause")
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Iniciar",
                                tint = Color.Black
                            )
                        }
                        IconButton(
                            onClick = { resetRun() },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = "Reiniciar")
                        }
                    }
                }

                // Metrics strip
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Puntos: $score", style = MaterialTheme.typography.labelMedium, color = StageAmber)
                    Text("Precisión: ${"%.0f".format(accuracyPct)}%", style = MaterialTheme.typography.labelMedium, color = StageTeal)
                    Text("Racha: $streak", style = MaterialTheme.typography.labelMedium, color = StageCoral)
                    Text("✓$hits / ✗$misses", style = MaterialTheme.typography.labelMedium)
                }

                // Controls strip: mode + hand + loop + speed
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FallingPracticeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = practiceMode == mode,
                            onClick = { practiceMode = mode },
                            label = { Text(mode.label, fontSize = 11.sp) }
                        )
                    }
                    HandMode.entries.forEach { h ->
                        FilterChip(
                            selected = handMode == h,
                            onClick = { handMode = h },
                            label = { Text(h.label, fontSize = 11.sp) }
                        )
                    }
                    FilterChip(
                        selected = loopSection,
                        onClick = { loopSection = !loopSection },
                        leadingIcon = { Icon(Icons.Rounded.Loop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Repetir", fontSize = 11.sp) }
                    )
                    listOf(0.5f, 0.75f, 1.0f, 1.25f).forEach { spd ->
                        FilterChip(
                            selected = speedMultiplier == spd && practiceMode != FallingPracticeMode.LENTO,
                            onClick = {
                                if (practiceMode == FallingPracticeMode.LENTO) practiceMode = FallingPracticeMode.PRACTICA
                                speedMultiplier = spd
                            },
                            label = { Text("${spd}x", fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // Falling Note Waterfall Canvas
        val whiteMidis = remember(minVisibleMidi, maxVisibleMidi) {
            (minVisibleMidi..maxVisibleMidi).filter { !NoteUtils.isBlackKey(it) }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0A0816))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val laneCount = whiteMidis.size.coerceAtLeast(1)
                val laneWidth = size.width / laneCount
                val hitLineY = size.height - 14f
                val lookAheadMs = 2400f

                // Draw vertical lane dividers
                for (i in 1 until laneCount) {
                    val x = i * laneWidth
                    drawLine(
                        color = Color(0xFF231E3D),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                }

                // Hit target zone glow
                drawRect(
                    color = StageTeal.copy(alpha = 0.16f),
                    topLeft = Offset(0f, hitLineY - 22f),
                    size = Size(size.width, 36f)
                )
                drawLine(
                    color = StageTeal,
                    start = Offset(0f, hitLineY),
                    end = Offset(size.width, hitLineY),
                    strokeWidth = 4f
                )

                // Draw falling note bars
                filteredNotes.forEach { note ->
                    val dtStart = note.startMs - songTimeMs
                    val dtEnd = (note.startMs + note.durationMs) - songTimeMs
                    if (dtStart <= lookAheadMs && dtEnd >= -200f) {
                        val bottomY = hitLineY - (dtStart / lookAheadMs) * hitLineY
                        val topY = hitLineY - (dtEnd / lookAheadMs) * hitLineY
                        val barH = (bottomY - topY).coerceAtLeast(22f)

                        val isBlack = NoteUtils.isBlackKey(note.midi)
                        val whiteIdx = if (!isBlack) {
                            whiteMidis.indexOf(note.midi).coerceAtLeast(0)
                        } else {
                            whiteMidis.indexOf(note.midi - 1).coerceAtLeast(0)
                        }
                        val barX = if (!isBlack) whiteIdx * laneWidth + 3f else (whiteIdx + 0.68f) * laneWidth
                        val barW = if (!isBlack) (laneWidth - 6f) else (laneWidth * 0.62f)

                        val color = when {
                            note.id in hitNoteIds -> StageTeal
                            note.id in missedNoteIds -> Color(0xFF4B4563)
                            else -> PitchColors[((note.midi % 12) + 12) % 12]
                        }

                        drawRoundRect(
                            color = color,
                            topLeft = Offset(barX, bottomY - barH),
                            size = Size(barW.coerceAtLeast(8f), barH),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }
            }

            // Upcoming next note hint badge
            val nextNote = filteredNotes.firstOrNull { it.id !in hitNoteIds && it.startMs >= songTimeMs - 200L }
            if (nextNote != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xBB16132B))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Siguiente: ${NoteUtils.noteName(nextNote.midi, settings.notation, true)} (${if (nextNote.hand == "LEFT") "Izq" else "Der"})",
                        color = StageAmber,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Playable bottom piano aligned with falling lanes
        InteractivePianoKeyboard(
            startOctave = startOctave,
            octaveCount = octaveCount,
            activePressedMidis = pressedMidis,
            highlightedMidis = filteredNotes
                .filter { abs(it.startMs - songTimeMs) <= 220L && it.id !in hitNoteIds }
                .map { it.midi }
                .toSet(),
            notation = settings.notation,
            whiteKeysMap = settings.whiteKeysMap,
            blackKeysMap = settings.blackKeysMap,
            splitTwoHands = handMode == HandMode.BOTH,
            onNoteDown = { handleKeyDown(it) },
            onNoteUp = { midi ->
                pressedMidis = pressedMidis - midi
                synthEngine.noteOff(midi, InstrumentType.PIANO)
            },
            modifier = Modifier.height(170.dp)
        )
    }
}

@Composable
fun NoteEditorScreen(
    activeSong: SongItem,
    settings: UserSettings,
    synthEngine: AudioSynthEngine,
    isPlayingPreview: Boolean,
    onTogglePreview: (List<MusicalNoteEvent>, Float) -> Unit,
    onSaveSong: (SongItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var title by remember(activeSong.id) { mutableStateOf(activeSong.title) }
    var bpm by remember(activeSong.id) { mutableIntStateOf(activeSong.bpm) }
    var keySignature by remember(activeSong.id) { mutableStateOf(activeSong.keySignature) }
    var notes by remember(activeSong.id) { mutableStateOf(activeSong.notes.sortedBy { it.startMs }) }

    var newMidi by remember { mutableIntStateOf(60) }
    var newHand by remember { mutableStateOf("RIGHT") }
    var newRole by remember { mutableStateOf("MELODY") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Editor y Visualizador de Notas", style = MaterialTheme.typography.headlineMedium)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Título") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = keySignature,
                onValueChange = { keySignature = it },
                label = { Text("Tonalidad") },
                singleLine = true,
                modifier = Modifier.width(120.dp)
            )
        }

        // Piano-roll Timeline Visualizer Canvas
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Línea de tiempo (${notes.size} notas · $bpm BPM)", style = MaterialTheme.typography.labelLarge, color = StageAmber)
                    Row {
                        IconButton(onClick = { onTogglePreview(notes, 0.8f) }) {
                            Icon(if (isPlayingPreview) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Reproducir")
                        }
                        IconButton(
                            onClick = {
                                val updated = activeSong.copy(
                                    title = title.ifBlank { "Mi Partitura" },
                                    bpm = bpm,
                                    keySignature = keySignature.ifBlank { "C Mayor" },
                                    category = if (activeSong.category == SongCategory.CRISTIANA) SongCategory.CRISTIANA else SongCategory.PERSONAL,
                                    notes = notes
                                )
                                onSaveSong(updated)
                            },
                            modifier = Modifier.testTag("editor_save_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "Guardar cambios", tint = StageTeal)
                        }
                    }
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(90.dp)) {
                    val maxT = (notes.maxOfOrNull { it.startMs + it.durationMs } ?: 4000L).coerceAtLeast(2000L).toFloat()
                    notes.forEach { n ->
                        val x = (n.startMs / maxT) * size.width
                        val w = ((n.durationMs / maxT) * size.width).coerceAtLeast(8f)
                        val normPitch = ((n.midi - 36).coerceIn(0, 48)) / 48f
                        val y = size.height - normPitch * (size.height - 14f) - 10f
                        drawRoundRect(
                            color = PitchColors[((n.midi % 12) + 12) % 12],
                            topLeft = Offset(x, y),
                            size = Size(w, 8f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }
        }

        // Quick Add Note Bar
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Agregar: ${NoteUtils.noteName(newMidi, settings.notation, true)}", fontWeight = FontWeight.Bold)
                    Row {
                        OutlinedButton(onClick = { newMidi = (newMidi - 1).coerceAtLeast(36); synthEngine.playNote(newMidi, 300L) }) { Text("-1") }
                        Spacer(Modifier.width(4.dp))
                        OutlinedButton(onClick = { newMidi = (newMidi + 1).coerceAtMost(84); synthEngine.playNote(newMidi, 300L) }) { Text("+1") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = newHand == "RIGHT", onClick = { newHand = "RIGHT" }, label = { Text("Derecha") })
                    FilterChip(selected = newHand == "LEFT", onClick = { newHand = "LEFT" }, label = { Text("Izquierda") })
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            val nextStart = (notes.maxOfOrNull { it.startMs + 500L } ?: 500L)
                            val item = MusicalNoteEvent(
                                id = "ed_${System.nanoTime()}",
                                midi = newMidi,
                                startMs = nextStart,
                                durationMs = 500L,
                                hand = newHand,
                                role = if (newHand == "LEFT") "BASS" else newRole,
                                confidence = 1.0f
                            )
                            notes = (notes + item).sortedBy { it.startMs }
                            synthEngine.playNote(newMidi, 350L)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StageAmber, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Añadir")
                    }
                }
            }
        }

        // Editable Note List
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(notes, key = { idx, n -> "${n.id}_$idx" }) { idx, note ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable { synthEngine.playNote(note.midi, 350L) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = NoteUtils.noteName(note.midi, settings.notation, true),
                            style = MaterialTheme.typography.titleMedium,
                            color = PitchColors[((note.midi % 12) + 12) % 12],
                            modifier = Modifier.width(105.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${note.startMs / 1000f}s · ${NoteUtils.durationToFigure(note.durationMs, bpm)}", style = MaterialTheme.typography.bodyMedium)
                            Text("${if (note.hand == "LEFT") "Mano Izq" else "Mano Der"} · ${note.role}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            notes = notes.toMutableList().also { list -> list[idx] = note.copy(midi = (note.midi + 1).coerceAtMost(84)) }
                        }) { Text("+") }
                        IconButton(onClick = {
                            notes = notes.toMutableList().also { list -> list[idx] = note.copy(midi = (note.midi - 1).coerceAtLeast(36)) }
                        }) { Text("-") }
                        IconButton(onClick = {
                            notes = notes.filterIndexed { i, _ -> i != idx }
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar nota", tint = StageCoral)
                        }
                    }
                }
            }
        }
    }
}
