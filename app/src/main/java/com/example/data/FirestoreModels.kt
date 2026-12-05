package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.example.domain.InstrumentType
import com.example.domain.MusicalNoteEvent
import com.example.domain.SongCategory
import com.example.domain.SongItem
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Músico",
    val xp: Long = 0L,
    val level: Long = 1L,
    val streakDays: Long = 1L,
    val totalNotesHit: Long = 0L,
    val bestAccuracy: Double = 0.0,
    val preferredInstrument: String = "PIANO",
    val badges: List<String> = emptyList(),
    val dailyGoalMinutes: Long = 15L,
    val todayMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedSongDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val category: String = "PERSONAL",
    val instrument: String = "PIANO",
    val bpm: Long = 90L,
    val keySignature: String = "C Mayor",
    val confidenceSummary: String = "",
    val chords: List<String> = emptyList(),
    val notes: List<Map<String, Any>> = emptyList(),
    val bestScore: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toSongItem(): SongItem {
        val parsedCat = SongCategory.entries.firstOrNull { it.name == category } ?: SongCategory.PERSONAL
        val parsedInst = InstrumentType.entries.firstOrNull { it.name == instrument } ?: InstrumentType.PIANO
        val parsedNotes = notes.mapIndexed { idx, map ->
            MusicalNoteEvent(
                id = (map["id"] as? String) ?: "n_${idx}_${id}",
                midi = (map["midi"] as? Number)?.toInt() ?: 60,
                startMs = (map["startMs"] as? Number)?.toLong() ?: 0L,
                durationMs = (map["durationMs"] as? Number)?.toLong() ?: 500L,
                hand = (map["hand"] as? String) ?: "RIGHT",
                role = (map["role"] as? String) ?: "MELODY",
                confidence = (map["confidence"] as? Number)?.toFloat() ?: 1.0f
            )
        }
        return SongItem(
            id = id,
            title = title,
            artist = artist,
            category = parsedCat,
            instrument = parsedInst,
            bpm = bpm.toInt(),
            keySignature = keySignature,
            confidenceSummary = confidenceSummary,
            chords = chords,
            notes = parsedNotes,
            bestScore = bestScore.toInt(),
            isLocalBuiltin = false
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PracticeSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val songTitle: String = "",
    val mode: String = "PIANO_VIRTUAL",
    val instrument: String = "PIANO",
    val score: Long = 0L,
    val accuracy: Double = 0.0,
    val maxStreak: Long = 0L,
    val correctNotes: Long = 0L,
    val missedNotes: Long = 0L,
    val durationSeconds: Long = 0L,
    val xpEarned: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyChallengeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetCount: Long = 10L,
    val currentCount: Long = 0L,
    val xpReward: Long = 50L,
    val completed: Boolean = false,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
