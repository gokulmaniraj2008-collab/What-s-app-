package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.ConversationChannel
import com.example.data.model.ConversationStatus
import com.example.data.model.IntegrationConfig
import com.example.data.model.IntegrationStatus
import com.example.data.model.KnowledgeEntry
import com.example.data.model.LanguagePreference
import com.example.data.model.UserProfile
import com.example.ui.DashboardMetrics
import com.example.ui.GeminiStatus
import com.example.ui.RelaySection
import com.example.ui.UiState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LanguageBadge
import com.example.ui.components.RelayMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.components.statusColorFor
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.MintAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun DashboardScreen(
    profileState: UiState<UserProfile?>,
    metrics: DashboardMetrics,
    conversationsState: UiState<List<Conversation>>,
    integrationState: UiState<IntegrationConfig>,
    knowledgeState: UiState<List<KnowledgeEntry>>,
    geminiStatus: GeminiStatus,
    onNavigate: (RelaySection) -> Unit,
    onOpenConversation: (Conversation) -> Unit,
    onStartAiChat: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val integration = (integrationState as? UiState.Success)?.data
    val activeKbCount = (knowledgeState as? UiState.Success)?.data?.count { it.enabled } ?: 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = DeepEmerald)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_relay_hero_banner_1797307150068),
                        contentDescription = "Relay Desk workspace banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        DeepEmerald.copy(alpha = 0.94f),
                                        DeepEmerald.copy(alpha = 0.55f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(label = "₹0 Free Tier", color = MintAccent)
                            StatusPill(label = "EN • தமிழ் • Tanglish", color = Color.White)
                        }
                        Text(
                            text = profile?.businessName?.takeIf { it.isNotBlank() } ?: "Relay Desk Workspace",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = "Welcome back, ${profile?.displayName ?: "Operator"}. Real-time Firestore & Gemini AI Logic active.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Button(
                                onClick = onStartAiChat,
                                modifier = Modifier.testTag("dashboard_new_ai_chat_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MintAccent,
                                    contentColor = DeepEmerald
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open AI Chat")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(RelaySection.INTEGRATIONS) },
                                modifier = Modifier.testTag("dashboard_whatsapp_setup_btn"),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp API")
                            }
                        }
                    }
                }
            }
        }

        if (conversationsState is UiState.Error) {
            item {
                ErrorBanner(message = conversationsState.message)
            }
        }

        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 600.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RelayMetricCard(
                            title = "Total Conversations",
                            value = metrics.totalConversations.toString(),
                            subtitle = "Saved in Firestore",
                            icon = Icons.Rounded.Forum,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        RelayMetricCard(
                            title = "Unanswered",
                            value = metrics.unansweredMessages.toString(),
                            subtitle = "Awaiting reply",
                            icon = Icons.Rounded.MarkChatUnread,
                            accentColor = StatusWarning,
                            modifier = Modifier.weight(1f)
                        )
                        RelayMetricCard(
                            title = "AI Responses",
                            value = metrics.aiResponses.toString(),
                            subtitle = "Gemini generated",
                            icon = Icons.Rounded.AutoAwesome,
                            accentColor = StatusInfo,
                            modifier = Modifier.weight(1f)
                        )
                        RelayMetricCard(
                            title = "Knowledge Rules",
                            value = activeKbCount.toString(),
                            subtitle = "Active grounding docs",
                            icon = Icons.Rounded.Book,
                            accentColor = StatusSuccess,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RelayMetricCard(
                                title = "Total Chats",
                                value = metrics.totalConversations.toString(),
                                subtitle = "Firestore synced",
                                icon = Icons.Rounded.Forum,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            RelayMetricCard(
                                title = "Unanswered",
                                value = metrics.unansweredMessages.toString(),
                                subtitle = "Needs attention",
                                icon = Icons.Rounded.MarkChatUnread,
                                accentColor = StatusWarning,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RelayMetricCard(
                                title = "AI Responses",
                                value = metrics.aiResponses.toString(),
                                subtitle = "Gemini generated",
                                icon = Icons.Rounded.AutoAwesome,
                                accentColor = StatusInfo,
                                modifier = Modifier.weight(1f)
                            )
                            RelayMetricCard(
                                title = "KB Grounding",
                                value = activeKbCount.toString(),
                                subtitle = "Active FAQ entries",
                                icon = Icons.Rounded.Book,
                                accentColor = StatusSuccess,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 600.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GeminiStatusCard(
                            geminiStatus = geminiStatus,
                            onOpenAiChat = { onNavigate(RelaySection.AI_CHAT) },
                            modifier = Modifier.weight(1f)
                        )
                        WhatsAppStatusCard(
                            integration = integration,
                            onOpenIntegrations = { onNavigate(RelaySection.INTEGRATIONS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GeminiStatusCard(
                            geminiStatus = geminiStatus,
                            onOpenAiChat = { onNavigate(RelaySection.AI_CHAT) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        WhatsAppStatusCard(
                            integration = integration,
                            onOpenIntegrations = { onNavigate(RelaySection.INTEGRATIONS) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Conversations",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = { onNavigate(RelaySection.CONVERSATIONS) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("View All")
                }
            }
        }

        when (conversationsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> Unit
            is UiState.Success -> {
                if (metrics.recentConversations.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_empty_inbox_1797307151282),
                                    contentDescription = "No conversations yet",
                                    modifier = Modifier
                                        .size(140.dp)
                                        .clip(RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    text = "No conversations yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Start an AI Chat in English, Tamil, or Tanglish, or create a WhatsApp thread from Contacts.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = onStartAiChat) {
                                    Text("Start First AI Chat")
                                }
                            }
                        }
                    }
                } else {
                    items(metrics.recentConversations, key = { it.id }) { conv ->
                        RecentConversationRow(
                            conversation = conv,
                            onClick = { onOpenConversation(conv) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiStatusCard(
    geminiStatus: GeminiStatus,
    onOpenAiChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (label, color, detail) = when (geminiStatus) {
        GeminiStatus.Ready -> Triple("Ready (Free Tier)", StatusSuccess, "Firebase AI Logic • gemini-4-hydrogen + fallback")
        is GeminiStatus.Streaming -> Triple("Streaming", StatusInfo, "Generating via ${geminiStatus.modelName}")
        is GeminiStatus.Connected -> Triple("Connected", StatusSuccess, "Last verified response via ${geminiStatus.lastModel}")
        is GeminiStatus.Error -> Triple("API Error", StatusError, geminiStatus.message)
    }

    Card(
        modifier = modifier.clickable(onClick = onOpenAiChat),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Gemini AI Status", style = MaterialTheme.typography.titleSmall)
                }
                StatusPill(label = label, color = color)
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WhatsAppStatusCard(
    integration: IntegrationConfig?,
    onOpenIntegrations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = IntegrationStatus.fromRaw(integration?.status)
    val statusColor = statusColorFor(status.name)
    val autoReplyLabel = if (integration?.autoReplyEnabled == true) "Auto-Reply ON" else "Auto-Reply OFF"

    Card(
        modifier = modifier.clickable(onClick = onOpenIntegrations),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    Text("WhatsApp Cloud API", style = MaterialTheme.typography.titleSmall)
                }
                StatusPill(label = status.label, color = statusColor)
            }
            Text(
                text = integration?.statusMessage ?: "Not configured. Official Meta Cloud API optional.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = autoReplyLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentConversationRow(
    conversation: Conversation,
    onClick: () -> Unit
) {
    val channel = ConversationChannel.fromRaw(conversation.channel)
    val status = ConversationStatus.fromRaw(conversation.status)
    val lang = LanguagePreference.fromRaw(conversation.language)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("recent_conv_${conversation.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (channel == ConversationChannel.AI_CHAT) Icons.Rounded.AutoAwesome else Icons.Rounded.ChatBubbleOutline,
                        contentDescription = channel.label,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    LanguageBadge(language = lang)
                }
                Text(
                    text = conversation.lastMessagePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusPill(label = status.label, color = statusColorFor(status.name))
                Text(
                    text = formatTimestamp(conversation.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
