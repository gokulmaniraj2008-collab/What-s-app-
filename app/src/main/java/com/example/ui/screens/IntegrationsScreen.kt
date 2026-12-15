package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.IntegrationConfig
import com.example.data.model.IntegrationStatus
import com.example.ui.UiState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColorFor

@Composable
fun IntegrationsScreen(
    integrationState: UiState<IntegrationConfig>,
    isVerifying: Boolean,
    onSaveAndVerify: (
        phoneNumberId: String,
        businessAccountId: String,
        webhookVerifyToken: String,
        accessToken: String,
        autoReplyEnabled: Boolean,
        verifyNow: Boolean
    ) -> Unit,
    onToggleAutoReply: (Boolean) -> Unit
) {
    val config = (integrationState as? UiState.Success)?.data
    var phoneNumberId by remember { mutableStateOf("") }
    var businessAccountId by remember { mutableStateOf("") }
    var verifyToken by remember { mutableStateOf("") }
    var accessToken by remember { mutableStateOf("") }
    var autoReply by remember { mutableStateOf(false) }
    var showToken by remember { mutableStateOf(false) }

    LaunchedEffect(config) {
        if (config != null) {
            phoneNumberId = config.phoneNumberId
            businessAccountId = config.businessAccountId
            verifyToken = config.webhookVerifyToken
            accessToken = config.accessToken.orEmpty()
            autoReply = config.autoReplyEnabled
        }
    }

    val status = IntegrationStatus.fromRaw(config?.status)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Integrations", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Official WhatsApp Business Cloud API (Meta Graph v21.0). Never simulates QR pairing or unverified accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (integrationState is UiState.Error) {
            item { ErrorBanner(message = integrationState.message) }
        }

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("WhatsApp Cloud API", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(label = status.label, color = statusColorFor(status.name))
                    }

                    Text(
                        text = config?.statusMessage ?: "Not configured yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automatic AI Reply", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Enabled only after official Cloud API verification succeeds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config?.autoReplyEnabled ?: autoReply,
                            onCheckedChange = {
                                autoReply = it
                                onToggleAutoReply(it)
                            },
                            enabled = config?.configured == true,
                            modifier = Modifier.testTag("whatsapp_autoreply_switch")
                        )
                    }

                    OutlinedTextField(
                        value = phoneNumberId,
                        onValueChange = { phoneNumberId = it },
                        label = { Text("Meta Phone Number ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wa_phone_number_id_input")
                    )

                    OutlinedTextField(
                        value = businessAccountId,
                        onValueChange = { businessAccountId = it },
                        label = { Text("WhatsApp Business Account ID (Optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = verifyToken,
                        onValueChange = { verifyToken = it },
                        label = { Text("Webhook Verify Token") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = accessToken,
                        onValueChange = { accessToken = it },
                        label = { Text("Permanent / System User Access Token") },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(
                                    imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showToken) "Hide token" else "Show token"
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wa_access_token_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                phoneNumberId = ""
                                businessAccountId = ""
                                accessToken = ""
                                autoReply = false
                                onSaveAndVerify("", "", verifyToken, "", false, false)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Disable / Clear")
                        }
                        Button(
                            onClick = {
                                onSaveAndVerify(
                                    phoneNumberId,
                                    businessAccountId,
                                    verifyToken,
                                    accessToken,
                                    autoReply,
                                    true
                                )
                            },
                            enabled = !isVerifying && phoneNumberId.isNotBlank() && accessToken.isNotBlank(),
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("wa_verify_button")
                        ) {
                            if (isVerifying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verify & Save")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("₹0 Free-Tier Policy & Alternatives", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        text = "• Meta WhatsApp Cloud API includes 1,000 free customer-initiated service conversations/month and a free test number on developers.facebook.com.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "• Business-initiated marketing/utility templates or verified high-volume messaging require Meta billing. If unavailable, keep WhatsApp disabled and use Relay Desk's free Gemini AI Chat & Drafts directly.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "• For 24/7 incoming webhooks at ₹0, deploy a free Cloudflare Worker or Google Apps Script webhook using your Webhook Verify Token above.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
