package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PipelineStage(val order: Int, val label: String, val ramHintMb: Int) {
    IDLE(0, "Idle", 0),
    RESEARCH(1, "Research", 95),
    SCRIPT(2, "Script (Qwen 3B)", 2350),
    VOICE(3, "Voice (Piper)", 320),
    CAPTIONS(4, "Captions (Whisper)", 390),
    IMAGES(5, "Images (SD 1.5)", 2600),
    RENDER(6, "FFmpeg Render", 480),
    UPLOAD(7, "YouTube Upload", 120),
}

enum class ModelStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    VERIFYING,
    VERIFIED,
    FAILED,
}

enum class RunStatus {
    RUNNING,
    COMPLETED,
    FAILED,
    WAITING_FOR_BRIDGE,
}

@Entity(tableName = "video_records")
data class VideoRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: String,
    val title: String,
    val scriptSummary: String,
    val narrationScript: String,
    val description: String,
    val tags: String,
    val hashtags: String,
    val thumbnailPrompt: String,
    val scenePromptsJson: String,
    val views: Long = 0L,
    val likes: Long = 0L,
    val comments: Long = 0L,
    val isPartTwo: Boolean = false,
    val scheduledAtMillis: Long = 0L,
    val uploadedAtMillis: Long = System.currentTimeMillis(),
    val uploadStatus: String = "SCHEDULED",
    val localVideoPath: String = "",
    val localThumbnailPath: String = "",
    val engineSource: String = "TERMUX",
)

@Entity(tableName = "model_assets")
data class ModelAssetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val repoUrl: String,
    val downloadUrl: String,
    val fileName: String,
    val sizeBytes: Long,
    val downloadedBytes: Long = 0L,
    val sha256Expected: String = "",
    val status: String = ModelStatus.NOT_DOWNLOADED.name,
    val localPath: String = "",
    val ramFootprintMb: Int = 256,
    val description: String,
)

@Entity(tableName = "pipeline_logs")
data class PipelineLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runId: String,
    val stage: String,
    val level: String = "INFO",
    val message: String,
    val ramUsedMb: Int = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "pipeline_runs")
data class PipelineRunEntity(
    @PrimaryKey val id: String,
    val startedAtMillis: Long = System.currentTimeMillis(),
    val finishedAtMillis: Long? = null,
    val currentStage: String = PipelineStage.IDLE.name,
    val status: String = RunStatus.RUNNING.name,
    val errorMessage: String? = null,
    val selectedTitle: String = "",
    val isPartTwo: Boolean = false,
)
