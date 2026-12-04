package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.TranslatorCoordinator
import com.example.model.AppLanguage
import com.example.model.ListeningState
import com.example.model.TranslationRecord
import com.example.model.TranslationUiState
import com.example.model.UserPreferences
import kotlinx.coroutines.flow.StateFlow

class TranslatorViewModel(application: Application) : AndroidViewModel(application) {

    private val coordinator = TranslatorCoordinator.getInstance(application)

    val preferences: StateFlow<UserPreferences> = coordinator.preferences
    val listeningState: StateFlow<ListeningState> = coordinator.listeningState
    val uiState: StateFlow<TranslationUiState> = coordinator.uiState
    val inputText: StateFlow<String> = coordinator.inputText
    val history: StateFlow<List<TranslationRecord>> = coordinator.history
    val selectedVoiceLabel: StateFlow<String> = coordinator.selectedVoiceLabel
    val isOnline: StateFlow<Boolean> = coordinator.isOnline

    fun updateInputText(text: String) = coordinator.updateInputText(text)

    fun translateText(text: String = inputText.value) =
        coordinator.translateText(text, isFromVoice = false)

    fun startListening() = coordinator.startListening()

    fun stopListening() = coordinator.stopListening()

    fun speakText(text: String, language: AppLanguage) =
        coordinator.speakText(text, language)

    fun stopSpeaking() = coordinator.stopSpeaking()

    fun setSourceLanguage(language: AppLanguage) = coordinator.setSourceLanguage(language)

    fun setTargetLanguage(language: AppLanguage) = coordinator.setTargetLanguage(language)

    fun setLanguagePair(source: AppLanguage, target: AppLanguage) =
        coordinator.setLanguagePair(source, target)

    fun swapLanguages() = coordinator.swapLanguages()

    fun setBackgroundModeEnabled(enabled: Boolean) =
        coordinator.setBackgroundModeEnabled(enabled)

    fun setAutoSpeakEnabled(enabled: Boolean) =
        coordinator.setAutoSpeakEnabled(enabled)

    fun setVoiceTuning(rate: Float, pitch: Float) =
        coordinator.setVoiceTuning(rate, pitch)

    fun clearHistory() = coordinator.clearHistory()

    fun testFemaleVoice() {
        val target = preferences.value.targetLanguage
        val sample = when (target) {
            AppLanguage.TELUGU -> "నమస్కారం! నేను నక్షత్ర. మీ సహాయం కోసం సిద్ధంగా ఉన్నాను."
            AppLanguage.HINDI -> "नमस्ते! मैं नक्षत्र हूँ। मैं आपकी मदद के लिए तैयार हूँ।"
            AppLanguage.ENGLISH -> "Hello! I am Nakshatra, ready to translate your speech clearly."
        }
        coordinator.speakText(sample, target)
    }
}
