package com.polishboard.ime.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed class DownloadState {
    data class Progress(val bytesDownloaded: Long, val totalBytes: Long, val percent: Int) : DownloadState()
    data class Completed(val file: File) : DownloadState()
    data class Error(val message: String) : DownloadState()
}

class ModelDownloadManager(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var cancelled = false

    fun cancel() {
        cancelled = true
    }

    fun downloadModel(spec: AiModelSpec): Flow<DownloadState> = flow {
        cancelled = false
        val targetFile = ModelCatalog.getModelFile(context, spec)
        val partFile = File(targetFile.parentFile, "${spec.fileName}.part")

        if (ModelCatalog.isModelDownloaded(context, spec)) {
            emit(DownloadState.Completed(targetFile))
            return@flow
        }

        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val requestBuilder = Request.Builder().url(spec.downloadUrl)
        if (existingBytes > 0L) {
            requestBuilder.addHeader("Range", "bytes=$existingBytes-")
        }

        try {
            val response = client.newCall(requestBuilder.build()).execute()
            if (!response.isSuccessful && response.code != 206) {
                emit(DownloadState.Error("HTTP ${response.code}: ${response.message}"))
                return@flow
            }

            val body = response.body ?: run {
                emit(DownloadState.Error("Empty response body"))
                return@flow
            }

            val isAppend = response.code == 206 && existingBytes > 0L
            val contentLength = body.contentLength()
            val totalBytes = if (contentLength > 0) {
                if (isAppend) existingBytes + contentLength else contentLength
            } else {
                spec.approximateSizeMb.toLong() * 1024L * 1024L
            }

            var downloaded = if (isAppend) existingBytes else 0L
            val buffer = ByteArray(64 * 1024)

            body.byteStream().use { input ->
                FileOutputStream(partFile, isAppend).use { output ->
                    var lastPercent = -1
                    while (true) {
                        if (cancelled) {
                            emit(DownloadState.Error("Download cancelled"))
                            return@flow
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                        if (pct != lastPercent) {
                            lastPercent = pct
                            emit(DownloadState.Progress(downloaded, totalBytes, pct))
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                emit(DownloadState.Error("Failed to finalize model file"))
                return@flow
            }
            emit(DownloadState.Completed(targetFile))
        } catch (e: Exception) {
            emit(DownloadState.Error(e.localizedMessage ?: "Download failed"))
        }
    }.flowOn(Dispatchers.IO)
}
