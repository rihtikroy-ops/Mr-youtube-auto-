package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class VideoScriptJson(
    val niche: String = "General",
    val title: String,
    val description: String,
    val tags: String,
    val hashtags: String,
    @Json(name = "narration_script") val narrationScript: String,
    @Json(name = "scene_prompts") val scenePrompts: List<String>,
    @Json(name = "thumbnail_prompt") val thumbnailPrompt: String,
    @Json(name = "thumbnail_overlay_text") val thumbnailOverlayText: String = "MUST WATCH",
    @Json(name = "is_part_two") val isPartTwo: Boolean = false,
)

data class NichePreset(
    val name: String,
    val defaultStyle: String,
    val sampleQuery: String,
    val accentHex: String,
    val description: String,
)

object NichePresets {
    val all: List<NichePreset> = listOf(
        NichePreset("Science & Space", "3D Render", "space facts universe shorts", "#00F5FF", "Black holes, planets, physics mysteries & future tech"),
        NichePreset("Tech & AI News", "Futuristic Neon", "latest technology ai shorts", "#A855F7", "Breakthrough gadgets, coding tips & AI explainers"),
        NichePreset("Motivation", "Cinematic Realistic", "daily motivation mindset shorts", "#FFC857", "Stoic lessons, discipline habits & success stories"),
        NichePreset("History Mysteries", "Vintage Documentary", "history mystery facts shorts", "#FF8A3D", "Unsolved events, ancient empires & untold stories"),
        NichePreset("Finance & Money", "Minimal Motion", "personal finance money tips shorts", "#00FFA3", "Investing basics, wealth psychology & saving hacks"),
        NichePreset("Fitness & Health", "Dynamic Athletic", "fitness workout tips shorts", "#38BDF8", "Science-backed workouts, nutrition & posture tips"),
        NichePreset("Gaming Lore", "Anime / Illustrated", "gaming facts lore shorts", "#FF2A6D", "Easter eggs, speedrun records & game universes"),
        NichePreset("Horror Stories", "Dark Moody", "scary story short animation", "#FF2A6D", "Supernatural tales, mysteries & suspense narration"),
        NichePreset("Custom", "Cinematic Realistic", "", "#00F5FF", "Define your own exact topic, audience, and tone"),
    )

    val visualStyles: List<String> = listOf(
        "Cinematic Realistic",
        "3D Render",
        "Anime / Illustrated",
        "Futuristic Neon",
        "Vintage Documentary",
        "Minimal Motion",
        "Dark Moody",
        "Dynamic Athletic",
    )
}

object VideoScriptValidator {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(VideoScriptJson::class.java)

    fun parseAndValidate(rawJson: String): Result<VideoScriptJson> = runCatching {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parsed = adapter.fromJson(cleaned)
            ?: error("JSON could not be mapped to VideoScriptJson schema.")
        require(parsed.title.isNotBlank() && parsed.title.length <= 70) {
            "Title must be non-empty and under 70 characters (got ${parsed.title.length})."
        }
        require(!parsed.tags.contains("#")) {
            "Tags must be comma-separated without hashtags."
        }
        require(parsed.scenePrompts.size in 6..8) {
            "scene_prompts must contain 6 to 8 detailed prompts (got ${parsed.scenePrompts.size})."
        }
        require(parsed.narrationScript.isNotBlank()) {
            "narration_script cannot be empty."
        }
        parsed
    }

    fun toPrettyJson(script: VideoScriptJson): String = adapter.indent("  ").toJson(script)

    fun sampleSchemaTemplate(
        niche: String = "Science & Space",
        visualStyle: String = "3D Render",
    ): VideoScriptJson {
        val cleanNiche = niche.trim().ifBlank { "Science & Space" }
        val tagSlug = cleanNiche.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
        val hashSlug = cleanNiche.replace(Regex("[^A-Za-z0-9]"), "")
        return VideoScriptJson(
            niche = cleanNiche,
            title = "Why One Spoon of Neutron Star Weighs Billions of Tons",
            description = "Quick daily $cleanNiche breakdown generated locally on-device. Subscribe for a new Short every day!",
            tags = "$tagSlug,educational shorts,viral facts,daily shorts,quick explainer",
            hashtags = "#${hashSlug.ifBlank { "Shorts" }} #Shorts #DidYouKnow #DailyFacts",
            narrationScript = "Imagine scooping a single teaspoon of material from the core of a dead star... It looks tiny, right? On Earth, that single spoon would weigh nearly six billion tons — heavier than an entire mountain range. That is the sheer gravity of a neutron star collapsing atoms together.",
            scenePrompts = listOf(
                "$visualStyle vertical 9:16 shot of a glowing neutron star spinning rapidly in deep space, volumetric light beams",
                "$visualStyle macro visualization of a metallic teaspoon glowing under immense gravitational distortion, 9:16",
                "$visualStyle dramatic scale comparison of a massive mountain range suspended inside an energy grid, 9:16",
                "$visualStyle close-up of atomic particles compressing into dense glowing plasma spheres, cinematic lighting",
                "$visualStyle futuristic observatory lens tracking a bright pulsar jet cutting through a nebula, 9:16",
                "$visualStyle clean minimal finale frame showing Earth bathed in distant blue starlight, ultra sharp",
            ),
            thumbnailPrompt = "high contrast $visualStyle YouTube thumbnail representing $cleanNiche, glowing focal point, clean composition",
            thumbnailOverlayText = "6 BILLION TONS?!",
            isPartTwo = false,
        )
    }
}
