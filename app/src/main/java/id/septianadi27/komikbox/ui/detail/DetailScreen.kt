package id.septianadi27.komikbox.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import id.septianadi27.komikbox.app
import id.septianadi27.komikbox.data.BookmarkEntity
import id.septianadi27.komikbox.data.ChapterSummary
import id.septianadi27.komikbox.data.DownloadState
import id.septianadi27.komikbox.data.Formatters
import id.septianadi27.komikbox.data.MangaCard
import id.septianadi27.komikbox.data.MangaDetail
import id.septianadi27.komikbox.data.ReadingStatus
import id.septianadi27.komikbox.ui.components.Badge
import id.septianadi27.komikbox.ui.components.CoverImage
import id.septianadi27.komikbox.ui.components.LoadingBox
import id.septianadi27.komikbox.ui.components.MessageView
import id.septianadi27.komikbox.ui.components.SectionHeader
import id.septianadi27.komikbox.ui.navigation.BottomBackPill
import id.septianadi27.komikbox.ui.navigation.openDetail
import id.septianadi27.komikbox.ui.navigation.openReader
import id.septianadi27.komikbox.ui.theme.komikAccent
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(nav: NavHostController, mangaId: String, initialTitle: String, initialCover: String?) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    val settings by app.settings.flow.collectAsState(initial = id.septianadi27.komikbox.data.AppSettings())
    val bookmarks by app.repo.bookmarks.collectAsState(initial = emptyList())
    val downloads by app.repo.downloads.collectAsState(initial = emptyList())
    val active by app.repo.activeDownloads.collectAsState()
    val bookmark: BookmarkEntity? = bookmarks.firstOrNull { it.mangaId == mangaId }

    var detail by remember { mutableStateOf<MangaDetail?>(null) }
    var chapters by remember { mutableStateOf<List<ChapterSummary>>(emptyList()) }
    var similar by remember { mutableStateOf<List<MangaCard>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showStatus by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }
    var chapterQuery by remember { mutableStateOf("") }

    suspend fun load() {
        loading = true; error = null
        app.api.baseUrl = settings.baseUrl
        try {
            kotlinx.coroutines.coroutineScope {
                val d = async { app.api.detail(mangaId) }
                val c = async { app.api.chapters(mangaId) }
                val s = async { app.api.similar(mangaId) }
                detail = d.await(); chapters = c.await(); similar = s.await()
            }
            if (bookmark != null) app.repo.markSeen(mangaId)
        } catch (e: Exception) {
            error = e.message ?: "Gagal memuat seri"
        }
        loading = false
    }
    LaunchedEffect(mangaId, settings.baseUrl) { load() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (loading && detail == null) item { LoadingBox() }
            if (error != null && detail == null) item { MessageView("Gagal memuat seri", error ?: "", icon = Icons.Default.Warning, retry = { scope.launch { load() } }) }

            detail?.let { d ->
                item {
                    Row(verticalAlignment = Alignment.Top) {
                        CoverImage(d.coverUrl ?: initialCover, 108.dp, 162.dp, corner = 14.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.title.ifBlank { initialTitle }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            val meta = listOfNotNull(d.statusText, d.releaseYear, d.countryId).joinToString(" · ")
                            if (meta.isNotBlank()) Text(meta, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                d.userRate?.let { Stat("Rating", String.format("%.1f", it)) }
                                d.viewCount?.let { Stat("Views", Formatters.compact(it)) }
                                d.rank?.let { Stat("Rank", "#$it") }
                            }
                            Spacer(Modifier.height(4.dp))
                            Badge("${d.totalChapters ?: chapters.size} chapter")
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = {
                            val first = chapters.lastOrNull()?.chapterId
                            if (first != null) nav.openReader(first, mangaId, d.title, d.coverUrl, d.taxonomy?.get("Format")?.firstOrNull()?.name)
                        }, enabled = chapters.isNotEmpty(), modifier = Modifier.weight(1f)) {
                            Text(if (chapters.isEmpty()) "Belum ada chapter" else "Mulai baca")
                        }
                        IconButton(onClick = { showStatus = true }, modifier = Modifier.background(MaterialTheme.colorScheme.surface, CircleShape)) {
                            Icon(if (bookmark != null) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "Bookmark", tint = komikAccent())
                        }
                        bookmark?.let { bm ->
                            IconButton(onClick = { scope.launch { app.repo.toggleMute(mangaId) } }) {
                                Text(if (bm.muted) "🔕" else "🔔", fontSize = 18.sp)
                            }
                        }
                    }
                }
                item {
                    val authors = d.taxonomy?.get("Author")?.mapNotNull { it.name }?.joinToString(", ").orEmpty()
                    val artists = d.taxonomy?.get("Artist")?.mapNotNull { it.name }?.joinToString(", ").orEmpty()
                    if (authors.isNotBlank()) Text("Author: $authors", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (artists.isNotBlank()) Text("Artist: $artists", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("Detail", "Chapter (${chapters.size})").forEachIndexed { idx, label ->
                            SegmentedButton(selected = tab == idx, onClick = { tab = idx }, shape = SegmentedButtonDefaults.itemShape(idx, 2)) {
                                Text(label, fontSize = 12.sp)
                            }
                        }
                    }
                }
                if (tab == 0) {
                    if (!d.description.isNullOrBlank()) item {
                        Text(d.description, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                    val tags = d.taxonomy?.entries?.flatMap { (k, v) -> v.mapNotNull { it.name } } ?: emptyList()
                    if (tags.isNotEmpty()) item {
                        Text(tags.joinToString(" · "), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (similar.isNotEmpty()) {
                        item { SectionHeader("Komik serupa") }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(similar, key = { it.mangaId }) { card ->
                                    Column(Modifier.width(100.dp).clickable { nav.openDetail(card.mangaId, card.title, card.coverUrl) }) {
                                        CoverImage(card.coverUrl, 100.dp, 150.dp)
                                        Text(card.title, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        androidx.compose.material3.OutlinedTextField(
                            value = chapterQuery,
                            onValueChange = { chapterQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Cari chapter...") },
                            singleLine = true
                        )
                    }
                    val filtered = chapters.filter {
                        chapterQuery.isBlank() || Formatters.chapter(it.chapterNumber).contains(chapterQuery, ignoreCase = true) || (it.chapterTitle ?: "").contains(chapterQuery, ignoreCase = true)
                    }
                    itemsIndexed(filtered, key = { _, c -> c.chapterId }) { _, ch ->
                        val dl = downloads.firstOrNull { it.chapterId == ch.chapterId }
                        val progress = active[ch.chapterId]
                        val isRead = false
                        Row(
                            Modifier.fillMaxWidth().clickable { nav.openReader(ch.chapterId, mangaId, d.title, d.coverUrl, d.taxonomy?.get("Format")?.firstOrNull()?.name) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Chapter ${Formatters.chapter(ch.chapterNumber)}", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                if (!ch.chapterTitle.isNullOrBlank()) Text(ch.chapterTitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                if (progress != null) {
                                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                                }
                            }
                            when {
                                progress != null -> IconButton(onClick = { app.repo.cancelDownload(ch.chapterId) }) {
                                    Icon(Icons.Default.Warning, "Batalkan unduhan", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                dl?.state == DownloadState.DONE -> IconButton(onClick = { scope.launch { app.repo.deleteDownload(ch.chapterId) } }) {
                                    Icon(Icons.Default.Delete, "Hapus unduhan", tint = MaterialTheme.colorScheme.error)
                                }
                                dl?.state == DownloadState.FAILED -> TextButton(onClick = {
                                    scope.launch { app.repo.enqueueDownload(ch, mangaId, d.title, d.totalChapters, chapters.map { it.chapterId }) }
                                }) { Text("Ulangi") }
                                dl?.state == DownloadState.QUEUED || dl?.state == DownloadState.DOWNLOADING -> IconButton(onClick = { app.repo.cancelDownload(ch.chapterId) }) {
                                    Icon(Icons.Default.Warning, "Batalkan", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                else -> IconButton(onClick = {
                                    scope.launch { app.repo.enqueueDownload(ch, mangaId, d.title, d.totalChapters, chapters.map { it.chapterId }) }
                                }) {
                                    Icon(Icons.Default.Download, "Unduh", tint = komikAccent())
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter)) {
            BottomBackPill(onBack = { nav.popBackStack() })
        }
    }

    if (showStatus) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showStatus = false },
            title = { Text("Status bookmark") },
            text = {
                Column {
                    ReadingStatus.entries.forEach { st ->
                        Text(
                            (if (bookmark?.status == st) "✓ " else "") + st.label,
                            modifier = Modifier.fillMaxWidth().clickable {
                                showStatus = false
                                val d = detail
                                scope.launch {
                                    if (bookmark == null && d == null) return@launch
                                    app.repo.upsertBookmark(
                                        mangaId = mangaId,
                                        title = d?.title ?: initialTitle,
                                        coverUrl = d?.coverUrl ?: initialCover,
                                        latest = d?.latestChapterNumber ?: chapters.firstOrNull()?.chapterNumber,
                                        latestChapterId = d?.latestChapterId,
                                        status = st,
                                        totalChapters = d?.totalChapters
                                    )
                                }
                            }.padding(vertical = 10.dp),
                            fontWeight = if (bookmark?.status == st) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    if (bookmark != null) {
                        TextButton(onClick = {
                            showStatus = false
                            scope.launch { app.repo.removeBookmark(mangaId) }
                        }) { Text("Hapus bookmark", color = MaterialTheme.colorScheme.error) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showStatus = false }) { Text("Tutup") } }
        )
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(label, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
