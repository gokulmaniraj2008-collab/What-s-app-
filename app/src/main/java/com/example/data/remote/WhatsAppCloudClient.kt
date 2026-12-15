package com.example.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class WhatsAppVerificationResult(
    val displayPhoneNumber: String,
    val verifiedName: String,
    val qualityRating: String
)

class WhatsAppCloudClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyConnection(
        phoneNumberId: String,
        accessToken: String
    ): Result<WhatsAppVerificationResult> = withContext(Dispatchers.IO) {
        try {
            val cleanId = phoneNumberId.trim()
            val cleanToken = accessToken.trim()
            if (cleanId.isEmpty() || cleanToken.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Phone Number ID and Access Token are required.")
                )
            }
            if (!cleanId.all { it.isDigit() || it == '_' || it == '-' }) {
                return@withContext Result.failure(
                    IllegalArgumentException("Invalid Meta Phone Number ID format.")
                )
            }

            val url = "https://graph.facebook.com/v21.0/$cleanId?fields=display_phone_number,verified_name,quality_rating"
            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $cleanToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = parseGraphError(body, response.code)
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }
                val json = JSONObject(body)
                Result.success(
                    WhatsAppVerificationResult(
                        displayPhoneNumber = json.optString("display_phone_number", "Verified Number"),
                        verifiedName = json.optString("verified_name", "Meta Cloud Business"),
                        qualityRating = json.optString("quality_rating", "UNKNOWN")
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendTextMessage(
        phoneNumberId: String,
        accessToken: String,
        recipientPhone: String,
        messageBody: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanId = phoneNumberId.trim()
            val cleanToken = accessToken.trim()
            val cleanRecipient = recipientPhone.filter { it.isDigit() }
            val trimmedBody = messageBody.trim()

            if (cleanId.isEmpty() || cleanToken.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("WhatsApp Cloud API is not configured.")
                )
            }
            if (cleanRecipient.length < 7) {
                return@withContext Result.failure(
                    IllegalArgumentException("Recipient phone number must include country code digits.")
                )
            }
            if (trimmedBody.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Message text cannot be empty.")
                )
            }

            val payload = JSONObject().apply {
                put("messaging_product", "whatsapp")
                put("recipient_type", "individual")
                put("to", cleanRecipient)
                put("type", "text")
                put("text", JSONObject().apply {
                    put("preview_url", false)
                    put("body", trimmedBody)
                })
            }

            val url = "https://graph.facebook.com/v21.0/$cleanId/messages"
            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $cleanToken")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = parseGraphError(body, response.code)
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }
                val json = JSONObject(body)
                val messages = json.optJSONArray("messages")
                val msgId = if (messages != null && messages.length() > 0) {
                    messages.getJSONObject(0).optString("id", "sent")
                } else {
                    "sent"
                }
                Result.success(msgId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseGraphError(rawBody: String, statusCode: Int): String {
        return try {
            val root = JSONObject(rawBody)
            val err = root.optJSONObject("error")
            val msg = err?.optString("message").orEmpty()
            val code = err?.optInt("code", statusCode) ?: statusCode
            if (msg.isNotBlank()) "Meta Graph API ($code): $msg" else "HTTP $statusCode from WhatsApp Cloud API"
        } catch (_: Exception) {
            "HTTP $statusCode from WhatsApp Cloud API"
        }
    }
}
