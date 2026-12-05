package com.example.data

import com.example.domain.InstrumentType
import com.example.domain.SongItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AcademyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("El usuario debe iniciar sesión con Google primero.")
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun observeProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSavedSongs(userId: String): Flow<List<SongItem>> = flow {
        val path = "users/$userId/songs"
        emitAll(
            db.collection("users").document(userId).collection("songs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedSongDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                        .map { it.toSongItem() }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSessions(userId: String): Flow<List<PracticeSessionDoc>> = flow {
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users").document(userId).collection("sessions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PracticeSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChallenges(userId: String): Flow<List<DailyChallengeDoc>> = flow {
        val path = "users/$userId/challenges"
        emitAll(
            db.collection("users").document(userId).collection("challenges")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DailyChallengeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserInitialized(displayName: String, preferredInstrument: InstrumentType): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val profilePath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().take(60).ifBlank { "Músico Armonía" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "xp" to 50L,
                    "level" to 1L,
                    "streakDays" to 1L,
                    "totalNotesHit" to 0L,
                    "bestAccuracy" to 0.0,
                    "preferredInstrument" to preferredInstrument.name,
                    "badges" to listOf("Inicio en Armonía"),
                    "dailyGoalMinutes" to 15L,
                    "todayMinutes" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }

            // Ensure today's daily challenges exist
            val dateKey = todayDateKey()
            val chalRef = docRef.collection("challenges")
            val existing = chalRef.get().await()
            val hasToday = existing.documents.any { it.getString("dateKey") == dateKey }
            if (!hasToday) {
                val defaults = listOf(
                    Triple("chal_notes_${dateKey}", "Toca 25 notas con precisión", 25L to 60L),
                    Triple("chal_chords_${dateKey}", "Identifica 5 acordes en vivo", 5L to 80L),
                    Triple("chal_worship_${dateKey}", "Completa 1 práctica cristiana", 1L to 100L)
                )
                defaults.forEach { (docId, title, targetXp) ->
                    chalRef.document(docId).set(
                        mapOf(
                            "userId" to uid,
                            "title" to title,
                            "targetCount" to targetXp.first,
                            "currentCount" to 0L,
                            "xpReward" to targetXp.second,
                            "completed" to false,
                            "dateKey" to dateKey,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredInstrument(instrument: InstrumentType): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredInstrument" to instrument.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileGoalAndName(displayName: String, dailyGoalMinutes: Int): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val safeName = displayName.trim().take(60).ifBlank { "Músico" }
            val safeGoal = dailyGoalMinutes.coerceIn(5, 300).toLong()
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "dailyGoalMinutes" to safeGoal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSong(song: SongItem): Result<String> {
        var path = "users/unknown/songs"
        return try {
            val uid = requireUserId()
            val songsCol = db.collection("users").document(uid).collection("songs")
            val isExistingUserDoc = song.id.isNotBlank() && !song.isLocalBuiltin && song.id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
            val docRef = if (isExistingUserDoc) songsCol.document(song.id) else songsCol.document()
            path = docRef.path

            val cleanNotes = song.notes.take(450).map { n ->
                mapOf(
                    "id" to n.id.take(40),
                    "midi" to n.midi.toLong(),
                    "startMs" to n.startMs,
                    "durationMs" to n.durationMs,
                    "hand" to n.hand,
                    "role" to n.role,
                    "confidence" to n.confidence.toDouble()
                )
            }
            val cleanChords = song.chords.take(64).map { it.take(30) }
            val safeTitle = song.title.trim().take(120).ifBlank { "Mi Canción" }
            val safeArtist = song.artist.trim().take(80)
            val safeBpm = song.bpm.coerceIn(30, 260).toLong()
            val safeKey = song.keySignature.trim().take(24).ifBlank { "C Mayor" }
            val safeConf = song.confidenceSummary.trim().take(200)

            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "artist" to safeArtist,
                        "category" to song.category.name,
                        "instrument" to song.instrument.name,
                        "bpm" to safeBpm,
                        "keySignature" to safeKey,
                        "confidenceSummary" to safeConf,
                        "chords" to cleanChords,
                        "notes" to cleanNotes,
                        "bestScore" to song.bestScore.coerceIn(0, 1_000_000).toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "artist" to safeArtist,
                        "category" to song.category.name,
                        "instrument" to song.instrument.name,
                        "bpm" to safeBpm,
                        "keySignature" to safeKey,
                        "confidenceSummary" to safeConf,
                        "chords" to cleanChords,
                        "notes" to cleanNotes,
                        "bestScore" to song.bestScore.coerceIn(0, 1_000_000).toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSong(songId: String): Result<Unit> {
        var path = "users/unknown/songs/$songId"
        return try {
            val uid = requireUserId()
            require(songId.isNotBlank()) { "ID inválido" }
            val docRef = db.collection("users").document(uid).collection("songs").document(songId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPracticeSession(
        songTitle: String,
        mode: String,
        instrument: InstrumentType,
        score: Int,
        accuracy: Float,
        maxStreak: Int,
        correctNotes: Int,
        missedNotes: Int,
        durationSeconds: Int
    ): Result<Unit> {
        var path = "users/unknown/sessions"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val sessRef = userRef.collection("sessions").document()
            path = sessRef.path

            val xpEarned = (20 + (correctNotes * 3) + (score / 25)).coerceIn(10, 5000).toLong()
            sessRef.set(
                mapOf(
                    "userId" to uid,
                    "songTitle" to songTitle.trim().take(120).ifBlank { "Práctica Libre" },
                    "mode" to mode,
                    "instrument" to instrument.name,
                    "score" to score.coerceIn(0, 1_000_000).toLong(),
                    "accuracy" to accuracy.toDouble().coerceIn(0.0, 100.0),
                    "maxStreak" to maxStreak.coerceIn(0, 100_000).toLong(),
                    "correctNotes" to correctNotes.coerceIn(0, 100_000).toLong(),
                    "missedNotes" to missedNotes.coerceIn(0, 100_000).toLong(),
                    "durationSeconds" to durationSeconds.coerceIn(0, 86400).toLong(),
                    "xpEarned" to xpEarned,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Update profile XP, level, bestAccuracy, badges, and challenges
            val profSnap = userRef.get().await()
            if (profSnap.exists()) {
                val curXp = profSnap.getLong("xp") ?: 0L
                val curNotes = profSnap.getLong("totalNotesHit") ?: 0L
                val curBestAcc = profSnap.getDouble("bestAccuracy") ?: 0.0
                val curMinutes = profSnap.getLong("todayMinutes") ?: 0L
                val curBadges = (profSnap.get("badges") as? List<*>)?.filterIsInstance<String>()?.toMutableList() ?: mutableListOf()

                val newXp = (curXp + xpEarned).coerceAtMost(10_000_000L)
                val newLevel = (1L + newXp / 250L).coerceIn(1L, 500L)
                val newNotes = (curNotes + correctNotes).coerceAtMost(100_000_000L)
                val newBestAcc = maxOf(curBestAcc, accuracy.toDouble().coerceIn(0.0, 100.0))
                val addedMin = maxOf(1L, durationSeconds / 60L)
                val newTodayMin = (curMinutes + addedMin).coerceAtMost(1440L)

                if (accuracy >= 90f && "Precisión de Oro" !in curBadges) curBadges.add("Precisión de Oro")
                if (maxStreak >= 15 && "Racha Imparable" !in curBadges) curBadges.add("Racha Imparable")
                if (mode == "CRISTIANA" && "Alabanza Viva" !in curBadges) curBadges.add("Alabanza Viva")
                if (mode == "INSTRUMENTO_REAL" && "Oído Real" !in curBadges) curBadges.add("Oído Real")
                if (newLevel >= 3L && "Músico Constante" !in curBadges) curBadges.add("Músico Constante")

                userRef.update(
                    mapOf(
                        "xp" to newXp,
                        "level" to newLevel,
                        "totalNotesHit" to newNotes,
                        "bestAccuracy" to newBestAcc,
                        "todayMinutes" to newTodayMin,
                        "badges" to curBadges.take(50),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Advance matching daily challenges
            val dateKey = todayDateKey()
            val chalSnap = userRef.collection("challenges").get().await()
            for (doc in chalSnap.documents) {
                if (doc.getString("dateKey") != dateKey) continue
                val done = doc.getBoolean("completed") ?: false
                if (done) continue
                val target = doc.getLong("targetCount") ?: 10L
                val current = doc.getLong("currentCount") ?: 0L
                val increment = when {
                    doc.id.startsWith("chal_notes") -> correctNotes.toLong()
                    doc.id.startsWith("chal_chords") && mode == "INSTRUMENTO_REAL" -> 1L
                    doc.id.startsWith("chal_worship") && mode == "CRISTIANA" -> 1L
                    else -> 0L
                }
                if (increment > 0L) {
                    val updatedCount = (current + increment).coerceAtMost(target)
                    doc.reference.update(
                        mapOf(
                            "currentCount" to updatedCount,
                            "completed" to (updatedCount >= target),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceChallengeProgress(challengeId: String, increment: Long): Result<Unit> {
        var path = "users/unknown/challenges/$challengeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("challenges").document(challengeId)
            path = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                val target = snap.getLong("targetCount") ?: 10L
                val current = snap.getLong("currentCount") ?: 0L
                val next = (current + increment).coerceIn(0L, target)
                docRef.update(
                    mapOf(
                        "currentCount" to next,
                        "completed" to (next >= target),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
