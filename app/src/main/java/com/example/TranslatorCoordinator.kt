package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.GeminiTranslationRepository
import com.example.data.PreferencesRepository
import com.example.data.TranslationNetworkException
import com.example.model.AppLanguage
import com.example.model.ListeningState
import com.example.model.TranslationRecord
import com.example.model.TranslationUiState
import com.example.model.UserPreferences
import com.example.service.TranslatorForegroundService
import com.example.speech.ContinuousSpeechManager
import com.example.speech.VoiceOutputManager
import com.example.util.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "TranslatorCoordinator"

class TranslatorCoordinator private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val prefsRepo = PreferencesRepository(appContext)
    private val translationRepo = GeminiTranslationRepository()
    private val voiceOutput = VoiceOutputManager(appContext)
    private val networkMonitor = NetworkMonitor(appContext)

    private val _preferences = MutableStateFlow(UserPreferences())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private val _listeningState = MutableStateFlow(ListeningState())
    val listeningState: StateFlow<ListeningState> = _listeningState.asStateFlow()

    private val _uiState = MutableStateFlow<TranslationUiState>(TranslationUiState.Idle)
    val uiState: StateFlow<TranslationUiState> = _uiState.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _history = MutableStateFlow<List<TranslationRecord>>(emptyList())
    val history: StateFlow<List<TranslationRecord>> = _history.asStateFlow()

    val selectedVoiceLabel: StateFlow<String> = voiceOutput.selectedVoiceLabel
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    private var activeTranslationJob: Job? = null
    private var pendingRetryText: String? = null
    private var pendingRetryFromVoice: Boolean = false

    private val speechManager = ContinuousSpeechManager(
        context = appContext,
        onPartialText = { partial ->
            _listeningState.update { it.copy(partialTranscript = partial) }
            if (partial.isNotBlank()) {
                _inputText.value = partial
            }
        },
        onFinalText = { spokenText ->
            _inputText.value = spokenText
            translateText(spokenText, isFromVoice = true)
        },
        onRmsChangedDb = { rms ->
            _listeningState.update { it.copy(rmsDb = rms) }
        },
        onStatusChanged = { status ->
            _listeningState.update { it.copy(statusMessage = status) }
        },
        onFatalError = { message ->
            stopListening()
            _uiState.value = TranslationUiState.Error(message)
        }
    )

    init {
        _listeningState.update {
            it.copy(speechRecognizerAvailable = speechManager.isRecognitionAvailable())
        }

        scope.launch {
            prefsRepo.preferencesFlow.collectLatest { prefs ->
                _preferences.value = prefs
                voiceOutput.previewVoiceLabel(prefs.targetLanguage)
                if (_listeningState.value.isListening) {
                    speechManager.updateLanguage(prefs.sourceLanguage)
                    refreshNotificationIfRunning()
                }
            }
        }

        scope.launch {
            voiceOutput.isSpeaking.collectLatest { speaking ->
                _listeningState.update { it.copy(isSpeaking = speaking) }
            }
        }

        // Auto-retry any queued translation as soon as internet connectivity is restored
        scope.launch {
            networkMonitor.isOnline.collectLatest { online ->
                val queued = pendingRetryText
                if (online && !queued.isNullOrBlank()) {
                    pendingRetryText = null
                    translateText(queued, isFromVoice = pendingRetryFromVoice)
                }
            }
        }
    }

    fun updateInputText(text: String) {
        _inputText.value = text
    }

    fun startListening() {
        val hasMicPermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission) {
            _uiState.value = TranslationUiState.Error(
                "Microphone permission is required before starting voice listening."
            )
            return
        }

        if (!speechManager.isRecognitionAvailable()) {
            _listeningState.update { it.copy(speechRecognizerAvailable = false) }
            _uiState.value = TranslationUiState.Error(
                "On-device speech recognition service is unavailable. Use text translation below."
            )
            return
        }

        val prefs = _preferences.value
        _listeningState.update {
            it.copy(
                isListening = true,
                statusMessage = "Starting continuous ${prefs.sourceLanguage.englishName} listening..."
            )
        }

        if (prefs.backgroundModeEnabled) {
            startForegroundService()
        }

        speechManager.startContinuousListening(prefs.sourceLanguage)
    }

    fun stopListening() {
        speechManager.stopContinuousListening()
        voiceOutput.stop()
        _listeningState.update {
            it.copy(
                isListening = false,
                isBackgroundServiceActive = false,
                partialTranscript = "",
                rmsDb = 0f,
                statusMessage = "Listening paused • Tap Start Listening to resume"
            )
        }
        stopForegroundService()
    }

    fun onForegroundServiceRunningChanged(active: Boolean) {
        _listeningState.update { it.copy(isBackgroundServiceActive = active) }
    }

    fun translateText(rawText: String = _inputText.value, isFromVoice: Boolean = false) {
        val text = rawText.trim()
        if (text.isEmpty()) {
            _uiState.value = TranslationUiState.Error("Enter or speak a phrase to translate.")
            return
        }

        if (!networkMonitor.checkCurrentlyOnline()) {
            pendingRetryText = text
            pendingRetryFromVoice = isFromVoice
            _uiState.value = TranslationUiState.Error(
                message = "No internet connection. Will automatically retry when network returns.",
                isNetworkError = true
            )
            refreshNotificationIfRunning("Waiting for internet connection...")
            return
        }

        pendingRetryText = null
        val prefs = _preferences.value
        activeTranslationJob?.cancel()
        activeTranslationJob = scope.launch {
            _uiState.value = TranslationUiState.Translating(
                sourceText = text,
                statusDetail = "Translating to ${prefs.targetLanguage.englishName}..."
            )
            if (isFromVoice) {
                _listeningState.update {
                    it.copy(statusMessage = "Translating to ${prefs.targetLanguage.englishName}...")
                }
            }

            try {
                val result = translationRepo.translate(
                    inputText = text,
                    sourceLanguage = prefs.sourceLanguage,
                    targetLanguage = prefs.targetLanguage,
                    onStatusUpdate = { status ->
                        _uiState.value = TranslationUiState.Translating(
                            sourceText = text,
                            statusDetail = status
                        )
                        if (isFromVoice) {
                            _listeningState.update { it.copy(statusMessage = status) }
                        }
                    }
                )

                val record = TranslationRecord(
                    id = UUID.randomUUID().toString(),
                    sourceText = text,
                    translatedText = result.translatedText,
                    pronunciationHint = result.pronunciationHint,
                    sourceLanguage = prefs.sourceLanguage,
                    targetLanguage = prefs.targetLanguage,
                    timestampMillis = System.currentTimeMillis(),
                    isFromVoice = isFromVoice
                )

                _uiState.value = TranslationUiState.Success(record)
                _history.update { current -> (listOf(record) + current).take(40) }
                refreshNotificationIfRunning(record.translatedText)

                if (prefs.autoSpeakEnabled) {
                    speakText(record.translatedText, record.targetLanguage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TranslationNetworkException) {
                Log.e(TAG, "Network or timeout translation error", e)
                pendingRetryText = text
                pendingRetryFromVoice = isFromVoice
                _uiState.value = TranslationUiState.Error(
                    message = e.message ?: "Network error while translating. Tap Retry.",
                    isNetworkError = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _uiState.value = TranslationUiState.Error(
                    message = e.localizedMessage ?: "Translation failed. Please try again.",
                    isNetworkError = false
                )
            }
        }
    }

    fun speakText(text: String, language: AppLanguage) {
        val prefs = _preferences.value
        val wasListening = _listeningState.value.isListening
        if (wasListening) {
            speechManager.pauseForVoiceOutput()
        }

        voiceOutput.speak(
            text = text,
            language = language,
            speechRate = prefs.speechRate,
            voicePitch = prefs.voicePitch
        ) {
            if (_listeningState.value.isListening) {
                speechManager.resumeAfterVoiceOutput()
            }
        }
    }

    fun stopSpeaking() {
        voiceOutput.stop()
        if (_listeningState.value.isListening) {
            speechManager.resumeAfterVoiceOutput()
        }
    }

    fun setSourceLanguage(language: AppLanguage) {
        val current = _preferences.value
        val newTarget = if (current.targetLanguage == language) {
            current.sourceLanguage
        } else {
            current.targetLanguage
        }
        scope.launch {
            prefsRepo.setSourceAndTarget(language, newTarget)
        }
    }

    fun setTargetLanguage(language: AppLanguage) {
        val current = _preferences.value
        val newSource = if (current.sourceLanguage == language) {
            current.targetLanguage
        } else {
            current.sourceLanguage
        }
        scope.launch {
            prefsRepo.setSourceAndTarget(newSource, language)
        }
    }

    fun setLanguagePair(source: AppLanguage, target: AppLanguage) {
        if (source == target) return
        scope.launch {
            prefsRepo.setSourceAndTarget(source, target)
        }
    }

    fun swapLanguages() {
        val current = _preferences.value
        scope.launch {
            prefsRepo.setSourceAndTarget(current.targetLanguage, current.sourceLanguage)
        }
    }

    fun setBackgroundModeEnabled(enabled: Boolean) {
        scope.launch {
            prefsRepo.setBackgroundModeEnabled(enabled)
            if (_listeningState.value.isListening) {
                if (enabled) {
                    startForegroundService()
                } else {
                    stopForegroundService()
                }
            }
        }
    }

    fun setAutoSpeakEnabled(enabled: Boolean) {
        scope.launch {
            prefsRepo.setAutoSpeakEnabled(enabled)
        }
    }

    fun setVoiceTuning(rate: Float, pitch: Float) {
        scope.launch {
            prefsRepo.setVoiceTuning(rate, pitch)
        }
    }

    fun clearHistory() {
        _history.value = emptyList()
    }

    private fun startForegroundService() {
        val prefs = _preferences.value
        val intent = Intent(appContext, TranslatorForegroundService::class.java).apply {
            action = TranslatorForegroundService.ACTION_START
            putExtra(
                TranslatorForegroundService.EXTRA_DIRECTION,
                "${prefs.sourceLanguage.englishName} → ${prefs.targetLanguage.englishName}"
            )
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    private fun refreshNotificationIfRunning(latestTranslation: String? = null) {
        if (!_listeningState.value.isBackgroundServiceActive) return
        val prefs = _preferences.value
        val intent = Intent(appContext, TranslatorForegroundService::class.java).apply {
            action = TranslatorForegroundService.ACTION_UPDATE
            putExtra(
                TranslatorForegroundService.EXTRA_DIRECTION,
                "${prefs.sourceLanguage.englishName} → ${prefs.targetLanguage.englishName}"
            )
            if (!latestTranslation.isNullOrBlank()) {
                putExtra(TranslatorForegroundService.EXTRA_PREVIEW, latestTranslation)
            }
        }
        appContext.startService(intent)
    }

    private fun stopForegroundService() {
        val intent = Intent(appContext, TranslatorForegroundService::class.java).apply {
            action = TranslatorForegroundService.ACTION_STOP
        }
        appContext.stopService(intent)
    }

    companion object {
        @Volatile
        private var instance: TranslatorCoordinator? = null

        fun getInstance(context: Context): TranslatorCoordinator =
            instance ?: synchronized(this) {
                instance ?: TranslatorCoordinator(context.applicationContext).also {
                    instance = it
                }
            }
    }
}
