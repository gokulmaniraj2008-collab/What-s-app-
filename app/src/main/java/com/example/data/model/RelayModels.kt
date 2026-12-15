package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class LanguagePreference(val label: String, val badge: String) {
    AUTO("Auto Detect", "Auto"),
    ENGLISH("English", "EN"),
    TAMIL("Tamil (தமிழ்)", "தமிழ்"),
    TANGLISH("Tanglish", "Tanglish");

    companion object {
        fun fromRaw(raw: String?): LanguagePreference =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class AiTone(val label: String) {
    PROFESSIONAL("Professional"),
    FRIENDLY("Friendly"),
    CONCISE("Concise");

    companion object {
        fun fromRaw(raw: String?): AiTone =
            entries.firstOrNull { it.name == raw } ?: FRIENDLY
    }
}

enum class ConversationChannel(val label: String) {
    AI_CHAT("AI Chat"),
    WHATSAPP("WhatsApp");

    companion object {
        fun fromRaw(raw: String?): ConversationChannel =
            entries.firstOrNull { it.name == raw } ?: AI_CHAT
    }
}

enum class ConversationStatus(val label: String) {
    OPEN("Open"),
    UNANSWERED("Unanswered"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): ConversationStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class MessageSender {
    USER,
    AI,
    CONTACT,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageSender =
            entries.firstOrNull { it.name == raw } ?: USER
    }
}

enum class DeliveryStatus(val label: String) {
    LOCAL("Saved"),
    SENT_WHATSAPP("Sent via WhatsApp"),
    RECEIVED_WHATSAPP("Incoming WhatsApp"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): DeliveryStatus =
            entries.firstOrNull { it.name == raw } ?: LOCAL
    }
}

enum class IntegrationStatus(val label: String) {
    NOT_CONFIGURED("Not Configured"),
    CONNECTED("Connected"),
    ERROR("Attention Needed");

    companion object {
        fun fromRaw(raw: String?): IntegrationStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_CONFIGURED
    }
}

enum class LogCategory {
    AI,
    WHATSAPP,
    AUTH,
    KNOWLEDGE,
    CONTACT,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): LogCategory =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class LogStatus {
    SUCCESS,
    WARNING,
    ERROR;

    companion object {
        fun fromRaw(raw: String?): LogStatus =
            entries.firstOrNull { it.name == raw } ?: SUCCESS
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val businessName: String? = null,
    val themeMode: String = ThemeMode.SYSTEM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val defaultLanguage: String = LanguagePreference.AUTO.name,
    val systemPrompt: String = "You are Relay Desk, a helpful, concise customer support and WhatsApp assistant fluent in English, Tamil (தமிழ்), and Tanglish.",
    val tone: String = AiTone.FRIENDLY.name,
    val useKnowledgeBase: Boolean = true,
    val autoReplyEnabled: Boolean = false,
    val maxReplySentences: Long = 4L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IntegrationConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val provider: String = "WHATSAPP_CLOUD_API",
    val configured: Boolean = false,
    val autoReplyEnabled: Boolean = false,
    val phoneNumberId: String = "",
    val businessAccountId: String = "",
    val webhookVerifyToken: String = "",
    val accessToken: String? = null,
    val status: String = IntegrationStatus.NOT_CONFIGURED.name,
    val statusMessage: String = "Configure Meta WhatsApp Business Cloud API credentials to enable sending.",
    val lastCheckedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Contact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phoneNumber: String = "",
    val preferredLanguage: String = LanguagePreference.AUTO.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val channel: String = ConversationChannel.AI_CHAT.name,
    val contactId: String? = null,
    val contactName: String? = null,
    val contactPhone: String? = null,
    val language: String = LanguagePreference.AUTO.name,
    val status: String = ConversationStatus.OPEN.name,
    val lastMessagePreview: String = "",
    val unreadCount: Long = 0L,
    val aiResponseCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val sender: String = MessageSender.USER.name,
    val content: String = "",
    val language: String = LanguagePreference.AUTO.name,
    val deliveryStatus: String = DeliveryStatus.LOCAL.name,
    val modelUsed: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KnowledgeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "General",
    val content: String = "",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val category: String = LogCategory.SYSTEM.name,
    val detail: String = "",
    val status: String = LogStatus.SUCCESS.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
