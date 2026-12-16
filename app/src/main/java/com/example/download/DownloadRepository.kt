package com.example.download

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }

data class DownloadItem(
    val id: String,
    val title: String,
    val url: String,
    val quality: String,
    val filePath: String,
    val downloadedBytes: Long = 0,
    val totalBytes: Long = -1,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val error: String? = null
) {
    val progress: Float get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    val localUri: Uri get() = Uri.fromFile(File(filePath))
}

/**
 * Local, resumable downloader for direct MP4 files. HLS/DASH manifests require Media3
 * DownloadManager and are deliberately rejected rather than saving an unusable manifest.
 */
class DownloadRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("movieghor_downloads", Context.MODE_PRIVATE)
    private val directory = File(appContext.getExternalFilesDir(null), "downloads").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val jobs = mutableMapOf<String, Job>()
    private val lock = Any()
    private val _items = MutableStateFlow(loadItems())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    private fun loadItems(): List<DownloadItem> {
        return prefs.getStringSet("ids", emptySet()).orEmpty().mapNotNull { id ->
            val raw = prefs.getString("item_$id", null) ?: return@mapNotNull null
            runCatching {
                val p = raw.split("\n", limit = 8)
                DownloadItem(p[0], p[1], p[2], p[3], p[4], p[5].toLong(), p[6].toLong(),
                    DownloadStatus.valueOf(p[7]))
            }.getOrNull()
        }.map { item ->
            if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED)
                item.copy(status = DownloadStatus.PAUSED) else item
        }
    }

    private fun persist(items: List<DownloadItem>) {
        prefs.edit().putStringSet("ids", items.map { it.id }.toSet()).apply()
        items.forEach { item ->
            prefs.edit().putString("item_${item.id}", listOf(item.id,item.title,item.url,item.quality,
                item.filePath,item.downloadedBytes.toString(),item.totalBytes.toString(),item.status.name)
                .joinToString("\n")).apply()
        }
    }

    private fun update(id: String, transform: (DownloadItem) -> DownloadItem) {
        synchronized(lock) {
            val updated = _items.value.map { if (it.id == id) transform(it) else it }
            _items.value = updated
            persist(updated)
        }
    }

    fun enqueue(id: String, title: String, url: String, quality: String, headers: Map<String,String> = emptyMap()) {
        require(url.startsWith("https://") || url.startsWith("http://")) { "Invalid download URL" }
        require(!url.substringBefore('?').endsWith(".m3u8", true) && !url.substringBefore('?').endsWith(".mpd", true)) {
            "HLS/DASH download support is not enabled for this source yet."
        }
        val file = File(directory, "${id.hashCode().toUInt()}.mp4")
        val item = DownloadItem(id, title, url, quality, file.absolutePath)
        synchronized(lock) {
            val list = _items.value.filterNot { it.id == id } + item
            _items.value = list
            persist(list)
        }
        resume(id, headers)
    }

    fun resume(id: String, headers: Map<String,String> = emptyMap()) {
        val item = _items.value.firstOrNull { it.id == id } ?: return
        if (item.status == DownloadStatus.COMPLETED) return
        jobs[id]?.cancel()
        update(id) { it.copy(status = DownloadStatus.QUEUED, error = null) }
        jobs[id] = scope.launch {
            try {
                val file = File(item.filePath)
                file.parentFile?.mkdirs()
                val offset = if (file.exists()) file.length() else 0L
                val builder = Request.Builder().url(item.url).header("Accept-Encoding", "identity")
                if (offset > 0) builder.header("Range", "bytes=$offset-")
                headers.forEach { (key,value) -> builder.header(key,value) }
                client.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) error("HTTP ${response.code}")
                    if (offset > 0 && response.code != 206) {
                        file.delete()
                    }
                    val append = offset > 0 && response.code == 206
                    val start = if (append) offset else 0L
                    val body = response.body ?: error("Empty response")
                    val length = body.contentLength()
                    val total = if (length >= 0) start + length else -1L
                    update(id) { it.copy(status = DownloadStatus.DOWNLOADING, downloadedBytes = start, totalBytes = total) }
                    RandomAccessFile(file, "rw").use { out ->
                        out.seek(start)
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                out.write(buffer, 0, read)
                                update(id) { it.copy(downloadedBytes = out.filePointer, totalBytes = total) }
                            }
                        }
                    }
                }
                update(id) { it.copy(status = DownloadStatus.COMPLETED, downloadedBytes = File(it.filePath).length()) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                update(id) { it.copy(status = DownloadStatus.PAUSED, downloadedBytes = File(it.filePath).takeIf(File::exists)?.length() ?: 0L) }
                throw e
            } catch (e: Exception) {
                update(id) { it.copy(status = DownloadStatus.FAILED, error = e.message ?: "Download failed") }
            }
        }
    }

    fun pause(id: String) { jobs[id]?.cancel() }
    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        val item = _items.value.firstOrNull { it.id == id } ?: return
        File(item.filePath).delete()
        synchronized(lock) {
            val list = _items.value.filterNot { it.id == id }
            _items.value = list
            prefs.edit().remove("item_$id").putStringSet("ids", list.map { it.id }.toSet()).apply()
        }
    }
    fun delete(id: String) = cancel(id)
    fun close() { scope.coroutineContext[kotlinx.coroutines.Job]?.cancel() }
}
