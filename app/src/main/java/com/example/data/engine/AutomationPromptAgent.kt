package com.example.data.engine

import com.example.data.preferences.AutomationSettings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AutomationCampaignPlan(
    val masterPrompt: String,
    val niche: String,
    val visualStyle: String,
    val accentHex: String,
    val languageMode: String,
    val uploadHour: Int,
    val uploadMinute: Int,
    val campaignDays: Int,
    val startDateMillis: Long,
    val researchQuery: String,
    val customInstructions: String,
    val summary: String,
)

/**
 * Natural-language 1-Prompt AI Agent:
 * Turns a single English, Hindi, or Hinglish prompt describing what to automate for the whole month
 * into a complete channel blueprint (Niche, Visual Style, Accent, Language, Upload Time, Start Date,
 * Campaign Duration Days, Trending Research Query, and Creator Instructions).
 */
object AutomationPromptAgent {

    private val DEVANAGARI_REGEX = Regex("[\\u0900-\\u097F]")
    private val DAYS_REGEX = Regex("(\\d{1,3})\\s*(?:days?|din|dino|d)\\b", RegexOption.IGNORE_CASE)
    private val WEEKS_REGEX = Regex("(\\d{1,2})\\s*(?:weeks?|hafte)\\b", RegexOption.IGNORE_CASE)
    private val MONTHS_REGEX = Regex("(\\d{1,2})\\s*(?:months?|mahine|month)\\b", RegexOption.IGNORE_CASE)

    // Matches: "9:30 pm", "21:15", "9 pm", "raat 9 baje", "subah 7:30 baje", "sham 6 baje"
    private val TIME_COLON_REGEX = Regex("(?:\\b|at\\s+)(\\d{1,2}):(\\d{2})\\s*(am|pm|baje)?\\b", RegexOption.IGNORE_CASE)
    private val TIME_AMPM_REGEX = Regex("\\b(\\d{1,2})\\s*(am|pm)\\b", RegexOption.IGNORE_CASE)
    private val TIME_HINDI_REGEX = Regex("(?:(subah|morning|raat|night|sham|evening|dopahar|afternoon)\\s+)?(\\d{1,2})(?::(\\d{2}))?\\s*baje\\b", RegexOption.IGNORE_CASE)

    fun parseCampaignPrompt(
        prompt: String,
        fallback: AutomationSettings = AutomationSettings(),
        nowMillis: Long = System.currentTimeMillis(),
    ): AutomationCampaignPlan {
        val clean = prompt.trim()
        val lower = clean.lowercase(Locale.US)

        val (niche, visualStyle, accentHex) = detectNicheAndStyle(lower, fallback)
        val languageMode = detectLanguage(clean, lower, fallback.languageMode)
        val (hour, minute) = detectUploadTime(lower, fallback.preferredUploadHour, fallback.preferredUploadMinute)
        val campaignDays = detectCampaignDays(lower, fallback.campaignDays)
        val startDateMillis = detectStartDateMillis(lower, fallback.campaignStartDateMillis, nowMillis)

        val queryTag = if (languageMode == "HINDI" || languageMode == "BILINGUAL") "hindi shorts viral" else "youtube shorts viral"
        val researchQuery = "$niche $queryTag"

        val customInstructions = buildString {
            append("Campaign brief: ").append(clean.take(280)).append(". ")
            append("Design a high-retention 2-second viral hook, dramatic thumbnail composition, SEO-rich tags, hashtags, and punchy captions.")
        }

        val daysLabel = if (campaignDays == 0) "Continuous" else "$campaignDays days"
        val startLabel = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(startDateMillis))
        val summary = "$niche • $visualStyle • $languageMode • %02d:%02d • $daysLabel (from $startLabel)"
            .format(hour, minute)

