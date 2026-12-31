package id.septianadi27.komikbox.ui.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import id.septianadi27.komikbox.data.MangaCard
import id.septianadi27.komikbox.ui.components.FilterChip
import id.septianadi27.komikbox.ui.components.LoadingBox
import id.septianadi27.komikbox.ui.components.MangaRow
import id.septianadi27.komikbox.ui.components.MessageView
import id.septianadi27.komikbox.ui.navigation.ChromeState
import id.septianadi27.komikbox.ui.navigation.ObserveScroll
import id.septianadi27.komikbox.ui.navigation.openDetail
import id.septianadi27.komikbox.ui.theme.komikAccent
import kotlinx.coroutines.launch

data class BrowseQuery(
    var format: String? = null,
    var status: String? = null,
    var type: String? = null,
    var genres: String? = null,
    var themes: String? = null,
    var subformat: String? = null,
    var minChapters: String? = null,
    var author: String? = null,
    var artist: String? = null,
    var sort: String = "latest",
    var order: String = "desc"
) {
    fun params(offset: Int, limit: Int): Map<String, String> {
        val m = mutableMapOf("limit" to limit.toString(), "offset" to offset.toString(), "sort" to sort, "sort_order" to order)
        format?.let { m["format"] = it }
        status?.let { m["status"] = it }
        type?.takeIf { it == "project" || it == "mirror" }?.let { m["type"] = it }
        genres?.let { m["genre"] = it }
        themes?.let { m["theme"] = it }
        subformat?.let { m["subformat"] = it }
        minChapters?.toIntOrNull()?.takeIf { it > 0 }?.let { m["min"] = it.toString() }
        author?.let { m["author"] = it }
        artist?.let { m["artist"] = it }
        return m
    }
    fun activeCount(): Int = listOf(format, status, type, genres, themes, subformat, minChapters, author?.takeIf { it.isNotBlank() }, artist?.takeIf { it.isNotBlank() }).count { !it.isNullOrBlank() }
    fun chips(): List<Pair<String, () -> Unit>> = buildList {
        if (!format.isNullOrBlank()) add("Format: $format" to { format = null; status = status })
        if (!status.isNullOrBlank()) add("Status: $status" to {})
        if (!type.isNullOrBlank()) add("Sumber: $type" to {})
        if (!genres.isNullOrBlank()) add("Genre" to {})
        if (!themes.isNullOrBlank()) add("Tema" to {})
        if (!subformat.isNullOrBlank()) add("Subformat" to {})
        if (!minChapters.isNullOrBlank()) add("Min chapter" to {})
        if (!author.isNullOrBlank()) add("Author" to {})
        if (!artist.isNullOrBlank()) add("Artist" to {})
    }
}

private val SORTS = listOf("latest" to "Update terbaru", "new_manga" to "Seri terbaru", "popularity" to "Paling populer", "rating" to "Rating tertinggi", "title" to "A-Z")

