package com.example.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceOutputManager"

class VoiceOutputManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var audioFocusRequest: AudioFocusRequest? = null

    private data class PendingSpeak(
        val text: String,
        val language: AppLanguage,
        val speechRate: Float,
        val voicePitch: Float,
        val onFinished: (() -> Unit)?
    )

    private var pendingCompletion: (() -> Unit)? = null
    private var pendingSpeakRequest: PendingSpeak? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _selectedVoiceLabel = MutableStateFlow("Natural Female Voice")
    val selectedVoiceLabel: StateFlow<String> = _selectedVoiceLabel.asStateFlow()

    private val _ttsError = MutableStateFlow<String?>(null)
    val ttsError: StateFlow<String?> = _ttsError.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        mainHandler.post {
            try {
                tts = TextToSpeech(appContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        isInitialized = true
                        configureAudioAttributes()
                        setupUtteranceListener()
                        Log.d(TAG, "TextToSpeech initialized successfully.")
                        pendingSpeakRequest?.let { req ->
                            pendingSpeakRequest = null
                            speak(req.text, req.language, req.speechRate, req.voicePitch, req.onFinished)
                        }
                    } else {
                        isInitialized = false
                        _ttsError.value = "Voice engine initialization failed (code $status)."
                        Log.e(TAG, "TextToSpeech init failed: $status")
                        pendingSpeakRequest?.onFinished?.invoke()
                        pendingSpeakRequest = null
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to construct TextToSpeech", e)
                _ttsError.value = "Voice output unavailable on this device."
            }
        }
    }

    private fun configureAudioAttributes() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        tts?.setAudioAttributes(attributes)
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                abandonFocus()
                _isSpeaking.value = false
                mainHandler.post {
                    pendingCompletion?.invoke()
                    pendingCompletion = null
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                abandonFocus()
                _isSpeaking.value = false
                mainHandler.post {
                    pendingCompletion?.invoke()
                    pendingCompletion = null
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                abandonFocus()
                _isSpeaking.value = false
                Log.e(TAG, "TTS utterance error: $errorCode")
                mainHandler.post {
                    pendingCompletion?.invoke()
                    pendingCompletion = null
                }
            }
        })
    }

    fun speak(
        text: String,
        language: AppLanguage,
        speechRate: Float = 0.95f,
        voicePitch: Float = 1.04f,
        onFinished: (() -> Unit)? = null,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            onFinished?.invoke()
            return
        }

        mainHandler.post {
            val engine = tts
            if (!isInitialized || engine == null) {
                Log.d(TAG, "TTS still initializing; queuing speech output.")
                pendingSpeakRequest = PendingSpeak(trimmed, language, speechRate, voicePitch, onFinished)
                return@post
            }

            pendingCompletion = onFinished
            val targetLocale = selectLocaleAndFemaleVoice(engine, language)
            engine.setSpeechRate(speechRate.coerceIn(0.65f, 1.35f))
            engine.setPitch(voicePitch.coerceIn(0.85f, 1.25f))

            requestFocus()
            _isSpeaking.value = true

            val utteranceId = UUID.randomUUID().toString()
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            }
            val result = engine.speak(trimmed, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            if (result == TextToSpeech.ERROR) {
                Log.e(TAG, "TTS speak failed for locale ${targetLocale.toLanguageTag()}")
                abandonFocus()
                _isSpeaking.value = false
                pendingCompletion?.invoke()
                pendingCompletion = null
            }
        }
    }

    fun stop() {
        mainHandler.post {
            pendingSpeakRequest = null
            pendingCompletion = null
            try {
                tts?.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping TTS", e)
            }
            abandonFocus()
            _isSpeaking.value = false
        }
    }

    fun previewVoiceLabel(language: AppLanguage) {
        mainHandler.post {
            val engine = tts
            if (isInitialized && engine != null) {
                selectLocaleAndFemaleVoice(engine, language)
            }
        }
    }

    private fun selectLocaleAndFemaleVoice(
        engine: TextToSpeech,
        language: AppLanguage,
    ): Locale {
        val primaryLocale = Locale.forLanguageTag(language.ttsLanguageTag)
        val fallbackLocales = when (language) {
            AppLanguage.ENGLISH -> listOf(primaryLocale, Locale.US, Locale.UK)
            AppLanguage.TELUGU -> listOf(primaryLocale, Locale("te", "IN"))
            AppLanguage.HINDI -> listOf(primaryLocale, Locale("hi", "IN"))
        }

        val chosenLocale = fallbackLocales.firstOrNull { loc ->
            val avail = engine.isLanguageAvailable(loc)
            avail >= TextToSpeech.LANG_AVAILABLE
        } ?: primaryLocale

        engine.language = chosenLocale

        val allVoices = try {
            engine.voices.orEmpty()
        } catch (e: Exception) {
            emptySet()
        }

        val bestFemaleVoice = pickBestFemaleVoice(allVoices, chosenLocale, language)
        if (bestFemaleVoice != null) {
            engine.voice = bestFemaleVoice
            val qualityBadge = if (bestFemaleVoice.quality >= Voice.QUALITY_HIGH) "HD" else "Natural"
            _selectedVoiceLabel.value = "${language.englishName} Female ($qualityBadge)"
        } else {
            _selectedVoiceLabel.value = "${language.englishName} Natural Female"
        }

        return chosenLocale
    }

    private fun pickBestFemaleVoice(
        voices: Set<Voice>,
        locale: Locale,
        language: AppLanguage,
    ): Voice? {
        if (voices.isEmpty()) return null

        val matchingLanguageVoices = voices.filter { voice ->
            voice.locale.language.equals(locale.language, ignoreCase = true)
        }
        if (matchingLanguageVoices.isEmpty()) return null

        val femaleHints = listOf(
            "female", "-f-", "tef", "hif", "enf", "sfg", "tpf", "sfb", "tpd",
            "iol", "iom", "iog", "lekha", "veena", "swara", "shruti", "neerja",
            "kajal", "aditi", "raveena", "aria", "jenny", "samantha", "wavenet-a",
            "wavenet-c", "wavenet-e", "neural2-a", "neural2-c", "neural2-e",
            "x-tef", "x-hif", "x-ene", "x-sfg", "x-tpf", "x-iol"
        )
        val maleHints = listOf(
            "male", "-m-", "tem", "him", "enm", "rishi", "prabhat", "madhur",
            "wavenet-b", "wavenet-d", "neural2-b", "neural2-d", "x-tem", "x-him", "x-end"
        )

        return matchingLanguageVoices.maxByOrNull { voice ->
            var score = 0
            val lowerName = voice.name.lowercase(Locale.ROOT)
            val featuresStr = voice.features.orEmpty().joinToString(",").lowercase(Locale.ROOT)

            if (voice.locale.country.equals(locale.country, ignoreCase = true)) {
                score += 40
            } else if (language == AppLanguage.ENGLISH && voice.locale.country.equals("US", true)) {
                score += 20
            }

            if (femaleHints.any { lowerName.contains(it) || featuresStr.contains(it) }) {
                score += 120
            }
            if (maleHints.any { lowerName.contains(it) || featuresStr.contains(it) }) {
                score -= 150
            }

            when {
                voice.quality >= Voice.QUALITY_VERY_HIGH -> score += 50
                voice.quality >= Voice.QUALITY_HIGH -> score += 35
                voice.quality >= Voice.QUALITY_NORMAL -> score += 15
            }

            if (!voice.isNetworkConnectionRequired) {
                score += 10
            }

            score
        }
    }

    private fun requestFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                audioFocusRequest = focusReq
                audioManager.requestAudioFocus(focusReq)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to request audio focus", e)
        }
    }

    private fun abandonFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to abandon audio focus", e)
        }
    }

    fun release() {
        mainHandler.post {
            pendingCompletion = null
            abandonFocus()
            tts?.stop()
            tts?.shutdown()
            tts = null
            isInitialized = false
        }
    }
}
