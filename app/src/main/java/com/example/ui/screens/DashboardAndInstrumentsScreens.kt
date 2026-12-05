package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyChallengeDoc
import com.example.data.UserProfileDoc
import com.example.domain.InstrumentType
import com.example.domain.NoteNotation
import com.example.domain.NoteUtils
import com.example.ui.DataUiState
import com.example.ui.Routes
import com.example.ui.components.AccordionSurface
import com.example.ui.components.BassFretboardSurface
import com.example.ui.components.CongasSurface
import com.example.ui.components.DrumsPadSurface
import com.example.ui.components.GuitarChordSurface
import com.example.ui.components.InteractivePianoKeyboard
import com.example.ui.theme.NoteColorFa
import com.example.ui.theme.NoteColorSol
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageCoral
import com.example.ui.theme.StageTeal

@Composable
fun DashboardScreen(
    profileState: DataUiState<UserProfileDoc?>,
    challengesState: DataUiState<List<DailyChallengeDoc>>,
    selectedInstrument: InstrumentType,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? DataUiState.Success)?.data
    val challenges = (challengesState as? DataUiState.Success)?.data ?: emptyList()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable { onNavigate(Routes.REAL_INSTRUMENT) }
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = "Panel principal Armonía",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(listOf(Color(0xE60D0B1A), Color(0x440D0B1A))))
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Hola, ${profile?.displayName ?: "Músico"}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Instrumento activo: ${selectedInstrument.displayName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StageAmber
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatBadge("Nivel ${profile?.level ?: 1}", StageAmber)
                    StatBadge("${profile?.xp ?: 0} XP", StageTeal)
                    StatBadge("Racha ${profile?.streakDays ?: 1}d", StageCoral)
                }
            }
        }

        // Daily Progress Bar
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val todayMin = (profile?.todayMinutes ?: 0L).toInt()
            val goalMin = (profile?.dailyGoalMinutes ?: 15L).toInt().coerceAtLeast(1)
            val progress = (todayMin.toFloat() / goalMin).coerceIn(0f, 1f)
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Meta diaria de práctica", style = MaterialTheme.typography.titleMedium)
                    Text("$todayMin / $goalMin min", style = MaterialTheme.typography.labelMedium, color = StageTeal)
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = StageTeal,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }
        }

        Text("Modos Principales", style = MaterialTheme.typography.titleLarge)

        // 2x2 Primary Mode Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardTile(
                title = "Instrumento Real",
                subtitle = "Micrófono polifónico",
                icon = Icons.Rounded.Mic,
                accent = StageTeal,
                tag = "nav_real_mic",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.REAL_INSTRUMENT) }
            )
            DashboardTile(
                title = "Piano Virtual",
                subtitle = "Táctil + Teclado PC",
                icon = Icons.Rounded.Piano,
                accent = StageAmber,
                tag = "nav_virtual_piano",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.VIRTUAL_PIANO) }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardTile(
                title = "Notas Descendentes",
                subtitle = "Aprende sin instrumento",
                icon = Icons.Rounded.PlayArrow,
                accent = StageCoral,
                tag = "nav_falling_notes",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.FALLING_NOTES) }
            )
            DashboardTile(
                title = "Analizar Canción",
                subtitle = "MP3, WAV, M4A, MIDI",
                icon = Icons.Rounded.GraphicEq,
                accent = NoteColorFa,
                tag = "nav_analyzer",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.SONG_ANALYZER) }
            )
        }

        Text("Academia, Repertorio y Tutor", style = MaterialTheme.typography.titleLarge)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardTile(
                title = "Acordes y Bajos",
                subtitle = "Punteos y armonía",
                icon = Icons.Rounded.School,
                accent = NoteColorSol,
                tag = "nav_chords_bass",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.CHORDS_BASS) }
            )
            DashboardTile(
                title = "Música Cristiana",
                subtitle = "Alabanza y adoración",
                icon = Icons.Rounded.Church,
                accent = StageAmber,
                tag = "nav_christian",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.CHRISTIAN_MUSIC) }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardTile(
                title = "Asistente IA",
                subtitle = "Profesor Armonía",
                icon = Icons.Rounded.AutoAwesome,
                accent = StageTeal,
                tag = "nav_ai_tutor",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.AI_TUTOR) }
            )
            DashboardTile(
                title = "Editor de Notas",
                subtitle = "Crea y edita partituras",
                icon = Icons.Rounded.EditNote,
                accent = StageCoral,
                tag = "nav_note_editor",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.NOTE_EDITOR) }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardTile(
                title = "6 Instrumentos",
                subtitle = "Bajo, Guitarra, Batería...",
                icon = Icons.Rounded.LibraryMusic,
                accent = StageAmber,
                tag = "nav_instruments",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.INSTRUMENTS) }
            )
            DashboardTile(
                title = "Retos y Logros",
                subtitle = "${challenges.count { it.completed }}/${challenges.size} hoy",
                icon = Icons.Rounded.EmojiEvents,
                accent = StageTeal,
                tag = "nav_challenges",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(Routes.CHALLENGES) }
            )
        }
        DashboardTile(
            title = "Estadísticas y Progreso",
            subtitle = "Historial de prácticas, precisión y medallas",
            icon = Icons.Rounded.BarChart,
            accent = NoteColorSol,
            tag = "nav_stats",
            modifier = Modifier.fillMaxWidth(),
            onClick = { onNavigate(Routes.STATS) }
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StatBadge(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.22f))
            .border(1.dp, color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DashboardTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .heightIn(min = 96.dp)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
fun InstrumentsHubScreen(
    selectedInstrument: InstrumentType,
    notation: NoteNotation,
    onSelectInstrument: (InstrumentType) -> Unit,
    onPlayNote: (Int, InstrumentType) -> Unit,
    onPlayChord: (List<Int>, InstrumentType) -> Unit,
    onOpenMicMode: () -> Unit,
    onOpenFallingNotes: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeMidis by remember { mutableStateOf(emptySet<Int>()) }
    var lastPlayed by remember { mutableStateOf("Toca el instrumento para escuchar") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Selecciona tu Instrumento", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Cada instrumento incluye su propia interfaz, sonidos sintetizados reales, ejercicios y detección acústica.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InstrumentType.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { inst ->
                            val isSel = inst == selectedInstrument
                            FilterChip(
                                selected = isSel,
                                onClick = { onSelectInstrument(inst) },
                                label = { Text(inst.displayName) },
                                leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(selectedInstrument.displayName, style = MaterialTheme.typography.titleLarge, color = StageAmber)
                Text(selectedInstrument.subtitle, style = MaterialTheme.typography.bodyMedium)
                Text(lastPlayed, style = MaterialTheme.typography.labelMedium, color = StageTeal)
            }
        }

        when (selectedInstrument) {
            InstrumentType.PIANO -> {
                InteractivePianoKeyboard(
                    startOctave = 4,
                    octaveCount = 2,
                    activePressedMidis = activeMidis,
                    notation = notation,
                    onNoteDown = { m ->
                        activeMidis = activeMidis + m
                        lastPlayed = "Nota: ${NoteUtils.noteName(m, notation, true)}"
                        onPlayNote(m, InstrumentType.PIANO)
                    },
                    onNoteUp = { m -> activeMidis = activeMidis - m },
                    modifier = Modifier.height(190.dp)
                )
            }
            InstrumentType.BASS -> {
                BassFretboardSurface(
                    notation = notation,
                    activeMidis = activeMidis,
                    onPlayNote = { m ->
                        activeMidis = setOf(m)
                        lastPlayed = "Bajo: ${NoteUtils.noteName(m, notation, true)}"
                        onPlayNote(m, InstrumentType.BASS)
                    }
                )
            }
            InstrumentType.GUITAR -> {
                GuitarChordSurface(
                    notation = notation,
                    onPlayChord = { midis ->
                        lastPlayed = "Acorde: ${NoteUtils.identifyChord(midis.toSet(), notation)}"
                        onPlayChord(midis, InstrumentType.GUITAR)
                    },
                    onPlayNote = { m ->
                        lastPlayed = "Cuerda: ${NoteUtils.noteName(m, notation, true)}"
                        onPlayNote(m, InstrumentType.GUITAR)
                    }
                )
            }
            InstrumentType.ACCORDION -> {
                AccordionSurface(
                    notation = notation,
                    onPlayChord = { midis ->
                        lastPlayed = "Acordeón Stradella: ${NoteUtils.identifyChord(midis.toSet(), notation)}"
                        onPlayChord(midis, InstrumentType.ACCORDION)
                    },
                    onPlayNote = { m ->
                        lastPlayed = "Botón: ${NoteUtils.noteName(m, notation, true)}"
                        onPlayNote(m, InstrumentType.ACCORDION)
                    }
                )
            }
            InstrumentType.DRUMS -> {
                DrumsPadSurface(onHitDrum = { m ->
                    lastPlayed = "Golpe: ${NoteUtils.drumPadName(m)}"
                    onPlayNote(m, InstrumentType.DRUMS)
                })
            }
            InstrumentType.CONGAS -> {
                CongasSurface(onHitConga = { m ->
                    lastPlayed = "Percusión: ${NoteUtils.congaPadName(m)}"
                    onPlayNote(m, InstrumentType.CONGAS)
                })
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onOpenMicMode,
                colors = ButtonDefaults.buttonColors(containerColor = StageTeal, contentColor = Color.Black),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Modo Micrófono")
            }
            Button(
                onClick = onOpenFallingNotes,
                colors = ButtonDefaults.buttonColors(containerColor = StageAmber, contentColor = Color.Black),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Practicar Notas")
            }
        }
    }
}
