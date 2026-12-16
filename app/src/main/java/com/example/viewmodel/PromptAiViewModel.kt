package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PromptEnhanceMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "PromptAiViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface PromptAiState {
    data object Idle : PromptAiState
    data object Loading : PromptAiState
    data class Streaming(val text: String) : PromptAiState
    data class Success(val text: String) : PromptAiState
    data class Error(val message: String) : PromptAiState
}

class PromptAiViewModel : ViewModel() {

    private val sharedSystemInstruction = content {
        text(
            """
            Eres un ingeniero de software senior experto en redactar instrucciones técnicas precisas para agentes autónomos de código en Google Antigravity.
            Transforma la nota o dictado informal del usuario en un prompt directo, estructurado y listo para pegar en Antigravity.
            Reglas:
            - Responde en el mismo idioma que la entrada del usuario (español por defecto si está en español).
            - Si el usuario incluyó un comando slash (como /plan, /browser, /test, /review, /fix, /refactor), consérvalo al principio de la primera línea.
            - No agregues saludos, introducciones ni texto fuera del prompt final.
            - Mantén el formato compacto, claro y accionable con secciones breves (Objetivo, Contexto/Alcance, Restricciones y Verificación).
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                temperature = 0.35f
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL throws HTTP 400).
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _aiState = MutableStateFlow<PromptAiState>(PromptAiState.Idle)
    val aiState: StateFlow<PromptAiState> = _aiState.asStateFlow()

    fun resetState() {
        _aiState.value = PromptAiState.Idle
    }

    fun enhancePrompt(
        rawDraft: String,
        mode: PromptEnhanceMode,
        workspaceContext: String,
        onComplete: (String) -> Unit
    ) {
        val cleanInput = rawDraft.trim()
        if (cleanInput.isEmpty()) {
            _aiState.value = PromptAiState.Error("Escribe o dicta una idea antes de pulirla con IA.")
            return
        }

        val modeDirective = when (mode) {
            PromptEnhanceMode.STRUCTURED_TASK ->
                "Estructura la tarea con: Objetivo concreto, Alcance técnico, Restricciones y Criterios de verificación."
            PromptEnhanceMode.BUG_REPORT ->
                "Estructura un reporte técnico de bug con: Síntoma observado, Posible causa / archivos a inspeccionar, Restricciones (no ocultar errores) y Prueba de confirmación."
            PromptEnhanceMode.CODE_REVIEW ->
                "Estructura una solicitud de revisión de código enfocada en: Regresiones, Seguridad, Manejo de errores, Rendimiento y Resumen priorizado."
            PromptEnhanceMode.ARCHITECTURE_PLAN ->
                "Pide explícitamente un plan técnico por fases antes de modificar archivos, incluyendo trade-offs, riesgos y plan de verificación."
        }

        val fullRequest = buildString {
            appendLine("Modo solicitado: ${mode.label}")
            appendLine("Instrucción de formato: $modeDirective")
            if (workspaceContext.isNotBlank()) {
                appendLine("Workspace destino: $workspaceContext")
            }
            appendLine()
            appendLine("Borrador / dictado del usuario:")
            append(cleanInput)
        }

        viewModelScope.launch {
            _aiState.value = PromptAiState.Loading
            try {
                val finalPrompt = runWithFallback { model ->
                    _aiState.value = PromptAiState.Loading
                    val buffer = StringBuilder()
                    model.generateContentStream(fullRequest).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _aiState.value = PromptAiState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString().trim()
                }
                if (finalPrompt.isNotBlank()) {
                    _aiState.value = PromptAiState.Success(finalPrompt)
                    onComplete(finalPrompt)
                } else {
                    _aiState.value = PromptAiState.Error("La IA devolvió una respuesta vacía. Intenta de nuevo.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TAG, "AI prompt enhancement timed out after fallback", e)
                _aiState.value = PromptAiState.Error(
                    "Se agotó el tiempo de espera. Revisa tu conexión e inténtalo de nuevo."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "AI prompt enhancement failed", e)
                _aiState.value = PromptAiState.Error(
                    e.localizedMessage ?: "No se pudo mejorar el prompt con IA."
                )
            }
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
