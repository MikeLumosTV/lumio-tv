package nl.lumio.tv.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.lumio.tv.data.Repo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text

private fun hideMissing() = !Repo.sbool("show_missing", false)

@Composable
fun MoviesScreen() {
    val c = Repo.catalog
    if (c.movies.isEmpty() && Repo.trendingMovies.isEmpty()) {
        EmptyState("Geen films gevonden. Controleer je verbinding bij Instellingen.")
        return
    }
    val rows = catPrefs("films", rememberRowDefs("films"))
    val noMissing = hideMissing()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(listState) { listState.trackMenuBar(60) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { Nav.barHidden = false } }
    LazyColumn(Modifier.fillMaxSize().focusRequester(Nav.contentFocus).focusGroup(), state = listState, contentPadding = PaddingValues(top = 156.dp, bottom = 48.dp)) {
        item {
            // Ook de genreknoppen scrollen helemaal naar boven, zodat het menu weer verschijnt.
            Box(Modifier.onFocusChanged { if (it.hasFocus) scope.launch { runCatching { listState.animateScrollToItem(0) } } }) { GenreFilter(true) }
        }
        itemsIndexed(rows.filter { it.visible }, key = { _, p -> p.id }) { index, p ->
            // Terug op de eerste rij: helemaal naar boven scrollen, zodat het menu weer verschijnt.
            Box(Modifier.onFocusChanged { if (it.hasFocus && index == 0) scope.launch { runCatching { listState.animateScrollToItem(0) } } }) {
            when {
                p.id == "trending" -> if (Repo.trendingMovies.isNotEmpty()) {
                    ContentRow("Trending Films", Repo.trendingMovies.withIndex().toList(), chevron = true, onMore = { Nav.open(Overlay.Collection("Trending Films", Repo.trendingMovies)) }) { (i, m) ->
                        MoviePoster(m, rank = i + 1) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                p.id == "recent" -> ContentRow("Recent toegevoegd", Repo.moviesUnique.take(30), chevron = true, onMore = { Nav.open(Overlay.Collection("Recent toegevoegd · Films", Repo.moviesUnique.take(300))) }) { m ->
                    MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                }
                p.id.startsWith("pl:") -> {
                    val cid = p.id.removePrefix("pl:")
                    val list = remember(c.movies, cid) { c.movies.filter { it.categoryId == cid }.sortedByDescending { it.added } }
                    if (list.isNotEmpty()) {
                        val label = Repo.catName(c.movieCategories.firstOrNull { it.id == cid }?.name) ?: "Map"
                        ContentRow(label, list.take(40), chevron = true, onMore = { Nav.open(Overlay.Collection(label, list.take(300))) }) { m ->
                            MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                        }
                    }
                }
                p.id.startsWith("col:") -> {
                    val id = p.id.removePrefix("col:")
                    val list = Repo.movieCols[id]?.filter { !(noMissing && it.id.startsWith("tmdb:")) }
                    if (!list.isNullOrEmpty()) {
                        val label = nl.lumio.tv.data.Collections.movies.firstOrNull { it.id == id }?.label ?: id
                        ContentRow(label, list, chevron = true, onMore = { Nav.open(Overlay.Collection(label, list)) }) { m ->
                            MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                        }
                    }
                }
            }
            }
        }
        item { ManageButton("films") }
    }
}

@Composable
fun ShowsScreen() {
    val c = Repo.catalog
    if (c.shows.isEmpty() && Repo.trendingShows.isEmpty()) {
        EmptyState("Geen series gevonden. Controleer je verbinding bij Instellingen.")
        return
    }
    val rows = catPrefs("series", rememberRowDefs("series"))
    val noMissing = hideMissing()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(listState) { listState.trackMenuBar(60) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { Nav.barHidden = false } }
    LazyColumn(Modifier.fillMaxSize().focusRequester(Nav.contentFocus).focusGroup(), state = listState, contentPadding = PaddingValues(top = 156.dp, bottom = 48.dp)) {
        item {
            Box(Modifier.onFocusChanged { if (it.hasFocus) scope.launch { runCatching { listState.animateScrollToItem(0) } } }) { GenreFilter(false) }
        }
        itemsIndexed(rows.filter { it.visible }, key = { _, p -> p.id }) { index, p ->
            // Terug op de eerste rij: helemaal naar boven scrollen, zodat het menu weer verschijnt.
            Box(Modifier.onFocusChanged { if (it.hasFocus && index == 0) scope.launch { runCatching { listState.animateScrollToItem(0) } } }) {
            when {
                p.id == "trending" -> if (Repo.trendingShows.isNotEmpty()) {
                    ContentRow("Trending Series", Repo.trendingShows.withIndex().toList(), chevron = true, onMore = { Nav.open(Overlay.Collection("Trending Series", Repo.trendingShows)) }) { (i, s) ->
                        ShowPoster(s, rank = i + 1) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
                p.id == "recent" -> ContentRow("Recent toegevoegd", Repo.showsUnique.take(30), chevron = true, onMore = { Nav.open(Overlay.Collection("Recent toegevoegd · Series", Repo.showsUnique.take(300))) }) { s ->
                    ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                }
                p.id.startsWith("pl:") -> {
                    val cid = p.id.removePrefix("pl:")
                    val list = remember(c.shows, cid) { c.shows.filter { it.categoryId == cid }.sortedByDescending { it.added } }
                    if (list.isNotEmpty()) {
                        val label = Repo.catName(c.showCategories.firstOrNull { it.id == cid }?.name) ?: "Map"
                        ContentRow(label, list.take(40), chevron = true, onMore = { Nav.open(Overlay.Collection(label, list.take(300))) }) { sh ->
                            ShowPoster(sh) { Nav.open(Overlay.ShowDetail(sh)) }
                        }
                    }
                }
                p.id.startsWith("col:") -> {
                    val id = p.id.removePrefix("col:")
                    val list = Repo.showCols[id]?.filter { !(noMissing && it.id.startsWith("tmdb:")) }
                    if (!list.isNullOrEmpty()) {
                        val label = nl.lumio.tv.data.Collections.shows.firstOrNull { it.id == id }?.label ?: id
                        ContentRow(label, list, chevron = true, onMore = { Nav.open(Overlay.Collection(label, list)) }) { s ->
                            ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                        }
                    }
                }
            }
            }
        }
        item { ManageButton("series") }
    }
}

/** Genre-knoppen bovenaan Films en Series: kies er meerdere en zie alleen titels die bij allemaal passen. */
@Composable
private fun GenreFilter(movie: Boolean) {
    val selected = remember { mutableStateListOf<String>() }
    val movies = Repo.moviesUnique
    val shows = Repo.showsUnique
    val names: List<String> = remember(movies, shows, movie) { if (movie) movies.map { it.name } else shows.map { it.name } }
    val bucket = Repo.metas.size / 25
    val genres = remember(names, bucket) {
        val counts = HashMap<String, Int>()
        names.take(3000).forEach { n -> Repo.metas[Repo.metaKey(movie, n)]?.genres?.forEach { g -> if (g.isNotBlank()) counts[g] = (counts[g] ?: 0) + 1 } }
        counts.entries.sortedByDescending { it.value }.take(16).map { it.key }.sorted()
    }
    if (genres.isEmpty()) return
    // Titels zonder gegevens even aanvullen, zodat de uitkomst gaandeweg vollediger wordt.
    LaunchedEffect(selected.toList(), names) {
        if (selected.isNotEmpty()) names.take(120).forEach { n -> if (Repo.metas[Repo.metaKey(movie, n)] == null) Repo.ensureMeta(movie, n) }
    }
    Column(Modifier.padding(start = 64.dp, end = 64.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        genres.chunked(8).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                line.forEach { g ->
                    val on = g in selected
                    FocusSurface(
                        onClick = { if (on) selected.remove(g) else selected.add(g) },
                        modifier = Modifier.width(128.dp),
                        shape = RoundedCornerShape(20.dp),
                        container = if (on) Color(0x38FFFFFF) else Color(0x14FFFFFF),
                        focusedContainer = Color.White,
                        focusedContent = Color.Black,
                        focusedScale = 1.05f,
                        showBorder = false,
                    ) {
                        Text(
                            g,
                            fontSize = 18.sp,
                            fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                            color = if (on) Color.Unspecified else Color(0xFF8E9498),
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(vertical = 9.dp, horizontal = 6.dp),
                        )
                    }
                }
            }
        }
    }
    if (selected.isNotEmpty()) {
        val label = "Resultaten voor: " + selected.joinToString(", ")
        if (movie) {
            val list = movies.filter { m -> Repo.metas[Repo.metaKey(true, m.name)]?.genres?.containsAll(selected) == true }.take(60)
            if (list.isEmpty()) Text("Nog geen titels gevonden. Even geduld, de gegevens worden opgehaald.", fontSize = 18.sp, color = Color(0xFF8E9498), modifier = Modifier.padding(start = 64.dp, top = 8.dp, bottom = 8.dp))
            else ContentRow(label, list) { m -> MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) } }
        } else {
            val list = shows.filter { sh -> Repo.metas[Repo.metaKey(false, sh.name)]?.genres?.containsAll(selected) == true }.take(60)
            if (list.isEmpty()) Text("Nog geen titels gevonden. Even geduld, de gegevens worden opgehaald.", fontSize = 18.sp, color = Color(0xFF8E9498), modifier = Modifier.padding(start = 64.dp, top = 8.dp, bottom = 8.dp))
            else ContentRow(label, list) { sh -> ShowPoster(sh) { Nav.open(Overlay.ShowDetail(sh)) } }
        }
    }
}
