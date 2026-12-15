package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.IntegrationConfig
import com.example.data.model.IntegrationStatus
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.ui.DashboardMetrics
import com.example.ui.GeminiStatus
import com.example.ui.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.RelayDeskTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches Relay Desk`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Relay Desk", appName)
    }

    @Test
    fun `auth screen displays Relay Desk branding and Google sign-in button`() {
        composeTestRule.setContent {
            RelayDeskTheme(themeMode = ThemeMode.LIGHT) {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Relay Desk").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun `dashboard displays real metrics and honest not-configured WhatsApp state`() {
        val profile = UserProfile(
            userId = "user_1",
            displayName = "Gokul",
            email = "gokul@example.com",
            businessName = "GK Support"
        )
        val metrics = DashboardMetrics(
            totalConversations = 3,
            unansweredMessages = 1,
            aiResponses = 7,
            recentConversations = emptyList()
        )
        val integration = IntegrationConfig(
            userId = "user_1",
            configured = false,
            status = IntegrationStatus.NOT_CONFIGURED.name,
            statusMessage = "Not configured."
        )

        composeTestRule.setContent {
            RelayDeskTheme(themeMode = ThemeMode.DARK) {
                DashboardScreen(
                    profileState = UiState.Success(profile),
                    metrics = metrics,
                    conversationsState = UiState.Success(emptyList()),
                    integrationState = UiState.Success(integration),
                    knowledgeState = UiState.Success(emptyList()),
                    geminiStatus = GeminiStatus.Ready,
                    onNavigate = {},
                    onOpenConversation = {},
                    onStartAiChat = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("GK Support").assertIsDisplayed()
        composeTestRule.onNodeWithText("Not Configured").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ready (Free Tier)").assertIsDisplayed()
    }
}
