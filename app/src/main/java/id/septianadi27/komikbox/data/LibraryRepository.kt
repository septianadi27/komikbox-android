package id.septianadi27.komikbox.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class ContinueItem(
    val mangaId: String, val title: String, val coverUrl: String?, val chapterId: String,
    val chapterNumber: Double, val pageIndex: Int, val pageCount: Int
)

class LibraryRepository(context: Context, private val settings: SettingsStore) {
    private val dao = AppDatabase.get(context).dao()
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val downloadMutex = Mutex()
    private val running = mutableSetOf<String>()
    private val cancelled = mutableSetOf<String>()

    val bookmarks: Flow<List<BookmarkEntity>> = dao.bookmarks()
    val progress: Flow<List<ProgressEntity>> = dao.progress()
    val downloads: Flow<List<DownloadEntity>> = dao.downloads()
    val searches: Flow<List<SearchEntity>> = dao.searches()

    private val _activeDownloads = MutableStateFlow<Map<String, Float>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, Float>> = _activeDownloads

    suspend fun bookmark(id: String) = dao.bookmark(id)

    suspend fun upsertBookmark(
        mangaId: String, title: String, coverUrl: String?, latest: Double?,
        latestChapterId: String?, status: ReadingStatus, totalChapters: Int?
    ) {
        val existing = dao.bookmark(mangaId)
        val now = System.currentTimeMillis()
        if (existing != null) {
            dao.putBookmark(
                existing.copy(
                    title = title, coverUrl = coverUrl, statusRaw = status.raw,
                    latestChapterNumber = latest ?: existing.latestChapterNumber,
                    latestChapterId = latestChapterId ?: existing.latestChapterId,
                    totalChapters = totalChapters ?: existing.totalChapters,
                    updatedAt = now
                )
            )
        } else {
            dao.putBookmark(
                BookmarkEntity(
                    mangaId = mangaId, title = title, coverUrl = coverUrl, statusRaw = status.raw,
                    latestChapterNumber = latest, latestChapterId = latestChapterId,
                    seenChapterNumber = latest, totalChapters = totalChapters,
                    addedAt = now, updatedAt = now
                )
            )
        }
    }

    suspend fun setStatus(mangaId: String, status: ReadingStatus) {
        dao.bookmark(mangaId)?.let { dao.putBookmark(it.copy(statusRaw = status.raw, updatedAt = System.currentTimeMillis())) }
    }

    suspend fun toggleMute(mangaId: String) {
        dao.bookmark(mangaId)?.let { dao.putBookmark(it.copy(muted = !it.muted, updatedAt = System.currentTimeMillis())) }
    }

