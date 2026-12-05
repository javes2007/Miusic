package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.audio.AudioSynthEngine
import com.example.audio.RealInstrumentListener
import com.example.data.UserSettings
import com.example.domain.InstrumentType
import com.example.domain.NoteNotation
import com.example.domain.NoteUtils
import com.example.domain.RealTimeDetectionState
import com.example.ui.components.InteractivePianoKeyboard
import com.example.ui.theme.StageAmber
import com.example.ui.theme.StageCoral
import com.example.ui.theme.StageTeal
import kotlin.math.roundToInt

@Composable
fun VirtualPianoScreen(
    settings: UserSettings,
    synthEngine: AudioSynthEngine,
    onVolumeChange: (Float) -> Unit,
    onOctaveChange: (Int) -> Unit,
    onTwoHandChange: (Boolean) -> Unit,
    onNotationChange: (NoteNotation) -> Unit,
    onSaveFreePractice: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var pressedMidis by remember { mutableStateOf(emptySet<Int>()) }
    var notesPlayedCount by remember { mutableIntStateOf(0) }

    val detectedNotesText = remember(pressedMidis, settings.notation) {
        if (pressedMidis.isEmpty()) "Toca una o varias teclas (o usa tu teclado físico)"
        else pressedMidis.sorted().joinToString(" · ") { NoteUtils.noteName(it, settings.notation, true) }
    }
    val detectedChordText = remember(pressedMidis, settings.notation) {
        NoteUtils.identifyChord(pressedMidis, settings.notation)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Note & Chord Readout
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Piano Virtual Interactivo", style = MaterialTheme.typography.titleLarge)
                    Text("Notas: $notesPlayedCount", style = MaterialTheme.typography.labelMedium, color = StageTeal)
                }
                Text(detectedChordText, style = MaterialTheme.typography.headlineSmall, color = StageAmber)
                Text(detectedNotesText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Controls Row: Octave, Volume, 1/2 Hands, Notation
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Octava: ${settings.baseOctave}", style = MaterialTheme.typography.labelLarge)
                        IconButton(
                            onClick = { onOctaveChange((settings.baseOctave - 1).coerceAtLeast(2)) },
                            modifier = Modifier.testTag("octave_down")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Bajar octava")
                        }
                        IconButton(
                            onClick = { onOctaveChange((settings.baseOctave + 1).coerceAtMost(6)) },
                            modifier = Modifier.testTag("octave_up")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Subir octava")
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (settings.twoHandMode) "2 Manos" else "1 Mano", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = settings.twoHandMode,
                            onCheckedChange = onTwoHandChange,
                            modifier = Modifier.testTag("two_hand_switch")
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Volumen", tint = StageAmber)
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = settings.volume,
                        onValueChange = onVolumeChange,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(settings.volume * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NoteNotation.entries.forEach { not ->
                        FilterChip(
                            selected = settings.notation == not,
                            onClick = { onNotationChange(not) },
                            label = { Text(not.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        // Realistic Interactive Piano Keyboard
        InteractivePianoKeyboard(
            startOctave = if (settings.twoHandMode) (settings.baseOctave - 1).coerceAtLeast(2) else settings.baseOctave,
            octaveCount = if (settings.twoHandMode) 2 else 1,
            activePressedMidis = pressedMidis,
            notation = settings.notation,
            whiteKeysMap = settings.whiteKeysMap,
            blackKeysMap = settings.blackKeysMap,
            splitTwoHands = settings.twoHandMode,
            onNoteDown = { midi ->
                if (midi !in pressedMidis) {
                    pressedMidis = pressedMidis + midi
                    notesPlayedCount++
                    synthEngine.noteOn(midi, InstrumentType.PIANO)
                }
            },
            onNoteUp = { midi ->
                pressedMidis = pressedMidis - midi
                synthEngine.noteOff(midi, InstrumentType.PIANO)
            },
            modifier = Modifier.height(240.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Teclado físico: ${settings.whiteKeysMap} · ${settings.blackKeysMap}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onSaveFreePractice(notesPlayedCount.coerceAtLeast(5)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_piano_session")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Guardar Sesión")
            }
        }
    }
}

@Composable
fun RealInstrumentScreen(
    detection: RealTimeDetectionState,
    settings: UserSettings,
    selectedInstrument: InstrumentType,
    micListener: RealInstrumentListener,
    onStartMic: (Int?) -> Unit,
    onStopMic: () -> Unit,
    onSaveSession: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var selectedDeviceId by remember { mutableStateOf<Int?>(null) }
    var deviceMenuExpanded by remember { mutableStateOf(false) }
    val availableInputs = remember(hasMicPermission) {
        if (hasMicPermission) micListener.getAvailableInputDevices() else emptyList()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) onStartMic(selectedDeviceId)
    }

    DisposableEffect(Unit) {
        onDispose { onStopMic() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Mic Toggle
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Instrumento Real (Micrófono)", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Entrada: ${detection.audioInputDeviceName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            if (detection.isListening) {
                                onStopMic()
                            } else if (hasMicPermission) {
                                onStartMic(selectedDeviceId)
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (detection.isListening) StageCoral else StageTeal,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("mic_toggle_button")
                    ) {
                        Icon(if (detection.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (detection.isListening) "Detener" else "Escuchar")
                    }
                }

                if (availableInputs.size > 1) {
                    Box {
                        OutlinedButton(onClick = { deviceMenuExpanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Seleccionar micrófono (${availableInputs.size})")
                        }
                        DropdownMenu(expanded = deviceMenuExpanded, onDismissRequest = { deviceMenuExpanded = false }) {
                            availableInputs.forEach { (id, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        selectedDeviceId = id
                                        deviceMenuExpanded = false
                                        if (detection.isListening) onStartMic(id)
                                    }
                                )
                            }
                        }
                    }
                }

                if (!hasMicPermission) {
                    Text(
                        "Toca 'Escuchar' para otorgar permiso de micrófono y detectar notas y acordes en vivo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StageAmber
                    )
                }
                if (detection.errorMessage != null) {
                    Text(detection.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Real-time 32-band FFT Spectrum Visualizer
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Análisis Espectral FFT Polifónico (${selectedInstrument.displayName})", style = MaterialTheme.typography.labelLarge, color = StageTeal)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                ) {
                    val bands = detection.spectrumBands
                    val barW = size.width / bands.size.coerceAtLeast(1)
                    bands.forEachIndexed { idx, amp ->
                        val h = (amp * size.height).coerceAtLeast(4f)
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(StageAmber, StageTeal)),
                            topLeft = Offset(idx * barW + 2f, size.height - h),
                            size = Size((barW - 4f).coerceAtLeast(2f), h),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }
        }

        // Visual Telemetry Indicators (7 requested metrics!)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryMetric("Nota(s) Detectada(s)", detection.detectedNoteName, StageAmber, Modifier.weight(1f))
                    TelemetryMetric("Acorde Identificado", detection.identifiedChord, StageTeal, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryMetric(
                        "Frecuencia / Octava",
                        if (detection.primaryFrequencyHz > 0f) "${"%.1f".format(detection.primaryFrequencyHz)} Hz · Oct ${detection.primaryOctave}" else "-- Hz",
                        MaterialTheme.colorScheme.onSurface,
                        Modifier.weight(1f)
                    )
                    TelemetryMetric("Bajo Identificado", detection.identifiedBass, StageCoral, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryMetric("Registro", detection.registerLabel, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    TelemetryMetric("Figura Musical", detection.musicalFigure, StageAmber, Modifier.weight(1f))
                }

                // Confidence & Stability Progress Bars
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Precisión de detección", style = MaterialTheme.typography.labelSmall)
                        Text("${(detection.confidence * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = StageTeal)
                    }
                    LinearProgressIndicator(
                        progress = { detection.confidence },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = StageTeal
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Estabilidad de la señal", style = MaterialTheme.typography.labelSmall)
                        Text("${(detection.stability * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = StageAmber)
                    }
                    LinearProgressIndicator(
                        progress = { detection.stability },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = StageAmber
                    )
                }
            }
        }

        // Virtual Piano automatically lighting up detected real instrument notes!
        val autoOctave = ((detection.primaryMidi ?: 60) / 12 - 1).coerceIn(3, 5)
        Text("Teclado en Tiempo Real (se ilumina automáticamente al tocar)", style = MaterialTheme.typography.titleMedium)
        InteractivePianoKeyboard(
            startOctave = autoOctave,
            octaveCount = 2,
            activePressedMidis = detection.detectedMidis,
            notation = settings.notation,
            showKeyHints = false,
            splitTwoHands = true,
            onNoteDown = {},
            onNoteUp = {},
            modifier = Modifier.height(180.dp)
        )

        OutlinedButton(
            onClick = { onSaveSession(detection.detectedMidis.size.coerceAtLeast(1) * 5) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Registrar práctica con instrumento real")
        }
    }
}

@Composable
private fun TelemetryMetric(title: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold, maxLines = 2)
    }
}
