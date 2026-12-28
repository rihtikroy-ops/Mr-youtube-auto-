package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VideoRecordEntity::class,
        ModelAssetEntity::class,
        PipelineLogEntity::class,
        PipelineRunEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MrYouTubeDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
    abstract fun modelAssetDao(): ModelAssetDao
    abstract fun pipelineLogDao(): PipelineLogDao
    abstract fun pipelineRunDao(): PipelineRunDao

    companion object {
        @Volatile
        private var INSTANCE: MrYouTubeDatabase? = null

        fun getInstance(context: Context): MrYouTubeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MrYouTubeDatabase::class.java,
                    "mr_youtube_auto.db",
                ).build().also { INSTANCE = it }
            }
        }

        val defaultModelRegistry: List<ModelAssetEntity> = listOf(
            ModelAssetEntity(
                id = "qwen_2_5_3b_q4",
                name = "Qwen 2.5 3B Instruct (Q4_K_M)",
                category = "LLM Script & SEO",
                repoUrl = "https://github.com/ggerganov/llama.cpp",
                downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
                fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
                sizeBytes = 2_073_000_000L,
                ramFootprintMb = 2350,
                description = "Strict JSON scriptwriter for any chosen niche, Part 2 sequel logic, SEO titles & 6-8 image prompts.",
            ),
            ModelAssetEntity(
                id = "sd_1_5_q4",
                name = "Stable Diffusion 1.5 Quantized",
                category = "Local Image Gen",
                repoUrl = "https://github.com/leejet/stable-diffusion.cpp",
                downloadUrl = "https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF/resolve/main/stable-diffusion-v1-5-pruned-emaonly-Q4_0.gguf",
                fileName = "v1-5-pruned-emaonly-q4_0.gguf",
                sizeBytes = 1_650_000_000L,
                ramFootprintMb = 2600,
                description = "Generates 6-8 vertical 9:16 scene visuals in your chosen style plus 1 high-contrast thumbnail on-device.",
            ),
            ModelAssetEntity(
                id = "whisper_tiny",
                name = "Whisper.cpp Tiny (ggml-tiny.bin)",
                category = "Offline STT Captions",
                repoUrl = "https://github.com/ggerganov/whisper.cpp",
                downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin",
                fileName = "ggml-tiny.bin",
                sizeBytes = 77_700_000L,
                ramFootprintMb = 390,
                description = "Transcribes Piper WAV voiceover into frame-accurate .srt bold subtitles.",
            ),
            ModelAssetEntity(
                id = "piper_voice_onnx",
                name = "Piper TTS Lessac Medium (ONNX)",
                category = "Offline Voiceover",
                repoUrl = "https://github.com/rhasspy/piper",
                downloadUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx",
                fileName = "en_US-lessac-medium.onnx",
                sizeBytes = 63_200_000L,
                ramFootprintMb = 320,
                description = "Synthesizes crisp, natural narration audio offline into voiceover.wav.",
            ),
            ModelAssetEntity(
                id = "piper_voice_config",
                name = "Piper TTS Voice Config (JSON)",
                category = "Offline Voiceover",
                repoUrl = "https://github.com/rhasspy/piper",
                downloadUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx.json",
                fileName = "en_US-lessac-medium.onnx.json",
                sizeBytes = 4_900L,
                ramFootprintMb = 16,
                description = "Phoneme & pacing metadata paired with the Piper ONNX voice model.",
            ),
        )
    }
}
