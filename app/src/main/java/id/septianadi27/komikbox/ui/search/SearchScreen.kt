package id.septianadi27.komikbox.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import id.septianadi27.komikbox.ui.components.SectionHeader
import id.septianadi27.komikbox.ui.navigation.ChromeState
import id.septianadi27.komikbox.ui.navigation.ObserveScroll
import id.septianadi27.komikbox.ui.navigation.openDetail
import kotlinx.coroutines.launch

private enum class SearchField(val label: String, val param: String) {
    TITLE("Judul", "q"), AUTHOR("Author", "author"), ARTIST("Artist", "artist")
}

@Composable
fun SearchScreen(nav: NavHostController, chrome: ChromeState) {
    val ctx = LocalContext.current
    val app = ctx.app
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val settings by app.settings.flow.collectAsState(initial = id.septianadi27.komikbox.data.AppSettings())
    val searches by app.repo.searches.collectAsState(initial = emptyList())

    var field by remember { mutableStateOf(SearchField.TITLE) }
    var text by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MangaCard>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<MangaCard>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hasNext by remember { mutableStateOf(false) }
    var token by remember { mutableIntStateOf(0) }

    ObserveScroll(listState, chrome)
    chrome.showTabs = true
    LaunchedEffect(settings.baseUrl) {
        app.api.baseUrl = settings.baseUrl
        runCatching { app.api.top(limit = 12).data ?: emptyList() }.onSuccess { suggestions = it }
    }
    LaunchedEffect(field, text) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) { results = emptyList(); error = null; loading = false; return@LaunchedEffect }
        kotlinx.coroutines.delay(300)
        val myToken = ++token
        loading = true; error = null
        try {
            val env = app.api.list(mapOf(field.param to trimmed, "limit" to "24", "offset" to "0"))
            if (myToken == token) {
                results = env.data ?: emptyList()
                hasNext = env.meta?.hasNext ?: false
                app.repo.recordSearch(trimmed)
            }
        } catch (e: Exception) {
            if (myToken == token) error = e.message ?: "Pencarian gagal"
        }
        if (myToken == token) loading = false
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { Text("Cari", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SearchField.entries.forEachIndexed { index, f ->
                    SegmentedButton(
                        selected = field == f,
                        onClick = { field = f },
                        shape = SegmentedButtonDefaults.itemShape(index, SearchField.entries.size)
                    ) { Text(f.label, fontSize = 12.sp) }
                }
            }
        }
        item {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (field == SearchField.TITLE) "Cari judul manga..." else if (field == SearchField.AUTHOR) "Nama author..." else "Nama artist...") },
                singleLine = true
            )
        }
        if (text.trim().isEmpty()) {
            if (searches.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader("Riwayat pencarian", modifier = Modifier.weight(1f))
                        TextButton(onClick = { scope.launch { app.repo.clearSearches() } }) { Text("Hapus semua", fontSize = 12.sp) }
                    }
                }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        searches.forEach { s ->
                            FilterChip(s.query, onClick = { text = s.query })
                        }
                    }
                }
            }
            if (suggestions.isNotEmpty()) {
                item { SectionHeader("Saran") }
                itemsIndexed(suggestions, key = { _, c -> "sug-" + c.mangaId }) { _, card ->
                    Box(Modifier.clickable { nav.openDetail(card.mangaId, card.title, card.coverUrl) }) {
                        MangaRow(card, showDescription = false)
                    }
                }
            }
        } else {
            if (loading && results.isEmpty()) item { LoadingBox() }
            if (error != null) item { MessageView("Pencarian gagal", error ?: "", retry = { token++ }) }
            if (!loading && results.isEmpty() && error == null) item {
                Text("Tidak ada hasil untuk \"${text.trim()}\"", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            }
            if (results.isNotEmpty()) item { Text("${results.size} hasil teratas", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            itemsIndexed(results, key = { _, c -> c.mangaId }) { _, card ->
                Box(Modifier.clickable { nav.openDetail(card.mangaId, card.title, card.coverUrl) }) {
                    MangaRow(card)
                }
            }
            if (hasNext) item {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            val env = app.api.list(mapOf(field.param to text.trim(), "limit" to "24", "offset" to results.size.toString()))
                            results = results + (env.data ?: emptyList())
                            hasNext = env.meta?.hasNext ?: false
                        } catch (_: Exception) { }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Muat lebih") }
            }
        }
    }
}
