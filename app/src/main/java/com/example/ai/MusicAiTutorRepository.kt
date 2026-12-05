package com.example.ai

import android.util.Log
import com.example.domain.InstrumentType
import com.example.domain.MusicalNoteEvent
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class GeneratedExercise(
    val title: String,
    val explanation: String,
    val chords: List<String>,
    val bpm: Int,
    val notes: List<MusicalNoteEvent>
)

class MusicAiTutorRepository {

    companion object {
        private const val TAG = "MusicAiTutor"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val systemPrompt = content {
        text(
            "Eres el Profesor Armonía, un tutor musical amigable, paciente y práctico que enseña en español " +
                "para personas sin conocimientos previos de teoría musical. Siempre incluye ejemplos concretos " +
                "con nombres de notas en notación latina y cifrado americano (ej. DO/C, SOL/G), dedos recomendados " +
                "(1=pulgar a 5=meñique), separación de mano derecha (melodía) y mano izquierda (bajos y acordes), " +
                "y consejos claros de ritmo. Sé conciso, claro y motivador."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val exerciseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Título corto del ejercicio musical en español"),
            "explanation" to Schema.string(description = "Explicación breve y sencilla de cómo tocarlo"),
            "bpm" to Schema.integer(description = "Tempo sugerido entre 60 y 120"),
            "chords" to Schema.array(items = Schema.string(), description = "Lista de acordes usados"),
            "midiNotes" to Schema.array(
                items = Schema.integer(),
                description = "Secuencia de 6 a 12 notas MIDI entre 48 y 79 para practicar"
            ),
            "hands" to Schema.array(
                items = Schema.string(),
                description = "Lista del mismo tamaño que midiNotes con 'RIGHT' o 'LEFT'"
            )
        )
    )

    private fun exerciseConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = exerciseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryExerciseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = systemPrompt,
            generationConfig = exerciseConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackExerciseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = systemPrompt,
            generationConfig = exerciseConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamTutorReply(
        history: List<Content>,
        userQuestion: String,
        instrument: InstrumentType,
        detectedNotesContext: String
    ): Flow<String> = flow {
        val contextualPrompt = buildString {
            append("Instrumento actual: ${instrument.displayName}. ")
            if (detectedNotesContext.isNotBlank()) {
                append("Contexto reciente del usuario: $detectedNotesContext. ")
            }
            append("Pregunta del estudiante: $userQuestion")
        }

        val accumulated = StringBuilder()
        runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            accumulated.clear()
            val chat = model.startChat(history = history)
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
    }

    suspend fun generateCustomExercise(
        goal: String,
        instrument: InstrumentType
    ): Result<GeneratedExercise> {
        return try {
            val prompt = "Crea un ejercicio musical práctico para ${instrument.displayName} enfocado en: $goal. " +
                "Usa notas MIDI entre 48 y 79, con mano 'LEFT' para bajos (<60) y 'RIGHT' para melodía/acordes (>=60)."
            val jsonStr = runWithFallback(primaryExerciseModel, fallbackExerciseModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            if (jsonStr.isBlank()) {
                return Result.failure(IllegalStateException("El asistente devolvió una respuesta vacía."))
            }
            val json = JSONObject(jsonStr)
            val title = json.optString("title", "Ejercicio Personalizado")
            val explanation = json.optString("explanation", "Practica lentamente manteniendo el pulso constante.")
            val bpm = json.optInt("bpm", 80).coerceIn(50, 140)
            val chordsArr = json.optJSONArray("chords")
            val chords = if (chordsArr != null) {
                (0 until chordsArr.length()).map { chordsArr.optString(it) }.filter { it.isNotBlank() }
            } else emptyList()

            val midiArr = json.getJSONArray("midiNotes")
            val handsArr = json.optJSONArray("hands")
            val stepMs = (60_000L / bpm).coerceIn(380L, 1200L)
            val notes = (0 until midiArr.length()).map { idx ->
                val midi = midiArr.getInt(idx).coerceIn(36, 84)
                val hand = handsArr?.optString(idx)?.takeIf { it == "LEFT" || it == "RIGHT" }
                    ?: if (midi < 60) "LEFT" else "RIGHT"
                MusicalNoteEvent(
                    id = "ai_${idx}_$midi",
                    midi = midi,
                    startMs = 600L + idx * stepMs,
                    durationMs = (stepMs * 0.85).toLong(),
                    hand = hand,
                    role = if (hand == "LEFT") "BASS" else "MELODY",
                    confidence = 1.0f
                )
            }
            Result.success(GeneratedExercise(title, explanation, chords, bpm, notes))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate custom exercise", e)
            Result.failure(e)
        }
    }
}
