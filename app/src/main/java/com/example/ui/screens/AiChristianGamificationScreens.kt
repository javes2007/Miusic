package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ai.GeneratedExercise
import com.example.data.DailyChallengeDoc
import com.example.data.PracticeSessionDoc
import com.example.data.UserProfileDoc
import com.example.data.UserSettings
import com.example.domain.InstrumentType
import com.example.domain.MusicalNoteEvent
import com.example.domain.NoteNotation
import com.example.domain.SongCategory
import com.example.domain.SongItem
import com.example.ui.AiChatMessage
import com.example.ui.DataUiState
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageCoral
import com.example.ui.theme.StageTeal
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiTutorScreen(
    messages: List<AiChatMessage>,
    isBusy: Boolean,
    generatedExercise: GeneratedExercise?,
    onSendQuestion: (String) -> Unit,
    onGenerateExercise: (String) -> Unit,
    onLaunchGeneratedExercise: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val quickQuestions = remember {
        listOf(
            "¿Qué acorde estoy tocando?",
            "¿Cómo hago el acompañamiento?",
            "¿Qué notas van en la mano izquierda?",
            "¿Cómo mejorar mi ritmo?",
            "¿Por qué suena mal este acorde?"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Asistente Musical IA", style = MaterialTheme.typography.headlineMedium)
                Text("Profesor Armonía · Impulsado por Gemini", style = MaterialTheme.typography.bodyMedium, color = StageTeal)
            }
            Button(
                onClick = { onGenerateExercise("Acordes mayores y bajos en piano para principiantes") },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = StageAmber, contentColor = Color.Black),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Crear Ejercicio")
            }
        }

        if (generatedExercise != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = StageTeal.copy(alpha = 0.14f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StageTeal, RoundedCornerShape(16.dp))
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ejercicio listo: ${generatedExercise.title}", style = MaterialTheme.typography.titleMedium, color = StageTeal)
                        Text(generatedExercise.explanation, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    }
                    Button(
                        onClick = onLaunchGeneratedExercise,
                        colors = ButtonDefaults.buttonColors(containerColor = StageTeal, contentColor = Color.Black)
                    ) {
                        Text("Practicar")
                    }
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            quickQuestions.forEach { q ->
                FilterChip(
                    selected = false,
                    onClick = { onSendQuestion(q) },
                    label = { Text(q, fontSize = 11.sp) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (msg.isUser) StageAmber.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.surfaceContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (msg.isUser) "Tú" else "Profesor Armonía",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.isUser) StageAmber else StageTeal
                            )
                            Spacer(Modifier.height(4.dp))
                            if (msg.isStreaming && msg.text.isBlank()) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text(msg.text, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Pregunta sobre acordes, ritmo o canciones...") },
                modifier = Modifier.weight(1f).testTag("ai_input_field"),
                maxLines = 3
            )
            IconButton(
                onClick = {
                    val q = inputText
                    inputText = ""
                    onSendQuestion(q)
                },
                enabled = !isBusy && inputText.isNotBlank(),
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StageAmber)
                    .testTag("ai_send_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar", tint = Color.Black)
            }
        }
    }
}

