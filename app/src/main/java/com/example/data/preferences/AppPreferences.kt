package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mrYouTubePrefs by preferencesDataStore(name = "mr_youtube_auto_prefs")

enum class EngineMode(val label: String, val shortLabel: String) {
    AUTO("Hybrid Auto (Inbuilt + Termux if online)", "Hybrid Auto"),
    INBUILT("100% Inbuilt (No Termux Ever)", "Inbuilt Only"),
    TERMUX("Termux Local AI Only", "Termux Only");

    companion object {
        fun fromName(name: String?): EngineMode = entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class AppThemeMode(
    val title: String,
    val tagline: String,
    val badgeHex: String,
) {
    LIQUID_OBSIDIAN("Liquid Obsidian", "Default Cyber Glass • Cyan & Crimson", "#00F5FF"),
    HACKER_MATRIX("Hacker Terminal", "Matrix Green • Phosphor Code Grid", "#00FF41"),
    CYBER_SYNTHWAVE("Cyber Synthwave", "Electric Magenta • Laser Violet", "#FF2E93"),
    STEALTH_GOLD("Stealth Titanium", "Luxury Carbon • Champagne Gold", "#FFD166");

    companion object {
        fun fromName(name: String?): AppThemeMode =
            entries.firstOrNull { it.name == name } ?: LIQUID_OBSIDIAN
    }
}

data class AutomationSettings(
    val tutorialCompleted: Boolean = false,
    val automationEnabled: Boolean = false,
    val nicheConfigured: Boolean = false,
    val contentNiche: String = "",
    val customNichePrompt: String = "",
    val masterAutomationPrompt: String = "",
    val visualStyle: String = "Cinematic Realistic",
    val researchQuery: String = "",
    val thumbnailAccentHex: String = "#00F5FF",
    val preferredUploadHour: Int = 20,
    val preferredUploadMinute: Int = 30,
    val campaignDays: Int = 30, // 0 = continuous unlimited
    val campaignStartDateMillis: Long = 0L, // 0L = start immediately from today
    val campaignRunsCompleted: Int = 0,
    val youtubeConnected: Boolean = false,
    val youtubeChannelTitle: String = "",
    val oauthClientId: String = "",
    val oauthClientSecret: String = "",
    val oauthClientType: String = "installed",
    val oauthRedirectUri: String = "http://localhost:8787/oauth2callback",
    val oauthAccessToken: String = "",
    val oauthRefreshToken: String = "",
    val oauthTokenExpiryMillis: Long = 0L,
    val pendingOAuthCodeVerifier: String = "",
    val pendingOAuthState: String = "",
    val lastCheckpointJson: String = "",
    val lastCheckpointStage: String = "",
    val termuxBridgeUrl: String = "http://127.0.0.1:8787",
    val engineMode: String = EngineMode.AUTO.name,
    val languageMode: String = "ENGLISH",
    val partTwoViewThreshold: Long = 5000L,
    val nextScheduledRunMillis: Long = 0L,
    val customBgmPath: String = "~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "21m00Tcm4TlvDq8ikWAM",
    val higgsfieldApiKey: String = "",
    val higgsfieldApiSecret: String = "",
    val autoSelfHealEnabled: Boolean = true,
    val adminBiometricEnabled: Boolean = true,
    val randomAutoPilotEnabled: Boolean = false,
    val randomAutoPilotHour: Int = 20,
    val randomAutoPilotMinute: Int = 0,
    val randomPreferredRatio: String = "9:16",
    val randomPreferredQuality: String = "1080p",
    val randomChannelKitSummary: String = "",
    val clipChannelUrl: String = "",
    val autoClipApprovalRequired: Boolean = true,
    val appThemeMode: String = AppThemeMode.LIQUID_OBSIDIAN.name,
    val reducedMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,
) {
    fun effectiveResearchQuery(): String {
        val q = researchQuery.trim()
        if (q.isNotBlank()) return q
        val niche = contentNiche.trim()
        return if (niche.isNotBlank()) "$niche youtube shorts viral" else "viral youtube shorts"
    }

    fun resolvedEngineMode(): EngineMode = EngineMode.fromName(engineMode)

    fun resolvedThemeMode(): AppThemeMode = AppThemeMode.fromName(appThemeMode)

    fun hasResumeCheckpoint(): Boolean = lastCheckpointJson.isNotBlank() && lastCheckpointStage.isNotBlank()

    fun isCampaignComplete(): Boolean = campaignDays > 0 && campaignRunsCompleted >= campaignDays
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val TUTORIAL_COMPLETED = booleanPreferencesKey("tutorial_completed")
        val AUTOMATION_ENABLED = booleanPreferencesKey("automation_enabled")
        val NICHE_CONFIGURED = booleanPreferencesKey("niche_configured")
        val CONTENT_NICHE = stringPreferencesKey("content_niche")
        val CUSTOM_NICHE_PROMPT = stringPreferencesKey("custom_niche_prompt")
        val MASTER_AUTOMATION_PROMPT = stringPreferencesKey("master_automation_prompt")
        val VISUAL_STYLE = stringPreferencesKey("visual_style")
        val RESEARCH_QUERY = stringPreferencesKey("research_query")
        val THUMBNAIL_ACCENT_HEX = stringPreferencesKey("thumbnail_accent_hex")
        val UPLOAD_HOUR = intPreferencesKey("upload_hour")
        val UPLOAD_MINUTE = intPreferencesKey("upload_minute")
        val CAMPAIGN_DAYS = intPreferencesKey("campaign_days")
        val CAMPAIGN_START_DATE = longPreferencesKey("campaign_start_date")
        val CAMPAIGN_RUNS_COMPLETED = intPreferencesKey("campaign_runs_completed")
        val YT_CONNECTED = booleanPreferencesKey("yt_connected")
        val YT_CHANNEL_TITLE = stringPreferencesKey("yt_channel_title")
        val OAUTH_CLIENT_ID = stringPreferencesKey("oauth_client_id")
        val OAUTH_CLIENT_SECRET = stringPreferencesKey("oauth_client_secret")
        val OAUTH_CLIENT_TYPE = stringPreferencesKey("oauth_client_type")
        val OAUTH_REDIRECT_URI = stringPreferencesKey("oauth_redirect_uri")
        val OAUTH_ACCESS_TOKEN = stringPreferencesKey("oauth_access_token")
        val OAUTH_REFRESH_TOKEN = stringPreferencesKey("oauth_refresh_token")
        val OAUTH_TOKEN_EXPIRY = longPreferencesKey("oauth_token_expiry")
        val PENDING_OAUTH_VERIFIER = stringPreferencesKey("pending_oauth_verifier")
        val PENDING_OAUTH_STATE = stringPreferencesKey("pending_oauth_state")
        val LAST_CHECKPOINT_JSON = stringPreferencesKey("last_checkpoint_json")
        val LAST_CHECKPOINT_STAGE = stringPreferencesKey("last_checkpoint_stage")
        val BRIDGE_URL = stringPreferencesKey("bridge_url")
        val ENGINE_MODE = stringPreferencesKey("engine_mode")
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val PART_TWO_THRESHOLD = longPreferencesKey("part_two_threshold")
        val NEXT_SCHEDULED_MILLIS = longPreferencesKey("next_scheduled_millis")
        val BGM_PATH = stringPreferencesKey("bgm_path")
        val ELEVENLABS_API_KEY = stringPreferencesKey("elevenlabs_api_key")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val HIGGSFIELD_API_KEY = stringPreferencesKey("higgsfield_api_key")
        val HIGGSFIELD_API_SECRET = stringPreferencesKey("higgsfield_api_secret")
        val AUTO_SELF_HEAL = booleanPreferencesKey("auto_self_heal")
        val ADMIN_BIOMETRIC_ENABLED = booleanPreferencesKey("admin_biometric_enabled")
        val RANDOM_AUTOPILOT_ENABLED = booleanPreferencesKey("random_autopilot_enabled")
        val RANDOM_AUTOPILOT_HOUR = intPreferencesKey("random_autopilot_hour")
        val RANDOM_AUTOPILOT_MINUTE = intPreferencesKey("random_autopilot_minute")
        val RANDOM_PREFERRED_RATIO = stringPreferencesKey("random_preferred_ratio")
        val RANDOM_PREFERRED_QUALITY = stringPreferencesKey("random_preferred_quality")
        val RANDOM_CHANNEL_KIT_SUMMARY = stringPreferencesKey("random_channel_kit_summary")
        val CLIP_CHANNEL_URL = stringPreferencesKey("clip_channel_url")
        val AUTO_CLIP_APPROVAL = booleanPreferencesKey("auto_clip_approval_required")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    }

    val settingsFlow: Flow<AutomationSettings> = context.mrYouTubePrefs.data.map { p ->
        AutomationSettings(
            tutorialCompleted = p[Keys.TUTORIAL_COMPLETED] ?: false,
            automationEnabled = p[Keys.AUTOMATION_ENABLED] ?: false,
            nicheConfigured = p[Keys.NICHE_CONFIGURED] ?: false,
            contentNiche = p[Keys.CONTENT_NICHE] ?: "",
            customNichePrompt = p[Keys.CUSTOM_NICHE_PROMPT] ?: "",
            masterAutomationPrompt = p[Keys.MASTER_AUTOMATION_PROMPT] ?: "",
            visualStyle = p[Keys.VISUAL_STYLE] ?: "Cinematic Realistic",
            researchQuery = p[Keys.RESEARCH_QUERY] ?: "",
            thumbnailAccentHex = p[Keys.THUMBNAIL_ACCENT_HEX] ?: "#00F5FF",
            preferredUploadHour = p[Keys.UPLOAD_HOUR] ?: 20,
            preferredUploadMinute = p[Keys.UPLOAD_MINUTE] ?: 30,
            campaignDays = p[Keys.CAMPAIGN_DAYS] ?: 30,
            campaignStartDateMillis = p[Keys.CAMPAIGN_START_DATE] ?: 0L,
            campaignRunsCompleted = p[Keys.CAMPAIGN_RUNS_COMPLETED] ?: 0,
            youtubeConnected = p[Keys.YT_CONNECTED] ?: false,
            youtubeChannelTitle = p[Keys.YT_CHANNEL_TITLE] ?: "",
            oauthClientId = p[Keys.OAUTH_CLIENT_ID] ?: "",
            oauthClientSecret = p[Keys.OAUTH_CLIENT_SECRET] ?: "",
            oauthClientType = p[Keys.OAUTH_CLIENT_TYPE] ?: "installed",
            oauthRedirectUri = p[Keys.OAUTH_REDIRECT_URI] ?: "http://localhost:8787/oauth2callback",
            oauthAccessToken = p[Keys.OAUTH_ACCESS_TOKEN] ?: "",
            oauthRefreshToken = p[Keys.OAUTH_REFRESH_TOKEN] ?: "",
            oauthTokenExpiryMillis = p[Keys.OAUTH_TOKEN_EXPIRY] ?: 0L,
            pendingOAuthCodeVerifier = p[Keys.PENDING_OAUTH_VERIFIER] ?: "",
            pendingOAuthState = p[Keys.PENDING_OAUTH_STATE] ?: "",
            lastCheckpointJson = p[Keys.LAST_CHECKPOINT_JSON] ?: "",
            lastCheckpointStage = p[Keys.LAST_CHECKPOINT_STAGE] ?: "",
            termuxBridgeUrl = p[Keys.BRIDGE_URL] ?: "http://127.0.0.1:8787",
            engineMode = p[Keys.ENGINE_MODE] ?: EngineMode.AUTO.name,
            languageMode = p[Keys.LANGUAGE_MODE] ?: "ENGLISH",
            partTwoViewThreshold = p[Keys.PART_TWO_THRESHOLD] ?: 5000L,
            nextScheduledRunMillis = p[Keys.NEXT_SCHEDULED_MILLIS] ?: 0L,
            customBgmPath = p[Keys.BGM_PATH] ?: "~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3",
            elevenLabsApiKey = p[Keys.ELEVENLABS_API_KEY] ?: "",
            elevenLabsVoiceId = p[Keys.ELEVENLABS_VOICE_ID] ?: "21m00Tcm4TlvDq8ikWAM",
            higgsfieldApiKey = p[Keys.HIGGSFIELD_API_KEY] ?: "",
            higgsfieldApiSecret = p[Keys.HIGGSFIELD_API_SECRET] ?: "",
            autoSelfHealEnabled = p[Keys.AUTO_SELF_HEAL] ?: true,
            adminBiometricEnabled = p[Keys.ADMIN_BIOMETRIC_ENABLED] ?: true,
            randomAutoPilotEnabled = p[Keys.RANDOM_AUTOPILOT_ENABLED] ?: false,
            randomAutoPilotHour = p[Keys.RANDOM_AUTOPILOT_HOUR] ?: 20,
            randomAutoPilotMinute = p[Keys.RANDOM_AUTOPILOT_MINUTE] ?: 0,
            randomPreferredRatio = p[Keys.RANDOM_PREFERRED_RATIO] ?: "9:16",
            randomPreferredQuality = p[Keys.RANDOM_PREFERRED_QUALITY] ?: "1080p",
            randomChannelKitSummary = p[Keys.RANDOM_CHANNEL_KIT_SUMMARY] ?: "",
            clipChannelUrl = p[Keys.CLIP_CHANNEL_URL] ?: "",
            autoClipApprovalRequired = p[Keys.AUTO_CLIP_APPROVAL] ?: true,
            appThemeMode = p[Keys.APP_THEME_MODE] ?: AppThemeMode.LIQUID_OBSIDIAN.name,
            reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
            hapticsEnabled = p[Keys.HAPTICS_ENABLED] ?: true,
        )
    }

    suspend fun setTutorialCompleted(completed: Boolean) {
        context.mrYouTubePrefs.edit { it[Keys.TUTORIAL_COMPLETED] = completed }
    }

    suspend fun setNicheConfig(
        niche: String,
        customPrompt: String,
        visualStyle: String,
        researchQuery: String,
        accentHex: String,
    ) {
        context.mrYouTubePrefs.edit {
            it[Keys.CONTENT_NICHE] = niche.trim()
            it[Keys.CUSTOM_NICHE_PROMPT] = customPrompt.trim()
            it[Keys.VISUAL_STYLE] = visualStyle.trim().ifBlank { "Cinematic Realistic" }
            it[Keys.RESEARCH_QUERY] = researchQuery.trim()
            it[Keys.THUMBNAIL_ACCENT_HEX] = accentHex.trim().ifBlank { "#00F5FF" }
            it[Keys.NICHE_CONFIGURED] = niche.trim().isNotBlank()
        }
    }

    suspend fun saveMasterPromptPlan(
        masterPrompt: String,
        niche: String,
        customPrompt: String,
        visualStyle: String,
        researchQuery: String,
        accentHex: String,
        languageMode: String,
        uploadHour: Int,
        uploadMinute: Int,
        campaignDays: Int,
        startDateMillis: Long,
        nextRunMillis: Long,
    ) {
        context.mrYouTubePrefs.edit {
            it[Keys.MASTER_AUTOMATION_PROMPT] = masterPrompt.trim()
            it[Keys.CONTENT_NICHE] = niche.trim()
            it[Keys.CUSTOM_NICHE_PROMPT] = customPrompt.trim()
            it[Keys.VISUAL_STYLE] = visualStyle.trim().ifBlank { "Cinematic Realistic" }
            it[Keys.RESEARCH_QUERY] = researchQuery.trim()
            it[Keys.THUMBNAIL_ACCENT_HEX] = accentHex.trim().ifBlank { "#00F5FF" }
            it[Keys.LANGUAGE_MODE] = languageMode
            it[Keys.UPLOAD_HOUR] = uploadHour.coerceIn(0, 23)
            it[Keys.UPLOAD_MINUTE] = uploadMinute.coerceIn(0, 59)
            it[Keys.CAMPAIGN_DAYS] = campaignDays.coerceAtLeast(0)
            it[Keys.CAMPAIGN_START_DATE] = startDateMillis.coerceAtLeast(0L)
            it[Keys.CAMPAIGN_RUNS_COMPLETED] = 0
            it[Keys.NICHE_CONFIGURED] = true
            it[Keys.AUTOMATION_ENABLED] = true
            it[Keys.NEXT_SCHEDULED_MILLIS] = nextRunMillis
        }
    }

    suspend fun setAutomationEnabled(enabled: Boolean, nextRunMillis: Long) {
        context.mrYouTubePrefs.edit {
            it[Keys.AUTOMATION_ENABLED] = enabled
            it[Keys.NEXT_SCHEDULED_MILLIS] = nextRunMillis
        }
    }

    suspend fun setUploadTime(hour: Int, minute: Int) {
        context.mrYouTubePrefs.edit {
            it[Keys.UPLOAD_HOUR] = hour.coerceIn(0, 23)
            it[Keys.UPLOAD_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setCampaignSchedule(campaignDays: Int, startDateMillis: Long, resetProgress: Boolean = false) {
        context.mrYouTubePrefs.edit {
            it[Keys.CAMPAIGN_DAYS] = campaignDays.coerceAtLeast(0)
            it[Keys.CAMPAIGN_START_DATE] = startDateMillis.coerceAtLeast(0L)
            if (resetProgress) it[Keys.CAMPAIGN_RUNS_COMPLETED] = 0
        }
    }

    suspend fun incrementCampaignRunsCompleted(): Int {
        var nextCount = 0
        context.mrYouTubePrefs.edit {
            nextCount = (it[Keys.CAMPAIGN_RUNS_COMPLETED] ?: 0) + 1
            it[Keys.CAMPAIGN_RUNS_COMPLETED] = nextCount
        }
        return nextCount
    }

    suspend fun resetCampaignProgress() {
        context.mrYouTubePrefs.edit { it[Keys.CAMPAIGN_RUNS_COMPLETED] = 0 }
    }

    suspend fun setStudioAiConfig(
        elevenLabsApiKey: String,
        elevenLabsVoiceId: String,
        higgsfieldApiKey: String,
        higgsfieldApiSecret: String,
        autoSelfHealEnabled: Boolean,
    ) {
        context.mrYouTubePrefs.edit {
            it[Keys.ELEVENLABS_API_KEY] = elevenLabsApiKey.trim()
            it[Keys.ELEVENLABS_VOICE_ID] = elevenLabsVoiceId.trim().ifBlank { "21m00Tcm4TlvDq8ikWAM" }
            it[Keys.HIGGSFIELD_API_KEY] = higgsfieldApiKey.trim()
            it[Keys.HIGGSFIELD_API_SECRET] = higgsfieldApiSecret.trim()
            it[Keys.AUTO_SELF_HEAL] = autoSelfHealEnabled
        }
    }

    suspend fun setOAuthClientConfig(
        clientId: String,
        clientSecret: String,
        redirectUri: String,
        clientType: String = "installed",
    ) {
        context.mrYouTubePrefs.edit {
            it[Keys.OAUTH_CLIENT_ID] = clientId
            it[Keys.OAUTH_CLIENT_SECRET] = clientSecret
            it[Keys.OAUTH_REDIRECT_URI] = redirectUri
            it[Keys.OAUTH_CLIENT_TYPE] = clientType
        }
    }

    suspend fun savePendingOAuthPkce(codeVerifier: String, state: String) {
        context.mrYouTubePrefs.edit {
            it[Keys.PENDING_OAUTH_VERIFIER] = codeVerifier
            it[Keys.PENDING_OAUTH_STATE] = state
        }
    }

    suspend fun clearPendingOAuthPkce() {
        context.mrYouTubePrefs.edit {
            it[Keys.PENDING_OAUTH_VERIFIER] = ""
            it[Keys.PENDING_OAUTH_STATE] = ""
        }
    }

    suspend fun saveCheckpoint(stageName: String, jsonPayload: String) {
        context.mrYouTubePrefs.edit {
            it[Keys.LAST_CHECKPOINT_STAGE] = stageName
            it[Keys.LAST_CHECKPOINT_JSON] = jsonPayload
        }
    }

    suspend fun clearCheckpoint() {
        context.mrYouTubePrefs.edit {
            it[Keys.LAST_CHECKPOINT_STAGE] = ""
            it[Keys.LAST_CHECKPOINT_JSON] = ""
        }
    }

    suspend fun saveYouTubeSession(
        channelTitle: String,
        accessToken: String,
        refreshToken: String,
        expiryMillis: Long,
    ) {
        context.mrYouTubePrefs.edit {
            it[Keys.YT_CONNECTED] = true
            it[Keys.YT_CHANNEL_TITLE] = channelTitle
            it[Keys.OAUTH_ACCESS_TOKEN] = accessToken
            if (refreshToken.isNotBlank()) {
                it[Keys.OAUTH_REFRESH_TOKEN] = refreshToken
            }
            it[Keys.OAUTH_TOKEN_EXPIRY] = expiryMillis
            it[Keys.PENDING_OAUTH_VERIFIER] = ""
            it[Keys.PENDING_OAUTH_STATE] = ""
        }
    }

    suspend fun disconnectYouTube() {
        context.mrYouTubePrefs.edit {
            it[Keys.YT_CONNECTED] = false
            it[Keys.YT_CHANNEL_TITLE] = ""
            it[Keys.OAUTH_ACCESS_TOKEN] = ""
            it[Keys.OAUTH_REFRESH_TOKEN] = ""
            it[Keys.OAUTH_TOKEN_EXPIRY] = 0L
            it[Keys.PENDING_OAUTH_VERIFIER] = ""
            it[Keys.PENDING_OAUTH_STATE] = ""
        }
    }

    suspend fun setBridgeUrl(url: String) {
        context.mrYouTubePrefs.edit { it[Keys.BRIDGE_URL] = url.trim().trimEnd('/') }
    }

    suspend fun setEngineMode(mode: EngineMode) {
        context.mrYouTubePrefs.edit { it[Keys.ENGINE_MODE] = mode.name }
    }

    suspend fun setLanguageMode(mode: String) {
        context.mrYouTubePrefs.edit { it[Keys.LANGUAGE_MODE] = mode }
    }

    suspend fun setPartTwoThreshold(views: Long) {
        context.mrYouTubePrefs.edit { it[Keys.PART_TWO_THRESHOLD] = views.coerceAtLeast(100L) }
    }

    suspend fun setBgmPath(path: String) {
        context.mrYouTubePrefs.edit { it[Keys.BGM_PATH] = path.trim() }
    }

    suspend fun setAdminBiometricEnabled(enabled: Boolean) {
        context.mrYouTubePrefs.edit { it[Keys.ADMIN_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setRandomAutoPilotConfig(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        ratio: String,
        quality: String,
    ) {
        context.mrYouTubePrefs.edit {
            it[Keys.RANDOM_AUTOPILOT_ENABLED] = enabled
            it[Keys.RANDOM_AUTOPILOT_HOUR] = hour.coerceIn(0, 23)
            it[Keys.RANDOM_AUTOPILOT_MINUTE] = minute.coerceIn(0, 59)
            it[Keys.RANDOM_PREFERRED_RATIO] = ratio
            it[Keys.RANDOM_PREFERRED_QUALITY] = quality
        }
    }

    suspend fun setRandomChannelKitSummary(summary: String) {
        context.mrYouTubePrefs.edit { it[Keys.RANDOM_CHANNEL_KIT_SUMMARY] = summary }
    }

    suspend fun setClipPreferences(channelUrl: String, approvalRequired: Boolean) {
        context.mrYouTubePrefs.edit {
            it[Keys.CLIP_CHANNEL_URL] = channelUrl.trim()
            it[Keys.AUTO_CLIP_APPROVAL] = approvalRequired
        }
    }

    suspend fun setAppThemeMode(mode: AppThemeMode) {
        context.mrYouTubePrefs.edit { it[Keys.APP_THEME_MODE] = mode.name }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.mrYouTubePrefs.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.mrYouTubePrefs.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }
}
