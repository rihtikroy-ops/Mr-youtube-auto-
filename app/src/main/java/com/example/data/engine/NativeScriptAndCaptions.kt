package com.example.data.engine

import com.example.data.model.VideoScriptJson
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.roundToLong

data class WavInfo(
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val dataOffset: Long,
    val dataSize: Int,
    val durationSec: Double,
)

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

/**
 * Pure-Kotlin helpers for the 100% Termux-free inbuilt Shorts engine:
 * - Niche- & trend-aware script generation producing strictly validated [VideoScriptJson]
 * - Reliable WAV RIFF header parsing for exact TTS duration
 * - Duration-synced SRT caption chunking tailored for vertical Shorts
 */
object NativeScriptAndCaptions {

    fun buildNativeScript(
        niche: String,
        visualStyle: String,
        customInstructions: String,
        languageMode: String,
        trendingTitles: List<String>,
        lastVideoTitle: String,
        lastVideoViews: Long,
        partTwoThreshold: Long,
    ): VideoScriptJson {
        val cleanNiche = niche.trim().ifBlank { "Amazing Facts" }
        val cleanStyle = visualStyle.trim().ifBlank { "Cinematic Realistic" }
        val isPartTwo = lastVideoTitle.isNotBlank() && lastVideoViews >= partTwoThreshold
        val trendSeed = trendingTitles
            .map { it.replace(Regex("#\\w+"), "").replace(Regex("[|\\[\\]()]"), " ").trim() }
            .firstOrNull { it.length in 10..60 }
            ?.take(42)
            ?.trim()
            .orEmpty()

        val topicHook = when {
            isPartTwo -> lastVideoTitle.replace(Regex("Part\\s*2", RegexOption.IGNORE_CASE), "").trim().take(36)
            trendSeed.isNotBlank() -> trendSeed
            else -> "$cleanNiche Secret"
        }

        val isHindi = languageMode.equals("HINDI", ignoreCase = true)
        val isBilingual = languageMode.equals("BILINGUAL", ignoreCase = true)

        val titleRaw = when {
            isPartTwo && isHindi -> "$topicHook Part 2: Asli Raaz!"
            isPartTwo -> "$topicHook Part 2: The Truth!"
            isHindi -> "$topicHook: Ye Fact Hila Dega!"
            else -> "$topicHook — Mind-Blowing Truth"
        }
        val title = titleRaw.replace(Regex("\\s+"), " ").trim().take(68)

        val extraNote = customInstructions.trim().take(80).let {
            if (it.isBlank()) "" else " $it."
        }

        val narration = when {
            isHindi -> buildString {
                if (isPartTwo) append("Part 1 ko $lastVideoViews se zyada views mile, to yeh raha Part 2. ")
                append("Ruko! Kya aapne kabhi $topicHook ke baare me socha hai? ")
                append("$cleanNiche ki duniya me ek aisa raaz hai jo 99 percent log nahi jaante. ")
                append("Scientists aur experts ne jab ise depth me study kiya, to results bilkul shocking the. ")
                append("Pehli nazar me ye simple lagta hai, par asli twist iske peeche chhupa hai. ")
                append("Isiliye $cleanNiche aaj itna viral ho raha hai.$extraNote ")
                append("Aise aur shocking facts ke liye abhi subscribe karo, aur comment me batao — kya aapko ye pehle se pata tha?")
            }
            isBilingual -> buildString {
                if (isPartTwo) append("Since Part 1 crossed $lastVideoViews views, here is Part 2! ")
                append("Wait — kya aapko $topicHook ka real secret pata hai? ")
                append("In $cleanNiche, most people completely miss the biggest clue right in front of them. ")
                append("Jab experts ne ise closely observe kiya, tab ek unexpected twist samne aaya. ")
                append("That one detail explains why everyone is talking about this right now.$extraNote ")
                append("Subscribe for daily $cleanNiche Shorts and comment YES if you want Part 3!")
            }
            else -> buildString {
                if (isPartTwo) append("You crushed $lastVideoViews views on Part 1, so here is Part 2! ")
                append("Stop scrolling. Almost nobody knows the real story behind $topicHook. ")
                append("In $cleanNiche, one hidden detail changes everything we thought we knew. ")
                append("When researchers looked closer, they uncovered a pattern hiding in plain sight. ")
                append("At first glance it looks ordinary, yet the truth beneath the surface is extraordinary.$extraNote ")
                append("Subscribe for daily $cleanNiche Shorts, and tell me in the comments — should we drop Part 3?")
            }
        }.replace(Regex("\\s+"), " ").trim()

        val scenePrompts = listOf(
            "$cleanStyle vertical establishing shot introducing $topicHook, dramatic volumetric rim lighting, ultra crisp 9:16 composition",
            "$cleanStyle close-up glowing discovery scene connected to $cleanNiche, moody depth of field, cinematic contrast",
            "$cleanStyle atmospheric wide shot revealing hidden details of $topicHook, floating dust particles and bold light shafts",
            "$cleanStyle dynamic angle showing the turning point twist, rich neon highlights against deep shadows",
            "$cleanStyle macro high-detail visual emphasizing the shocking fact, vibrant color grading",
            "$cleanStyle epic finale silhouette framing the conclusion and subtle call to action, sleek modern aesthetic",
        )

        val nicheSlug = cleanNiche.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(3)
        val tags = (listOf("shorts", "viral", "facts", "trending") + nicheSlug)
            .distinct()
            .joinToString(", ")
        val hashtags = (listOf("#shorts", "#viral") + nicheSlug.take(2).map { "#$it" })
            .distinct()
            .joinToString(" ")

        val overlayText = when {
            isPartTwo -> "PART 2 REVEALED"
            isHindi -> "YE SACH THA?"
            else -> "THE REAL TRUTH"
        }

        val description = buildString {
            append(narration.take(240))
            if (trendSeed.isNotBlank()) {
                append("\n\nInspired by trending $cleanNiche conversations: $trendSeed.")
            }
            append("\nCreated automatically with Mr YouTube Auto (Inbuilt Android Engine).")
        }

        return VideoScriptJson(
            niche = cleanNiche,
            title = title,
            description = description,
            tags = tags,
            hashtags = hashtags,
            narrationScript = narration,
            scenePrompts = scenePrompts,
            thumbnailPrompt = "$cleanStyle high-contrast YouTube thumbnail for $topicHook, bold focal subject, glowing rim light",
            thumbnailOverlayText = overlayText,
            isPartTwo = isPartTwo,
        )
    }