        return AutomationCampaignPlan(
            masterPrompt = clean,
            niche = niche,
            visualStyle = visualStyle,
            accentHex = accentHex,
            languageMode = languageMode,
            uploadHour = hour,
            uploadMinute = minute,
            campaignDays = campaignDays,
            startDateMillis = startDateMillis,
            researchQuery = researchQuery,
            customInstructions = customInstructions,
            summary = summary,
        )
    }

    private fun hasAnyKeyword(lower: String, vararg words: String): Boolean {
        return words.any { kw ->
            if (' ' in kw) {
                kw in lower
            } else {
                Regex("\\b${Regex.escape(kw)}\\w*\\b").containsMatchIn(lower)
            }
        }
    }

    private fun detectNicheAndStyle(
        lower: String,
        fallback: AutomationSettings,
    ): Triple<String, String, String> {
        val nicheMatch = when {
            hasAnyKeyword(lower, "horror", "bhoot", "ghost", "scary", "haunted", "dark mystery", "darawni", "creepy") ->
                Triple("Horror & Scary Mysteries", "Dark Moody", "#FF2E63")
            hasAnyKeyword(lower, "space", "cosmos", "nasa", "planet", "universe", "galaxy", "science", "black hole", "antariksh") ->
                Triple("Space & Science", "Cinematic Realistic", "#00F5FF")
            hasAnyKeyword(lower, "ai", "artificial intelligence", "tech", "gadget", "future", "coding", "robot", "software") ->
                Triple("AI & Future Tech", "Cyberpunk Neon", "#00F5FF")
            hasAnyKeyword(lower, "finance", "money", "paisa", "rich", "invest", "stock", "crypto", "business") ->
                Triple("Finance & Wealth", "3D Futuristic", "#10B981")
            hasAnyKeyword(lower, "history", "empire", "ancient", "war", "king", "itihas", "mahabharat", "ramayan") ->
                Triple("History & Untold Stories", "Documentary Vintage", "#F59E0B")
            hasAnyKeyword(lower, "psychology", "mind", "habit", "human", "manipulation", "brain") ->
                Triple("Psychology & Mind Facts", "Cinematic Realistic", "#8B5CF6")
            hasAnyKeyword(lower, "motivation", "success", "discipline", "gym", "fitness", "workout") ->
                Triple("Motivation & Fitness", "Cinematic Realistic", "#FF6B35")
            hasAnyKeyword(lower, "gaming", "minecraft", "bgmi", "gta", "valorant", "free fire") ->
                Triple("Gaming & Esports", "Cyberpunk Neon", "#A855F7")
            hasAnyKeyword(lower, "anime", "manga", "sakura", "samurai") ->
                Triple("Anime Stories & Lore", "Anime Dramatic", "#FF2E63")
            hasAnyKeyword(lower, "fact", "rochak", "tathya", "mystery", "rahasya", "unknown") ->
                Triple("Viral Facts & Mysteries", "Cinematic Realistic", "#00F5FF")
            else -> Triple(
                fallback.contentNiche.ifBlank { "Viral Facts & Mysteries" },
                fallback.visualStyle.ifBlank { "Cinematic Realistic" },
                fallback.thumbnailAccentHex.ifBlank { "#00F5FF" },
            )
        }

        val styleOverride = when {
            hasAnyKeyword(lower, "anime") -> "Anime Dramatic"
            hasAnyKeyword(lower, "cyberpunk") -> "Cyberpunk Neon"
            hasAnyKeyword(lower, "3d") -> "3D Futuristic"
            hasAnyKeyword(lower, "vintage", "documentary") -> "Documentary Vintage"
            hasAnyKeyword(lower, "dark", "moody") -> "Dark Moody"
            hasAnyKeyword(lower, "neon") -> "Cyberpunk Neon"
            hasAnyKeyword(lower, "realistic", "cinematic") -> "Cinematic Realistic"
            else -> nicheMatch.second
        }

        return Triple(nicheMatch.first, styleOverride, nicheMatch.third)
    }

    private fun detectLanguage(raw: String, lower: String, currentLang: String): String = when {
        "bilingual" in lower || "hinglish" in lower -> "BILINGUAL"
        DEVANAGARI_REGEX.containsMatchIn(raw) || "hindi" in lower || "kahaani" in lower || "baje" in lower || "rahasya" in lower || "bhoot" in lower -> "HINDI"
        "english" in lower -> "ENGLISH"
        else -> currentLang.ifBlank { "ENGLISH" }
    }

    private fun detectUploadTime(lower: String, defaultHour: Int, defaultMin: Int): Pair<Int, Int> {
        TIME_HINDI_REGEX.find(lower)?.let { m ->
            val period = m.groupValues[1].lowercase(Locale.US)
            var h = m.groupValues[2].toIntOrNull() ?: defaultHour
            val min = m.groupValues[3].toIntOrNull()?.coerceIn(0, 59) ?: 0
            if (period in listOf("raat", "night", "sham", "evening", "dopahar", "afternoon") && h in 1..11) {
                h += 12
            } else if (period in listOf("subah", "morning") && h == 12) {
                h = 0
            }
            return h.coerceIn(0, 23) to min
        }
        TIME_COLON_REGEX.find(lower)?.let { m ->
            var h = m.groupValues[1].toIntOrNull() ?: defaultHour
            val min = m.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: defaultMin
            val suffix = m.groupValues[3].lowercase(Locale.US)
            if (suffix == "pm" && h in 1..11) h += 12
            if (suffix == "am" && h == 12) h = 0
            return h.coerceIn(0, 23) to min
        }
        TIME_AMPM_REGEX.find(lower)?.let { m ->
            var h = m.groupValues[1].toIntOrNull() ?: defaultHour
            val ap = m.groupValues[2].lowercase(Locale.US)
            if (ap == "pm" && h in 1..11) h += 12
            if (ap == "am" && h == 12) h = 0
            return h.coerceIn(0, 23) to 0
        }
        return defaultHour to defaultMin
    }

    private fun detectCampaignDays(lower: String, defaultDays: Int): Int {
        if ("unlimited" in lower || "forever" in lower || "hamesha" in lower) return 0
        DAYS_REGEX.find(lower)?.let { m ->
            return (m.groupValues[1].toIntOrNull() ?: defaultDays).coerceIn(1, 365)
        }
        WEEKS_REGEX.find(lower)?.let { m ->
            return ((m.groupValues[1].toIntOrNull() ?: 1) * 7).coerceIn(1, 365)
        }
        MONTHS_REGEX.find(lower)?.let { m ->
            return ((m.groupValues[1].toIntOrNull() ?: 1) * 30).coerceIn(1, 365)
        }
        if ("pure month" in lower || "pura month" in lower || "poore mahine" in lower || "whole month" in lower) {
            return 30
        }
        return defaultDays
    }

    private fun detectStartDateMillis(lower: String, defaultStartMillis: Long, nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when {
            "tomorrow" in lower || "kal se" in lower -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.timeInMillis
            }
            "today" in lower || "aaj se" in lower || "abhi" in lower -> cal.timeInMillis
            defaultStartMillis > 0L -> defaultStartMillis
            else -> cal.timeInMillis
        }
    }
}
