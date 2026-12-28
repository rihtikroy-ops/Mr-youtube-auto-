package com.example.data.network

import android.content.Context
import android.os.StatFs
import com.example.data.local.ModelAssetEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class ModelDownloader(
    private val context: Context,
    private val httpClient: OkHttpClient,
) {
    private val cancelFlags = ConcurrentHashMap<String, AtomicBoolean>()

    val modelsDir: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "models").apply {
            if (!exists()) mkdirs()
        }

    fun availableStorageBytes(): Long {
        val stat = StatFs(modelsDir.absolutePath)
        return stat.availableBlocksLong * stat.blockSizeLong
    }

    fun totalStorageBytes(): Long {
        val stat = StatFs(modelsDir.absolutePath)
        return stat.blockCountLong * stat.blockSizeLong
    }

    fun formatBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) String.format("%.2f GB", gb)
        else String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun cancelDownload(modelId: String) {
        cancelFlags[modelId]?.set(true)
    }

    suspend fun downloadModel(
        model: ModelAssetEntity,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onVerifying: suspend () -> Unit = {},
    ): Result<File> = withContext(Dispatchers.IO) {
        val flag = AtomicBoolean(false)
        cancelFlags[model.id] = flag
        try {
            runCatching {
                val avail = availableStorageBytes()
                require(avail > model.sizeBytes + 250_000_000L) {
                    "Low storage: need ${formatBytes(model.sizeBytes)} + 250 MB buffer, only ${formatBytes(avail)} free."
                }
                val dest = File(modelsDir, model.fileName)
                val part = File(modelsDir, "${model.fileName}.part")
                val existingBytes = if (part.exists()) part.length() else 0L

                val requestBuilder = Request.Builder().url(model.downloadUrl)
                if (existingBytes > 0L) {
                    requestBuilder.header("Range", "bytes=$existingBytes-")
                }

                httpClient.newCall(requestBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) {
                        error("Download failed with HTTP ${resp.code} for ${model.fileName}")
                    }
                    val body = resp.body ?: error("Empty response body.")
                    val append = resp.code == 206 && existingBytes > 0L
                    val totalExpected = if (append) existingBytes + body.contentLength()
                    else if (body.contentLength() > 0L) body.contentLength()
                    else model.sizeBytes

                    var downloaded = if (append) existingBytes else 0L
                    var lastEmit = 0L
                    body.byteStream().use { input ->
                        val raf = if (append) RandomAccessFile(part, "rw").apply { seek(existingBytes) } else null
                        val fos = if (!append) FileOutputStream(part, false) else null
                        try {
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                if (flag.get()) {
                                    error("Download cancelled by user.")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                if (raf != null) raf.write(buffer, 0, read) else fos?.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit > 250L) {
                                    lastEmit = now
                                    onProgress(downloaded, totalExpected)
                                }
                            }
                        } finally {
                            raf?.close()
                            fos?.close()
                        }
                    }
                    onProgress(downloaded, totalExpected)
                }

                onVerifying()
                if (part.exists()) {
                    if (dest.exists()) dest.delete()
                    check(part.renameTo(dest)) { "Could not finalize downloaded file ${dest.name}" }
                }
                if (model.sha256Expected.isNotBlank()) {
                    val actual = computeSha256(dest)
                    require(actual.equals(model.sha256Expected, ignoreCase = true)) {
                        "SHA-256 verification failed for ${model.fileName}"
                    }
                }
                dest
            }
        } finally {
            cancelFlags.remove(model.id)
        }
    }

    fun deleteModelFile(model: ModelAssetEntity) {
        File(modelsDir, model.fileName).delete()
        File(modelsDir, "${model.fileName}.part").delete()
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
