package id.septianadi27.komikbox.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import id.septianadi27.komikbox.ui.browse.BrowseScreen
import id.septianadi27.komikbox.ui.detail.DetailScreen
import id.septianadi27.komikbox.ui.home.HomeScreen
import id.septianadi27.komikbox.ui.library.LibraryScreen
import id.septianadi27.komikbox.ui.reader.ReaderScreen
import id.septianadi27.komikbox.ui.search.SearchScreen
import id.septianadi27.komikbox.ui.theme.AppBackground
import id.septianadi27.komikbox.ui.theme.komikAccent
import kotlinx.coroutines.flow.distinctUntilChanged
import java.net.URLDecoder
import java.net.URLEncoder

class ChromeState {
    var tab by mutableIntStateOf(0)
    var collapsed by mutableStateOf(false)
    var showTabs by mutableStateOf(true)
}

data class TabSpec(val title: String, val icon: ImageVector, val route: String)

val TABS = listOf(
    TabSpec("Beranda", Icons.Default.Home, "home"),
    TabSpec("Jelajah", Icons.Default.Explore, "browse"),
    TabSpec("Cari", Icons.Default.Search, "search"),
    TabSpec("Rak", Icons.Default.Bookmarks, "library")
)

fun enc(v: String?): String = URLEncoder.encode(v ?: "", "UTF-8")
fun dec(v: String?): String = URLDecoder.decode(v ?: "", "UTF-8")

/** Amati arah gulir: turun → collapse, naik → expand. */
@Composable
fun ObserveScroll(state: LazyListState, chrome: ChromeState) {
    LaunchedEffect(state) {
        var lastY = 0
        var travelled = 0
        snapshotPair(state).collect { (index, offset) ->
            val y = index * 10000 + offset
            val delta = y - lastY
            lastY = y
            if (y < 30) {
                travelled = 0
                if (chrome.collapsed) chrome.collapsed = false
            } else if (!chrome.collapsed && delta > 0) {
                travelled += delta
                if (y > 90 && travelled > 60) {
                    travelled = 0
                    chrome.collapsed = true
                }
            } else if (chrome.collapsed && delta < 0) {
                travelled += -delta
                if (travelled > 50) {
                    travelled = 0
                    chrome.collapsed = false
                }
            } else {
                travelled = 0
            }
        }
    }
}

private fun snapshotPair(state: LazyListState) = androidx.compose.runtime.snapshotFlow {
    state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
}.distinctUntilChanged()

@Composable
fun RootNav() {
    val nav = rememberNavController()
    val chrome = remember { ChromeState() }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    LaunchedEffect(route) {
        val tabRoutes = TABS.map { it.route }
        val idx = tabRoutes.indexOf(route)
        if (idx >= 0) chrome.tab = idx
        chrome.showTabs = idx >= 0
        if (idx >= 0) chrome.collapsed = false
    }

    Box(Modifier.fillMaxSize()) {
        AppBackground()
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.fillMaxSize()) {
            composable("home") { HomeScreen(nav, chrome) }
            composable("browse") { BrowseScreen(nav, chrome) }
            composable("search") { SearchScreen(nav, chrome) }
            composable("library") { LibraryScreen(nav, chrome) }
            composable(
                "detail/{mangaId}?title={title}&cover={cover}",
                arguments = listOf(
                    navArgument("mangaId") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType; defaultValue = "" },
                    navArgument("cover") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val id = entry.arguments?.getString("mangaId").orEmpty()
                val title = dec(entry.arguments?.getString("title"))
                val cover = dec(entry.arguments?.getString("cover")).takeIf { it.isNotBlank() }
                DetailScreen(nav, id, title, cover)
            }
            composable(
                "reader/{chapterId}/{mangaId}?mangaTitle={mangaTitle}&cover={cover}&format={format}",
                arguments = listOf(
                    navArgument("chapterId") { type = NavType.StringType },
                    navArgument("mangaId") { type = NavType.StringType },
                    navArgument("mangaTitle") { type = NavType.StringType; defaultValue = "" },
                    navArgument("cover") { type = NavType.StringType; defaultValue = "" },
                    navArgument("format") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val chapterId = entry.arguments?.getString("chapterId").orEmpty()
                val mangaId = entry.arguments?.getString("mangaId").orEmpty()
                val mangaTitle = dec(entry.arguments?.getString("mangaTitle"))
                val cover = dec(entry.arguments?.getString("cover")).takeIf { it.isNotBlank() }
                val format = dec(entry.arguments?.getString("format")).takeIf { it.isNotBlank() }
                ReaderScreen(nav, chapterId, mangaId, mangaTitle, cover, format)
            }
        }

        if (chrome.showTabs) {
            FloatingTabBar(
                chrome = chrome,
                onSelect = { idx ->
                    chrome.collapsed = false
                    if (idx != chrome.tab) {
                        chrome.tab = idx
                        nav.navigate(TABS[idx].route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun FloatingTabBar(chrome: ChromeState, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val accent = komikAccent()
    val surface = MaterialTheme.colorScheme.surface
    val collapsed = chrome.collapsed

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (collapsed) {
            Row(
                Modifier
                    .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
                    .clip(CircleShape)
                    .background(surface.copy(alpha = 0.94f))
                    .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.1f))), CircleShape)
                    .clickable { chrome.collapsed = false }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(TABS[chrome.tab].icon, null, tint = accent, modifier = Modifier.size(17.dp))
                Text(TABS[chrome.tab].title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Icon(Icons.Default.KeyboardArrowUp, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        } else {
            Row(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .shadow(16.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.22f))
                    .clip(CircleShape)
                    .background(surface.copy(alpha = 0.92f))
                    .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.12f))), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TABS.forEachIndexed { index, tab ->
                    val selected = chrome.tab == index
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable { onSelect(index) }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .width(44.dp)
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tab.icon, tab.title, tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            tab.title,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** Tombol Kembali bawah (pengganti tab bar di Detail). */
@Composable
fun BottomBackPill(onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.1f))), CircleShape)
                .clickable(onClick = onBack)
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(androidx.compose.material.icons.Icons.Default.ArrowBack, null, tint = komikAccent(), modifier = Modifier.size(18.dp))
            Text("Kembali", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

fun NavHostController.openDetail(mangaId: String, title: String, cover: String?) {
    navigate("detail/$mangaId?title=${enc(title)}&cover=${enc(cover)}")
}

fun NavHostController.openReader(chapterId: String, mangaId: String, mangaTitle: String, cover: String?, format: String? = null) {
    navigate("reader/$chapterId/$mangaId?mangaTitle=${enc(mangaTitle)}&cover=${enc(cover)}&format=${enc(format)}")
}
