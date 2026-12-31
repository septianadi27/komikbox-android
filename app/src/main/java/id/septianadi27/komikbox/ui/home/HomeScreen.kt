package id.septianadi27.komikbox.ui.home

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import id.septianadi27.komikbox.app
import id.septianadi27.komikbox.data.BookmarkEntity
import id.septianadi27.komikbox.data.ContinueItem
import id.septianadi27.komikbox.data.Formatters
import id.septianadi27.komikbox.data.MangaCard
import id.septianadi27.komikbox.data.ProgressEntity
import id.septianadi27.komikbox.ui.components.Badge
import id.septianadi27.komikbox.ui.components.CoverImage
import id.septianadi27.komikbox.ui.components.FilterChip
import id.septianadi27.komikbox.ui.components.LoadingBox
import id.septianadi27.komikbox.ui.components.MangaRow
import id.septianadi27.komikbox.ui.components.MessageView
import id.septianadi27.komikbox.ui.components.SectionHeader
import id.septianadi27.komikbox.ui.navigation.ChromeState
import id.septianadi27.komikbox.ui.navigation.ObserveScroll
import id.septianadi27.komikbox.ui.navigation.openDetail
import id.septianadi27.komikbox.ui.navigation.openReader
import id.septianadi27.komikbox.ui.settings.SettingsDialog
import id.septianadi27.komikbox.ui.theme.AppColor
import id.septianadi27.komikbox.ui.theme.komikAccent
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

private enum class HomeTab(val label: String, val filter: String?) {
    RECO("Rekomendasi", null), DAILY("Harian", "daily"), WEEKLY("Mingguan", "weekly"), ALL("Semua", "all_time")
}

@Composable
fun HomeScreen(nav: NavHostController, chrome: ChromeState) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val settings by app.settings.flow.collectAsState(initial = id.septianadi27.komikbox.data.AppSettings())
    val bookmarks by app.repo.bookmarks.collectAsState(initial = emptyList())
    val progress by app.repo.progress.collectAsState(initial = emptyList())

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var recommendations by remember { mutableStateOf<List<MangaCard>>(emptyList()) }
    var feed by remember { mutableStateOf<List<MangaCard>>(emptyList()) }
    var tab by remember { mutableStateOf(HomeTab.RECO) }
    var tabItems by remember { mutableStateOf<List<MangaCard>>(emptyList()) }
    var showSettings by remember { mutableStateOf(false) }

    ObserveScroll(listState, chrome)
    chrome.showTabs = true

    LaunchedEffect(settings.baseUrl) {
        app.api.baseUrl = settings.baseUrl
        loading = true; error = null
        try {
            val reco = async { app.api.recommendationList("home") }
            val top = async { app.api.top(limit = 20, filter = "daily") }
            val list = async { app.api.list(mapOf("limit" to "20", "sort" to "latest", "sort_order" to "desc")) }
            val r = reco.await()
            recommendations = r.mangas ?: emptyList()
            tabItems = top.await().data ?: emptyList()
            feed = list.await().data ?: emptyList()
        } catch (e: Exception) {
            error = e.message ?: "Gagal memuat beranda"
        }
        loading = false
        scope.launch { runCatching { app.repo.refreshUpdates(app.api) } }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Komik Box", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showSettings = true }, modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surface)) {
                    Icon(Icons.Default.Settings, "Pengaturan", tint = komikAccent())
                }
            }
        }

        val continues = continueItems(progress)
        if (continues.isNotEmpty()) {
            item { SectionHeader("Lanjutkan") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(continues, key = { it.mangaId }) { item ->
                        Row(
                            Modifier.width(240.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface)
                                .clickable { nav.openReader(item.chapterId, item.mangaId, item.title, item.coverUrl) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverImage(item.coverUrl, 48.dp, 72.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(item.title, fontWeight = FontWeight.SemiBold, maxLines = 2, fontSize = 13.sp)
                                Text("Ch. ${Formatters.chapter(item.chapterNumber)}" + if (item.pageCount > 0) " · hal ${item.pageIndex + 1}/${item.pageCount}" else "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        val updates = bookmarks.filter { it.hasUpdate }
        if (updates.isNotEmpty()) {
            item { SectionHeader("Update") }
            items(updates, key = { "up-" + it.mangaId }) { bm ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { nav.openDetail(bm.mangaId, bm.title, bm.coverUrl) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverImage(bm.coverUrl, 44.dp, 64.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(bm.title, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp)
                        bm.latestChapterNumber?.let {
                            Text("Chapter ${Formatters.chapter(it)} baru", fontSize = 12.sp, color = komikAccent())
                        }
                    }
                    Icon(Icons.Default.Star, null, tint = Color(0xFFE0A100), modifier = Modifier.size(16.dp))
                }
            }
        }

        if (error != null) {
            item { MessageView("Gagal memuat beranda", error ?: "", retry = { scope.launch { app.api.clearCaches(); tab = HomeTab.RECO } }) }
        }

        if (recommendations.isNotEmpty()) {
            item { SectionHeader("Rekomendasi") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recommendations, key = { it.mangaId }) { card ->
                        Column(Modifier.width(112.dp).clickable { nav.openDetail(card.mangaId, card.title, card.coverUrl) }) {
                            CoverImage(card.coverUrl, 112.dp, 168.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(card.title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 2)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeTab.entries.forEach { t ->
                    FilterChip(t.label, selected = tab == t, onClick = {
                        tab = t
                        scope.launch {
                            if (t == HomeTab.RECO) {
                                tabItems = recommendations
                            } else {
                                try { tabItems = app.api.top(limit = 20, filter = t.filter).data ?: emptyList() } catch (_: Exception) {}
                            }
                        }
                    })
                }
            }
        }

        if (tab == HomeTab.RECO) {
            itemsIndexed(tabItems.ifEmpty { recommendations }, key = { _, c -> "reco-" + c.mangaId }) { idx, card ->
                Box(Modifier.clickable { nav.openDetail(card.mangaId, card.title, card.coverUrl) }) {
                    MangaRow(card, position = idx + 1)
                }
            }
        } else {
            itemsIndexed(tabItems, key = { _, c -> "top-" + c.mangaId + "-" + tab.name }) { idx, card ->
                Box(Modifier.clickable { nav.openDetail(card.mangaId, card.title, card.coverUrl) }) {
                    MangaRow(card, position = idx + 1)
                }
            }
        }

        item { SectionHeader("Update terbaru") }
        items(feed, key = { "feed-" + it.mangaId }) { card ->
            Box(Modifier.clickable { nav.openDetail(card.mangaId, card.title, card.coverUrl) }) {
                MangaRow(card)
            }
        }

        if (loading) item { LoadingBox() }
    }

    if (showSettings) {
        SettingsDialog(onClose = { showSettings = false })
    }
}

private fun continueItems(progress: List<ProgressEntity>): List<ContinueItem> {
    val seen = mutableSetOf<String>()
    val out = mutableListOf<ContinueItem>()
    for (p in progress) {
        if (!seen.add(p.mangaId)) continue
        if (p.completed) {
            val next = p.nextChapterId ?: continue
            out.add(ContinueItem(p.mangaId, p.mangaTitle, p.coverUrl, next, p.chapterNumber + 1, 0, 0))
        } else {
            out.add(ContinueItem(p.mangaId, p.mangaTitle, p.coverUrl, p.chapterId, p.chapterNumber, p.pageIndex, p.pageCount))
        }
    }
    return out
}
