package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AppLanguage
import com.example.model.ListeningState
import com.example.model.TranslationRecord
import com.example.model.TranslationUiState
import com.example.model.UserPreferences
import com.example.ui.components.AcousticWaveform
import com.example.ui.components.VoiceSettingsSheet
import com.example.ui.theme.ActiveCoral
import com.example.ui.theme.TeluguFontFamily
import kotlinx.coroutines.launch

@Composable
fun TranslatorScreen(
    viewModel: TranslatorViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val listeningState by viewModel.listeningState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val selectedVoiceLabel by viewModel.selectedVoiceLabel.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    var showVoiceSettings by remember { mutableStateOf(false) }
    var micPermissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

        if (micGranted) {
            micPermissionDenied = false
            viewModel.startListening()
        } else {
            micPermissionDenied = true
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Microphone permission is needed for continuous speech listening."
                )
            }
        }
    }

    fun requestPermissionsAndStart() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (needed.isEmpty()) {
            micPermissionDenied = false
            viewModel.startListening()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            ListeningBottomDock(
                isListening = listeningState.isListening,
                isBackgroundActive = listeningState.isBackgroundServiceActive,
                backgroundModeEnabled = preferences.backgroundModeEnabled,
                onStartListening = { requestPermissionsAndStart() },
                onStopListening = { viewModel.stopListening() }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    HeaderHeroCard(
                        preferences = preferences,
                        listeningState = listeningState,
                        onOpenSettings = { showVoiceSettings = true },
                        onToggleBackgroundMode = { viewModel.setBackgroundModeEnabled(it) }
                    )
                }

                if (!isOnline) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_status_banner")
                        ) {
                            Text(
                                text = "Offline — Waiting for internet connection to resume live translation.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                if (micPermissionDenied) {
                    item {
                        PermissionBanner(
                            onGrantClick = { requestPermissionsAndStart() },
                            onOpenAppSettings = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                                context.startActivity(intent)
                            }
                        )
                    }
                }

                item {
                    LanguageSelectionSection(
                        sourceLanguage = preferences.sourceLanguage,
                        targetLanguage = preferences.targetLanguage,
                        onSelectSource = viewModel::setSourceLanguage,
                        onSelectTarget = viewModel::setTargetLanguage,
                        onSwap = viewModel::swapLanguages,
                        onQuickPair = viewModel::setLanguagePair
                    )
                }

                item {
                    SpeechAndTextInputCard(
                        inputText = inputText,
                        sourceLanguage = preferences.sourceLanguage,
                        listeningState = listeningState,
                        onInputChange = viewModel::updateInputText,
                        onClear = { viewModel.updateInputText("") },
                        onTranslate = {
                            keyboardController?.hide()
                            viewModel.translateText()
                        },
                        onPhraseClick = { phrase ->
                            keyboardController?.hide()
                            viewModel.updateInputText(phrase)
                            viewModel.translateText(phrase)
                        }
                    )
                }

                item {
                    TranslationOutputCard(
                        uiState = uiState,
                        targetLanguage = preferences.targetLanguage,
                        isSpeaking = listeningState.isSpeaking,
                        selectedVoiceLabel = selectedVoiceLabel,
                        onSpeak = { text, lang ->
                            if (listeningState.isSpeaking) {
                                viewModel.stopSpeaking()
                            } else {
                                viewModel.speakText(text, lang)
                            }
                        },
                        onCopy = { translated ->
                            clipboard.setText(AnnotatedString(translated))
                            scope.launch {
                                snackbarHostState.showSnackbar("Copied translation")
                            }
                        },
                        onShare = { record ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "${record.sourceText}\n→ ${record.translatedText}"
                                )
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Share translation")
                            )
                        },
                        onRetry = { viewModel.translateText() }
                    )
                }

                item {
                    BackgroundModeCard(
                        backgroundModeEnabled = preferences.backgroundModeEnabled,
                        isServiceActive = listeningState.isBackgroundServiceActive,
                        autoSpeakEnabled = preferences.autoSpeakEnabled,
                        onBackgroundModeChanged = viewModel::setBackgroundModeEnabled,
                        onAutoSpeakChanged = viewModel::setAutoSpeakEnabled
                    )
                }

                if (history.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Translations (${history.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(
                                onClick = viewModel::clearHistory,
                                modifier = Modifier.testTag("clear_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear")
                            }
                        }
                    }

                    items(history, key = { it.id }) { record ->
                        HistoryItemCard(
                            record = record,
                            onSpeak = { viewModel.speakText(record.translatedText, record.targetLanguage) },
                            onCopy = {
                                clipboard.setText(AnnotatedString(record.translatedText))
                                scope.launch {
                                    snackbarHostState.showSnackbar("Copied translation")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showVoiceSettings) {
        VoiceSettingsSheet(
            preferences = preferences,
            selectedVoiceLabel = selectedVoiceLabel,
            onDismiss = { showVoiceSettings = false },
            onAutoSpeakChanged = viewModel::setAutoSpeakEnabled,
            onBackgroundModeChanged = viewModel::setBackgroundModeEnabled,
            onVoiceTuningChanged = viewModel::setVoiceTuning,
            onTestVoice = viewModel::testFemaleVoice
        )
    }
}

@Composable
private fun HeaderHeroCard(
    preferences: UserPreferences,
    listeningState: ListeningState,
    onOpenSettings: () -> Unit,
    onToggleBackgroundMode: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 4.dp,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_nakshatra_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xE612102C),
                                Color(0xBA1A1640),
                                Color(0x9912102C)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Nakshatra",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_subtitle_te),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = TeluguFontFamily
                        ),
                        color = Color(0xFFFDE68A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (preferences.backgroundModeEnabled) {
                            Color(0x382DD4BF)
                        } else {
                            Color(0x26FFFFFF)
                        },
                        modifier = Modifier
                            .clickable { onToggleBackgroundMode(!preferences.backgroundModeEnabled) }
                            .testTag("header_bg_mode_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (listeningState.isBackgroundServiceActive) {
                                    Icons.Default.NotificationsActive
                                } else {
                                    Icons.Outlined.Lock
                                },
                                contentDescription = null,
                                tint = if (preferences.backgroundModeEnabled) {
                                    Color(0xFF5EEAD4)
                                } else {
                                    Color(0xFFD1D5DB)
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    listeningState.isBackgroundServiceActive -> "BG Listening Live"
                                    preferences.backgroundModeEnabled -> "Background Mode ON"
                                    else -> "Background Mode OFF"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                FilledTonalIconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_voice_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Voice and background settings"
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionBanner(
    onGrantClick: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Microphone Access Needed",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = "Allow microphone access so Nakshatra can continuously listen and translate Telugu, English, and Hindi speech even when locked.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onGrantClick) {
                    Text("Allow Mic")
                }
                OutlinedButton(onClick = onOpenAppSettings) {
                    Text("App Settings")
                }
            }
        }
    }
}

