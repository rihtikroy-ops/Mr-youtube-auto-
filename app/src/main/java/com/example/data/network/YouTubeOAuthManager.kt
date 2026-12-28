package com.example.data.network

import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

data class OAuthClientConfig(
    val clientId: String,
    val clientSecret: String,
    val redirectUri: String,
    val clientType: String = "installed",
)

data class OAuthAuthRequest(
    val uri: Uri,
    val codeVerifier: String,
    val state: String,
)

data class OAuthTokenResult(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSec: Long,
)

class YouTubeOAuthManager(private val httpClient: OkHttpClient) {

    fun parseClientSecretJson(rawJson: String): Result<OAuthClientConfig> = runCatching {
        val root = JSONObject(rawJson)
        val (clientType, node) = when {
            root.has("installed") -> "installed" to root.getJSONObject("installed")
            root.has("web") -> "web" to root.getJSONObject("web")
            else -> "installed" to root
        }
        val clientId = node.optString("client_id").trim()
        require(clientId.isNotBlank()) { "client_id missing in client_secret.json" }
        val clientSecret = node.optString("client_secret").trim()
        // Prefer declared redirect URI if custom scheme is listed on web clients; otherwise loopback custom scheme
        val uris = node.optJSONArray("redirect_uris")
        val declaredCustom = buildList {
            if (uris != null) {
                for (i in 0 until uris.length()) {
                    val u = uris.optString(i).trim()
                    if (u.isNotBlank()) add(u)
                }
            }
        }
        val redirectUri = when {
            clientType == "web" && declaredCustom.isNotEmpty() -> declaredCustom.first()
            else -> DEFAULT_REDIRECT_URI
        }
        OAuthClientConfig(
            clientId = clientId,
            clientSecret = clientSecret,
            redirectUri = redirectUri,
            clientType = clientType,
        )
    }

    companion object {
        const val DEFAULT_REDIRECT_URI = "http://localhost:8787/oauth2callback"
    }

    fun buildAuthorizationRequest(config: OAuthClientConfig): OAuthAuthRequest {
        val verifier = generateRandomUrlSafe(32)
        val state = generateRandomUrlSafe(18)
        val challenge = generateCodeChallenge(verifier)
        val uri = Uri.parse("https://accounts.google.com/o/oauth2/v2/auth")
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
            .appendQueryParameter("state", state)
            .build()
        return OAuthAuthRequest(uri = uri, codeVerifier = verifier, state = state)
    }

    fun validateAndExtractCode(codeOrUrl: String, expectedState: String): Result<String> = runCatching {
        val trimmed = codeOrUrl.trim()
        require(trimmed.isNotBlank()) { "Authorization code is empty." }
        if (trimmed.contains("code=") || trimmed.startsWith("http") || trimmed.startsWith("mryoutubeauto://")) {
            val uri = Uri.parse(trimmed)
            val err = uri.getQueryParameter("error")
            require(err.isNullOrBlank()) { "Google OAuth declined: $err" }
            val returnedState = uri.getQueryParameter("state").orEmpty()
            if (expectedState.isNotBlank() && returnedState.isNotBlank()) {
                require(returnedState == expectedState) { "OAuth state mismatch (security check failed). Please retry sign-in." }
            }
            val code = uri.getQueryParameter("code").orEmpty()
            require(code.isNotBlank()) { "No authorization code found in redirect URL." }
            code
        } else {
            trimmed
        }
    }

    suspend fun exchangeCodeForTokens(
        code: String,
        config: OAuthClientConfig,
        codeVerifier: String,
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
            if (codeVerifier.isNotBlank()) {
                formBuilder.add("code_verifier", codeVerifier)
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

    private fun generateRandomUrlSafe(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
