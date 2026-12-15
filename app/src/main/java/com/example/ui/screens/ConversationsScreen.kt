package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationChannel
import com.example.data.model.ConversationStatus
import com.example.data.model.DeliveryStatus
import com.example.data.model.IntegrationConfig
import com.example.data.model.IntegrationStatus
import com.example.data.model.LanguagePreference
import com.example.data.model.MessageSender
import com.example.ui.UiState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LanguageBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.components.statusColorFor

private enum class ConversationFilter(val label: String) {
    ALL("All"),
    UNANSWERED("Unanswered"),
    WHATSAPP("WhatsApp"),
    AI_CHAT("AI Chat")
}

@Composable
fun ConversationsScreen(
    conversationsState: UiState<List<Conversation>>,
    activeConversationId: String?,
    messagesState: UiState<List<ChatMessage>>,
    integrationState: UiState<IntegrationConfig>,
    draftText: String,
    isAiGenerating: Boolean,
    isSendingWhatsApp: Boolean,
    onSelectConversation: (String?) -> Unit,
    onCreateConversation: (String, String, LanguagePreference) -> Unit,
    onAddIncomingMessage: (Conversation, String) -> Unit,
    onGenerateAiDraft: (Conversation) -> Unit,
    onUpdateDraftText: (String) -> Unit,
    onSaveReplyLocally: (Conversation, String, Boolean) -> Unit,
    onSendWhatsAppReply: (Conversation, String, Boolean) -> Unit,
    onUpdateStatus: (String, ConversationStatus) -> Unit,
    onDeleteConversation: (String) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ConversationFilter.ALL) }
    var showNewDialog by remember { mutableStateOf(false) }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val filtered = conversations.filter { conv ->
        val matchesFilter = when (filter) {
            ConversationFilter.ALL -> true
            ConversationFilter.UNANSWERED ->
                conv.status == ConversationStatus.UNANSWERED.name || conv.unreadCount > 0L
            ConversationFilter.WHATSAPP -> conv.channel == ConversationChannel.WHATSAPP.name
            ConversationFilter.AI_CHAT -> conv.channel == ConversationChannel.AI_CHAT.name
        }
        val matchesQuery = searchQuery.isBlank() ||
            conv.title.contains(searchQuery, ignoreCase = true) ||
            conv.lastMessagePreview.contains(searchQuery, ignoreCase = true) ||
            conv.contactPhone.orEmpty().contains(searchQuery, ignoreCase = true)
        matchesFilter && matchesQuery
    }

    val selectedConv = conversations.firstOrNull { it.id == activeConversationId }
    val integration = (integrationState as? UiState.Success)?.data

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 840.dp

        if (isTwoPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                ConversationListPane(
                    conversationsState = conversationsState,
                    filtered = filtered,
                    selectedId = selectedConv?.id,
                    searchQuery = searchQuery,
                    filter = filter,
                    onSearchChange = { searchQuery = it },
                    onFilterChange = { filter = it },
                    onSelect = { onSelectConversation(it.id) },
                    onOpenNewDialog = { showNewDialog = true },
                    modifier = Modifier.weight(0.42f)
                )
                VerticalDividerCompat()
                Box(modifier = Modifier.weight(0.58f)) {
                    if (selectedConv != null) {
                        ConversationDetailPane(
                            conversation = selectedConv,
                            messagesState = messagesState,
                            integration = integration,
                            draftText = draftText,
                            isAiGenerating = isAiGenerating,
                            isSendingWhatsApp = isSendingWhatsApp,
                            showBackButton = false,
                            onBack = { onSelectConversation(null) },
                            onAddIncomingMessage = { text -> onAddIncomingMessage(selectedConv, text) },
                            onGenerateAiDraft = { onGenerateAiDraft(selectedConv) },
                            onUpdateDraftText = onUpdateDraftText,
                            onSaveReplyLocally = { text, fromAi -> onSaveReplyLocally(selectedConv, text, fromAi) },
                            onSendWhatsAppReply = { text, fromAi -> onSendWhatsAppReply(selectedConv, text, fromAi) },
                            onToggleResolved = {
                                val next = if (selectedConv.status == ConversationStatus.RESOLVED.name) {
                                    ConversationStatus.OPEN
                                } else {
                                    ConversationStatus.RESOLVED
                                }
                                onUpdateStatus(selectedConv.id, next)
                            },
                            onDelete = { onDeleteConversation(selectedConv.id) }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Select a conversation to view messages and AI reply drafts.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            if (selectedConv != null) {
                BackHandler { onSelectConversation(null) }
                ConversationDetailPane(
                    conversation = selectedConv,
                    messagesState = messagesState,
                    integration = integration,
                    draftText = draftText,
                    isAiGenerating = isAiGenerating,
                    isSendingWhatsApp = isSendingWhatsApp,
                    showBackButton = true,
                    onBack = { onSelectConversation(null) },
                    onAddIncomingMessage = { text -> onAddIncomingMessage(selectedConv, text) },
                    onGenerateAiDraft = { onGenerateAiDraft(selectedConv) },
                    onUpdateDraftText = onUpdateDraftText,
                    onSaveReplyLocally = { text, fromAi -> onSaveReplyLocally(selectedConv, text, fromAi) },
                    onSendWhatsAppReply = { text, fromAi -> onSendWhatsAppReply(selectedConv, text, fromAi) },
                    onToggleResolved = {
                        val next = if (selectedConv.status == ConversationStatus.RESOLVED.name) {
                            ConversationStatus.OPEN
                        } else {
                            ConversationStatus.RESOLVED
                        }
                        onUpdateStatus(selectedConv.id, next)
                    },
                    onDelete = { onDeleteConversation(selectedConv.id) }
                )
            } else {
                ConversationListPane(
                    conversationsState = conversationsState,
                    filtered = filtered,
                    selectedId = null,
                    searchQuery = searchQuery,
                    filter = filter,
                    onSearchChange = { searchQuery = it },
                    onFilterChange = { filter = it },
                    onSelect = { onSelectConversation(it.id) },
                    onOpenNewDialog = { showNewDialog = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showNewDialog) {
        NewConversationDialog(
            onDismiss = { showNewDialog = false },
            onCreate = { title, phone, lang ->
                showNewDialog = false
                onCreateConversation(title, phone, lang)
            }
        )
    }
}

@Composable
private fun VerticalDividerCompat() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxSize()
    ) {
        HorizontalDivider(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun ConversationListPane(
    conversationsState: UiState<List<Conversation>>,
    filtered: List<Conversation>,
    selectedId: String?,
    searchQuery: String,
    filter: ConversationFilter,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ConversationFilter) -> Unit,
    onSelect: (Conversation) -> Unit,
    onOpenNewDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Conversations", style = MaterialTheme.typography.titleLarge)
                FilledTonalButton(
                    onClick = onOpenNewDialog,
                    modifier = Modifier.testTag("new_conversation_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Thread")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search name, phone, or message...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("conversation_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConversationFilter.entries.forEach { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { onFilterChange(item) },
                        label = { Text(item.label) }
                    )
                }
            }
        }

        if (conversationsState is UiState.Error) {
            Box(modifier = Modifier.padding(16.dp)) {
                ErrorBanner(message = conversationsState.message)
            }
        } else if (conversationsState is UiState.Loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching conversations. Tap 'New Thread' to create a WhatsApp or support conversation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { conv ->
                    val isSelected = conv.id == selectedId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(conv) },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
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
                                Text(
                                    text = conv.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    label = ConversationStatus.fromRaw(conv.status).label,
                                    color = statusColorFor(conv.status)
                                )
                            }
                            if (!conv.contactPhone.isNullOrBlank()) {
                                Text(
                                    text = conv.contactPhone,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = conv.lastMessagePreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LanguageBadge(LanguagePreference.fromRaw(conv.language))
                                    Text(
                                        text = ConversationChannel.fromRaw(conv.channel).label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatTimestamp(conv.updatedAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationDetailPane(
    conversation: Conversation,
    messagesState: UiState<List<ChatMessage>>,
    integration: IntegrationConfig?,
    draftText: String,
    isAiGenerating: Boolean,
    isSendingWhatsApp: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onAddIncomingMessage: (String) -> Unit,
    onGenerateAiDraft: () -> Unit,
    onUpdateDraftText: (String) -> Unit,
    onSaveReplyLocally: (String, Boolean) -> Unit,
    onSendWhatsAppReply: (String, Boolean) -> Unit,
    onToggleResolved: () -> Unit,
    onDelete: () -> Unit
) {
    var showIncomingDialog by remember { mutableStateOf(false) }
    var draftCameFromAi by remember { mutableStateOf(false) }

    val waConnected = integration?.configured == true &&
        integration.status == IntegrationStatus.CONNECTED.name &&
        !integration.accessToken.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("conv_detail_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to list")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = conversation.contactPhone?.takeIf { it.isNotBlank() }
                            ?: ConversationChannel.fromRaw(conversation.channel).label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleResolved) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = "Toggle resolved status",
                        tint = if (conversation.status == ConversationStatus.RESOLVED.name) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete conversation",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Box(modifier = Modifier.weight(1f)) {
            when (messagesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.padding(16.dp)) {
                    ErrorBanner(message = messagesState.message)
                }
                is UiState.Success -> {
                    val msgs = messagesState.data
                    if (msgs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No messages yet. Record an incoming customer inquiry or draft an AI reply below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(msgs, key = { it.id }) { msg ->
                                val isInbound = msg.sender == MessageSender.CONTACT.name
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = if (isInbound) Alignment.Start else Alignment.End
                                ) {
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isInbound) {
                                                MaterialTheme.colorScheme.surface
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            }
                                        ),
                                        border = if (isInbound) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "${msg.sender} • ${DeliveryStatus.fromRaw(msg.deliveryStatus).label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = formatTimestamp(msg.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { showIncomingDialog = true }) {
                        Text("+ Customer Message")
                    }
                    FilledTonalButton(
                        onClick = {
                            draftCameFromAi = true
                            onGenerateAiDraft()
                        },
                        enabled = !isAiGenerating,
                        modifier = Modifier.testTag("draft_ai_reply_btn")
                    ) {
                        if (isAiGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Draft AI Reply")
                    }
                }

                OutlinedTextField(
                    value = draftText,
                    onValueChange = {
                        draftCameFromAi = false
                        onUpdateDraftText(it)
                    },
                    placeholder = { Text("Write reply or generate Gemini draft...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSaveReplyLocally(draftText, draftCameFromAi) },
                        enabled = draftText.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Reply")
                    }
                    Button(
                        onClick = { onSendWhatsAppReply(draftText, draftCameFromAi) },
                        enabled = waConnected && draftText.isNotBlank() && !isSendingWhatsApp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_whatsapp_btn")
                    ) {
                        if (isSendingWhatsApp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (waConnected) "Send WhatsApp" else "WA Disabled")
                    }
                }
                if (!waConnected) {
                    Text(
                        text = "WhatsApp sending is disabled until Meta Business Cloud API is verified in Integrations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showIncomingDialog) {
        var incomingMsg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showIncomingDialog = false },
            title = { Text("Add Customer Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Log an incoming message (English, Tamil, or Tanglish) to test AI drafting without a live webhook server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = incomingMsg,
                        onValueChange = { incomingMsg = it },
                        label = { Text("Customer message") },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddIncomingMessage(incomingMsg)
                        showIncomingDialog = false
                    },
                    enabled = incomingMsg.isNotBlank()
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showIncomingDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NewConversationDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, LanguagePreference) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf(LanguagePreference.AUTO) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Conversation Thread") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Contact or Thread Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("WhatsApp Phone (e.g. +919876543210)") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguagePreference.entries.forEach { option ->
                        FilterChip(
                            selected = lang == option,
                            onClick = { lang = option },
                            label = { Text(option.badge) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, phone, lang) },
                enabled = title.isNotBlank() || phone.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
