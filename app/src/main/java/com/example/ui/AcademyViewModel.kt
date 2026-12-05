package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeneratedExercise
import com.example.ai.MusicAiTutorRepository
import com.example.audio.AudioSynthEngine
import com.example.audio.RealInstrumentListener
import com.example.audio.SongFileAnalyzer
import com.example.data.AcademyRepository
import com.example.data.CatalogSongs
import com.example.data.DailyChallengeDoc
import com.example.data.PracticeSessionDoc
import com.example.data.PreferencesRepository
import com.example.data.UserProfileDoc
import com.example.data.UserSettings
import com.example.domain.InstrumentType
import com.example.domain.MusicalNoteEvent
import com.example.domain.NoteNotation
import com.example.domain.NoteUtils
import com.example.domain.RealTimeDetectionState
import com.example.domain.SongCategory
import com.example.domain.SongItem
import com.example.domain.SongPart
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

sealed interface AnalyzerUiState {
    data object Idle : AnalyzerUiState
    data class Loading(val fileName: String) : AnalyzerUiState
    data class Success(val result: SongFileAnalyzer.AnalysisResult) : AnalyzerUiState
    data class Error(val message: String) : AnalyzerUiState
}

class AcademyViewModel(
    private val currentUserId: String,
    private val displayName: String,
    private val repository: AcademyRepository,
    private val prefsRepo: PreferencesRepository,
    private val aiTutor: MusicAiTutorRepository,
    val synthEngine: AudioSynthEngine,
    val micListener: RealInstrumentListener
) : ViewModel() {

    companion object {
        private const val TAG = "AcademyVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    val settings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserSettings())

    val profileState: StateFlow<DataUiState<UserProfileDoc?>> = repository.observeProfile(currentUserId)
        .map<UserProfileDoc?, DataUiState<UserProfileDoc?>> { DataUiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Profile observe error", root)
            emit(DataUiState.Error(root.message ?: "Error al cargar el perfil"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val savedSongsState: StateFlow<DataUiState<List<SongItem>>> = repository.observeSavedSongs(currentUserId)
        .map<List<SongItem>, DataUiState<List<SongItem>>> { DataUiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Songs observe error", root)
            emit(DataUiState.Error(root.message ?: "Error al cargar canciones"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val allSongs: StateFlow<List<SongItem>> = savedSongsState
        .map { state ->
            val userSongs = (state as? DataUiState.Success)?.data ?: emptyList()
            userSongs + CatalogSongs.builtinSongs
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CatalogSongs.builtinSongs)

    val sessionsState: StateFlow<DataUiState<List<PracticeSessionDoc>>> = repository.observeSessions(currentUserId)
        .map<List<PracticeSessionDoc>, DataUiState<List<PracticeSessionDoc>>> { DataUiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Sessions observe error", root)
            emit(DataUiState.Error(root.message ?: "Error al cargar historial"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val challengesState: StateFlow<DataUiState<List<DailyChallengeDoc>>> = repository.observeChallenges(currentUserId)
        .map<List<DailyChallengeDoc>, DataUiState<List<DailyChallengeDoc>>> { DataUiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Challenges observe error", root)
            emit(DataUiState.Error(root.message ?: "Error al cargar retos"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    private val _selectedInstrument = MutableStateFlow(InstrumentType.PIANO)
    val selectedInstrument: StateFlow<InstrumentType> = _selectedInstrument.asStateFlow()

    private val _activeSong = MutableStateFlow(CatalogSongs.builtinSongs.first())
    val activeSong: StateFlow<SongItem> = _activeSong.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Real-time mic state
    val micDetection: StateFlow<RealTimeDetectionState> = micListener.state

    // Song Analyzer state
    private val _analyzerState = MutableStateFlow<AnalyzerUiState>(AnalyzerUiState.Idle)
    val analyzerState: StateFlow<AnalyzerUiState> = _analyzerState.asStateFlow()

    private val _isPlayingPreview = MutableStateFlow(false)
    val isPlayingPreview: StateFlow<Boolean> = _isPlayingPreview.asStateFlow()
    private var previewJob: Job? = null

    // AI Tutor state
    private val _chatMessages = MutableStateFlow(
        listOf(
            AiChatMessage(
                id = "welcome_ai",
                isUser = false,
                text = "¡Hola! Soy el Profesor Armonía. Pregúntame qué acorde estás tocando, cómo hacer un acompañamiento, qué notas van en la mano izquierda o pídeme un ejercicio personalizado."
            )
        )
    )
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _isAiBusy = MutableStateFlow(false)
    val isAiBusy: StateFlow<Boolean> = _isAiBusy.asStateFlow()

    private val _generatedExercise = MutableStateFlow<GeneratedExercise?>(null)
    val generatedExercise: StateFlow<GeneratedExercise?> = _generatedExercise.asStateFlow()

    private val aiHistory = mutableListOf<Content>()

    init {
        synthEngine.start()
        viewModelScope.launch {
            settings.collect { s ->
                synthEngine.masterVolume = s.volume
            }
        }
        viewModelScope.launch {
            repository.ensureUserInitialized(displayName, _selectedInstrument.value)
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun selectInstrument(instrument: InstrumentType) {
        _selectedInstrument.value = instrument
        viewModelScope.launch {
            repository.updatePreferredInstrument(instrument)
        }
    }

    fun selectActiveSong(song: SongItem) {
        _activeSong.value = song
    }

    fun completeOnboarding(instrument: InstrumentType, notation: NoteNotation) {
        _selectedInstrument.value = instrument
        viewModelScope.launch {
            prefsRepo.setNotation(notation)
            prefsRepo.setOnboardingDone(true)
            repository.ensureUserInitialized(displayName, instrument)
            repository.updatePreferredInstrument(instrument)
        }
    }

    fun setDarkMode(dark: Boolean) {
        viewModelScope.launch { prefsRepo.setDarkMode(dark) }
    }

    fun setNotation(notation: NoteNotation) {
        viewModelScope.launch { prefsRepo.setNotation(notation) }
    }

    fun setVolume(vol: Float) {
        viewModelScope.launch { prefsRepo.setVolume(vol) }
    }

    fun setBaseOctave(oct: Int) {
        viewModelScope.launch { prefsRepo.setBaseOctave(oct) }
    }

    fun setTwoHandMode(twoHand: Boolean) {
        viewModelScope.launch { prefsRepo.setTwoHandMode(twoHand) }
    }

    fun updateKeyboardMapping(white: String, black: String) {
        viewModelScope.launch {
            prefsRepo.setKeyboardMapping(white, black)
            _statusBanner.value = "Distribución de teclado guardada."
        }
    }

    fun updateProfileSettings(name: String, goalMinutes: Int) {
        viewModelScope.launch {
            val res = repository.updateProfileGoalAndName(name, goalMinutes)
            _statusBanner.value = if (res.isSuccess) "Perfil actualizado." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun startMicrophone(preferredDeviceId: Int? = null) {
        micListener.startListening(
            scope = viewModelScope,
            notation = settings.value.notation,
            instrument = _selectedInstrument.value,
            preferredDeviceId = preferredDeviceId
        )
    }

    fun stopMicrophone() {
        micListener.stopListening()
    }

    fun analyzeAudioFile(context: Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            _analyzerState.value = AnalyzerUiState.Loading(displayName)
            val result = SongFileAnalyzer.analyzeUri(context, uri, displayName, _selectedInstrument.value)
            _analyzerState.value = result.fold(
                onSuccess = {
                    _activeSong.value = it.song
                    AnalyzerUiState.Success(it)
                },
                onFailure = {
                    AnalyzerUiState.Error(it.localizedMessage ?: "No se pudo analizar el archivo.")
                }
            )
        }
    }

    fun filterNotesForPart(notes: List<MusicalNoteEvent>, part: SongPart): List<MusicalNoteEvent> = when (part) {
        SongPart.MELODY -> notes.filter { it.role == "MELODY" }.ifEmpty { notes.filter { it.midi >= 60 } }
        SongPart.ARPEGGIO -> notes.filter { it.role == "ARPEGGIO" }.ifEmpty { notes.filter { it.hand == "RIGHT" } }
        SongPart.CHORDS -> notes.filter { it.role == "CHORD" }.ifEmpty { notes }
        SongPart.BASS -> notes.filter { it.role == "BASS" || it.midi < 55 }
        SongPart.FIGURES -> notes.filter { it.role == "FIGURE" || it.role == "RHYTHM" }.ifEmpty { notes }
        SongPart.RIGHT_HAND -> notes.filter { it.hand == "RIGHT" || it.midi >= 60 }
        SongPart.LEFT_HAND -> notes.filter { it.hand == "LEFT" || it.midi < 60 }
        SongPart.FULL_SONG -> notes
    }

    fun togglePreviewPlayback(notes: List<MusicalNoteEvent>, speedFactor: Float, instrument: InstrumentType) {
        if (_isPlayingPreview.value) {
            previewJob?.cancel()
            previewJob = null
            _isPlayingPreview.value = false
            return
        }
        if (notes.isEmpty()) return
        _isPlayingPreview.value = true
        previewJob = viewModelScope.launch {
            try {
                val sorted = notes.sortedBy { it.startMs }
                var lastStart = 0L
                for (note in sorted) {
                    val waitMs = (((note.startMs - lastStart).coerceAtLeast(0L)) / speedFactor).toLong()
                    if (waitMs > 0) delay(waitMs)
                    lastStart = note.startMs
                    synthEngine.playNote(note.midi, (note.durationMs / speedFactor).toLong(), instrument)
                }
                delay(500L)
            } finally {
                _isPlayingPreview.value = false
            }
        }
    }

    fun saveSongToCloud(song: SongItem, categoryOverride: SongCategory? = null) {
        viewModelScope.launch {
            val toSave = if (categoryOverride != null) song.copy(category = categoryOverride) else song
            val res = repository.saveSong(toSave)
            res.fold(
                onSuccess = { savedId ->
                    _activeSong.value = toSave.copy(id = savedId, isLocalBuiltin = false)
                    _statusBanner.value = "Canción guardada en tu biblioteca."
                },
                onFailure = { err ->
                    _statusBanner.value = "Error al guardar: ${err.localizedMessage}"
                }
            )
        }
    }

    fun deleteSavedSong(songId: String) {
        viewModelScope.launch {
            val res = repository.deleteSong(songId)
            if (res.isFailure) {
                _statusBanner.value = "No se pudo eliminar: ${res.exceptionOrNull()?.localizedMessage}"
            } else {
                _statusBanner.value = "Canción eliminada."
            }
        }
    }

    fun recordSession(
        songTitle: String,
        mode: String,
        instrument: InstrumentType = _selectedInstrument.value,
        score: Int,
        accuracy: Float,
        maxStreak: Int,
        correctNotes: Int,
        missedNotes: Int,
        durationSeconds: Int
    ) {
        viewModelScope.launch {
            val res = repository.recordPracticeSession(
                songTitle = songTitle,
                mode = mode,
                instrument = instrument,
                score = score,
                accuracy = accuracy,
                maxStreak = maxStreak,
                correctNotes = correctNotes,
                missedNotes = missedNotes,
                durationSeconds = durationSeconds
            )
            if (res.isSuccess) {
                _statusBanner.value = "¡Práctica guardada! +${(20 + correctNotes * 3 + score / 25)} XP"
            }
        }
    }

    fun sendAiQuestion(question: String) {
        val clean = question.trim()
        if (clean.isBlank() || _isAiBusy.value) return

        val mic = micDetection.value
        val contextDesc = buildString {
            if (mic.detectedMidis.isNotEmpty()) {
                append("Notas detectadas por micrófono: ${mic.detectedNoteName}, Acorde: ${mic.identifiedChord}, Bajo: ${mic.identifiedBass}. ")
            }
            append("Canción actual: ${_activeSong.value.title} (${_activeSong.value.keySignature}).")
        }

        val userMsg = AiChatMessage("u_${System.currentTimeMillis()}", true, clean)
        val modelId = "m_${System.currentTimeMillis() + 1}"
        _chatMessages.value = _chatMessages.value + userMsg + AiChatMessage(modelId, false, "", isStreaming = true)
        _isAiBusy.value = true

        viewModelScope.launch {
            try {
                var finalReply = ""
                aiTutor.streamTutorReply(
                    history = aiHistory.toList(),
                    userQuestion = clean,
                    instrument = _selectedInstrument.value,
                    detectedNotesContext = contextDesc
                ).collect { partial ->
                    finalReply = partial
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == modelId) msg.copy(text = partial, isStreaming = true) else msg
                    }
                }
                if (finalReply.isBlank()) {
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == modelId) msg.copy(text = "El asistente no devolvió respuesta. Intenta de nuevo.", isStreaming = false) else msg
                    }
                } else {
                    aiHistory.add(content("user") { text(clean) })
                    aiHistory.add(content("model") { text(finalReply) })
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == modelId) msg.copy(text = finalReply, isStreaming = false) else msg
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == modelId) msg.copy(text = "Tiempo de espera agotado. Intenta nuevamente.", isStreaming = false) else msg
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Tutor error", e)
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == modelId) msg.copy(
                        text = "Error del asistente IA: ${e.localizedMessage ?: "Verifica tu conexión."}",
                        isStreaming = false
                    ) else msg
                }
            } finally {
                _isAiBusy.value = false
            }
        }
    }

    fun generateAiExercise(goal: String) {
        if (_isAiBusy.value) return
        _isAiBusy.value = true
        viewModelScope.launch {
            val res = aiTutor.generateCustomExercise(goal, _selectedInstrument.value)
            _isAiBusy.value = false
            res.fold(
                onSuccess = { ex ->
                    _generatedExercise.value = ex
                    _activeSong.value = SongItem(
                        id = "ai_ex_${System.currentTimeMillis()}",
                        title = ex.title,
                        artist = "Ejercicio Profesor IA",
                        category = SongCategory.ACADEMIA,
                        instrument = _selectedInstrument.value,
                        bpm = ex.bpm,
                        keySignature = "Personalizado",
                        confidenceSummary = ex.explanation.take(120),
                        chords = ex.chords,
                        notes = ex.notes,
                        isLocalBuiltin = true
                    )
                    _statusBanner.value = "Ejercicio generado: ${ex.title}"
                },
                onFailure = { err ->
                    _statusBanner.value = "No se pudo generar el ejercicio: ${err.localizedMessage}"
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        previewJob?.cancel()
        micListener.stopListening()
        synthEngine.release()
    }
}
