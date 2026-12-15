package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.Conversation

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RelaySection(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    AI_CHAT("AI Chat", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    CONVERSATIONS("Conversations", Icons.Rounded.Forum, Icons.Outlined.Forum),
    CONTACTS("Contacts", Icons.Rounded.Contacts, Icons.Outlined.Contacts),
    KNOWLEDGE_BASE("Knowledge Base", Icons.Rounded.Book, Icons.Outlined.Book),
    INTEGRATIONS("Integrations", Icons.Rounded.Hub, Icons.Outlined.Hub),
    ACTIVITY_LOGS("Activity Logs", Icons.Rounded.History, Icons.Outlined.History),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

sealed interface GeminiStatus {
    data object Ready : GeminiStatus
    data class Streaming(val modelName: String) : GeminiStatus
    data class Connected(val lastModel: String) : GeminiStatus
    data class Error(val message: String) : GeminiStatus
}

data class DashboardMetrics(
    val totalConversations: Int = 0,
    val unansweredMessages: Int = 0,
    val aiResponses: Int = 0,
    val recentConversations: List<Conversation> = emptyList()
)