@Composable
private fun LanguageSelectionSection(
    sourceLanguage: AppLanguage,
    targetLanguage: AppLanguage,
    onSelectSource: (AppLanguage) -> Unit,
    onSelectTarget: (AppLanguage) -> Unit,
    onSwap: () -> Unit,
    onQuickPair: (AppLanguage, AppLanguage) -> Unit,
) {
    val quickPairs = listOf(
        AppLanguage.TELUGU to AppLanguage.ENGLISH,
        AppLanguage.TELUGU to AppLanguage.HINDI,
        AppLanguage.ENGLISH to AppLanguage.TELUGU,
        AppLanguage.HINDI to AppLanguage.TELUGU,
        AppLanguage.ENGLISH to AppLanguage.HINDI,
        AppLanguage.HINDI to AppLanguage.ENGLISH
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LanguageDropdownButton(
                    label = "Speak / Type",
                    selected = sourceLanguage,
                    onSelected = onSelectSource,
                    testTag = "source_language_button",
                    modifier = Modifier.weight(1f)
                )

                FilledTonalIconButton(
                    onClick = onSwap,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("swap_languages_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Swap languages"
                    )
                }

                LanguageDropdownButton(
                    label = "Translate To",
                    selected = targetLanguage,
                    onSelected = onSelectTarget,
                    testTag = "target_language_button",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPairs.forEach { (src, tgt) ->
                val isSelected = src == sourceLanguage && tgt == targetLanguage
                FilterChip(
                    selected = isSelected,
                    onClick = { onQuickPair(src, tgt) },
                    label = {
                        Text(
                            text = "${src.nativeName} → ${tgt.nativeName}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = if (src == AppLanguage.TELUGU || tgt == AppLanguage.TELUGU) {
                                    TeluguFontFamily
                                } else {
                                    MaterialTheme.typography.labelMedium.fontFamily
                                }
                            )
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("quick_pair_${src.code}_${tgt.code}")
                )
            }
        }
    }
}

