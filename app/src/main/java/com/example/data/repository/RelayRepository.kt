package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ActivityLog
import com.example.data.model.AiSettings
import com.example.data.model.AiTone
import com.example.data.model.ChatMessage
import com.example.data.model.Contact
import com.example.data.model.Conversation
import com.example.data.model.ConversationChannel
import com.example.data.model.ConversationStatus
import com.example.data.model.DeliveryStatus
import com.example.data.model.IntegrationConfig
import com.example.data.model.IntegrationStatus
import com.example.data.model.KnowledgeEntry
import com.example.data.model.LanguagePreference
import com.example.data.model.LogCategory
import com.example.data.model.LogStatus
import com.example.data.model.MessageSender
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RelayRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSnapshotFlow(
        path: String,
        uid: String,
        source: Flow<T>
    ): Flow<T> = flow {
        emitAll(
            source.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    suspend fun ensureWorkspaceInitialized(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val profileRef = userDoc(uid)
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                val displayName = user.displayName?.take(80)?.takeIf { it.isNotBlank() } ?: "Relay Operator"
                val email = user.email?.take(120).orEmpty()
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "businessName" to "Relay Desk Support",
                    "themeMode" to ThemeMode.SYSTEM.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profileRef.set(profilePayload).await()
            }

            val aiRef = userDoc(uid).collection("settings").document("ai")
            if (!aiRef.get().await().exists()) {
                val aiPayload = mapOf(
                    "userId" to uid,
                    "defaultLanguage" to LanguagePreference.AUTO.name,
                    "systemPrompt" to "You are Relay Desk, a helpful customer support and WhatsApp assistant fluent in English, Tamil (தமிழ்), and Tanglish.",
                    "tone" to AiTone.FRIENDLY.name,
                    "useKnowledgeBase" to true,
                    "autoReplyEnabled" to false,
                    "maxReplySentences" to 4L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                aiRef.set(aiPayload).await()
            }

            val waRef = userDoc(uid).collection("integrations").document("whatsapp")
            if (!waRef.get().await().exists()) {
                val waPayload = mapOf(
                    "userId" to uid,
                    "provider" to "WHATSAPP_CLOUD_API",
                    "configured" to false,
                    "autoReplyEnabled" to false,
                    "phoneNumberId" to "",
                    "businessAccountId" to "",
                    "webhookVerifyToken" to "relay_desk_${uid.take(8)}",
                    "status" to IntegrationStatus.NOT_CONFIGURED.name,
                    "statusMessage" to "Not configured. Add Meta Cloud API credentials or use AI Chat for ₹0.",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                waRef.set(waPayload).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        safeSnapshotFlow(
            path = "users/$uid",
            uid = uid,
            source = userDoc(uid).snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                } else null
            }
        )

    fun observeAiSettings(uid: String): Flow<AiSettings> =
        safeSnapshotFlow(
            path = "users/$uid/settings/ai",
            uid = uid,
            source = userDoc(uid).collection("settings").document("ai").snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(AiSettings::class.java, ServerTimestampBehavior.ESTIMATE)
                        ?: AiSettings(userId = uid)
                } else {
                    AiSettings(userId = uid)
                }
            }
        )

    fun observeWhatsAppIntegration(uid: String): Flow<IntegrationConfig> =
        safeSnapshotFlow(
            path = "users/$uid/integrations/whatsapp",
            uid = uid,
            source = userDoc(uid).collection("integrations").document("whatsapp").snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(IntegrationConfig::class.java, ServerTimestampBehavior.ESTIMATE)
                        ?: IntegrationConfig(userId = uid)
                } else {
                    IntegrationConfig(userId = uid)
                }
            }
        )

    fun observeConversations(uid: String): Flow<List<Conversation>> =
        safeSnapshotFlow(
            path = "users/$uid/conversations",
            uid = uid,
            source = userDoc(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, ServerTimestampBehavior.ESTIMATE)
                }
        )

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> =
        safeSnapshotFlow(
            path = "users/$uid/conversations/$conversationId/messages",
            uid = uid,
            source = userDoc(uid).collection("conversations")
                .document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                }
        )

    fun observeContacts(uid: String): Flow<List<Contact>> =
        safeSnapshotFlow(
            path = "users/$uid/contacts",
            uid = uid,
            source = userDoc(uid).collection("contacts")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Contact::class.java, ServerTimestampBehavior.ESTIMATE)
                }
        )

    fun observeKnowledgeBase(uid: String): Flow<List<KnowledgeEntry>> =
        safeSnapshotFlow(
            path = "users/$uid/knowledge_base",
            uid = uid,
            source = userDoc(uid).collection("knowledge_base")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(KnowledgeEntry::class.java, ServerTimestampBehavior.ESTIMATE)
                }
        )

    fun observeActivityLogs(uid: String): Flow<List<ActivityLog>> =
        safeSnapshotFlow(
            path = "users/$uid/activity_logs",
            uid = uid,
            source = userDoc(uid).collection("activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ActivityLog::class.java, ServerTimestampBehavior.ESTIMATE)
                }
        )

    suspend fun updateThemeMode(themeMode: ThemeMode): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            userDoc(uid).update(
                mapOf(
                    "themeMode" to themeMode.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(displayName: String, businessName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotBlank()) { "Display name cannot be empty." }
            val cleanBiz = businessName.trim().take(100)
            userDoc(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "businessName" to cleanBiz,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAiSettings(settings: AiSettings): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/settings/ai"
        return try {
            val docRef = userDoc(uid).collection("settings").document("ai")
            val payload = mapOf(
                "defaultLanguage" to LanguagePreference.fromRaw(settings.defaultLanguage).name,
                "systemPrompt" to settings.systemPrompt.trim().take(1500),
                "tone" to AiTone.fromRaw(settings.tone).name,
                "useKnowledgeBase" to settings.useKnowledgeBase,
                "autoReplyEnabled" to settings.autoReplyEnabled,
                "maxReplySentences" to settings.maxReplySentences.coerceIn(1L, 10L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            logActivity(
                action = "AI_SETTINGS_UPDATED",
                category = LogCategory.AI,
                detail = "Updated default language (${settings.defaultLanguage}) & tone (${settings.tone}).",
                status = LogStatus.SUCCESS
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveWhatsAppIntegration(
        phoneNumberId: String,
        businessAccountId: String,
        webhookVerifyToken: String,
        accessToken: String,
        autoReplyEnabled: Boolean,
        status: IntegrationStatus,
        statusMessage: String,
        markChecked: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/integrations/whatsapp"
        return try {
            val cleanPhoneId = phoneNumberId.trim().take(80)
            val cleanBizId = businessAccountId.trim().take(80)
            val cleanVerify = webhookVerifyToken.trim().take(120)
            val cleanToken = accessToken.trim().take(512)
            val isConfigured = cleanPhoneId.isNotEmpty() && cleanToken.isNotEmpty()

            val payload = mutableMapOf<String, Any>(
                "configured" to isConfigured,
                "autoReplyEnabled" to (autoReplyEnabled && isConfigured),
                "phoneNumberId" to cleanPhoneId,
                "businessAccountId" to cleanBizId,
                "webhookVerifyToken" to cleanVerify,
                "accessToken" to cleanToken,
                "status" to status.name,
                "statusMessage" to statusMessage.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (markChecked) {
                payload["lastCheckedAt"] = FieldValue.serverTimestamp()
            }

            userDoc(uid).collection("integrations").document("whatsapp").update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createConversation(
        title: String,
        channel: ConversationChannel,
        language: LanguagePreference,
        contact: Contact? = null,
        initialStatus: ConversationStatus = ConversationStatus.OPEN,
        preview: String = "New conversation started"
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("conversations").document()
            path = docRef.path

            val rawMap = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Conversation" }.take(120),
                "channel" to channel.name,
                "contactId" to contact?.id?.takeIf { it.isNotBlank() }?.take(128),
                "contactName" to contact?.name?.takeIf { it.isNotBlank() }?.take(80),
                "contactPhone" to contact?.phoneNumber?.takeIf { it.isNotBlank() }?.take(30),
                "language" to language.name,
                "status" to initialStatus.name,
                "lastMessagePreview" to preview.trim().take(300),
                "unreadCount" to 0L,
                "aiResponseCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            @Suppress("UNCHECKED_CAST")
            docRef.set(rawMap as Map<String, Any>).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        conversationId: String,
        sender: MessageSender,
        content: String,
        language: LanguagePreference,
        deliveryStatus: DeliveryStatus,
        modelUsed: String? = null,
        newConversationStatus: ConversationStatus? = null,
        incrementUnread: Boolean = false,
        incrementAiCount: Boolean = false,
        resetUnread: Boolean = false
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank." }
            val trimmedContent = content.trim().take(8000)
            require(trimmedContent.isNotEmpty()) { "Message content cannot be empty." }

            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val msgMap = mapOf(
                "userId" to uid,
                "conversationId" to conversationId,
                "sender" to sender.name,
                "content" to trimmedContent,
                "language" to language.name,
                "deliveryStatus" to deliveryStatus.name,
                "modelUsed" to modelUsed?.takeIf { it.isNotBlank() }?.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            @Suppress("UNCHECKED_CAST")
            msgRef.set(msgMap as Map<String, Any>).await()

            val convUpdate = mutableMapOf<String, Any>(
                "lastMessagePreview" to trimmedContent.replace("\n", " ").take(300),
                "language" to language.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newConversationStatus != null) {
                convUpdate["status"] = newConversationStatus.name
            }
            if (resetUnread) {
                convUpdate["unreadCount"] = 0L
            } else if (incrementUnread) {
                convUpdate["unreadCount"] = FieldValue.increment(1L)
            }
            if (incrementAiCount) {
                convUpdate["aiResponseCount"] = FieldValue.increment(1L)
            }

            convRef.update(convUpdate).await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversationStatus(
        conversationId: String,
        status: ConversationStatus
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == ConversationStatus.RESOLVED || status == ConversationStatus.OPEN) {
                updates["unreadCount"] = 0L
            }
            userDoc(uid).collection("conversations").document(conversationId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            val messages = convRef.collection("messages").get().await()
            for (doc in messages.documents) {
                doc.reference.delete().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveContact(contact: Contact): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/contacts"
        return try {
            val uid = requireUserId()
            val cleanName = contact.name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Contact name is required." }
            val cleanPhone = contact.phoneNumber.trim().take(30)
            val cleanNotes = contact.notes.trim().take(500)
            val lang = LanguagePreference.fromRaw(contact.preferredLanguage).name

            if (contact.id.isBlank()) {
                val docRef = userDoc(uid).collection("contacts").document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "phoneNumber" to cleanPhone,
                        "preferredLanguage" to lang,
                        "notes" to cleanNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = userDoc(uid).collection("contacts").document(contact.id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "phoneNumber" to cleanPhone,
                        "preferredLanguage" to lang,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/contacts/$contactId"
        return try {
            userDoc(uid).collection("contacts").document(contactId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveKnowledgeEntry(entry: KnowledgeEntry): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/knowledge_base"
        return try {
            val uid = requireUserId()
            val cleanTitle = entry.title.trim().take(120)
            val cleanCategory = entry.category.trim().ifBlank { "General" }.take(60)
            val cleanContent = entry.content.trim().take(4000)
            require(cleanTitle.isNotEmpty() && cleanContent.isNotEmpty()) {
                "Title and content are required."
            }

            if (entry.id.isBlank()) {
                val docRef = userDoc(uid).collection("knowledge_base").document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "category" to cleanCategory,
                        "content" to cleanContent,
                        "enabled" to entry.enabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = userDoc(uid).collection("knowledge_base").document(entry.id)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to cleanCategory,
                        "content" to cleanContent,
                        "enabled" to entry.enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleKnowledgeEntry(entryId: String, enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/knowledge_base/$entryId"
        return try {
            userDoc(uid).collection("knowledge_base").document(entryId).update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteKnowledgeEntry(entryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/knowledge_base/$entryId"
        return try {
            userDoc(uid).collection("knowledge_base").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun logActivity(
        action: String,
        category: LogCategory,
        detail: String,
        status: LogStatus
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = userDoc(uid).collection("activity_logs").document()
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "action" to action.trim().take(80),
                    "category" to category.name,
                    "detail" to detail.trim().take(400),
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
