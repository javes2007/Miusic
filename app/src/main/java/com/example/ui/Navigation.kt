package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ai.MusicAiTutorRepository
import com.example.audio.AudioSynthEngine
import com.example.audio.RealInstrumentListener
import com.example.data.AcademyRepository
import com.example.data.PreferencesRepository
import com.example.domain.InstrumentType
import com.example.domain.SongCategory
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.ChallengesScreen
import com.example.ui.screens.ChordsAndBassScreen
import com.example.ui.screens.ChristianMusicScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FallingNotesScreen
import com.example.ui.screens.InstrumentsHubScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.RealInstrumentScreen
import com.example.ui.screens.SongAnalyzerScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.VirtualPianoScreen
import com.example.ui.screens.WelcomeSetupScreen
import com.google.firebase.firestore.FirebaseFirestore

object Routes {
    const val DASHBOARD = "dashboard"
    const val INSTRUMENTS = "instruments"
    const val VIRTUAL_PIANO = "virtual_piano"
    const val REAL_INSTRUMENT = "real_instrument"
    const val FALLING_NOTES = "falling_notes"
    const val SONG_ANALYZER = "song_analyzer"
    const val NOTE_EDITOR = "note_editor"
    const val CHORDS_BASS = "chords_bass"
    const val AI_TUTOR = "ai_tutor"
    const val CHALLENGES = "challenges"
    const val STATS = "stats"
    const val CHRISTIAN_MUSIC = "christian_music"
    const val PROFILE_SETTINGS = "profile_settings"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val primaryTabs = listOf(
    NavDestinationItem(Routes.DASHBOARD, "Inicio", Icons.Rounded.Home),
    NavDestinationItem(Routes.VIRTUAL_PIANO, "Piano", Icons.Rounded.Piano),
    NavDestinationItem(Routes.REAL_INSTRUMENT, "Micrófono", Icons.Rounded.Mic),
    NavDestinationItem(Routes.FALLING_NOTES, "Aprender", Icons.Rounded.PlayArrow),
    NavDestinationItem(Routes.AI_TUTOR, "Tutor IA", Icons.Rounded.AutoAwesome)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedAcademyApp(
    currentUserId: String,
    displayName: String,
    darkThemeOverride: (Boolean) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val vm: AcademyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                AcademyViewModel(
                    currentUserId = currentUserId,
                    displayName = displayName,
                    repository = AcademyRepository(db),
                    prefsRepo = PreferencesRepository(app),
                    aiTutor = MusicAiTutorRepository(),
                    synthEngine = AudioSynthEngine(),
                    micListener = RealInstrumentListener(app)
                )
            }
        }
    )

    val settings by vm.settings.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()
    val sessionsState by vm.sessionsState.collectAsStateWithLifecycle()
    val challengesState by vm.challengesState.collectAsStateWithLifecycle()
    val selectedInstrument by vm.selectedInstrument.collectAsStateWithLifecycle()
    val activeSong by vm.activeSong.collectAsStateWithLifecycle()
    val micDetection by vm.micDetection.collectAsStateWithLifecycle()
    val analyzerState by vm.analyzerState.collectAsStateWithLifecycle()
    val isPlayingPreview by vm.isPlayingPreview.collectAsStateWithLifecycle()
    val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()
    val isAiBusy by vm.isAiBusy.collectAsStateWithLifecycle()
    val generatedExercise by vm.generatedExercise.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()

    LaunchedEffect(settings.darkMode) {
        darkThemeOverride(settings.darkMode)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    if (!settings.onboardingDone) {
        WelcomeSetupScreen(
            onFinishSetup = { inst, notation ->
                vm.completeOnboarding(inst, notation)
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD
    val isTopLevel = currentRoute in primaryTabs.map { it.route }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        val titleText = when (currentRoute) {
                            Routes.DASHBOARD -> "Armonía"
                            Routes.INSTRUMENTS -> "Instrumentos"
                            Routes.VIRTUAL_PIANO -> "Piano Virtual"
                            Routes.REAL_INSTRUMENT -> "Instrumento Real"
                            Routes.FALLING_NOTES -> "Notas Descendentes"
                            Routes.SONG_ANALYZER -> "Analizar Canción"
                            Routes.NOTE_EDITOR -> "Editor de Notas"
                            Routes.CHORDS_BASS -> "Acordes y Bajos"
                            Routes.AI_TUTOR -> "Tutor Musical IA"
                            Routes.CHALLENGES -> "Retos y Niveles"
                            Routes.STATS -> "Estadísticas"
                            Routes.CHRISTIAN_MUSIC -> "Música Cristiana"
                            Routes.PROFILE_SETTINGS -> "Perfil y Ajustes"
                            else -> "Armonía"
                        }
                        Text(titleText)
                    },
                    navigationIcon = {
                        if (!isTopLevel) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { navigateTo(Routes.SONG_ANALYZER) }) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = "Analizar canción")
                        }
                        IconButton(onClick = { navigateTo(Routes.PROFILE_SETTINGS) }) {
                            Icon(Icons.Rounded.Person, contentDescription = "Perfil y ajustes")
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        primaryTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        primaryTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                profileState = profileState,
                                challengesState = challengesState,
                                selectedInstrument = selectedInstrument,
                                onNavigate = { navigateTo(it) }
                            )
                        }
                        composable(Routes.INSTRUMENTS) {
                            InstrumentsHubScreen(
                                selectedInstrument = selectedInstrument,
                                notation = settings.notation,
                                onSelectInstrument = { vm.selectInstrument(it) },
                                onPlayNote = { m, inst -> vm.synthEngine.playNote(m, 480L, inst) },
                                onPlayChord = { midis, inst -> vm.synthEngine.playChord(midis, 800L, inst) },
                                onOpenMicMode = { navigateTo(Routes.REAL_INSTRUMENT) },
                                onOpenFallingNotes = { navigateTo(Routes.FALLING_NOTES) }
                            )
                        }
                        composable(Routes.VIRTUAL_PIANO) {
                            VirtualPianoScreen(
                                settings = settings,
                                synthEngine = vm.synthEngine,
                                onVolumeChange = { vm.setVolume(it) },
                                onOctaveChange = { vm.setBaseOctave(it) },
                                onTwoHandChange = { vm.setTwoHandMode(it) },
                                onNotationChange = { vm.setNotation(it) },
                                onSaveFreePractice = { hits ->
                                    vm.recordSession(
                                        songTitle = "Práctica Libre en Piano",
                                        mode = "PIANO_VIRTUAL",
                                        instrument = InstrumentType.PIANO,
                                        score = hits * 15,
                                        accuracy = 100f,
                                        maxStreak = hits,
                                        correctNotes = hits,
                                        missedNotes = 0,
                                        durationSeconds = 60
                                    )
                                }
                            )
                        }
                        composable(Routes.REAL_INSTRUMENT) {
                            RealInstrumentScreen(
                                detection = micDetection,
                                settings = settings,
                                selectedInstrument = selectedInstrument,
                                micListener = vm.micListener,
                                onStartMic = { devId -> vm.startMicrophone(devId) },
                                onStopMic = { vm.stopMicrophone() },
                                onSaveSession = { hits ->
                                    vm.recordSession(
                                        songTitle = "Instrumento Real (${selectedInstrument.displayName})",
                                        mode = "INSTRUMENTO_REAL",
                                        instrument = selectedInstrument,
                                        score = hits * 20,
                                        accuracy = (micDetection.confidence * 100f).coerceIn(50f, 100f),
                                        maxStreak = hits,
                                        correctNotes = hits,
                                        missedNotes = 0,
                                        durationSeconds = 90
                                    )
                                }
                            )
                        }
                        composable(Routes.FALLING_NOTES) {
                            FallingNotesScreen(
                                activeSong = activeSong,
                                allSongs = allSongs,
                                settings = settings,
                                synthEngine = vm.synthEngine,
                                onSelectSong = { vm.selectActiveSong(it) },
                                onRecordSession = { title, mode, score, acc, maxStreak, hits, misses, dur ->
                                    vm.recordSession(
                                        songTitle = title,
                                        mode = if (activeSong.category == SongCategory.CRISTIANA) "CRISTIANA" else mode,
                                        instrument = activeSong.instrument,
                                        score = score,
                                        accuracy = acc,
                                        maxStreak = maxStreak,
                                        correctNotes = hits,
                                        missedNotes = misses,
                                        durationSeconds = dur
                                    )
                                }
                            )
                        }
                        composable(Routes.SONG_ANALYZER) {
                            SongAnalyzerScreen(
                                analyzerState = analyzerState,
                                settings = settings,
                                isPlayingPreview = isPlayingPreview,
                                filterPart = { notes, part -> vm.filterNotesForPart(notes, part) },
                                onAnalyzeUri = { uri, name -> vm.analyzeAudioFile(context, uri, name) },
                                onToggleSlowPreview = { notes, speed ->
                                    vm.togglePreviewPlayback(notes, speed, selectedInstrument)
                                },
                                onPracticeInFallingNotes = { song ->
                                    vm.selectActiveSong(song)
                                    navigateTo(Routes.FALLING_NOTES)
                                },
                                onOpenEditor = { song ->
                                    vm.selectActiveSong(song)
                                    navigateTo(Routes.NOTE_EDITOR)
                                },
                                onSaveSong = { song -> vm.saveSongToCloud(song) }
                            )
                        }
                        composable(Routes.NOTE_EDITOR) {
                            NoteEditorScreen(
                                activeSong = activeSong,
                                settings = settings,
                                synthEngine = vm.synthEngine,
                                isPlayingPreview = isPlayingPreview,
                                onTogglePreview = { notes, speed ->
                                    vm.togglePreviewPlayback(notes, speed, activeSong.instrument)
                                },
                                onSaveSong = { song -> vm.saveSongToCloud(song) }
                            )
                        }
                        composable(Routes.CHORDS_BASS) {
                            ChordsAndBassScreen(
                                settings = settings,
                                synthEngine = vm.synthEngine,
                                onPracticeSuccess = { lessonTitle ->
                                    vm.recordSession(
                                        songTitle = lessonTitle,
                                        mode = "ACORDES_BAJOS",
                                        instrument = InstrumentType.PIANO,
                                        score = 150,
                                        accuracy = 100f,
                                        maxStreak = 5,
                                        correctNotes = 5,
                                        missedNotes = 0,
                                        durationSeconds = 45
                                    )
                                }
                            )
                        }
                        composable(Routes.AI_TUTOR) {
                            AiTutorScreen(
                                messages = chatMessages,
                                isBusy = isAiBusy,
                                generatedExercise = generatedExercise,
                                onSendQuestion = { vm.sendAiQuestion(it) },
                                onGenerateExercise = { vm.generateAiExercise(it) },
                                onLaunchGeneratedExercise = { navigateTo(Routes.FALLING_NOTES) }
                            )
                        }
                        composable(Routes.CHALLENGES) {
                            ChallengesScreen(
                                profileState = profileState,
                                challengesState = challengesState,
                                allSongs = allSongs,
                                onPracticeSong = { song ->
                                    vm.selectActiveSong(song)
                                    navigateTo(Routes.FALLING_NOTES)
                                }
                            )
                        }
                        composable(Routes.STATS) {
                            StatsScreen(
                                profileState = profileState,
                                sessionsState = sessionsState
                            )
                        }
                        composable(Routes.CHRISTIAN_MUSIC) {
                            ChristianMusicScreen(
                                allSongs = allSongs,
                                onPracticeSong = { song ->
                                    vm.selectActiveSong(song)
                                    navigateTo(Routes.FALLING_NOTES)
                                },
                                onEditSong = { song ->
                                    vm.selectActiveSong(song)
                                    navigateTo(Routes.NOTE_EDITOR)
                                },
                                onCreateChristianSong = { song ->
                                    vm.saveSongToCloud(song, SongCategory.CRISTIANA)
                                },
                                onDeleteSong = { id -> vm.deleteSavedSong(id) }
                            )
                        }
                        composable(Routes.PROFILE_SETTINGS) {
                            ProfileSettingsScreen(
                                profileState = profileState,
                                settings = settings,
                                onSetDarkMode = { vm.setDarkMode(it) },
                                onSetNotation = { vm.setNotation(it) },
                                onUpdateKeyMap = { w, b -> vm.updateKeyboardMapping(w, b) },
                                onUpdateProfileGoal = { n, g -> vm.updateProfileSettings(n, g) },
                                onSignedOut = onSignedOut
                            )
                        }
                    }
                }
            }
        }
    }
}