    fun buildSubtitleCues(narration: String, durationMs: Long, wordsPerCue: Int = 5): List<SubtitleCue> {
        val words = narration.replace(Regex("\\s+"), " ").trim().split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val safeDuration = durationMs.coerceAtLeast(3_000L)
        val chunks = words.chunked(wordsPerCue.coerceIn(3, 7))
        val totalChars = chunks.sumOf { it.joinToString(" ").length.coerceAtLeast(1) }.toDouble()
        val cues = mutableListOf<SubtitleCue>()
        var cursor = 0L
        chunks.forEachIndexed { idx, chunk ->
            val text = chunk.joinToString(" ")
            val slice = if (idx == chunks.lastIndex) {
                (safeDuration - cursor).coerceAtLeast(400L)
            } else {
                ((text.length / totalChars) * safeDuration).roundToLong().coerceAtLeast(450L)
            }
            val end = (cursor + slice).coerceAtMost(safeDuration)
            cues += SubtitleCue(index = idx + 1, startMs = cursor, endMs = end.coerceAtLeast(cursor + 200L), text = text)
            cursor = end
        }
        return cues
    }

    fun formatSrt(cues: List<SubtitleCue>): String = buildString {
        cues.forEach { cue ->
            append(cue.index).append('\n')
            append(formatSrtTimestamp(cue.startMs)).append(" --> ").append(formatSrtTimestamp(cue.endMs)).append('\n')
            append(cue.text).append("\n\n")
        }
    }

    fun formatSrtTimestamp(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val minutes = (clamped % 3_600_000L) / 60_000L
        val seconds = (clamped % 60_000L) / 1000L
        val millis = clamped % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun readWavInfo(file: File): WavInfo? = runCatching {
        if (!file.exists() || file.length() < 44L) return null
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(12)
            raf.readFully(header)
            if (String(header, 0, 4) != "RIFF" || String(header, 8, 4) != "WAVE") return null
            var sampleRate = 22050
            var channels = 1
            var bitsPerSample = 16
            var dataOffset = -1L
            var dataSize = 0
            val chunkHeader = ByteArray(8)
            while (raf.filePointer + 8L <= raf.length()) {
                raf.readFully(chunkHeader)
                val id = String(chunkHeader, 0, 4)
                val size = ByteBuffer.wrap(chunkHeader, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                if (size < 0) break
                if (id == "fmt " && size >= 16) {
                    val fmt = ByteArray(size)
                    raf.readFully(fmt)
                    val bb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)
                    bb.short // audioFormat
                    channels = bb.short.toInt().coerceAtLeast(1)
                    sampleRate = bb.int.coerceAtLeast(8000)
                    bb.int // byteRate
                    bb.short // blockAlign
                    bitsPerSample = bb.short.toInt().coerceAtLeast(8)
                } else if (id == "data") {
                    dataOffset = raf.filePointer
                    dataSize = size.coerceAtMost((raf.length() - dataOffset).toInt())
                    break
                } else {
                    val next = raf.filePointer + size + (size % 2)
                    if (next > raf.length()) break
                    raf.seek(next)
                }
            }
            if (dataOffset < 0 || dataSize <= 0) return null
            val bytesPerSec = sampleRate * channels * (bitsPerSample / 8)
            val durationSec = if (bytesPerSec > 0) dataSize.toDouble() / bytesPerSec.toDouble() else 0.0
            WavInfo(
                sampleRate = sampleRate,
                channels = channels,
                bitsPerSample = bitsPerSample,
                dataOffset = dataOffset,
                dataSize = dataSize,
                durationSec = durationSec,
            )
        }
    }.getOrNull()

    fun writeSilentWav(dest: File, durationSec: Double = 14.0, sampleRate: Int = 22050) {
        val channels = 1
        val bitsPerSample = 16
        val totalSamples = (sampleRate * durationSec).toInt().coerceAtLeast(sampleRate)
        val dataSize = totalSamples * channels * (bitsPerSample / 8)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1.toShort()) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * channels * (bitsPerSample / 8))
            putShort((channels * (bitsPerSample / 8)).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray())
            putInt(dataSize)
        }.array()
        dest.parentFile?.mkdirs()
        dest.outputStream().use { out ->
            out.write(header)
            val zeros = ByteArray(4096)
            var remaining = dataSize
            while (remaining > 0) {
                val n = minOf(remaining, zeros.size)
                out.write(zeros, 0, n)
                remaining -= n
            }
        }
    }
}
