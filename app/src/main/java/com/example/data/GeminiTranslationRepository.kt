package com.example.data

import android.util.Log
import com.example.model.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val TAG = "GeminiTranslationRepo"

data class TranslationResult(
    val translatedText: String,
    val pronunciationHint: String,
    val detectedSourceCode: String,
)

class TranslationNetworkException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

class GeminiTranslationRepository {

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "translatedText" to Schema.string(
                description = "Accurate, natural, idiomatic translation in the target language using its native script (Telugu script for Telugu, Devanagari for Hindi, Latin for English)."
            ),
            "pronunciationHint" to Schema.string(
                description = "Clear Romanized phonetic pronunciation when target is Telugu or Hindi; empty string when target is English."
            ),
            "detectedSourceCode" to Schema.enumeration(
                values = listOf("te", "en", "hi"),
                description = "Detected input language code among te, en, hi."
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are Nakshatra, an expert trilingual translator specializing in Telugu, English, and Hindi. " +
                "Translate spoken and written phrases accurately, naturally, and idiomatically. " +
                "Preserve meaning, tone, and politeness. " +
                "Always write Telugu in Telugu script (తెలుగు), Hindi in Devanagari script (हिन्दी), and English in standard English. " +
                "Return concise, direct translations without extra commentary."
        )
    }

    private fun buildConfig() = generationConfig {
        temperature = 0.1f
        maxOutputTokens = 384
        responseMimeType = "application/json"
        responseSchema = translationSchema
    }

    // Ultra-fast primary model to minimize latency and prevent timeouts during live speech
    private val fastModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(),
            systemInstruction = systemPrompt
        )
    }

    // Fallback model if primary attempt encounters a transient backend or model error
    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = buildConfig(),
            systemInstruction = systemPrompt
        )
    }

    suspend fun translate(
        inputText: String,
        sourceLanguage: AppLanguage,
        targetLanguage: AppLanguage,
        onStatusUpdate: (String) -> Unit = {},
    ): TranslationResult = withContext(Dispatchers.IO) {
        val trimmed = inputText.trim()
        require(trimmed.isNotEmpty()) { "Input text cannot be empty." }

        if (sourceLanguage == targetLanguage) {
            return@withContext TranslationResult(
                translatedText = trimmed,
                pronunciationHint = "",
                detectedSourceCode = sourceLanguage.code
            )
        }

        val prompt = buildString {
            append("Translate the following ${sourceLanguage.englishName} (${sourceLanguage.nativeName}) ")
            append("text into ${targetLanguage.englishName} (${targetLanguage.nativeName}).\n")
            if (targetLanguage == AppLanguage.ENGLISH) {
                append("Leave pronunciationHint as an empty string.\n")
            } else {
                append("Provide a concise Romanized pronunciationHint for speaking ${targetLanguage.englishName}.\n")
            }
            append("Text:\n")
            append(trimmed)
        }

        val maxAttempts = 3
        var lastError: Exception? = null

        for (attempt in 1..maxAttempts) {
            val activeModel = if (attempt <= 2) fastModel else fallbackModel
            if (attempt > 1) {
                val backoffMs = if (attempt == 2) 750L else 1500L
                onStatusUpdate("Connection slow — retrying ($attempt/$maxAttempts)...")
                delay(backoffMs)
            } else {
                onStatusUpdate("Translating to ${targetLanguage.englishName}...")
            }

            try {
                val response = withTimeout(60_000L) {
                    activeModel.generateContent(prompt)
                }

                val rawText = response.text?.trim()
                if (rawText.isNullOrEmpty()) {
                    throw IllegalStateException("Translation model returned an empty response.")
                }

                return@withContext parseStructuredResponse(rawText, sourceLanguage, targetLanguage)
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Translation attempt $attempt timed out", e)
                lastError = TranslationNetworkException(
                    "Translation timed out. Retrying on a fresh request...",
                    e
                )
            } catch (e: CancellationException) {
                // Cooperative coroutine cancellation must always propagate immediately
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation attempt $attempt failed", e)
                lastError = e
                if (!isRetryableError(e)) {
                    throw TranslationNetworkException(
                        friendlyErrorMessage(e),
                        e
                    )
                }
            }
        }

        val finalException = lastError
        throw TranslationNetworkException(
            friendlyErrorMessage(finalException),
            finalException
        )
    }

    private fun parseStructuredResponse(
        rawText: String,
        sourceLanguage: AppLanguage,
        targetLanguage: AppLanguage,
    ): TranslationResult {
        val json = JSONObject(rawText)
        val translatedText = json.optString("translatedText", "").trim()
        if (translatedText.isEmpty()) {
            throw IllegalStateException("Translation result was empty.")
        }
        val pronunciationHint = if (targetLanguage == AppLanguage.ENGLISH) {
            ""
        } else {
            json.optString("pronunciationHint", "").trim()
        }
        val detected = json.optString("detectedSourceCode", sourceLanguage.code)
        return TranslationResult(
            translatedText = translatedText,
            pronunciationHint = pronunciationHint,
            detectedSourceCode = detected
        )
    }

    private fun isRetryableError(e: Exception): Boolean {
        val msg = e.localizedMessage.orEmpty().lowercase()
        return e is IOException ||
            e is SocketTimeoutException ||
            e is UnknownHostException ||
            e is TimeoutCancellationException ||
            msg.contains("timeout") ||
            msg.contains("timed out") ||
            msg.contains("unable to resolve host") ||
            msg.contains("connection") ||
            msg.contains("network") ||
            msg.contains("unavailable") ||
            msg.contains("503") ||
            msg.contains("500") ||
            msg.contains("429")
    }

    private fun friendlyErrorMessage(e: Throwable?): String {
        val msg = e?.localizedMessage.orEmpty()
        val lower = msg.lowercase()
        return when {
            e is TimeoutCancellationException || lower.contains("timed out") || lower.contains("timeout") ->
                "Translation timed out due to a slow network. Tap Retry to try again."
            e is UnknownHostException || lower.contains("unable to resolve host") || lower.contains("network") ->
                "Network connection issue. Please check your internet and tap Retry."
            lower.contains("403") || lower.contains("app check") ->
                "App attestation failed (403). Please reopen the app from a valid build."
            msg.isNotBlank() -> msg
            else -> "Translation failed due to a temporary error. Please tap Retry."
        }
    }
}
