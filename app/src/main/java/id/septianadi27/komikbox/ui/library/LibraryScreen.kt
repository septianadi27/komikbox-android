package id.septianadi27.komikbox.ui.library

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import id.septianadi27.komikbox.app
import id.septianadi27.komikbox.data.BookmarkEntity
import id.septianadi27.komikbox.data.DownloadState
import id.septianadi27.komikbox.data.Formatters
import id.septianadi27.komikbox.data.ProgressEntity
import id.septianadi27.komikbox.data.ReadingStatus
import id.septianadi27.komikbox.ui.components.Badge
import id.septianadi27.komikbox.ui.components.CoverImage
import id.septianadi27.komikbox.ui.components.MessageView
import id.septianadi27.komikbox.ui.navigation.ChromeState
import id.septianadi27.komikbox.ui.navigation.ObserveScroll
import id.septianadi27.komikbox.ui.navigation.openDetail
import id.septianadi27.komikbox.ui.navigation.openReader
import id.septianadi27.komikbox.ui.theme.komikAccent
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class LibTab(val label: String) { BOOKMARKS("Bookmark"), DOWNLOADS("Unduhan"), HISTORY("Riwayat") }

private data class DownloadGroup(val mangaId: String, val title: String, val items: List<id.septianadi27.komikbox.data.DownloadEntity>)

