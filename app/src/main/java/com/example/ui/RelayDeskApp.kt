package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOut
import com.example.data.model.ThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.data.remote.WhatsAppCloudClient
import com.example.data.repository.GeminiAiRepository
import com.example.data.repository.RelayRepository
import com.example.ui.screens.ActivityLogsScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.ConversationsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.IntegrationsScreen
import com.example.ui.screens.KnowledgeBaseScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RelayDeskTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun RelayDeskRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val themePrefs = remember { ThemePreferences(context.applicationContext) }
    val localTheme by themePrefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        RelayDeskTheme(themeMode = localTheme) {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: RelayViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        RelayViewModel(
                            currentUserId = uid,
                            repository = RelayRepository(db),
                            geminiRepository = GeminiAiRepository(),
                            whatsAppClient = WhatsAppCloudClient(),
                            themePreferences = ThemePreferences(app)
                        )
                    }
                }
            )
            val activeTheme by viewModel.themeMode.collectAsStateWithLifecycle()
            RelayDeskTheme(themeMode = activeTheme) {
                RelayDeskShell(
                    viewModel = viewModel,
                    currentTheme = activeTheme
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelayDeskShell(
    viewModel: RelayViewModel,
    currentTheme: ThemeMode
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val selectedSection by viewModel.selectedSection.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val aiSettingsState by viewModel.aiSettings.collectAsStateWithLifecycle()
    val integrationState by viewModel.integrationConfig.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
    val contactsState by viewModel.contacts.collectAsStateWithLifecycle()
    val knowledgeState by viewModel.knowledgeBase.collectAsStateWithLifecycle()
    val activityLogsState by viewModel.activityLogs.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessages.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val isAiGenerating by viewModel.isAiGenerating.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiStatus.collectAsStateWithLifecycle()
    val draftText by viewModel.aiDraftForConversation.collectAsStateWithLifecycle()
    val isVerifyingWhatsApp by viewModel.isVerifyingWhatsApp.collectAsStateWithLifecycle()
    val isSendingWhatsApp by viewModel.isSendingWhatsApp.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (selectedSection != RelaySection.DASHBOARD) {
        BackHandler {
            viewModel.navigateTo(RelaySection.DASHBOARD)
        }
    }

    val performSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    val profileName = (profileState as? UiState.Success)?.data?.displayName ?: "Relay Operator"
    val profileEmail = (profileState as? UiState.Success)?.data?.email.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    header = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Relay Desk",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        RelaySection.entries.forEach { section ->
                            val selected = selectedSection == section
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(section) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) section.selectedIcon else section.unselectedIcon,
                                        contentDescription = section.title
                                    )
                                },
                                label = { Text(section.title, maxLines = 1) }
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        RelayTopBar(
                            title = selectedSection.title,
                            showMenuButton = false,
                            currentTheme = currentTheme,
                            onMenuClick = {},
                            onToggleTheme = {
                                val next = if (currentTheme == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                                viewModel.setThemeMode(next)
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        RelaySectionContent(
                            selectedSection = selectedSection,
                            viewModel = viewModel,
                            profileState = profileState,
                            aiSettingsState = aiSettingsState,
                            integrationState = integrationState,
                            conversationsState = conversationsState,
                            contactsState = contactsState,
                            knowledgeState = knowledgeState,
                            activityLogsState = activityLogsState,
                            activeConversationId = activeConversationId,
                            activeMessagesState = activeMessagesState,
                            metrics = metrics,
                            selectedLanguage = selectedLanguage,
                            streamingText = streamingText,
                            isAiGenerating = isAiGenerating,
                            geminiStatus = geminiStatus,
                            draftText = draftText,
                            isVerifyingWhatsApp = isVerifyingWhatsApp,
                            isSendingWhatsApp = isSendingWhatsApp,
                            currentTheme = currentTheme,
                            onSignOut = performSignOut,
                            onShowSnackbar = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    }
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Column {
                                    Text("Relay Desk", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = profileEmail.ifBlank { profileName },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outline
                            )

                            RelaySection.entries.forEach { section ->
                                val selected = selectedSection == section
                                NavigationDrawerItem(
                                    label = { Text(section.title) },
                                    selected = selected,
                                    onClick = {
                                        viewModel.navigateTo(section)
                                        scope.launch { drawerState.close() }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) section.selectedIcon else section.unselectedIcon,
                                            contentDescription = section.title
                                        )
                                    },
                                    modifier = Modifier.testTag("drawer_item_${section.name.lowercase()}"),
                                    colors = NavigationDrawerItemDefaults.colors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Spacer(modifier = Modifier.height(8.dp))

                            NavigationDrawerItem(
                                label = { Text("Sign Out") },
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    performSignOut()
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = "Sign Out",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            )
                        }
                    }
                }
            ) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        RelayTopBar(
                            title = selectedSection.title,
                            showMenuButton = true,
                            currentTheme = currentTheme,
                            onMenuClick = { scope.launch { drawerState.open() } },
                            onToggleTheme = {
                                val next = if (currentTheme == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                                viewModel.setThemeMode(next)
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        RelaySectionContent(
                            selectedSection = selectedSection,
                            viewModel = viewModel,
                            profileState = profileState,
                            aiSettingsState = aiSettingsState,
                            integrationState = integrationState,
                            conversationsState = conversationsState,
                            contactsState = contactsState,
                            knowledgeState = knowledgeState,
                            activityLogsState = activityLogsState,
                            activeConversationId = activeConversationId,
                            activeMessagesState = activeMessagesState,
                            metrics = metrics,
                            selectedLanguage = selectedLanguage,
                            streamingText = streamingText,
                            isAiGenerating = isAiGenerating,
                            geminiStatus = geminiStatus,
                            draftText = draftText,
                            isVerifyingWhatsApp = isVerifyingWhatsApp,
                            isSendingWhatsApp = isSendingWhatsApp,
                            currentTheme = currentTheme,
                            onSignOut = performSignOut,
                            onShowSnackbar = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelayTopBar(
    title: String,
    showMenuButton: Boolean,
    currentTheme: ThemeMode,
    onMenuClick: () -> Unit,
    onToggleTheme: () -> Unit
) {
    TopAppBar(
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        },
        navigationIcon = {
            if (showMenuButton) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.testTag("drawer_menu_button")
                ) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Open navigation drawer")
                }
            }
        },
        actions = {
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("topbar_theme_toggle")
            ) {
                Icon(
                    imageVector = if (currentTheme == ThemeMode.DARK) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle light or dark theme"
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun RelaySectionContent(
    selectedSection: RelaySection,
    viewModel: RelayViewModel,
    profileState: UiState<com.example.data.model.UserProfile?>,
    aiSettingsState: UiState<com.example.data.model.AiSettings>,
    integrationState: UiState<com.example.data.model.IntegrationConfig>,
    conversationsState: UiState<List<com.example.data.model.Conversation>>,
    contactsState: UiState<List<com.example.data.model.Contact>>,
    knowledgeState: UiState<List<com.example.data.model.KnowledgeEntry>>,
    activityLogsState: UiState<List<com.example.data.model.ActivityLog>>,
    activeConversationId: String?,
    activeMessagesState: UiState<List<com.example.data.model.ChatMessage>>,
    metrics: DashboardMetrics,
    selectedLanguage: com.example.data.model.LanguagePreference,
    streamingText: String?,
    isAiGenerating: Boolean,
    geminiStatus: GeminiStatus,
    draftText: String,
    isVerifyingWhatsApp: Boolean,
    isSendingWhatsApp: Boolean,
    currentTheme: ThemeMode,
    onSignOut: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    when (selectedSection) {
        RelaySection.DASHBOARD -> DashboardScreen(
            profileState = profileState,
            metrics = metrics,
            conversationsState = conversationsState,
            integrationState = integrationState,
            knowledgeState = knowledgeState,
            geminiStatus = geminiStatus,
            onNavigate = viewModel::navigateTo,
            onOpenConversation = { conv ->
                viewModel.selectConversation(conv.id)
                val target = if (conv.channel == com.example.data.model.ConversationChannel.AI_CHAT.name) {
                    RelaySection.AI_CHAT
                } else {
                    RelaySection.CONVERSATIONS
                }
                viewModel.navigateTo(target)
            },
            onStartAiChat = {
                viewModel.navigateTo(RelaySection.AI_CHAT)
            }
        )

        RelaySection.AI_CHAT -> AiChatScreen(
            conversationsState = conversationsState,
            activeConversationId = activeConversationId,
            messagesState = activeMessagesState,
            knowledgeState = knowledgeState,
            selectedLanguage = selectedLanguage,
            streamingText = streamingText,
            isGenerating = isAiGenerating,
            geminiStatus = geminiStatus,
            onSelectConversation = { id -> viewModel.selectConversation(id) },
            onNewChat = viewModel::startNewAiChat,
            onSelectLanguage = viewModel::setLanguage,
            onSendMessage = viewModel::sendAiChatMessage,
            onShowMessage = onShowSnackbar
        )

        RelaySection.CONVERSATIONS -> ConversationsScreen(
            conversationsState = conversationsState,
            activeConversationId = activeConversationId,
            messagesState = activeMessagesState,
            integrationState = integrationState,
            draftText = draftText,
            isAiGenerating = isAiGenerating,
            isSendingWhatsApp = isSendingWhatsApp,
            onSelectConversation = viewModel::selectConversation,
            onCreateConversation = viewModel::createNewWhatsAppConversation,
            onAddIncomingMessage = viewModel::addCustomerMessageToConversation,
            onGenerateAiDraft = viewModel::generateAiDraftForConversation,
            onUpdateDraftText = viewModel::updateDraftText,
            onSaveReplyLocally = viewModel::saveManualOrAiReplyLocally,
            onSendWhatsAppReply = viewModel::sendViaWhatsAppCloudApi,
            onUpdateStatus = viewModel::updateConversationStatus,
            onDeleteConversation = viewModel::deleteConversation
        )

        RelaySection.CONTACTS -> ContactsScreen(
            contactsState = contactsState,
            onSaveContact = viewModel::saveContact,
            onDeleteContact = viewModel::deleteContact,
            onOpenChat = viewModel::openOrCreateConversationForContact
        )

        RelaySection.KNOWLEDGE_BASE -> KnowledgeBaseScreen(
            knowledgeState = knowledgeState,
            onSaveEntry = viewModel::saveKnowledgeEntry,
            onToggleEntry = viewModel::toggleKnowledgeEntry,
            onDeleteEntry = viewModel::deleteKnowledgeEntry
        )

        RelaySection.INTEGRATIONS -> IntegrationsScreen(
            integrationState = integrationState,
            isVerifying = isVerifyingWhatsApp,
            onSaveAndVerify = viewModel::saveAndVerifyWhatsApp,
            onToggleAutoReply = viewModel::toggleWhatsAppAutoReply
        )

        RelaySection.ACTIVITY_LOGS -> ActivityLogsScreen(
            logsState = activityLogsState
        )

        RelaySection.SETTINGS -> SettingsScreen(
            profileState = profileState,
            aiSettingsState = aiSettingsState,
            themeMode = currentTheme,
            onSetThemeMode = viewModel::setThemeMode,
            onSaveProfile = viewModel::saveProfile,
            onSaveAiSettings = viewModel::saveAiSettings,
            onSignOut = onSignOut
        )
    }
}
