package com.example.model

enum class AppLanguage(
    val code: String,
    val speechLocale: String,
    val ttsLanguageTag: String,
    val englishName: String,
    val nativeName: String,
    val shortCode: String,
) {
    TELUGU(
        code = "te",
        speechLocale = "te-IN",
        ttsLanguageTag = "te-IN",
        englishName = "Telugu",
        nativeName = "తెలుగు",
        shortCode = "TE"
    ),
    ENGLISH(
        code = "en",
        speechLocale = "en-IN",
        ttsLanguageTag = "en-IN",
        englishName = "English",
        nativeName = "English",
        shortCode = "EN"
    ),
    HINDI(
        code = "hi",
        speechLocale = "hi-IN",
        ttsLanguageTag = "hi-IN",
        englishName = "Hindi",
        nativeName = "हिन्दी",
        shortCode = "HI"
    );

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TELUGU
    }
}

data class TranslationRecord(
    val id: String,
    val sourceText: String,
    val translatedText: String,
    val pronunciationHint: String,
    val sourceLanguage: AppLanguage,
    val targetLanguage: AppLanguage,
    val timestampMillis: Long,
    val isFromVoice: Boolean,
)

sealed interface TranslationUiState {
    data object Idle : TranslationUiState
    data class Translating(
        val sourceText: String,
        val statusDetail: String = "Translating accurately..."
    ) : TranslationUiState
    data class Success(val record: TranslationRecord) : TranslationUiState
    data class Error(
        val message: String,
        val isNetworkError: Boolean = false
    ) : TranslationUiState
}

data class ListeningState(
    val isListening: Boolean = false,
    val isBackgroundServiceActive: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialTranscript: String = "",
    val rmsDb: Float = 0f,
    val statusMessage: String = "Tap Start Listening or type to translate",
    val speechRecognizerAvailable: Boolean = true,
)

data class UserPreferences(
    val sourceLanguage: AppLanguage = AppLanguage.TELUGU,
    val targetLanguage: AppLanguage = AppLanguage.ENGLISH,
    val backgroundModeEnabled: Boolean = true,
    val autoSpeakEnabled: Boolean = true,
    val speechRate: Float = 0.95f,
    val voicePitch: Float = 1.04f,
)
