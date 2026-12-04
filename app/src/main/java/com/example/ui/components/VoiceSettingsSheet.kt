package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.UserPreferences
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSettingsSheet(
    preferences: UserPreferences,
    selectedVoiceLabel: String,
    onDismiss: () -> Unit,
    onAutoSpeakChanged: (Boolean) -> Unit,
    onBackgroundModeChanged: (Boolean) -> Unit,
    onVoiceTuningChanged: (Float, Float) -> Unit,
    onTestVoice: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column {
                    Text(
                        text = "Voice & Background Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Active profile: $selectedVoiceLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Speak Translations",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Automatically speak results in a clear natural female voice",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = preferences.autoSpeakEnabled,
                    onCheckedChange = onAutoSpeakChanged,
                    modifier = Modifier.testTag("sheet_auto_speak_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.height(16.dp)
                        )
                        Text(
                            text = "Background Mode (Lock Screen)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Keep foreground microphone service & persistent notification active when screen is locked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = preferences.backgroundModeEnabled,
                    onCheckedChange = onBackgroundModeChanged,
                    modifier = Modifier.testTag("sheet_background_mode_switch")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val speedLabel = ((preferences.speechRate * 100).roundToInt() / 100f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Voice Speed", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${speedLabel}x",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = preferences.speechRate,
                    onValueChange = { onVoiceTuningChanged(it, preferences.voicePitch) },
                    valueRange = 0.70f..1.25f,
                    modifier = Modifier.testTag("voice_speed_slider")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val pitchLabel = ((preferences.voicePitch * 100).roundToInt() / 100f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Female Voice Pitch", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${pitchLabel}x",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = preferences.voicePitch,
                    onValueChange = { onVoiceTuningChanged(preferences.speechRate, it) },
                    valueRange = 0.88f..1.20f,
                    modifier = Modifier.testTag("voice_pitch_slider")
                )
            }

            FilledTonalButton(
                onClick = onTestVoice,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("test_female_voice_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (preferences.targetLanguage) {
                        AppLanguage.TELUGU -> "Test Natural Female Voice (తెలుగు)"
                        AppLanguage.HINDI -> "Test Natural Female Voice (हिन्दी)"
                        AppLanguage.ENGLISH -> "Test Natural Female Voice (English)"
                    }
                )
            }
        }
    }
}
