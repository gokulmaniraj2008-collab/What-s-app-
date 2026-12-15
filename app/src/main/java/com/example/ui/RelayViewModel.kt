package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityLog
import com.example.data.model.AiSettings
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
import com.example.data.preferences.ThemePreferences
import com.example.data.remote.WhatsAppCloudClient
import com.example.data.repository.AiStreamEvent
import com.example.data.repository.GeminiAiRepository
import com.example.data.repository.RelayRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RelayViewModel(
    private val currentUserId: String,
    private val repository: RelayRepository,
    private val geminiRepository: GeminiAiRepository,
    private val whatsAppClient: WhatsAppCloudClient,
    private val themePreferences: ThemePreferences
) : ViewModel() {

    companion object {
        private const val TAG = "RelayViewModel"
        private const val STOP_TIMEOUT_MS = 5_000L
    }

    private val _selectedSection = MutableStateFlow(RelaySection.DASHBOARD)
    val selectedSection: StateFlow<RelaySection> = _selectedSection.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(LanguagePreference.AUTO)
    val selectedLanguage: StateFlow<LanguagePreference> = _selectedLanguage.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isAiGenerating = MutableStateFlow(false)
    val isAiGenerating: StateFlow<Boolean> = _isAiGenerating.asStateFlow()

    private val _geminiStatus = MutableStateFlow<GeminiStatus>(GeminiStatus.Ready)
    val geminiStatus: StateFlow<GeminiStatus> = _geminiStatus.asStateFlow()

    private val _aiDraftForConversation = MutableStateFlow("")
    val aiDraftForConversation: StateFlow<String> = _aiDraftForConversation.asStateFlow()

    private val _isVerifyingWhatsApp = MutableStateFlow(false)
    val isVerifyingWhatsApp: StateFlow<Boolean> = _isVerifyingWhatsApp.asStateFlow()

    private val _isSendingWhatsApp = MutableStateFlow(false)
    val isSendingWhatsApp: StateFlow<Boolean> = _isSendingWhatsApp.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("profile")

    val aiSettings: StateFlow<UiState<AiSettings>> =
        repository.observeAiSettings(currentUserId).toUiState("AI settings")

    val integrationConfig: StateFlow<UiState<IntegrationConfig>> =
        repository.observeWhatsAppIntegration(currentUserId).toUiState("WhatsApp integration")

    val conversations: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).toUiState("conversations")

    val contacts: StateFlow<UiState<List<Contact>>> =
        repository.observeContacts(currentUserId).toUiState("contacts")

    val knowledgeBase: StateFlow<UiState<List<KnowledgeEntry>>> =
        repository.observeKnowledgeBase(currentUserId).toUiState("knowledge base")

    val activityLogs: StateFlow<UiState<List<ActivityLog>>> =
        repository.observeActivityLogs(currentUserId).toUiState("activity logs")

    val activeMessages: StateFlow<UiState<List<ChatMessage>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) {
                    flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeMessages(currentUserId, convId)
                        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing messages", rootError)
                            emit(UiState.Error(rootError.message ?: "Failed to load messages"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val dashboardMetrics: StateFlow<DashboardMetrics> =
        conversations.map { state ->
            when (state) {
                is UiState.Success -> {
                    val list = state.data
                    DashboardMetrics(
                        totalConversations = list.size,
                        unansweredMessages = list.count {
                            it.status == ConversationStatus.UNANSWERED.name || it.unreadCount > 0L
                        },
                        aiResponses = list.sumOf { it.aiResponseCount.toInt() },
                        recentConversations = list.take(5)
                    )
                }
                else -> DashboardMetrics()
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = DashboardMetrics()
        )

    val themeMode: StateFlow<ThemeMode> = combine(
        themePreferences.themeMode,
        userProfile
    ) { localTheme, profileState ->
        if (profileState is UiState.Success && profileState.data != null) {
            ThemeMode.fromRaw(profileState.data.themeMode)
        } else {
            localTheme
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ThemeMode.SYSTEM
    )

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null && user.uid == currentUserId) {
                repository.ensureWorkspaceInitialized(user)
            }
        }
    }

    fun navigateTo(section: RelaySection) {
        _selectedSection.value = section
    }

    fun selectConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
        _aiDraftForConversation.value = ""
    }

    fun setLanguage(language: LanguagePreference) {
        _selectedLanguage.value = language
    }

    fun updateDraftText(text: String) {
        _aiDraftForConversation.value = text
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
            repository.updateThemeMode(mode).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save theme mode")
            }
        }
    }

    fun startNewAiChat() {
        viewModelScope.launch {
            val lang = _selectedLanguage.value
            val result = repository.createConversation(
                title = "Gemini AI Chat",
                channel = ConversationChannel.AI_CHAT,
                language = lang,
                initialStatus = ConversationStatus.OPEN,
                preview = "Ask in English, Tamil (தமிழ்), or Tanglish"
            )
            result.onSuccess { newId ->
                _activeConversationId.value = newId
                _selectedSection.value = RelaySection.AI_CHAT
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to create chat")
            }
        }
    }

    fun sendAiChatMessage(promptText: String) {
        val trimmed = promptText.trim()
        if (trimmed.isEmpty() || _isAiGenerating.value) return

        viewModelScope.launch {
            _isAiGenerating.value = true
            _streamingText.value = ""
            val lang = _selectedLanguage.value
            val currentSettings = (aiSettings.value as? UiState.Success)?.data
                ?: AiSettings(userId = currentUserId)
            val currentKb = (knowledgeBase.value as? UiState.Success)?.data.orEmpty()

            try {
                var convId = _activeConversationId.value
                val existingConv = (conversations.value as? UiState.Success)?.data
                    ?.firstOrNull { it.id == convId && it.channel == ConversationChannel.AI_CHAT.name }

                if (convId.isNullOrBlank() || existingConv == null) {
                    val autoTitle = trimmed.replace("\n", " ").take(48).ifBlank { "Gemini AI Chat" }
                    val createResult = repository.createConversation(
                        title = autoTitle,
                        channel = ConversationChannel.AI_CHAT,
                        language = lang,
                        initialStatus = ConversationStatus.OPEN,
                        preview = trimmed
                    )
                    convId = createResult.getOrElse { err ->
                        _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not start conversation")
                        _isAiGenerating.value = false
                        _streamingText.value = null
                        return@launch
                    }
                    _activeConversationId.value = convId
                }

                val historyBeforePrompt = (activeMessages.value as? UiState.Success)?.data.orEmpty()

                val userMsgResult = repository.addMessage(
                    conversationId = convId,
                    sender = MessageSender.USER,
                    content = trimmed,
                    language = lang,
                    deliveryStatus = DeliveryStatus.LOCAL,
                    newConversationStatus = ConversationStatus.OPEN,
                    resetUnread = true
                )
                if (userMsgResult.isFailure) {
                    _snackbarEvents.tryEmit(
                        userMsgResult.exceptionOrNull()?.localizedMessage ?: "Failed to save message"
                    )
                    _isAiGenerating.value = false
                    _streamingText.value = null
                    return@launch
                }

                _geminiStatus.value = GeminiStatus.Streaming("gemini-4-hydrogen")
                var finalModel = "gemini-4-hydrogen"
                var finalReply = ""

                geminiRepository.streamReply(
                    historyMessages = historyBeforePrompt,
                    userPrompt = trimmed,
                    settings = currentSettings,
                    language = lang,
                    knowledgeBase = currentKb
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Chunk -> {
                            _streamingText.value = event.accumulatedText
                            _geminiStatus.value = GeminiStatus.Streaming(event.modelName)
                        }
                        is AiStreamEvent.Completed -> {
                            finalReply = event.fullText
                            finalModel = event.modelName
                        }
                    }
                }

                if (finalReply.isNotBlank()) {
                    repository.addMessage(
                        conversationId = convId,
                        sender = MessageSender.AI,
                        content = finalReply,
                        language = lang,
                        deliveryStatus = DeliveryStatus.LOCAL,
                        modelUsed = finalModel,
                        newConversationStatus = ConversationStatus.OPEN,
                        incrementAiCount = true
                    )
                    repository.logActivity(
                        action = "AI_CHAT_RESPONSE",
                        category = LogCategory.AI,
                        detail = "Gemini ($finalModel) replied in ${lang.label}.",
                        status = LogStatus.SUCCESS
                    )
                    _geminiStatus.value = GeminiStatus.Connected(finalModel)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat streaming failed", e)
                val msg = e.localizedMessage ?: "Gemini request failed."
                _geminiStatus.value = GeminiStatus.Error(msg)
                _snackbarEvents.tryEmit(msg)
                repository.logActivity(
                    action = "AI_CHAT_ERROR",
                    category = LogCategory.AI,
                    detail = msg.take(380),
                    status = LogStatus.ERROR
                )
            } finally {
                _isAiGenerating.value = false
                _streamingText.value = null
            }
        }
    }

    fun openOrCreateConversationForContact(contact: Contact) {
        viewModelScope.launch {
            val existing = (conversations.value as? UiState.Success)?.data
                ?.firstOrNull { it.contactId == contact.id }
            if (existing != null) {
                _activeConversationId.value = existing.id
                _selectedSection.value = RelaySection.CONVERSATIONS
                return@launch
            }
            val lang = LanguagePreference.fromRaw(contact.preferredLanguage)
            repository.createConversation(
                title = contact.name,
                channel = ConversationChannel.WHATSAPP,
                language = lang,
                contact = contact,
                initialStatus = ConversationStatus.OPEN,
                preview = "WhatsApp thread with ${contact.name}"
            ).onSuccess { newId ->
                _activeConversationId.value = newId
                _selectedSection.value = RelaySection.CONVERSATIONS
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to open conversation")
            }
        }
    }

    fun createNewWhatsAppConversation(title: String, phone: String, language: LanguagePreference) {
        viewModelScope.launch {
            val cleanTitle = title.trim().ifBlank { phone.trim() }.ifBlank { "WhatsApp Thread" }
            val dummyContact = Contact(name = cleanTitle, phoneNumber = phone.trim())
            repository.createConversation(
                title = cleanTitle,
                channel = ConversationChannel.WHATSAPP,
                language = language,
                contact = dummyContact,
                initialStatus = ConversationStatus.OPEN,
                preview = "New conversation"
            ).onSuccess { id ->
                _activeConversationId.value = id
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not create conversation")
            }
        }
    }

    fun addCustomerMessageToConversation(conversation: Conversation, messageText: String) {
        val trimmed = messageText.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val lang = LanguagePreference.fromRaw(conversation.language)
            repository.addMessage(
                conversationId = conversation.id,
                sender = MessageSender.CONTACT,
                content = trimmed,
                language = lang,
                deliveryStatus = DeliveryStatus.RECEIVED_WHATSAPP,
                newConversationStatus = ConversationStatus.UNANSWERED,
                incrementUnread = true
            ).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to record incoming message")
            }
        }
    }

    fun generateAiDraftForConversation(conversation: Conversation) {
        if (_isAiGenerating.value) return
        viewModelScope.launch {
            _isAiGenerating.value = true
            _aiDraftForConversation.value = ""
            val messages = (activeMessages.value as? UiState.Success)?.data.orEmpty()
            val settings = (aiSettings.value as? UiState.Success)?.data ?: AiSettings(userId = currentUserId)
            val kb = (knowledgeBase.value as? UiState.Success)?.data.orEmpty()
            val lang = LanguagePreference.fromRaw(conversation.language)

            val lastCustomerMsg = messages.lastOrNull {
                it.sender == MessageSender.CONTACT.name || it.sender == MessageSender.USER.name
            }?.content ?: "Greet the customer politely and ask how we can help."

            try {
                _geminiStatus.value = GeminiStatus.Streaming("gemini-4-hydrogen")
                var modelUsed = "gemini-4-hydrogen"
                var finalDraft = ""
                geminiRepository.streamReply(
                    historyMessages = messages.dropLast(1),
                    userPrompt = lastCustomerMsg,
                    settings = settings,
                    language = lang,
                    knowledgeBase = kb
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Chunk -> {
                            _aiDraftForConversation.value = event.accumulatedText
                        }
                        is AiStreamEvent.Completed -> {
                            finalDraft = event.fullText
                            modelUsed = event.modelName
                        }
                    }
                }
                _aiDraftForConversation.value = finalDraft
                _geminiStatus.value = GeminiStatus.Connected(modelUsed)
                repository.logActivity(
                    action = "AI_DRAFT_GENERATED",
                    category = LogCategory.AI,
                    detail = "Drafted reply for ${conversation.title} via $modelUsed.",
                    status = LogStatus.SUCCESS
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to draft AI reply"
                _geminiStatus.value = GeminiStatus.Error(msg)
                _snackbarEvents.tryEmit(msg)
            } finally {
                _isAiGenerating.value = false
            }
        }
    }

    fun saveManualOrAiReplyLocally(conversation: Conversation, text: String, fromAi: Boolean) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val lang = LanguagePreference.fromRaw(conversation.language)
            repository.addMessage(
                conversationId = conversation.id,
                sender = if (fromAi) MessageSender.AI else MessageSender.USER,
                content = trimmed,
                language = lang,
                deliveryStatus = DeliveryStatus.LOCAL,
                modelUsed = if (fromAi) "gemini-4-hydrogen" else null,
                newConversationStatus = ConversationStatus.OPEN,
                incrementAiCount = fromAi,
                resetUnread = true
            ).onSuccess {
                _aiDraftForConversation.value = ""
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save reply")
            }
        }
    }

    fun sendViaWhatsAppCloudApi(conversation: Conversation, text: String, fromAi: Boolean) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _isSendingWhatsApp.value) return
        val config = (integrationConfig.value as? UiState.Success)?.data
        if (config == null || !config.configured || config.accessToken.isNullOrBlank()) {
            _snackbarEvents.tryEmit("WhatsApp Cloud API is not configured. Configure credentials in Integrations.")
            return
        }
        val recipient = conversation.contactPhone.orEmpty()
        if (recipient.filter { it.isDigit() }.length < 7) {
            _snackbarEvents.tryEmit("Contact phone number (with country code) is required for WhatsApp delivery.")
            return
        }

        viewModelScope.launch {
            _isSendingWhatsApp.value = true
            val lang = LanguagePreference.fromRaw(conversation.language)
            val sendResult = whatsAppClient.sendTextMessage(
                phoneNumberId = config.phoneNumberId,
                accessToken = config.accessToken,
                recipientPhone = recipient,
                messageBody = trimmed
            )
            sendResult.onSuccess { msgId ->
                repository.addMessage(
                    conversationId = conversation.id,
                    sender = if (fromAi) MessageSender.AI else MessageSender.USER,
                    content = trimmed,
                    language = lang,
                    deliveryStatus = DeliveryStatus.SENT_WHATSAPP,
                    modelUsed = if (fromAi) "gemini-4-hydrogen" else null,
                    newConversationStatus = ConversationStatus.OPEN,
                    incrementAiCount = fromAi,
                    resetUnread = true
                )
                repository.logActivity(
                    action = "WHATSAPP_MESSAGE_SENT",
                    category = LogCategory.WHATSAPP,
                    detail = "Sent WhatsApp reply ($msgId) to $recipient.",
                    status = LogStatus.SUCCESS
                )
                _aiDraftForConversation.value = ""
                _snackbarEvents.tryEmit("Sent via WhatsApp Cloud API")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "WhatsApp send failed"
                repository.addMessage(
                    conversationId = conversation.id,
                    sender = if (fromAi) MessageSender.AI else MessageSender.USER,
                    content = trimmed,
                    language = lang,
                    deliveryStatus = DeliveryStatus.FAILED
                )
                repository.logActivity(
                    action = "WHATSAPP_SEND_FAILED",
                    category = LogCategory.WHATSAPP,
                    detail = msg.take(380),
                    status = LogStatus.ERROR
                )
                _snackbarEvents.tryEmit(msg)
            }
            _isSendingWhatsApp.value = false
        }
    }

    fun updateConversationStatus(conversationId: String, status: ConversationStatus) {
        viewModelScope.launch {
            repository.updateConversationStatus(conversationId, status).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to update status")
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
            repository.deleteConversation(conversationId).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to delete conversation")
            }
        }
    }

    fun saveContact(contact: Contact) {
        viewModelScope.launch {
            repository.saveContact(contact).onSuccess {
                repository.logActivity(
                    action = if (contact.id.isBlank()) "CONTACT_CREATED" else "CONTACT_UPDATED",
                    category = LogCategory.CONTACT,
                    detail = "Saved contact ${contact.name}.",
                    status = LogStatus.SUCCESS
                )
                _snackbarEvents.tryEmit("Contact saved")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save contact")
            }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContact(contactId).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to delete contact")
            }
        }
    }

    fun saveKnowledgeEntry(entry: KnowledgeEntry) {
        viewModelScope.launch {
            repository.saveKnowledgeEntry(entry).onSuccess {
                repository.logActivity(
                    action = if (entry.id.isBlank()) "KB_ENTRY_ADDED" else "KB_ENTRY_UPDATED",
                    category = LogCategory.KNOWLEDGE,
                    detail = "Saved knowledge entry '${entry.title}'.",
                    status = LogStatus.SUCCESS
                )
                _snackbarEvents.tryEmit("Knowledge base updated")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save knowledge entry")
            }
        }
    }

    fun toggleKnowledgeEntry(entryId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleKnowledgeEntry(entryId, enabled).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to toggle entry")
            }
        }
    }

    fun deleteKnowledgeEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteKnowledgeEntry(entryId).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to delete entry")
            }
        }
    }

    fun saveAndVerifyWhatsApp(
        phoneNumberId: String,
        businessAccountId: String,
        webhookVerifyToken: String,
        accessToken: String,
        autoReplyEnabled: Boolean,
        verifyNow: Boolean
    ) {
        viewModelScope.launch {
            val cleanPhoneId = phoneNumberId.trim()
            val cleanToken = accessToken.trim()

            if (cleanPhoneId.isEmpty() || cleanToken.isEmpty()) {
                repository.saveWhatsAppIntegration(
                    phoneNumberId = cleanPhoneId,
                    businessAccountId = businessAccountId,
                    webhookVerifyToken = webhookVerifyToken,
                    accessToken = cleanToken,
                    autoReplyEnabled = false,
                    status = IntegrationStatus.NOT_CONFIGURED,
                    statusMessage = "Not configured. Enter Meta Phone Number ID & Access Token to connect.",
                    markChecked = false
                )
                _snackbarEvents.tryEmit("WhatsApp integration disabled (credentials cleared)")
                return@launch
            }

            if (!verifyNow) {
                repository.saveWhatsAppIntegration(
                    phoneNumberId = cleanPhoneId,
                    businessAccountId = businessAccountId,
                    webhookVerifyToken = webhookVerifyToken,
                    accessToken = cleanToken,
                    autoReplyEnabled = autoReplyEnabled,
                    status = IntegrationStatus.NOT_CONFIGURED,
                    statusMessage = "Saved locally. Tap 'Verify Connection' to check Meta Graph API.",
                    markChecked = false
                )
                _snackbarEvents.tryEmit("Integration credentials saved")
                return@launch
            }

            _isVerifyingWhatsApp.value = true
            val result = whatsAppClient.verifyConnection(cleanPhoneId, cleanToken)
            result.onSuccess { verified ->
                val msg = "Connected: ${verified.verifiedName} (${verified.displayPhoneNumber}) • Quality: ${verified.qualityRating}"
                repository.saveWhatsAppIntegration(
                    phoneNumberId = cleanPhoneId,
                    businessAccountId = businessAccountId,
                    webhookVerifyToken = webhookVerifyToken,
                    accessToken = cleanToken,
                    autoReplyEnabled = autoReplyEnabled,
                    status = IntegrationStatus.CONNECTED,
                    statusMessage = msg,
                    markChecked = true
                )
                repository.logActivity(
                    action = "WHATSAPP_VERIFIED",
                    category = LogCategory.WHATSAPP,
                    detail = msg,
                    status = LogStatus.SUCCESS
                )
                _snackbarEvents.tryEmit("WhatsApp Cloud API verified")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Verification failed"
                repository.saveWhatsAppIntegration(
                    phoneNumberId = cleanPhoneId,
                    businessAccountId = businessAccountId,
                    webhookVerifyToken = webhookVerifyToken,
                    accessToken = cleanToken,
                    autoReplyEnabled = false,
                    status = IntegrationStatus.ERROR,
                    statusMessage = msg,
                    markChecked = true
                )
                repository.logActivity(
                    action = "WHATSAPP_VERIFY_ERROR",
                    category = LogCategory.WHATSAPP,
                    detail = msg.take(380),
                    status = LogStatus.ERROR
                )
                _snackbarEvents.tryEmit(msg)
            }
            _isVerifyingWhatsApp.value = false
        }
    }

    fun toggleWhatsAppAutoReply(enabled: Boolean) {
        val current = (integrationConfig.value as? UiState.Success)?.data ?: return
        if (!current.configured) {
            _snackbarEvents.tryEmit("Configure and verify WhatsApp Cloud API before enabling Auto-Reply.")
            return
        }
        viewModelScope.launch {
            repository.saveWhatsAppIntegration(
                phoneNumberId = current.phoneNumberId,
                businessAccountId = current.businessAccountId,
                webhookVerifyToken = current.webhookVerifyToken,
                accessToken = current.accessToken.orEmpty(),
                autoReplyEnabled = enabled,
                status = IntegrationStatus.fromRaw(current.status),
                statusMessage = current.statusMessage,
                markChecked = false
            )
            repository.logActivity(
                action = if (enabled) "WHATSAPP_AUTOREPLY_ON" else "WHATSAPP_AUTOREPLY_OFF",
                category = LogCategory.WHATSAPP,
                detail = if (enabled) "WhatsApp auto-reply preference enabled." else "WhatsApp auto-reply disabled.",
                status = LogStatus.SUCCESS
            )
        }
    }

    fun saveAiSettings(settings: AiSettings) {
        viewModelScope.launch {
            repository.saveAiSettings(settings).onSuccess {
                _snackbarEvents.tryEmit("AI settings saved")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save AI settings")
            }
        }
    }

    fun saveProfile(displayName: String, businessName: String) {
        viewModelScope.launch {
            repository.updateProfile(displayName, businessName).onSuccess {
                _snackbarEvents.tryEmit("Profile saved")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save profile")
            }
        }
    }
}
