package com.example

import com.example.data.model.AiTone
import com.example.data.model.ConversationStatus
import com.example.data.model.IntegrationStatus
import com.example.data.model.LanguagePreference
import com.example.data.model.ThemeMode
import com.example.data.remote.WhatsAppCloudClient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `enum fallbacks handle unknown schema drift safely`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromRaw("UNKNOWN_THEME"))
        assertEquals(LanguagePreference.AUTO, LanguagePreference.fromRaw(null))
        assertEquals(LanguagePreference.TANGLISH, LanguagePreference.fromRaw("TANGLISH"))
        assertEquals(AiTone.FRIENDLY, AiTone.fromRaw("UNKNOWN"))
        assertEquals(ConversationStatus.OPEN, ConversationStatus.fromRaw("LEGACY"))
        assertEquals(IntegrationStatus.NOT_CONFIGURED, IntegrationStatus.fromRaw(null))
    }

    @Test
    fun `whatsapp cloud client rejects unconfigured credentials without faking success`() = runTest {
        val client = WhatsAppCloudClient()
        val verifyRes = client.verifyConnection("", "")
        assertTrue(verifyRes.isFailure)

        val sendRes = client.sendTextMessage(
            phoneNumberId = "",
            accessToken = "",
            recipientPhone = "+919876543210",
            messageBody = "Hello"
        )
        assertTrue(sendRes.isFailure)
    }
}