    suspend fun markSeen(mangaId: String) {
        dao.bookmark(mangaId)?.let {
            dao.putBookmark(it.copy(seenChapterNumber = it.latestChapterNumber, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun removeBookmark(mangaId: String) = dao.deleteBookmark(mangaId)

    suspend fun refreshUpdates(api: ApiClient) {
        val list = dao.bookmarks().first().filter { !it.muted }
        for (item in list) {
            try {
                val detail = api.detail(item.mangaId)
                val latest = detail.latestChapterNumber ?: continue
                if (item.latestChapterNumber != latest || item.totalChapters != detail.totalChapters) {
                    dao.putBookmark(
                        item.copy(
                            latestChapterNumber = latest,
                            latestChapterId = detail.latestChapterId ?: item.latestChapterId,
                            totalChapters = detail.totalChapters ?: item.totalChapters,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            } catch (_: Exception) { }
        }
    }

    suspend fun recordProgress(
        chapterId: String, mangaId: String, mangaTitle: String, coverUrl: String?,
        chapterNumber: Double, totalChapters: Int? = null, pageIndex: Int, pageOffset: Float,
        pageCount: Int, nextChapterId: String?
    ) {
        val existing = dao.progressRow(chapterId)
        val safeCount = maxOf(pageCount, 0)
        val safeIndex = if (safeCount > 0) pageIndex.coerceIn(0, safeCount - 1) else 0
        dao.putProgress(
            ProgressEntity(
                chapterId = chapterId, mangaId = mangaId, mangaTitle = mangaTitle,
                coverUrl = coverUrl ?: existing?.coverUrl, chapterNumber = chapterNumber,
                totalChapters = totalChapters ?: existing?.totalChapters,
                pageIndex = safeIndex, pageOffset = pageOffset.coerceIn(0f, 1f),
                pageCount = safeCount, completed = existing?.completed ?: false,
                nextChapterId = nextChapterId ?: existing?.nextChapterId,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setProgressPosition(chapterId: String, pageIndex: Int, pageOffset: Float) {
        dao.progressRow(chapterId)?.let {
            dao.putProgress(it.copy(pageIndex = pageIndex.coerceAtLeast(0), pageOffset = pageOffset.coerceIn(0f, 1f), updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun markCompleted(chapterId: String) {
        dao.progressRow(chapterId)?.let {
            if (!it.completed) dao.putProgress(it.copy(completed = true, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun progressRow(chapterId: String) = dao.progressRow(chapterId)
    suspend fun deleteProgress(chapterId: String) = dao.deleteProgress(chapterId)
    suspend fun deleteAllProgress() = dao.deleteAllProgress()

    suspend fun recordSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        dao.deleteSearch(q)
        dao.putSearch(SearchEntity(q))
    }

    suspend fun deleteSearch(query: String) = dao.deleteSearch(query)
    suspend fun clearSearches() = dao.clearSearches()

    // ---------- Downloads ----------

    private val downloadsRoot: File get() = File(appContext.filesDir, "downloads")

    private fun chapterDir(mangaId: String, chapterId: String) = File(downloadsRoot, "$mangaId/$chapterId")

    suspend fun enqueueDownload(chapter: ChapterSummary, mangaId: String, mangaTitle: String, totalChapters: Int?, orderedIds: List<String>) {
        val existing = dao.downloadRow(chapter.chapterId)
        cancelled.remove(chapter.chapterId)
        if (existing != null) {
            if (existing.state == DownloadState.DONE || existing.state == DownloadState.DOWNLOADING) return
            dao.putDownload(existing.copy(stateRaw = DownloadState.QUEUED.raw, error = null))
        } else {
            dao.putDownload(
                DownloadEntity(
                    chapterId = chapter.chapterId, mangaId = mangaId, mangaTitle = mangaTitle,
                    chapterNumber = chapter.chapterNumber, totalChapters = totalChapters,
                    quality = if (settings.flow.first().lowQuality) "low" else "normal",
                    orderedChapterIds = orderedIds.joinToString(",")
                )
            )
        }
        startChapter(chapter.chapterId)
    }

    fun cancelDownload(chapterId: String) {
        cancelled.add(chapterId)
        scope.launch { deleteDownloadInternal(chapterId) }
    }

    suspend fun deleteDownload(chapterId: String) { deleteDownloadInternal(chapterId) }

    private suspend fun deleteDownloadInternal(chapterId: String) {
        dao.downloadRow(chapterId)?.let { row ->
            if (row.state == DownloadState.DOWNLOADING || row.state == DownloadState.QUEUED) cancelled.add(chapterId)
            File(downloadsRoot, "${row.mangaId}/$chapterId").deleteRecursively()
            dao.deleteDownload(chapterId)
        }
        _activeDownloads.value = _activeDownloads.value - chapterId
    }

    suspend fun deleteSeriesDownloads(mangaId: String) {
        val rows = dao.downloads().first().filter { it.mangaId == mangaId }
        rows.forEach { deleteDownloadInternal(it.chapterId) }
        File(downloadsRoot, mangaId).deleteRecursively()
    }

    suspend fun deleteAllDownloads() {
        val rows = dao.downloads().first()
        rows.forEach { cancelDownload(it.chapterId) }
        downloadsRoot.deleteRecursively()
        _activeDownloads.value = emptyMap()
    }

    private fun startChapter(chapterId: String) {
        if (!running.add(chapterId)) return
        scope.launch {
            try { downloadChapter(chapterId) } finally {
                running.remove(chapterId)
                _activeDownloads.value = _activeDownloads.value - chapterId
            }
        }
    }

    private suspend fun downloadChapter(chapterId: String) {
        val row = dao.downloadRow(chapterId) ?: return
        val api = ApiClient()
        try {
            dao.putDownload(row.copy(stateRaw = DownloadState.DOWNLOADING.raw, error = null))
            val detail = api.chapterDetail(chapterId)
            val low = row.quality == "low"
            val pages = ImageUrl.pages(detail, low)
            if (pages.isEmpty()) throw ApiException("Chapter tidak punya halaman")
            val dir = chapterDir(row.mangaId, chapterId).apply { mkdirs() }
            var total = 0L
            val widths = mutableListOf<Int>()
            val heights = mutableListOf<Int>()
            for ((index, page) in pages.withIndex()) {
                if (chapterId in cancelled) { dir.deleteRecursively(); return }
                val ext = page.url.substringAfterLast('.', "jpg").substringBefore('?').ifBlank { "jpg" }
                val target = File(dir, "page-%04d.%s".format(index + 1, ext))
                if (!target.exists()) {
                    val req = Request.Builder().url(page.url).build()
                    val bytes = kotlinx.coroutines.withContext(Dispatchers.IO) {
                        http.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) throw ApiException("Gambar ${resp.code}")
                            resp.body?.bytes() ?: throw ApiException("Gambar kosong")
                        }
                    }
                    kotlinx.coroutines.withContext(Dispatchers.IO) { target.writeBytes(bytes) }
                    total += bytes.size
                } else total += target.length()
                widths.add(page.width); heights.add(page.height)
                _activeDownloads.value = _activeDownloads.value + (chapterId to (index + 1).toFloat() / pages.size)
                dao.downloadRow(chapterId)?.let {
                    dao.putDownload(it.copy(byteSize = total, pageCount = pages.size))
                }
            }
            if (chapterId in cancelled) { dir.deleteRecursively(); return }
            dao.downloadRow(chapterId)?.let {
                dao.putDownload(
                    it.copy(
                        stateRaw = DownloadState.DONE.raw, byteSize = total, pageCount = pages.size,
                        pageWidths = widths.joinToString(","), pageHeights = heights.joinToString(","),
                        downloadedAt = System.currentTimeMillis()
                    )
                )
            }
        } catch (e: Exception) {
            if (chapterId in cancelled) return
            dao.downloadRow(chapterId)?.let {
                dao.putDownload(it.copy(stateRaw = DownloadState.FAILED.raw, error = e.message))
            }
        } finally {
            cancelled.remove(chapterId)
        }
    }

    suspend fun localPages(chapterId: String): List<PageImage> {
        val row = dao.downloadRow(chapterId) ?: return emptyList()
        if (row.state != DownloadState.DONE) return emptyList()
        val dir = chapterDir(row.mangaId, chapterId)
        val widths = row.pageWidths.split(",").mapNotNull { it.toIntOrNull() }
        val heights = row.pageHeights.split(",").mapNotNull { it.toIntOrNull() }
        val files = dir.listFiles()?.filter { it.isFile && it.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp") }
            ?.sortedBy { it.name } ?: return emptyList()
        return files.mapIndexed { idx, f ->
            PageImage(f.toURI().toString(), widths.getOrNull(idx) ?: 0, heights.getOrNull(idx) ?: 0)
        }
    }
}