@Composable
fun BrowseScreen(nav: NavHostController, chrome: ChromeState) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val settings by app.settings.flow.collectAsState(initial = id.septianadi27.komikbox.data.AppSettings())

    var query by remember { mutableStateOf(BrowseQuery()) }
    var items by remember { mutableStateOf<List<MangaCard>>(emptyList()) }
    var hasNext by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showFilter by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }

    ObserveScroll(listState, chrome)
    chrome.showTabs = true
    LaunchedEffect(settings.baseUrl) { app.api.baseUrl = settings.baseUrl; generation++ }
    LaunchedEffect(generation, query) {
        loading = true; error = null
        try {
            val env = app.api.list(query.params(0, 24))
            items = env.data ?: emptyList()
            hasNext = env.meta?.hasNext ?: ((env.data?.size ?: 0) >= 24)
        } catch (e: Exception) {
            error = e.message ?: "Gagal memuat katalog"
        }
        loading = false
    }
    val nearEnd by remember { derivedStateOf { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 >= items.size - 3 } }
    LaunchedEffect(nearEnd, hasNext, items.size) {
        if (nearEnd && hasNext && !loadingMore && !loading) {
            loadingMore = true
            try {
                val env = app.api.list(query.params(items.size, 24))
                items = items + (env.data ?: emptyList())
                hasNext = env.meta?.hasNext ?: false
            } catch (_: Exception) { }
            loadingMore = false
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Text("Jelajah", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PillButton(icon = Icons.Default.FilterList, text = "Filter" + if (query.activeCount() > 0) " · ${query.activeCount()}" else "") { showFilter = true }
                Box {
                    PillButton(icon = Icons.Default.SwapVert, text = SORTS.first { it.first == query.sort }.second, trailing = true) { showSort = true }
                    DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                        SORTS.forEach { (value, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                showSort = false
                                query = query.copy(sort = value, order = if (value == "title") "asc" else "desc")
                            })
                        }
                    }
                }
            }
        }
        val chips = query.chips()
        if (chips.isNotEmpty()) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("Hapus filter", onClick = { query = BrowseQuery(sort = query.sort, order = query.order) })
                    chips.forEach { (label, _) ->
                        FilterChip(label + " ✕", onClick = { query = BrowseQuery(sort = query.sort, order = query.order) })
                    }
                }
            }
        }
        if (error != null && items.isEmpty()) item { MessageView("Gagal memuat katalog", error ?: "", retry = { generation++ }) }
        itemsIndexed(items, key = { _, c -> c.mangaId }) { _, card ->
            Box(Modifier.clickable { nav.openDetail(card.mangaId, card.title, card.coverUrl) }) { MangaRow(card) }
        }
        if (loading || loadingMore) item { LoadingBox() }
        if (!hasNext && items.isNotEmpty()) item { Text("— akhir daftar —", modifier = Modifier.fillMaxWidth().padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    if (showFilter) {
        FilterDialog(query = query, onDismiss = { showFilter = false }, onApply = { query = it; showFilter = false })
    }
}

@Composable
private fun PillButton(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, trailing: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(15.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        if (trailing) Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.width(14.dp))
    }
}

@Composable
private fun FilterDialog(query: BrowseQuery, onDismiss: () -> Unit, onApply: (BrowseQuery) -> Unit) {
    var q by remember { mutableStateOf(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter") },
        text = {
            Column(Modifier.horizontalScroll(rememberScrollState()).height(360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Format", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("manga", "manhwa", "manhua").forEach { f ->
                        FilterChip(f, selected = q.format == f, onClick = { q = q.copy(format = if (q.format == f) null else f) })
                    }
                }
                Text("Status", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ongoing" to "Ongoing", "completed" to "Tamat", "hiatus" to "Hiatus").forEach { (v, l) ->
                        FilterChip(l, selected = q.status == v, onClick = { q = q.copy(status = if (q.status == v) null else v) })
                    }
                }
                Text("Sumber", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("project" to "Project", "mirror" to "Mirror").forEach { (v, l) ->
                        FilterChip(l, selected = q.type == v, onClick = { q = q.copy(type = if (q.type == v) null else v) })
                    }
                }
                Text("Subformat", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("long-strip", "web-comic", "adaptasi", "full-color").forEach { f ->
                        FilterChip(f, selected = q.subformat == f, onClick = { q = q.copy(subformat = if (q.subformat == f) null else f) })
                    }
                }
                OutlinedTextField(value = q.genres ?: "", onValueChange = { q = q.copy(genres = it.ifBlank { null }) }, label = { Text("Genre (pisah koma, slug)") }, singleLine = true)
                OutlinedTextField(value = q.themes ?: "", onValueChange = { q = q.copy(themes = it.ifBlank { null }) }, label = { Text("Tema (pisah koma)") }, singleLine = true)
                OutlinedTextField(value = q.author ?: "", onValueChange = { q = q.copy(author = it.ifBlank { null }) }, label = { Text("Author") }, singleLine = true)
                OutlinedTextField(value = q.artist ?: "", onValueChange = { q = q.copy(artist = it.ifBlank { null }) }, label = { Text("Artist") }, singleLine = true)
                OutlinedTextField(value = q.minChapters ?: "", onValueChange = { q = q.copy(minChapters = it.ifBlank { null }) }, label = { Text("Min chapter") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onApply(q) }) { Text("Terapkan") } },
        dismissButton = { TextButton(onClick = { q = BrowseQuery(sort = q.sort, order = q.order) }) { Text("Reset") } }
    )
}
