package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("SELECT * FROM video_records ORDER BY uploadedAtMillis DESC")
    fun observeAllVideos(): Flow<List<VideoRecordEntity>>

    @Query("SELECT * FROM video_records ORDER BY uploadedAtMillis DESC LIMIT 1")
    suspend fun getLatestVideo(): VideoRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: VideoRecordEntity): Long

    @Query("UPDATE video_records SET views = :views, likes = :likes, comments = :comments WHERE videoId = :videoId")
    suspend fun updateMetrics(videoId: String, views: Long, likes: Long, comments: Long)

    @Query("DELETE FROM video_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ModelAssetDao {
    @Query("SELECT * FROM model_assets ORDER BY ramFootprintMb DESC")
    fun observeAllModels(): Flow<List<ModelAssetEntity>>

    @Query("SELECT * FROM model_assets WHERE id = :id LIMIT 1")
    suspend fun getModelById(id: String): ModelAssetEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(models: List<ModelAssetEntity>)

    @Update
    suspend fun updateModel(model: ModelAssetEntity)

    @Query("UPDATE model_assets SET downloadedBytes = :downloaded, status = :status, localPath = :localPath WHERE id = :id")
    suspend fun updateDownloadState(id: String, downloaded: Long, status: String, localPath: String)
}

@Dao
interface PipelineLogDao {
    @Query("SELECT * FROM pipeline_logs ORDER BY timestampMillis DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<PipelineLogEntity>>

    @Insert
    suspend fun insertLog(log: PipelineLogEntity)

    @Query("DELETE FROM pipeline_logs")
    suspend fun clearLogs()
}

@Dao
interface PipelineRunDao {
    @Query("SELECT * FROM pipeline_runs ORDER BY startedAtMillis DESC LIMIT 20")
    fun observeRecentRuns(): Flow<List<PipelineRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRun(run: PipelineRunEntity)
}

@Dao
interface ClipQueueDao {
    @Query("SELECT * FROM clip_queue ORDER BY createdAtMillis DESC")
    fun observeAllClips(): Flow<List<ClipQueueEntity>>

    @Query("SELECT * FROM clip_queue WHERE status = 'SCHEDULED' AND scheduledAtMillis > 0 AND scheduledAtMillis <= :nowMillis ORDER BY scheduledAtMillis ASC")
    suspend fun getDueScheduledClips(nowMillis: Long): List<ClipQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClip(clip: ClipQueueEntity): Long

    @Query("DELETE FROM clip_queue WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis ASC")
    fun observeAllMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}