@Composable
private fun LanguageDropdownButton(
    label: String,
    selected: AppLanguage,
    onSelected: (AppLanguage) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = true }
                .testTag(testTag)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = selected.nativeName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (selected == AppLanguage.TELUGU) TeluguFontFamily else MaterialTheme.typography.titleMedium.fontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = selected.englishName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            AppLanguage.entries.forEach { lang ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = lang.nativeName,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = lang.englishName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelected(lang)
                    }
                )
            }
        }
    }
}

@Composable
private fun SpeechAndTextInputCard(
    inputText: String,
    sourceLanguage: AppLanguage,
    listeningState: ListeningState,
    onInputChange: (String) -> Unit,
    onClear: () -> Unit,
    onTranslate: () -> Unit,
    onPhraseClick: (String) -> Unit,
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            listeningState.isListening -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        },
        animationSpec = tween(250),
        label = "inputCardBorder"
    )

    val samplePhrases = when (sourceLanguage) {
        AppLanguage.TELUGU -> listOf(
            "నమస్కారం, మీరు ఎలా ఉన్నారు?",
            "దయచేసి నాకు సహాయం చేయండి",
            "దీని ధర ఎంత?"
        )
        AppLanguage.HINDI -> listOf(
            "नमस्ते, आप कैसे हैं?",
            "कृपया मेरी मदद करें",
            "इसकी कीमत क्या है?"
        )
        AppLanguage.ENGLISH -> listOf(
            "Hello, how are you?",
            "Please help me find this place",
            "Thank you very much"
        )
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (listeningState.isListening) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    listeningState.isSpeaking -> MaterialTheme.colorScheme.tertiary
                                    listeningState.isListening -> ActiveCoral
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            )
                    )
                    Text(
                        text = listeningState.statusMessage,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (listeningState.isListening) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (listeningState.isListening) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Audio active",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            AcousticWaveform(
                isListening = listeningState.isListening,
                isSpeaking = listeningState.isSpeaking,
                rmsDb = listeningState.rmsDb
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                placeholder = {
                    Text(
                        text = when (sourceLanguage) {
                            AppLanguage.TELUGU -> "తెలుగులో మాట్లాడండి లేదా ఇక్కడ టైప్ చేయండి..."
                            AppLanguage.HINDI -> "हिन्दी में बोलें या यहाँ लिखें..."
                            AppLanguage.ENGLISH -> "Speak or type in English..."
                        },
                        style = TextStyle(
                            fontFamily = if (sourceLanguage == AppLanguage.TELUGU) {
                                TeluguFontFamily
                            } else {
                                MaterialTheme.typography.bodyLarge.fontFamily
                            },
                            fontSize = 16.sp
                        )
                    )
                },
                textStyle = TextStyle(
                    fontFamily = if (sourceLanguage == AppLanguage.TELUGU) {
                        TeluguFontFamily
                    } else {
                        MaterialTheme.typography.bodyLarge.fontFamily
                    },
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                minLines = 2,
                maxLines = 4,
                trailingIcon = {
                    if (inputText.isNotEmpty()) {
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier.testTag("clear_input_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear text"
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onTranslate() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("source_text_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${sourceLanguage.nativeName} Input",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onTranslate,
                    enabled = inputText.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("translate_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.translate_button))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(visible = inputText.isBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Try a quick phrase:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        samplePhrases.forEachIndexed { idx, phrase ->
                            AssistChip(
                                onClick = { onPhraseClick(phrase) },
                                label = {
                                    Text(
                                        text = phrase,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = if (sourceLanguage == AppLanguage.TELUGU) {
                                                TeluguFontFamily
                                            } else {
                                                MaterialTheme.typography.bodyMedium.fontFamily
                                            }
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("sample_phrase_chip_$idx")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TranslationOutputCard(
    uiState: TranslationUiState,
    targetLanguage: AppLanguage,
    isSpeaking: Boolean,
    selectedVoiceLabel: String,
    onSpeak: (String, AppLanguage) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (TranslationRecord) -> Unit,
    onRetry: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                shape = RoundedCornerShape(22.dp)
            )
            .testTag("translation_output_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "${targetLanguage.nativeName} • ${targetLanguage.englishName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = selectedVoiceLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            when (uiState) {
                is TranslationUiState.Idle -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "నక్షత్ర సిద్ధంగా ఉంది • Ready to Translate",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = TeluguFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap Start Listening for continuous speech translation or enter text above. Translations are spoken aloud in a clear natural female voice.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is TranslationUiState.Translating -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = uiState.statusDetail,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                is TranslationUiState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("retry_translation_button")
                        ) {
                            Text("Retry Translation")
                        }
                    }
                }

                is TranslationUiState.Success -> {
                    val record = uiState.record
                    Text(
                        text = record.translatedText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = if (record.targetLanguage == AppLanguage.TELUGU) {
                                TeluguFontFamily
                            } else {
                                MaterialTheme.typography.headlineMedium.fontFamily
                            },
                            fontSize = 24.sp,
                            lineHeight = 32.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("translated_result_text")
                    )

                    if (record.pronunciationHint.isNotBlank()) {
                        Text(
                            text = "Pronunciation: ${record.pronunciationHint}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { onSpeak(record.translatedText, record.targetLanguage) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("speak_translation_button")
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) {
                                    Icons.Default.Stop
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSpeaking) "Stop Voice" else "Female Voice")
                        }

                        FilledTonalIconButton(
                            onClick = { onCopy(record.translatedText) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("copy_translation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy translation"
                            )
                        }

                        FilledTonalIconButton(
                            onClick = { onShare(record) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("share_translation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share translation"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundModeCard(
    backgroundModeEnabled: Boolean,
    isServiceActive: Boolean,
    autoSpeakEnabled: Boolean,
    onBackgroundModeChanged: (Boolean) -> Unit,
    onAutoSpeakChanged: (Boolean) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (backgroundModeEnabled) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockClock,
                            contentDescription = null,
                            tint = if (backgroundModeEnabled) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (backgroundModeEnabled) {
                                "Background Mode ON"
                            } else {
                                "Background Mode OFF"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isServiceActive) {
                                "Foreground mic service & notification running"
                            } else {
                                "Continue listening when phone screen is locked"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = backgroundModeEnabled,
                    onCheckedChange = onBackgroundModeChanged,
                    modifier = Modifier.testTag("background_mode_switch")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Auto Female Voice Output",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Speak translations aloud immediately",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = autoSpeakEnabled,
                    onCheckedChange = onAutoSpeakChanged,
                    modifier = Modifier.testTag("auto_speak_switch")
                )
            }
        }
    }
}

@Composable
private fun HistoryItemCard(
    record: TranslationRecord,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${record.sourceLanguage.shortCode} → ${record.targetLanguage.shortCode}" +
                            if (record.isFromVoice) " • Voice" else " • Text",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Row {
                    IconButton(
                        onClick = onSpeak,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Play female voice",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy translation"
                        )
                    }
                }
            }

            Text(
                text = record.sourceText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (record.sourceLanguage == AppLanguage.TELUGU) {
                        TeluguFontFamily
                    } else {
                        MaterialTheme.typography.bodyMedium.fontFamily
                    }
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = record.translatedText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = if (record.targetLanguage == AppLanguage.TELUGU) {
                        TeluguFontFamily
                    } else {
                        MaterialTheme.typography.titleMedium.fontFamily
                    }
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ListeningBottomDock(
    isListening: Boolean,
    isBackgroundActive: Boolean,
    backgroundModeEnabled: Boolean,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
) {
    Surface(
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isListening) {
                    Text(
                        text = if (isBackgroundActive || backgroundModeEnabled) {
                            "Continuous listening active • Persistent lock-screen service ON"
                        } else {
                            "Continuous listening active • In-app mode"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onStartListening,
                        enabled = !isListening,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("start_listening_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isListening) "Listening..." else stringResource(R.string.start_listening),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onStopListening,
                        enabled = isListening,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isListening) ActiveCoral else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isListening) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("stop_listening_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.stop_listening),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
