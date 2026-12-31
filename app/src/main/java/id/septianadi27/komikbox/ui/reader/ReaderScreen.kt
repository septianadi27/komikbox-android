package id.septianadi27.komikbox.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import id.septianadi27.komikbox.app
import id.septianadi27.komikbox.data.ChapterDetail
import id.septianadi27.komikbox.data.ChapterSummary
import id.septianadi27.komikbox.data.Formatters
import id.septianadi27.komikbox.data.ImageUrl
import id.septianadi27.komikbox.data.PageImage
import id.septianadi27.komikbox.data.ReadingStatus
import id.septianadi27.komikbox.ui.settings.SettingsDialog
import id.septianadi27.komikbox.ui.theme.komikAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(nav: NavHostController, chapterId: String, mangaId: String, mangaTitle: String, cover: String?, format: String?) {
    val ctx = LocalContext.current
    val app = ctx.app
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val settings by app.settings.flow.collectAsState(initial = id.septianadi27.komikbox.data.AppSettings())
    val bookmarks by app.repo.bookmarks.collectAsState(initial = emptyList())
    val bookmark = bookmarks.firstOrNull { it.mangaId == mangaId }
    val activity = remember(ctx) { ctx.findActivity() }
    val view = LocalView.current

    var currentChapterId by remember { mutableStateOf(chapterId) }
    var detail by remember { mutableStateOf<ChapterDetail?>(null) }
    var pages by remember { mutableStateOf<List<PageImage>>(emptyList()) }
    var chapterNumber by remember { mutableStateOf(0.0) }
    var totalChapters by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var chromeVisible by remember { mutableStateOf(true) }
    var autoScrollOn by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showChapters by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var chapters by remember { mutableStateOf<List<ChapterSummary>>(emptyList()) }
    var chapterQuery by remember { mutableStateOf("") }
    var endHandled by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(0) }
    var scrollFraction by remember { mutableStateOf(0f) }
    val readerOpenedAt = remember { System.currentTimeMillis() }
    var awakeExpired by remember { mutableStateOf(false) }

    suspend fun load(id: String, title: String, coverUrl: String?, keepAuto: Boolean) {
        val wasAuto = keepAuto || autoScrollOn
        autoScrollOn = false
        endHandled = false
        loading = true
        error = null
        currentChapterId = id
        app.api.baseUrl = settings.baseUrl
        try {
            val stored = app.repo.progressRow(id)
            val local = app.repo.localPages(id)
            if (local.isNotEmpty()) {
                pages = local
                chapterNumber = stored?.chapterNumber ?: 0.0
                totalChapters = stored?.totalChapters
                detail = null
            } else {
                val d = app.api.chapterDetail(id)
                detail = d
                chapterNumber = d.chapterNumber
                pages = ImageUrl.pages(d, settings.lowQuality)
                totalChapters = stored?.totalChapters ?: runCatching { app.api.detail(mangaId).totalChapters }.getOrNull()
                app.repo.recordProgress(
                    chapterId = id, mangaId = mangaId, mangaTitle = mangaTitle, coverUrl = coverUrl ?: stored?.coverUrl,
                    chapterNumber = d.chapterNumber, totalChapters = totalChapters,
                    pageIndex = stored?.pageIndex ?: 0, pageOffset = stored?.pageOffset ?: 0f,
                    pageCount = pages.size, nextChapterId = d.nextId
                )
            }
            loading = false
            val target = (stored?.pageIndex ?: 0).coerceIn(0, maxOf(pages.size - 1, 0))
            delay(60)
            if (pages.isNotEmpty()) {
                listState.scrollToItem(target, (stored?.pageOffset ?: 0f).let { (it * 800).toInt() })
            }
            if (wasAuto && pages.isNotEmpty()) {
                delay(300)
                autoScrollOn = true
            }
        } catch (e: Exception) {
            error = e.message ?: "Gagal memuat chapter"
            loading = false
        }
    }

    LaunchedEffect(chapterId) { load(chapterId, mangaTitle, cover, false) }

    val accent = komikAccent()
    val progress = ((currentPage + scrollFraction) / maxOf(pages.size, 1)).coerceIn(0f, 1f)

    // Track scroll → current page, chrome auto hide/show, progress
    LaunchedEffect(listState, settings.tapToScroll) {
        var lastY = 0
        var travelled = 0
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index < pages.size }
            Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, visible?.size ?: 1)
        }.distinctUntilChanged().collect { (idx, off, h) ->
            currentPage = idx.coerceIn(0, maxOf(pages.size - 1, 0))
            scrollFraction = if (h > 0) (off.toFloat() / h).coerceIn(0f, 1f) else 0f
            val y = idx * 10000 + off
            val delta = y - lastY
            lastY = y
            if (settings.tapToScroll) {
                if (delta < 0) {
                    travelled += -delta
                    if (y > 80 && travelled > 60) { travelled = 0; if (chromeVisible) chromeVisible = false }
                } else if (delta > 0) {
                    travelled += delta
                    if (travelled > 50) { travelled = 0; if (!chromeVisible) chromeVisible = true }
                } else travelled = 0
            }
        }
    }

    // Persist progress debounce 500 ms
    LaunchedEffect(listState, currentChapterId, pages.size) {
        if (pages.isEmpty()) return@LaunchedEffect
        snapshotFlow { Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, pages.size) }
            .distinctUntilChanged()
            .collect { (idx, off, total) ->
                delay(450)
                val h = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == idx }?.size ?: 1
                app.repo.recordProgress(
                    chapterId = currentChapterId, mangaId = mangaId, mangaTitle = mangaTitle, coverUrl = cover,
                    chapterNumber = chapterNumber, totalChapters = totalChapters,
                    pageIndex = idx.coerceIn(0, maxOf(total - 1, 0)), pageOffset = if (h > 0) off.toFloat() / h else 0f,
                    pageCount = total, nextChapterId = detail?.nextId
                )
            }
    }

    // Mark completed when end card (index pages.size) visible / at bottom
    LaunchedEffect(listState, pages.size, endHandled) {
        if (pages.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()
            listState.layoutInfo.totalItemsCount > 0 && last != null && last.index >= pages.size && listState.canScrollForward.not()
        }.distinctUntilChanged().collect { atEnd ->
            if (atEnd && !endHandled) {
                endHandled = true
                scope.launch {
                    app.repo.markCompleted(currentChapterId)
                    if (settings.autoNext) {
                        val next = detail?.nextId
                        if (next != null) {
                            delay(settings.autoNextDelay * 1000L)
                            load(next, mangaTitle, cover, keepAuto = autoScrollOn)
                        } else autoScrollOn = false
                    } else autoScrollOn = false
                }
            }
        }
    }

    // Auto scroll loop
    LaunchedEffect(autoScrollOn) {
        if (!autoScrollOn) return@LaunchedEffect
        val pxPerFrame = with(density) { (settings.autoScrollSpeed / 60f).dp.toPx() }
        while (autoScrollOn) {
            delay(16)
            if (!autoScrollOn) break
            val consumed = listState.dispatchRawDelta(pxPerFrame)
            if (consumed == 0f && !listState.canScrollForward) break
        }
    }

    // Always wake with absolute timeout
    DisposableEffect(settings.alwaysAwake, settings.awakeMinutes, awakeExpired) {
        val window = activity?.window
        val keep = settings.alwaysAwake && !awakeExpired
        if (keep) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val remaining = settings.awakeMinutes * 60_000L - (System.currentTimeMillis() - readerOpenedAt)
        val job = if (keep && remaining > 0) scope.launch {
            delay(remaining)
            awakeExpired = true
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            autoScrollOn = false
            val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= 26) vib?.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
            else @Suppress("DEPRECATION") vib?.vibrate(200)
        } else if (keep) { awakeExpired = true; null } else null
        onDispose {
            job?.cancel()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    fun scrollDownHalf() {
        scope.launch {
            val viewport = listState.layoutInfo.viewportSize.height.toFloat()
            listState.animateScrollBy(viewport * 0.5f)
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (loading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else if (error != null) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Gagal memuat chapter", fontWeight = FontWeight.Bold)
                Text(error ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                TextButton(onClick = { scope.launch { load(currentChapterId, mangaTitle, cover, false) } }) { Text("Coba lagi") }
            }
        } else if (pages.isEmpty()) {
            Text("Chapter belum tersedia", modifier = Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(settings.tapToScroll) {
                        detectTapGestures(
                            onTap = {
                                if (settings.tapToScroll) scrollDownHalf() else chromeVisible = !chromeVisible
                            },
                            onDoubleTap = { chromeVisible = !chromeVisible }
                        )
                    },
                verticalArrangement = Arrangement.Top
            ) {
                items(pages.size, key = { idx -> pages[idx].url }) { idx ->
                    val p = pages[idx]
                    val ratio = if (p.width > 0 && p.height > 0) p.height.toFloat() / p.width else 1.5f
                    AsyncImage(
                        model = p.url,
                        contentDescription = "Halaman ${idx + 1}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth().height(
                            with(density) {
                                val screenWidthDp = 390f
                                (screenWidthDp * ratio).dp
                            }
                        )
                    )
                }
                item(key = "end-card") {
                    Column(
                        Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(if (detail?.nextId != null) "Lanjut ke chapter berikutnya?" else "Seri ini sudah habis", fontWeight = FontWeight.Bold)
                        if (detail?.nextId != null) {
                            androidx.compose.material3.Button(onClick = {
                                val next = detail?.nextId ?: return@Button
                                scope.launch { load(next, mangaTitle, cover, keepAuto = false) }
                            }) { Text("Chapter berikutnya") }
                        } else {
                            androidx.compose.material3.Button(onClick = { nav.popBackStack() }) { Text("Kembali ke seri") }
                        }
                    }
                }
            }

            // Progress line — selalu tampil
            androidx.compose.material3.LinearProgressIndicator(
                progress = { progress },
                color = accent,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().height(2.5.dp).statusBarsPadding().align(Alignment.TopCenter)
            )

            if (chromeVisible) {
                // Top bar
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp).align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoundIconButton(Icons.Default.ArrowBack) { nav.popBackStack() }
                    Column(Modifier.weight(1f)) {
                        Text(mangaTitle.ifBlank { "Komik" }, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                        Text("Chapter ${Formatters.chapter(chapterNumber)}" + (totalChapters?.let { " / $it" } ?: ""), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RoundIconButton(if (bookmark != null) Icons.Default.Bookmark else Icons.Default.BookmarkBorder) {
                        scope.launch {
                            if (bookmark != null) app.repo.removeBookmark(mangaId)
                            else app.repo.upsertBookmark(mangaId, mangaTitle, cover, chapterNumber, detail?.chapterId ?: currentChapterId, ReadingStatus.READING, totalChapters)
                        }
                    }
                    Box {
                        RoundIconButton(Icons.Default.MoreVert) { showMore = true }
                        DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                            DropdownMenuItem(text = { Text("Daftar chapter") }, leadingIcon = { Icon(Icons.Default.List, null) }, onClick = {
                                showMore = false; showChapters = true
                                scope.launch { runCatching { chapters = app.api.chapters(mangaId) } }
                            })
                            DropdownMenuItem(text = { Text("Pengaturan baca") }, leadingIcon = { Icon(Icons.Default.Tune, null) }, onClick = { showMore = false; showSettings = true })
                            DropdownMenuItem(text = { Text("Tutup reader") }, leadingIcon = { Icon(Icons.Default.ArrowBack, null) }, onClick = { showMore = false; nav.popBackStack() })
                        }
                    }
                }

                // Quick actions right-bottom
                Column(
                    Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RoundIconButton(Icons.Default.Home) {
                        nav.popBackStack("home", inclusive = false)
                    }
                    RoundIconButton(Icons.Default.KeyboardArrowDown) {
                        scope.launch { listState.animateScrollToItem(pages.size) }
                    }
                }

                // Floating bottom pill
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp)
                        .shadow(14.dp, CircleShape)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.12f))), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PillIcon(Icons.Default.KeyboardArrowLeft, enabled = detail?.previousId != null) {
                        val prev = detail?.previousId ?: return@PillIcon
                        scope.launch { load(prev, mangaTitle, cover, keepAuto = autoScrollOn) }
                    }
                    PillDivider()
                    PillLabel(Icons.Default.List, "Chapter") { showChapters = true; scope.launch { runCatching { chapters = app.api.chapters(mangaId) } } }
                    PillLabel(if (autoScrollOn) Icons.Default.Pause else Icons.Default.PlayArrow, "Auto", active = autoScrollOn) { autoScrollOn = !autoScrollOn }
                    PillLabel(Icons.Default.Tune, "Mode") { showSettings = true }
                    PillLabel(Icons.Default.KeyboardArrowUp, "Top") {
                        scope.launch { listState.animateScrollToItem(0) }
                    }
                    PillDivider()
                    PillIcon(Icons.Default.KeyboardArrowRight, enabled = detail?.nextId != null) {
                        val next = detail?.nextId ?: return@PillIcon
                        scope.launch { load(next, mangaTitle, cover, keepAuto = autoScrollOn) }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(onClose = { showSettings = false })
    }
    if (showChapters) {
        ModalBottomSheet(onDismissRequest = { showChapters = false }) {
            Column(Modifier.padding(16.dp)) {
                Text("Daftar chapter", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = chapterQuery, onValueChange = { chapterQuery = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Cari chapter...") }, singleLine = true)
                LazyColumn(Modifier.height(360.dp)) {
                    val filtered = chapters.filter { chapterQuery.isBlank() || Formatters.chapter(it.chapterNumber).contains(chapterQuery, ignoreCase = true) || (it.chapterTitle ?: "").contains(chapterQuery, ignoreCase = true) }
                    items(filtered, key = { it.chapterId }) { ch ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                showChapters = false
                                scope.launch { load(ch.chapterId, mangaTitle, cover, keepAuto = false) }
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Chapter ${Formatters.chapter(ch.chapterNumber)}", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            if (ch.chapterId == currentChapterId) Text("Sedang dibaca", fontSize = 10.sp, color = accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
    ) {
        Icon(icon, null, tint = komikAccent(), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun PillDivider() {
    Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)))
}

@Composable
private fun PillIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(38.dp)) {
        Icon(icon, null, tint = komikAccent().copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun PillLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.width(34.dp).height(24.dp).clip(CircleShape).background(if (active) komikAccent().copy(alpha = 0.16f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = komikAccent(), modifier = Modifier.size(18.dp))
        }
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}
