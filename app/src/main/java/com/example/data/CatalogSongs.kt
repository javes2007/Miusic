package com.example.data

import com.example.domain.InstrumentType
import com.example.domain.MusicalNoteEvent
import com.example.domain.SongCategory
import com.example.domain.SongItem

object CatalogSongs {

    private fun note(midi: Int, startMs: Long, durMs: Long = 500L, hand: String = "RIGHT", role: String = "MELODY"): MusicalNoteEvent =
        MusicalNoteEvent(
            id = "cat_${startMs}_${midi}_$hand",
            midi = midi,
            startMs = startMs,
            durationMs = durMs,
            hand = hand,
            role = role,
            confidence = 1.0f
        )

    private fun chordBlock(midis: List<Int>, startMs: Long, durMs: Long = 900L, hand: String = "LEFT", role: String = "CHORD"): List<MusicalNoteEvent> =
        midis.mapIndexed { idx, m ->
            MusicalNoteEvent(
                id = "cat_ch_${startMs}_${m}_$idx",
                midi = m,
                startMs = startMs,
                durationMs = durMs,
                hand = hand,
                role = role,
                confidence = 1.0f
            )
        }

    val builtinSongs: List<SongItem> by lazy {
        listOf(
            // 1. Himno de la Alegría (Academia - Principiante)
            SongItem(
                id = "builtin_alegria",
                title = "Himno de la Alegría",
                artist = "Beethoven · Arreglo Academia",
                category = SongCategory.ACADEMIA,
                instrument = InstrumentType.PIANO,
                bpm = 96,
                keySignature = "C Mayor",
                difficulty = "Principiante",
                unlockLevel = 1,
                confidenceSummary = "Partitura didáctica de 2 manos",
                chords = listOf("C", "G", "C", "G7", "C"),
                sections = listOf("Tema A", "Variación B"),
                notes = listOf(
                    note(64, 500, 500), note(64, 1100, 500), note(65, 1700, 500), note(67, 2300, 500),
                    note(67, 2900, 500), note(65, 3500, 500), note(64, 4100, 500), note(62, 4700, 500),
                    note(60, 5300, 500), note(60, 5900, 500), note(62, 6500, 500), note(64, 7100, 500),
                    note(64, 7700, 750), note(62, 8550, 350), note(62, 9000, 900),
                    // Left hand bass & chords
                    note(48, 500, 1100, "LEFT", "BASS"),
                    note(55, 1700, 1100, "LEFT", "BASS"),
                    note(43, 2900, 1100, "LEFT", "BASS"),
                    note(48, 5300, 1100, "LEFT", "BASS"),
                    note(43, 7700, 1400, "LEFT", "BASS")
                ) + chordBlock(listOf(48, 52, 55), 500, 900) + chordBlock(listOf(43, 47, 50), 2900, 900),
                isLocalBuiltin = true
            ),

            // 2. Progresión Pop I-V-vi-IV (Academia)
            SongItem(
                id = "builtin_pop_prog",
                title = "Progresión Moderna I–V–vi–IV",
                artist = "Armonía Contemporánea",
                category = SongCategory.ACADEMIA,
                instrument = InstrumentType.PIANO,
                bpm = 88,
                keySignature = "C Mayor",
                difficulty = "Principiante",
                unlockLevel = 1,
                confidenceSummary = "Acordes + Punteo + Bajo",
                chords = listOf("C", "G", "Am", "F"),
                sections = listOf("Acordes Base", "Punteo Arpegiado"),
                notes = buildList {
                    val roots = listOf(48, 43, 45, 41)
                    val chords = listOf(
                        listOf(60, 64, 67),
                        listOf(59, 62, 67),
                        listOf(60, 64, 69),
                        listOf(60, 65, 69)
                    )
                    roots.forEachIndexed { idx, bass ->
                        val t = 600L + idx * 2400L
                        add(note(bass, t, 1800, "LEFT", "BASS"))
                        add(note(bass + 12, t + 1200, 800, "LEFT", "BASS"))
                        addAll(chordBlock(chords[idx], t, 900, "RIGHT", "CHORD"))
                        // Arpeggio / punteo
                        chords[idx].forEachIndexed { j, arpMidi ->
                            add(note(arpMidi + 12, t + 1000L + j * 400L, 380, "RIGHT", "ARPEGGIO"))
                        }
                    }
                },
                isLocalBuiltin = true
            ),

            // 3. Cuán Grande Es Él (Música Cristiana)
            SongItem(
                id = "builtin_cuan_grande",
                title = "Cuán Grande Es Él",
                artist = "Himno Cristiano Clásico",
                category = SongCategory.CRISTIANA,
                instrument = InstrumentType.PIANO,
                bpm = 74,
                keySignature = "C Mayor",
                difficulty = "Principiante",
                unlockLevel = 1,
                confidenceSummary = "Melodía + Acordes + Bajos de adoración",
                chords = listOf("C", "F", "C", "G", "C"),
                sections = listOf("Estrofa", "Coro"),
                notes = listOf(
                    // "Señor mi Dios, al contemplar los cielos"
                    note(67, 600, 500), note(67, 1200, 500), note(64, 1800, 700),
                    note(67, 2600, 500), note(67, 3200, 500), note(69, 3800, 700),
                    note(69, 4600, 500), note(65, 5200, 500), note(69, 5800, 800),
                    // Coro: "Mi corazón entona la canción"
                    note(67, 6900, 500), note(72, 7500, 700), note(76, 8300, 700),
                    note(74, 9100, 500), note(72, 9700, 500), note(69, 10300, 700),
                    note(67, 11100, 1000),
                    // Bajos y acompañamiento
                    note(48, 600, 2000, "LEFT", "BASS"),
                    note(41, 3800, 2200, "LEFT", "BASS"),
                    note(48, 6900, 2000, "LEFT", "BASS"),
                    note(43, 9100, 1500, "LEFT", "BASS"),
                    note(48, 11100, 1400, "LEFT", "BASS")
                ) + chordBlock(listOf(60, 64, 67), 600, 1200, "LEFT", "CHORD") +
                    chordBlock(listOf(60, 65, 69), 3800, 1200, "LEFT", "CHORD") +
                    chordBlock(listOf(59, 62, 67), 9100, 1200, "LEFT", "CHORD"),
                isLocalBuiltin = true
            ),

            // 4. Sublime Gracia (Música Cristiana)
            SongItem(
                id = "builtin_sublime_gracia",
                title = "Sublime Gracia",
                artist = "Repertorio de Adoración",
                category = SongCategory.CRISTIANA,
                instrument = InstrumentType.PIANO,
                bpm = 70,
                keySignature = "F Mayor",
                difficulty = "Principiante",
                unlockLevel = 1,
                confidenceSummary = "Melodía, arpegio suave y bajos",
                chords = listOf("F", "Bb", "F", "C7", "F"),
                sections = listOf("Estrofa 1", "Estrofa 2"),
                notes = listOf(
                    note(60, 600, 600), note(65, 1300, 1100), note(69, 2500, 450),
                    note(65, 3000, 450), note(69, 3600, 1100), note(67, 4800, 600),
                    note(65, 5500, 1100), note(62, 6700, 600), note(60, 7400, 1200),
                    note(41, 1300, 1800, "LEFT", "BASS"),
                    note(46, 5500, 1400, "LEFT", "BASS"),
                    note(48, 7400, 1400, "LEFT", "BASS")
                ) + chordBlock(listOf(53, 57, 60), 1300, 1200, "LEFT", "CHORD") +
                    chordBlock(listOf(58, 62, 65), 5500, 1200, "LEFT", "CHORD"),
                isLocalBuiltin = true
            ),

            // 5. Aquí Estás / Way Maker (Música Cristiana Contemporánea)
            SongItem(
                id = "builtin_aqui_estas",
                title = "Aquí Estás (Adoración)",
                artist = "Alabanza Contemporánea",
                category = SongCategory.CRISTIANA,
                instrument = InstrumentType.PIANO,
                bpm = 68,
                keySignature = "C Mayor",
                difficulty = "Intermedio",
                unlockLevel = 2,
                confidenceSummary = "Progresión F - C - G - Am con figura rítmica",
                chords = listOf("F", "C", "G", "Am"),
                sections = listOf("Intro Pad", "Coro", "Puente"),
                notes = buildList {
                    val prog = listOf(
                        41 to listOf(60, 65, 69),
                        48 to listOf(60, 64, 67),
                        43 to listOf(59, 62, 67),
                        45 to listOf(60, 64, 69)
                    )
                    prog.forEachIndexed { i, (bass, triad) ->
                        val t = 600L + i * 2400L
                        add(note(bass, t, 2000, "LEFT", "BASS"))
                        addAll(chordBlock(triad, t, 1000, "RIGHT", "CHORD"))
                        add(note(triad[2] + 12, t + 1100L, 500, "RIGHT", "FIGURE"))
                        add(note(triad[1] + 12, t + 1650L, 500, "RIGHT", "FIGURE"))
                    }
                },
                isLocalBuiltin = true
            ),

            // 6. Alaba a Dios (Música Cristiana Rítmica)
            SongItem(
                id = "builtin_alaba_a_dios",
                title = "Alaba a Dios",
                artist = "Repertorio Congregacional",
                category = SongCategory.CRISTIANA,
                instrument = InstrumentType.GUITAR,
                bpm = 82,
                keySignature = "G Mayor",
                difficulty = "Intermedio",
                unlockLevel = 1,
                confidenceSummary = "Acordes y punteo de adoración",
                chords = listOf("G", "D/F#", "Em", "C", "D"),
                sections = listOf("Estrofa", "Coro"),
                notes = listOf(
                    note(67, 500, 600), note(71, 1200, 600), note(74, 1900, 800),
                    note(72, 2800, 600), note(71, 3500, 600), note(69, 4200, 1000),
                    note(43, 500, 1800, "LEFT", "BASS"),
                    note(42, 2800, 1600, "LEFT", "BASS"),
                    note(40, 4800, 1800, "LEFT", "BASS")
                ) + chordBlock(listOf(55, 59, 62), 500, 1200, "LEFT", "CHORD") +
                    chordBlock(listOf(54, 57, 62), 2800, 1200, "LEFT", "CHORD"),
                isLocalBuiltin = true
            ),

            // 7. Groove de Bajo en Mi Menor (Bajo Eléctrico)
            SongItem(
                id = "builtin_bass_groove",
                title = "Groove Fundamental en Mi Menor",
                artist = "Academia de Bajo",
                category = SongCategory.ACADEMIA,
                instrument = InstrumentType.BASS,
                bpm = 92,
                keySignature = "E Menor",
                difficulty = "Principiante",
                unlockLevel = 1,
                confidenceSummary = "Línea de bajo con octavas y quintas",
                chords = listOf("Em", "C", "G", "D"),
                sections = listOf("Base Rítmica", "Fill de Octava"),
                notes = listOf(
                    note(40, 500, 450, "LEFT", "BASS"), note(40, 1100, 450, "LEFT", "BASS"),
                    note(47, 1700, 450, "LEFT", "BASS"), note(52, 2300, 450, "LEFT", "BASS"),
                    note(36, 2900, 450, "LEFT", "BASS"), note(43, 3500, 450, "LEFT", "BASS"),
                    note(48, 4100, 600, "LEFT", "BASS"), note(43, 4900, 500, "LEFT", "BASS"),
                    note(38, 5500, 500, "LEFT", "BASS"), note(45, 6100, 700, "LEFT", "BASS")
                ),
                isLocalBuiltin = true
            ),

            // 8. Tumbao Latino de Congas (Congas / Percusión)
            SongItem(
                id = "builtin_congas_tumbao",
                title = "Patrón Tumbao Básico",
                artist = "Percusión Latina",
                category = SongCategory.ACADEMIA,
                instrument = InstrumentType.CONGAS,
                bpm = 104,
                keySignature = "4/4 Rítmico",
                difficulty = "Principiante",
                unlockLevel = 1,
                confidenceSummary = "Golpes abiertos, secos y tumbadora",
                chords = listOf("Tumbao 4/4"),
                sections = listOf("Marcha", "Repique"),
                notes = listOf(
                    note(61, 500, 300, "RIGHT", "RHYTHM"),
                    note(63, 950, 300, "RIGHT", "RHYTHM"),
                    note(60, 1400, 400, "RIGHT", "RHYTHM"),
                    note(62, 1850, 400, "RIGHT", "RHYTHM"),
                    note(64, 2400, 500, "LEFT", "RHYTHM"),
                    note(64, 2950, 500, "LEFT", "RHYTHM")
                ),
                isLocalBuiltin = true
            )
        )
    }
}
