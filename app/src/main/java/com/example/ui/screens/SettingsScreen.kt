package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AiSettings
import com.example.data.model.AiTone
import com.example.data.model.LanguagePreference
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.ui.UiState
import com.example.ui.components.ErrorBanner
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    profileState: UiState<UserProfile?>,
    aiSettingsState: UiState<AiSettings>,
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSaveProfile: (String, String) -> Unit,
    onSaveAiSettings: (AiSettings) -> Unit,
    onSignOut: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val ai = (aiSettingsState as? UiState.Success)?.data

    var displayName by remember { mutableStateOf("") }
    var businessName by remember { mutableStateOf("") }
    var defaultLanguage by remember { mutableStateOf(LanguagePreference.AUTO) }
    var tone by remember { mutableStateOf(AiTone.FRIENDLY) }
    var systemPrompt by remember { mutableStateOf("") }
    var useKb by remember { mutableStateOf(true) }
    var autoReply by remember { mutableStateOf(false) }
    var sentenceLimit by remember { mutableFloatStateOf(4f) }

    LaunchedEffect(profile) {
        if (profile != null) {
            displayName = profile.displayName
            businessName = profile.businessName.orEmpty()
        }
    }

    LaunchedEffect(ai) {
        if (ai != null) {
            defaultLanguage = LanguagePreference.fromRaw(ai.defaultLanguage)
            tone = AiTone.fromRaw(ai.tone)
            systemPrompt = ai.systemPrompt
            useKb = ai.useKnowledgeBase
            autoReply = ai.autoReplyEnabled
            sentenceLimit = ai.maxReplySentences.toFloat().coerceIn(1f, 10f)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.titleLarge)
        }

        if (aiSettingsState is UiState.Error) {
            item { ErrorBanner(message = aiSettingsState.message) }
        }

        // Theme Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }
        }

        // Workspace Profile Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Workspace Profile", style = MaterialTheme.typography.titleMedium)
                    val profileEmail = profile?.email
                    if (!profileEmail.isNullOrBlank()) {
                        Text(
                            text = "Signed in as $profileEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Business / Desk Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveProfile(displayName, businessName) },
                        enabled = displayName.isNotBlank(),
                        modifier = Modifier.testTag("save_profile_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Profile")
                    }
                }
            }
        }

        // Gemini AI Settings Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Gemini AI Assistant", style = MaterialTheme.typography.titleMedium)

                    Text("Default Language", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguagePreference.entries.forEach { lang ->
                            FilterChip(
                                selected = defaultLanguage == lang,
                                onClick = { defaultLanguage = lang },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    Text("Response Tone", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiTone.entries.forEach { t ->
                            FilterChip(
                                selected = tone == t,
                                onClick = { tone = t },
                                label = { Text(t.label) }
                            )
                        }
                    }

                    Text(
                        text = "Reply Length Cap: ${sentenceLimit.roundToInt()} sentences",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = sentenceLimit,
                        onValueChange = { sentenceLimit = it },
                        valueRange = 1f..10f,
                        steps = 8
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Use Knowledge Base Grounding", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = useKb, onCheckedChange = { useKb = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable AI Auto-Reply Preference", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = autoReply, onCheckedChange = { autoReply = it })
                    }

                    OutlinedTextField(
                        value = systemPrompt,
                        onValueChange = { systemPrompt = it },
                        label = { Text("Assistant System Instruction") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveAiSettings(
                                (ai ?: AiSettings()).copy(
                                    defaultLanguage = defaultLanguage.name,
                                    tone = tone.name,
                                    systemPrompt = systemPrompt,
                                    useKnowledgeBase = useKb,
                                    autoReplyEnabled = autoReply,
                                    maxReplySentences = sentenceLimit.roundToInt().toLong()
                                )
                            )
                        },
                        modifier = Modifier.testTag("save_ai_settings_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save AI Preferences")
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