@Composable
fun ChristianMusicScreen(
    allSongs: List<SongItem>,
    onPracticeSong: (SongItem) -> Unit,
    onEditSong: (SongItem) -> Unit,
    onCreateChristianSong: (SongItem) -> Unit,
    onDeleteSong: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val christianSongs = remember(allSongs) {
        allSongs.filter { it.category == SongCategory.CRISTIANA }
    }
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(22.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_christian_worship),
                contentDescription = "Música Cristiana",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD0D0B1A))))
            )
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Text("Música Cristiana y Adoración", style = MaterialTheme.typography.headlineSmall, color = StageAmber)
                Text("Practica melodías, acompañamientos, acordes y bajos por secciones", style = MaterialTheme.typography.bodyMedium, color = Color.White)
            }
        }

        Button(
            onClick = { showCreateDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = StageTeal, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("add_christian_song_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Incorporar Canción Cristiana Propia")
        }

        christianSongs.forEach { song ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(song.title, style = MaterialTheme.typography.titleMedium, color = StageAmber)
                            Text("${song.artist} · ${song.keySignature} · ${song.bpm} BPM", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!song.isLocalBuiltin) {
                            IconButton(onClick = { onDeleteSong(song.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = StageCoral)
                            }
                        }
                    }
                    if (song.chords.isNotEmpty()) {
                        Text("Acordes: ${song.chords.joinToString(" · ")}", style = MaterialTheme.typography.labelMedium, color = StageTeal)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onPracticeSong(song) },
                            colors = ButtonDefaults.buttonColors(containerColor = StageAmber, contentColor = Color.Black),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Practicar")
                        }
                        OutlinedButton(
                            onClick = { onEditSong(song) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Ver Secciones / Editar")
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newKey by remember { mutableStateOf("C Mayor") }
        var newChords by remember { mutableStateOf("C, G, Am, F") }
        var newBpm by remember { mutableStateOf("74") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Nueva Canción Cristiana") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Nombre del canto") }, singleLine = true)
                    OutlinedTextField(value = newKey, onValueChange = { newKey = it }, label = { Text("Tonalidad") }, singleLine = true)
                    OutlinedTextField(value = newChords, onValueChange = { newChords = it }, label = { Text("Acordes (separados por coma)") }, singleLine = true)
                    OutlinedTextField(value = newBpm, onValueChange = { newBpm = it.filter { c -> c.isDigit() } }, label = { Text("Tempo (BPM)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val chordsList = newChords.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    val bpmInt = newBpm.toIntOrNull()?.coerceIn(40, 200) ?: 74
                    val generatedNotes = listOf(60, 64, 67, 65, 64, 62, 60).mapIndexed { idx, midi ->
                        MusicalNoteEvent(id = "chr_$idx", midi = midi, startMs = 600L + idx * 700L, durationMs = 600L, hand = "RIGHT", role = "MELODY")
                    } + listOf(48, 43, 45, 41).mapIndexed { idx, midi ->
                        MusicalNoteEvent(id = "chrb_$idx", midi = midi, startMs = 600L + idx * 1400L, durationMs = 1200L, hand = "LEFT", role = "BASS")
                    }
                    onCreateChristianSong(
                        SongItem(
                            title = newTitle.ifBlank { "Canto de Adoración" },
                            artist = "Repertorio Propio",
                            category = SongCategory.CRISTIANA,
                            instrument = InstrumentType.PIANO,
                            bpm = bpmInt,
                            keySignature = newKey.ifBlank { "C Mayor" },
                            confidenceSummary = "Repertorio cristiano guardado",
                            chords = chordsList,
                            notes = generatedNotes
                        )
                    )
                    showCreateDialog = false
                }) {
                    Text("Guardar Canto")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChallengesScreen(
    profileState: DataUiState<UserProfileDoc?>,
    challengesState: DataUiState<List<DailyChallengeDoc>>,
    allSongs: List<SongItem>,
    onPracticeSong: (SongItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? DataUiState.Success)?.data
    val challenges = (challengesState as? DataUiState.Success)?.data ?: emptyList()
    val level = (profile?.level ?: 1L).toInt()
    val xp = (profile?.xp ?: 0L).toInt()
    val xpIntoLevel = xp % 250
    val badges = profile?.badges ?: listOf("Inicio en Armonía")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Retos, Niveles y Medallas", style = MaterialTheme.typography.headlineMedium)

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Nivel $level", style = MaterialTheme.typography.headlineSmall, color = StageAmber)
                    Text("$xp XP Total", style = MaterialTheme.typography.titleMedium, color = StageTeal)
                }
                LinearProgressIndicator(
                    progress = { (xpIntoLevel / 250f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = StageAmber
                )
                Text("Faltan ${250 - xpIntoLevel} XP para el Nivel ${level + 1}", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Text("Retos Diarios", style = MaterialTheme.typography.titleLarge)
        challenges.forEach { ch ->
            val pct = (ch.currentCount.toFloat() / ch.targetCount.coerceAtLeast(1L)).coerceIn(0f, 1f)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(ch.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (ch.completed) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Completado", tint = StageTeal)
                        } else {
                            Text("+${ch.xpReward} XP", style = MaterialTheme.typography.labelMedium, color = StageAmber)
                        }
                    }
                    LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(6.dp), color = StageTeal)
                    Text("${ch.currentCount} / ${ch.targetCount}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Text("Medallas Desbloqueadas", style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            badges.forEach { badge ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = StageAmber.copy(alpha = 0.16f)),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = StageAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(badge, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        Text("Canciones Desbloqueables", style = MaterialTheme.typography.titleLarge)
        allSongs.take(6).forEach { song ->
            val unlocked = level >= song.unlockLevel
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().clickable(enabled = unlocked) { onPracticeSong(song) }
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(song.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (unlocked) "Desbloqueada · ${song.difficulty}" else "Requiere Nivel ${song.unlockLevel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (unlocked) StageTeal else StageCoral
                        )
                    }
                    Icon(
                        if (unlocked) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (unlocked) StageAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun StatsScreen(
    profileState: DataUiState<UserProfileDoc?>,
    sessionsState: DataUiState<List<PracticeSessionDoc>>,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? DataUiState.Success)?.data
    val sessions = (sessionsState as? DataUiState.Success)?.data ?: emptyList()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Estadísticas y Progreso", style = MaterialTheme.typography.headlineMedium)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryStatCard("Notas Acertadas", "${profile?.totalNotesHit ?: 0}", StageAmber, Modifier.weight(1f))
            SummaryStatCard("Mejor Precisión", "${"%.1f".format(profile?.bestAccuracy ?: 0.0)}%", StageTeal, Modifier.weight(1f))
            SummaryStatCard("Sesiones", "${sessions.size}", StageCoral, Modifier.weight(1f))
        }

        if (sessions.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tendencia de Precisión (Últimas sesiones)", style = MaterialTheme.typography.titleMedium)
                    Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                        val recent = sessions.take(10).reversed()
                        val barW = size.width / recent.size.coerceAtLeast(1)
                        recent.forEachIndexed { idx, s ->
                            val h = ((s.accuracy / 100.0).toFloat() * size.height).coerceIn(8f, size.height)
                            drawRoundRect(
                                color = if (s.accuracy >= 80.0) StageTeal else StageAmber,
                                topLeft = Offset(idx * barW + 6f, size.height - h),
                                size = Size((barW - 12f).coerceAtLeast(6f), h),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                    }
                }
            }
        }

        Text("Historial de Prácticas", style = MaterialTheme.typography.titleLarge)
        if (sessions.isEmpty()) {
            Text(
                "Aún no hay prácticas registradas. Completa una sesión en Notas Descendentes, Piano Virtual o Instrumento Real.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            sessions.forEach { sess ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sess.songTitle, style = MaterialTheme.typography.titleMedium)
                            Text("${sess.mode} · ${"%.0f".format(sess.accuracy)}% precisión · +${sess.xpEarned} XP", style = MaterialTheme.typography.bodyMedium, color = StageTeal)
                        }
                        Text("${sess.score} pts", style = MaterialTheme.typography.titleMedium, color = StageAmber)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ProfileSettingsScreen(
    profileState: DataUiState<UserProfileDoc?>,
    settings: UserSettings,
    onSetDarkMode: (Boolean) -> Unit,
    onSetNotation: (NoteNotation) -> Unit,
    onUpdateKeyMap: (String, String) -> Unit,
    onUpdateProfileGoal: (String, Int) -> Unit,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val profile = (profileState as? DataUiState.Success)?.data
    val user = Firebase.auth.currentUser

    var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: user?.displayName ?: "Músico") }
    var goalMinutes by remember(profile?.dailyGoalMinutes) { mutableIntStateOf((profile?.dailyGoalMinutes ?: 15L).toInt()) }
    var whiteKeys by remember(settings.whiteKeysMap) { mutableStateOf(settings.whiteKeysMap) }
    var blackKeys by remember(settings.blackKeysMap) { mutableStateOf(settings.blackKeysMap) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Perfil y Configuración", style = MaterialTheme.typography.headlineMedium)

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(user?.email ?: "Cuenta Google conectada", style = MaterialTheme.typography.labelMedium, color = StageTeal)
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nombre en la academia") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Meta diaria: $goalMinutes minutos", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = goalMinutes.toFloat(),
                    onValueChange = { goalMinutes = it.toInt() },
                    valueRange = 5f..90f
                )
                Button(
                    onClick = { onUpdateProfileGoal(nameInput, goalMinutes) },
                    colors = ButtonDefaults.buttonColors(containerColor = StageAmber, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Guardar Perfil y Meta")
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Modo Oscuro", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = settings.darkMode, onCheckedChange = onSetDarkMode)
                }
                Text("Notación musical predeterminada", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NoteNotation.entries.forEach { not ->
                        FilterChip(
                            selected = settings.notation == not,
                            onClick = { onSetNotation(not) },
                            label = { Text(not.label) }
                        )
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Teclado físico (Computador)", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = whiteKeys,
                    onValueChange = { whiteKeys = it },
                    label = { Text("Teclas blancas (ej. ASDFGHJKLÑ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = blackKeys,
                    onValueChange = { blackKeys = it },
                    label = { Text("Teclas negras (ej. WETYUIO)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onUpdateKeyMap(whiteKeys, blackKeys) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Guardar Distribución")
                }
            }
        }

        OutlinedButton(
            onClick = {
                signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("sign_out_button")
        ) {
            Icon(Icons.Rounded.Logout, contentDescription = null, tint = StageCoral)
            Spacer(Modifier.width(8.dp))
            Text("Cerrar Sesión", color = StageCoral)
        }
    }
}
