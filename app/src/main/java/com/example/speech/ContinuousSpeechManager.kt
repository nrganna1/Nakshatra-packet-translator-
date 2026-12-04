package com.example.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.model.AppLanguage

private const val TAG = "ContinuousSpeechMgr"

class ContinuousSpeechManager(
    context: Context,
    private val onPartialText: (String) -> Unit,
    private val onFinalText: (String) -> Unit,
    private val onRmsChangedDb: (Float) -> Unit,
    private val onStatusChanged: (String) -> Unit,
    private val onFatalError: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var currentLanguage: AppLanguage = AppLanguage.TELUGU
    private var shouldKeepListening = false
    private var isPausedForSpeech = false
    private var isCurrentlyRecognizing = false
    private var consecutiveErrorCount = 0

    private val restartRunnable = Runnable {
        if (shouldKeepListening && !isPausedForSpeech) {
            beginRecognitionSession()
        }
    }

    fun isRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startContinuousListening(language: AppLanguage) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                shouldKeepListening = false
                onFatalError("Speech recognition service is not installed on this device. You can still use instant text translation.")
                return@post
            }

            currentLanguage = language
            shouldKeepListening = true
            isPausedForSpeech = false
            mainHandler.removeCallbacks(restartRunnable)
            beginRecognitionSession()
        }
    }

    fun updateLanguage(language: AppLanguage) {
        mainHandler.post {
            if (currentLanguage == language) return@post
            currentLanguage = language
            if (shouldKeepListening && !isPausedForSpeech) {
                destroyRecognizer()
                scheduleRestart(150L)
            }
        }
    }

    fun pauseForVoiceOutput() {
        mainHandler.post {
            if (!shouldKeepListening) return@post
            isPausedForSpeech = true
            mainHandler.removeCallbacks(restartRunnable)
            destroyRecognizer()
            onRmsChangedDb(0f)
        }
    }

    fun resumeAfterVoiceOutput() {
        mainHandler.post {
            if (!shouldKeepListening) return@post
            isPausedForSpeech = false
            scheduleRestart(220L)
        }
    }

    fun stopContinuousListening() {
        mainHandler.post {
            shouldKeepListening = false
            isPausedForSpeech = false
            mainHandler.removeCallbacks(restartRunnable)
            destroyRecognizer()
            onRmsChangedDb(0f)
            onPartialText("")
            onStatusChanged("Stopped listening")
        }
    }

    private fun beginRecognitionSession() {
        if (!shouldKeepListening || isPausedForSpeech) return
        if (isCurrentlyRecognizing) return

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(createListener())
                }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguage.speechLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, currentLanguage.speechLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            }

            isCurrentlyRecognizing = true
            onStatusChanged("Listening in ${currentLanguage.englishName} (${currentLanguage.nativeName})...")
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            isCurrentlyRecognizing = false
            destroyRecognizer()
            scheduleRestart(600L)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (shouldKeepListening && !isPausedForSpeech) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun destroyRecognizer() {
        isCurrentlyRecognizing = false
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying SpeechRecognizer", e)
        }
        speechRecognizer = null
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrorCount = 0
            onStatusChanged("Listening continuously • ${currentLanguage.nativeName}")
        }

        override fun onBeginningOfSpeech() {
            consecutiveErrorCount = 0
            onStatusChanged("Hearing ${currentLanguage.englishName} speech...")
        }

        override fun onRmsChanged(rmsdB: Float) {
            onRmsChangedDb(rmsdB.coerceAtLeast(0f))
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            isCurrentlyRecognizing = false
            onRmsChangedDb(0f)
        }

        override fun onError(error: Int) {
            isCurrentlyRecognizing = false
            onRmsChangedDb(0f)

            if (!shouldKeepListening || isPausedForSpeech) return

            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    shouldKeepListening = false
                    destroyRecognizer()
                    onFatalError("Microphone permission is required for speech listening.")
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    consecutiveErrorCount = 0
                    onStatusChanged("Listening continuously • ${currentLanguage.nativeName}")
                    scheduleRestart(220L)
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_CLIENT -> {
                    consecutiveErrorCount++
                    destroyRecognizer()
                    if (consecutiveErrorCount >= 8) {
                        shouldKeepListening = false
                        onFatalError("Speech recognizer is busy or unavailable. Tap Start Listening to retry.")
                    } else {
                        scheduleRestart(450L)
                    }
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_AUDIO,
                SpeechRecognizer.ERROR_SERVER -> {
                    consecutiveErrorCount++
                    Log.w(TAG, "Transient speech recognition error: $error (count=$consecutiveErrorCount)")
                    destroyRecognizer()
                    if (consecutiveErrorCount >= 8) {
                        shouldKeepListening = false
                        onFatalError("Microphone or speech service is unavailable right now. Check connection and tap Start Listening.")
                    } else {
                        onStatusChanged("Reconnecting microphone listener...")
                        scheduleRestart(850L)
                    }
                }
                else -> {
                    consecutiveErrorCount++
                    destroyRecognizer()
                    if (consecutiveErrorCount >= 8) {
                        shouldKeepListening = false
                        onFatalError("Speech recognition stopped unexpectedly. Tap Start Listening to retry.")
                    } else {
                        scheduleRestart(500L)
                    }
                }
            }
        }

        override fun onResults(results: Bundle?) {
            consecutiveErrorCount = 0
            isCurrentlyRecognizing = false
            onRmsChangedDb(0f)
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val bestText = matches?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            onPartialText("")

            if (bestText.isNotEmpty()) {
                onFinalText(bestText)
                // If TTS didn't pause us, schedule next continuous listen turn
                if (shouldKeepListening && !isPausedForSpeech) {
                    scheduleRestart(300L)
                }
            } else if (shouldKeepListening && !isPausedForSpeech) {
                scheduleRestart(250L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            if (partial.isNotEmpty()) {
                onPartialText(partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun release() {
        stopContinuousListening()
    }
}