@Composable
fun LibraryScreen(nav: NavHostController, chrome: ChromeState) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bookmarks by app.repo.bookmarks.collectAsState(initial = emptyList())
    val progress by app.repo.progress.collectAsState(initial = emptyList())
    val downloads by app.repo.downloads.collectAsState(initial = emptyList())
    val active by app.repo.activeDownloads.collectAsState()

    var tab by remember { mutableStateOf(LibTab.BOOKMARKS) }
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<ReadingStatus?>(null) }
    var sort by remember { mutableStateOf("updated") }
    var pendingDelete by remember { mutableStateOf<BookmarkEntity?>(null) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    ObserveScroll(listState, chrome)
    chrome.showTabs = true

    val progressMap = remember(progress) { progress.associateBy { it.mangaId } }
    val totalMap = remember(bookmarks, progress) {
        val m = mutableMapOf<String, Int>()
        progress.forEach { if (it.totalChapters != null) m[it.mangaId] = it.totalChapters }
        bookmarks.forEach { if (it.totalChapters != null) m.putIfAbsent(it.mangaId, it.totalChapters!!) }
        m
    }
    val coverMap = remember(bookmarks, progress) {
        val m = mutableMapOf<String, String>()
        progress.forEach { if (!it.coverUrl.isNullOrBlank()) m[it.mangaId] = it.coverUrl }
        bookmarks.forEach { if (!it.coverUrl.isNullOrBlank()) m[it.mangaId] = it.coverUrl }
        m
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Rak", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                LibTab.entries.forEachIndexed { idx, t ->
                    SegmentedButton(selected = tab == t, onClick = { tab = t }, shape = SegmentedButtonDefaults.itemShape(idx, 3)) {
                        Text(t.label, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = search, onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Cari di Rak") }, label = { Text("Cari di Rak") }
            )
        }

        when (tab) {
            LibTab.BOOKMARKS -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            Row(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable { showStatusMenu = true }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(statusFilter?.label ?: "Semua status", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                                DropdownMenuItem(text = { Text((if (statusFilter == null) "✓ " else "") + "Semua status") }, onClick = { statusFilter = null; showStatusMenu = false })
                                ReadingStatus.entries.forEach { st ->
                                    DropdownMenuItem(text = { Text((if (statusFilter == st) "✓ " else "") + st.label) }, onClick = { statusFilter = st; showStatusMenu = false })
                                }
                            }
                        }
                        Box {
                            Row(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable { showSortMenu = true }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (sort == "updated") "Terakhir dibaca" else if (sort == "latest") "Rilis terbaru" else "Terakhir ditambah", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                listOf("updated" to "Terakhir dibaca", "latest" to "Rilis terbaru", "added" to "Terakhir ditambah").forEach { (v, l) ->
                                    DropdownMenuItem(text = { Text(l) }, onClick = { sort = v; showSortMenu = false })
                                }
                            }
                        }
                    }
                }
                val filtered = bookmarks
                    .filter { statusFilter == null || it.status == statusFilter }
                    .filter { search.isBlank() || it.title.contains(search, ignoreCase = true) }
                    .let { list ->
                        when (sort) {
                            "latest" -> list.sortedByDescending { it.latestChapterNumber ?: 0.0 }
                            "added" -> list.sortedByDescending { it.addedAt }
                            else -> list.sortedByDescending { it.updatedAt }
                        }
                    }
                if (filtered.isEmpty()) item {
                    MessageView("Belum ada bookmark", if (search.isBlank()) "Tandai seri dari halaman Detail untuk menyimpannya di sini." else "Tidak ada hasil untuk \"$search\".")
                }
                items(filtered, key = { it.mangaId }) { item ->
                    val p = progressMap[item.mangaId]
                    val total = item.totalChapters ?: p?.totalChapters
                    val fraction = if (p != null && p.pageCount > 0) ((p.pageIndex + 1).toFloat() / p.pageCount).coerceIn(0f, 1f) else 0f
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Box(Modifier.clickable { nav.openDetail(item.mangaId, item.title, item.coverUrl) }) {
                                CoverImage(item.coverUrl, 56.dp, 84.dp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, modifier = Modifier.clickable { nav.openDetail(item.mangaId, item.title, item.coverUrl) })
                                Badge(item.status.label, tint = when (item.status) {
                                    ReadingStatus.READING -> komikAccent()
                                    ReadingStatus.READ_LATER -> androidx.compose.ui.graphics.Color(0xFFE08A00)
                                    ReadingStatus.COMPLETED -> androidx.compose.ui.graphics.Color(0xFF2E9E5B)
                                    ReadingStatus.DROP -> MaterialTheme.colorScheme.onSurfaceVariant
                                })
                                if (p != null) {
                                    Text("Ch. ${Formatters.chapter(p.chapterNumber)}" + (total?.let { " / $it" } ?: "") + " · hal ${p.pageIndex + 1}/${maxOf(p.pageCount, 1)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
                                    Text("${(fraction * 100).toInt()}% selesai", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else item.latestChapterNumber?.let { latest ->
                                    Text("Ch. ${Formatters.chapter(latest)}" + (total?.let { " / $it" } ?: ""), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val target = p?.chapterId ?: item.latestChapterId
                            if (target != null) {
                                Button(onClick = { nav.openReader(target, item.mangaId, item.title, item.coverUrl) }, modifier = Modifier.weight(1f)) {
                                    Text(if (p != null) "Lanjut baca" else "Baca chapter terbaru")
                                }
                            }
                            IconButton(onClick = { nav.openDetail(item.mangaId, item.title, item.coverUrl) }) { Text("ℹ️", fontSize = 18.sp) }
                            IconButton(onClick = { scope.launch { app.repo.toggleMute(item.mangaId) } }) {
                                Icon(if (item.muted) Icons.Default.NotificationsOff else Icons.Default.Notifications, "Bisukan", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { pendingDelete = item }) {
                                Icon(Icons.Default.Delete, "Hapus", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            LibTab.DOWNLOADS -> {
                val done = downloads.filter { it.state == DownloadState.DONE }
                val queue = downloads.filter { it.state != DownloadState.DONE }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pemakaian ${Formatters.bytes(downloads.sumOf { it.byteSize })}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        if (downloads.isNotEmpty()) TextButton(onClick = { confirmDeleteAll = true }) { Text("Hapus semua", color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    }
                }
                if (queue.isEmpty() && done.isEmpty()) item {
                    MessageView("Belum ada chapter terunduh", "Unduh chapter dari halaman Detail untuk membaca tanpa jaringan.")
                }
                items(queue, key = { "q-" + it.chapterId }) { d ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${d.mangaTitle} · Ch. ${Formatters.chapter(d.chapterNumber)}" + (d.totalChapters?.let { " / $it" } ?: ""), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                when (d.state) {
                                    DownloadState.FAILED -> Text("Gagal mengunduh — ketuk × untuk membatalkan", fontSize = 11.sp, color = androidx.compose.ui.graphics.Color(0xFFE08A00))
                                    DownloadState.QUEUED -> Text("Menunggu antrean", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    else -> {
                                        val p = active[d.chapterId] ?: 0f
                                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                                        Text("Mengunduh ${(p * 100).toInt()}%", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            IconButton(onClick = { app.repo.cancelDownload(d.chapterId) }) { Text("✕", fontSize = 16.sp) }
                        }
                    }
                }
                val groups = done.groupBy { it.mangaId }.map { (mid, items) -> DownloadGroup(mid, items.first().mangaTitle, items.sortedByDescending { it.chapterNumber }) }
                items(groups, key = { "g-" + it.mangaId }) { group ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                            CoverImage(coverMap[group.mangaId], 56.dp, 84.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(group.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2)
                                Text("${group.items.size} chapter terunduh", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.bytes(group.items.sumOf { it.byteSize }), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { scope.launch { app.repo.deleteSeriesDownloads(group.mangaId) } }) { Text("Hapus seri", color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
                        }
                        group.items.forEach { d ->
                            Row(
                                Modifier.fillMaxWidth().clickable { nav.openReader(d.chapterId, d.mangaId, d.mangaTitle, coverMap[d.mangaId]) }.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Chapter ${Formatters.chapter(d.chapterNumber)}" + (d.totalChapters?.let { " / $it" } ?: ""), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                Text(Formatters.bytes(d.byteSize), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                IconButton(onClick = { scope.launch { app.repo.deleteDownload(d.chapterId) } }) {
                                    Icon(Icons.Default.Delete, "Hapus chapter", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            LibTab.HISTORY -> {
                val latestPerManga = mutableListOf<ProgressEntity>()
                val seen = mutableSetOf<String>()
                for (p in progress) if (seen.add(p.mangaId)) latestPerManga.add(p)
                val filtered = latestPerManga.filter { search.isBlank() || it.mangaTitle.contains(search, ignoreCase = true) || Formatters.chapter(it.chapterNumber).contains(search) }
                if (filtered.isEmpty()) item {
                    MessageView("Belum ada riwayat baca", if (search.isBlank()) "Riwayat chapter yang Anda buka akan muncul di sini." else "Tidak ada hasil untuk \"$search\".")
                }
                val groups = filtered.groupBy { bucket(it.updatedAt) }
                listOf("Hari ini", "Kemarin", "Minggu ini", "Lebih lama").forEach { b ->
                    val items = groups[b] ?: return@forEach
                    item { Text(b.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(items, key = { "h-" + it.chapterId }) { p ->
                        val total = p.totalChapters ?: totalMap[p.mangaId]
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(Modifier.weight(1f).clickable { nav.openReader(p.chapterId, p.mangaId, p.mangaTitle, p.coverUrl) }, verticalAlignment = Alignment.CenterVertically) {
                                CoverImage(p.coverUrl, 56.dp, 84.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(p.mangaTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2)
                                    Text("Ch. ${Formatters.chapter(p.chapterNumber)}" + (total?.let { " / $it" } ?: "") + " · hal ${p.pageIndex + 1}/${maxOf(p.pageCount, 1)}" + if (p.completed) " · selesai" else "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { nav.openDetail(p.mangaId, p.mangaTitle, p.coverUrl) }) { Text("ℹ️", fontSize = 16.sp) }
                            IconButton(onClick = { scope.launch { app.repo.deleteProgress(p.chapterId) } }) {
                                Icon(Icons.Default.Delete, "Hapus riwayat", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus bookmark?") },
            text = { Text("\"${item.title}\" akan dihapus dari rak bookmark. Unduhan dan riwayat baca tetap tersimpan.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { app.repo.removeBookmark(item.mangaId) }
                    pendingDelete = null
                }) { Text("Hapus \"${item.title}\"", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Batal") } }
        )
    }
    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Hapus semua unduhan?") },
            text = { Text("Semua chapter terunduh akan dihapus dari perangkat.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    scope.launch { app.repo.deleteAllDownloads() }
                }) { Text("Hapus semua", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Batal") } }
        )
    }
}

private fun bucket(time: Long): String {
    val cal = Calendar.getInstance()
    val now = cal.timeInMillis
    val startToday = cal.apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    return when {
        time >= startToday -> "Hari ini"
        time >= startToday - 86400_000L -> "Kemarin"
        time >= now - 7 * 86400_000L -> "Minggu ini"
        else -> "Lebih lama"
    }
}
