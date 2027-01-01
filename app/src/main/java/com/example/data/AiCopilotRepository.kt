package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import kotlinx.coroutines.withTimeout

private const val TAG = "AiCopilotRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

data class DrivingContextSnapshot(
    val speedKmh: Float,
    val locationLabel: String?,
    val weatherLabel: String,
    val temperatureC: Double?,
    val windKmh: Double?,
    val drivingMinutes: Int,
    val tripDistanceKm: Float,
    val breakIntervalMinutes: Int,
    val isBreakDue: Boolean,
    val activeMediaTitle: String?,
)

class AiCopilotRepository {

    private val sharedSystemInstruction: Content = content {
        text(
            """
            Sen YolMedya adlı Türkçe araç içi sürüş asistanısın. Görevin sürücüye güvenli, kısa, anlaşılır ve pratik Türkçe tavsiyeler vermektir.
            Kurallar:
            - Cevapların sürücünün gözünü yoldan ayırmadan okuyabileceği şekilde kısa, net ve madde madde (en fazla 3-5 satır) olsun.
            - Kesinlikle uzun deneme veya gereksiz selamlama yazma.
            - Mola hatırlatmalarında yorgunluk belirtilerini, kısa yürüyüş/su/esneme önerilerini, hava ve yol koşullarına göre güvenlik uyarılarını dikkate al.
            - Sürüş esnasında video izlemeyi asla önerme; yalnızca radyo veya müzik önerebilirsin.
            - Trafik/kaza/acil durumda her zaman 112 ve resmi trafik kanallarını hatırlat.
            """.trimIndent(),
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                temperature = 0.6f
                maxOutputTokens = 600
            },
            systemInstruction = sharedSystemInstruction,
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency low.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun streamReply(
        userPrompt: String,
        history: List<AiChatMessage>,
        context: DrivingContextSnapshot,
        onChunk: (accumulatedText: String) -> Unit,
    ): Result<String> {
        val telemetryHeader = buildString {
            append("[Anlık Sürüş Verileri: ")
            append("Hız=${context.speedKmh.toInt()} km/s")
            if (!context.locationLabel.isNullOrBlank()) append(", Konum=${context.locationLabel}")
            append(", Hava=${context.weatherLabel}")
            context.temperatureC?.let { append(" ${it.toInt()}°C") }
            context.windKmh?.let { append(", Rüzgar=${it.toInt()} km/s") }
            append(", Kesintisiz Sürüş=${context.drivingMinutes} dk")
            append(", Mesafe=${"%.1f".format(context.tripDistanceKm)} km")
            append(", Mola Hedefi=${context.breakIntervalMinutes} dk")
            if (context.isBreakDue) append(" (MOLA ZAMANI GELDİ)")
            if (!context.activeMediaTitle.isNullOrBlank()) append(", Çalan=${context.activeMediaTitle}")
            append("]")
        }

        val conversationHistory = history
            .takeLast(8)
            .filter { it.text.isNotBlank() && !it.isError }
            .map { msg ->
                content(role = if (msg.isFromUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val contents = conversationHistory + content(role = "user") {
            text("$telemetryHeader\n\nSürücü sorusu: $userPrompt")
        }

        return try {
            val fullText = runWithFallback { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(contents).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString().trim()
            }
            if (fullText.isNotBlank()) {
                Result.success(fullText)
            } else {
                Result.failure(IllegalStateException("Yapay zeka boş yanıt döndürdü. Lütfen tekrar deneyin."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI generation failed", e)
            Result.failure(e)
        }
    }
}
