package com.example.data.network

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

data class OAuthClientConfig(
    val clientId: String,
    val clientSecret: String,
    val redirectUri: String,
)

data class OAuthTokenResult(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSec: Long,
)

class YouTubeOAuthManager(private val httpClient: OkHttpClient) {

    @Volatile
    private var lastCodeVerifier: String = ""

    fun parseClientSecretJson(rawJson: String): Result<OAuthClientConfig> = runCatching {
        val root = JSONObject(rawJson)
        val node = when {
            root.has("installed") -> root.getJSONObject("installed")
            root.has("web") -> root.getJSONObject("web")
            else -> root
        }
        val clientId = node.optString("client_id").trim()
        require(clientId.isNotBlank()) { "client_id missing in client_secret.json" }
        val clientSecret = node.optString("client_secret").trim()
        val redirectUri = "mryoutubeauto://oauth2callback"
        OAuthClientConfig(clientId = clientId, clientSecret = clientSecret, redirectUri = redirectUri)
    }

    fun buildAuthorizationUri(config: OAuthClientConfig): Uri {
        val verifier = generateCodeVerifier()
        lastCodeVerifier = verifier
        val challenge = generateCodeChallenge(verifier)
        return Uri.parse("https://accounts.google.com/o/oauth2/v2/auth")
            .buildUpon()
            .appendQueryParameter("client_id", config.clientId)
            .appendQueryParameter("redirect_uri", config.redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter(
                "scope",
                "https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly",
            )
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
    }

    suspend fun exchangeCodeForTokens(
        code: String,
        config: OAuthClientConfig,
    ): Result<OAuthTokenResult> = withContext(Dispatchers.IO) {
        runCatching {
            val formBuilder = FormBody.Builder()
                .add("code", code)
                .add("client_id", config.clientId)
                .add("redirect_uri", config.redirectUri)
                .add("grant_type", "authorization_code")
            if (config.clientSecret.isNotBlank()) {
                formBuilder.add("client_secret", config.clientSecret)
            }
            if (lastCodeVerifier.isNotBlank()) {
                formBuilder.add("code_verifier", lastCodeVerifier)
            }
            val request = Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(formBuilder.build())
                .build()
            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Token exchange failed (${resp.code}): $body")
                }
                val json = JSONObject(body)
                OAuthTokenResult(
                    accessToken = json.getString("access_token"),
                    refreshToken = json.optString("refresh_token", ""),
                    expiresInSec = json.optLong("expires_in", 3600L),
                )
            }
        }
    }

    suspend fun refreshAccessToken(
        refreshToken: String,
        config: OAuthClientConfig,
    ): Result<OAuthTokenResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(refreshToken.isNotBlank()) { "Refresh token is empty. Reconnect YouTube account." }
            val formBuilder = FormBody.Builder()
                .add("refresh_token", refreshToken)
                .add("client_id", config.clientId)
                .add("grant_type", "refresh_token")
            if (config.clientSecret.isNotBlank()) {
                formBuilder.add("client_secret", config.clientSecret)
            }
            val request = Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(formBuilder.build())
                .build()
            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Token refresh failed (${resp.code}): $body")
                }
                val json = JSONObject(body)
                OAuthTokenResult(
                    accessToken = json.getString("access_token"),
                    refreshToken = json.optString("refresh_token", refreshToken),
                    expiresInSec = json.optLong("expires_in", 3600L),
                )
            }
        }
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
