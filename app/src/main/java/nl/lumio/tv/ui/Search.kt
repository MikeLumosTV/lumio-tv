package nl.lumio.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text as TvText
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.lumio.tv.data.Collections
import nl.lumio.tv.data.Movie
import nl.lumio.tv.data.Show
import nl.lumio.tv.data.TitleCleaner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.tv.material3.Icon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import nl.lumio.tv.data.PlayItem
import nl.lumio.tv.data.Repo

@Composable
fun SearchScreen() {
    var query by remember { mutableStateOf("") }
    var debounced by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val results = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(query) {
        delay(300)
        debounced = query.trim()
    }
    val c = Repo.catalog
    val movies = remember(debounced, c) {
        if (debounced.length < 2) emptyList() else Repo.moviesUnique.filter { it.name.contains(debounced, ignoreCase = true) }.take(30)
    }
    val shows = remember(debounced, c) {
        if (debounced.length < 2) emptyList() else Repo.showsUnique.filter { it.name.contains(debounced, ignoreCase = true) }.take(30)
    }
    val channels = remember(debounced, c) {
        if (debounced.length < 2) emptyList() else c.channels.filter { it.name.contains(debounced, ignoreCase = true) }.take(30)
    }

    Column(Modifier.fillMaxSize().padding(top = 128.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val voice = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { res ->
            val text = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!text.isNullOrBlank()) query = text
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
                androidx.compose.material3.TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { androidx.compose.material3.Text("Zoek films, series en zenders", color = Color(0xFFB4B8C8)) },
                    leadingIcon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Search, contentDescription = null, tint = Color(0xFFD0D3E0)) },
                    singleLine = true,
                    shape = RoundedCornerShape(30.dp),
                    colors = androidx.compose.material3.TextFieldDefaults.colors(
                        focusedContainerColor = Color(0x38FFFFFF),
                        unfocusedContainerColor = Color(0x26FFFFFF),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = Color.White,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus)
                        // Omlaag in het zoekveld gaat naar de resultaten of tegels eronder.
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && ev.key == androidx.compose.ui.input.key.Key.DirectionDown) {
                                runCatching { results.requestFocus() }.isSuccess
                            } else false
                        },
                )
            }
            FocusSurface(
                onClick = {
                    runCatching {
                        voice.launch(
                            android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "nl-NL")
                                .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Zeg wat je zoekt"),
                        )
                    }
                },
                modifier = Modifier.size(60.dp),
                shape = CircleShape,
                container = Color(0x33FFFFFF),
                focusedContainer = Color.White,
                focusedContent = Color.Black,
                focusedScale = 1.08f,
                showBorder = false,
            ) {
                Icon(Icons.Outlined.Mic, contentDescription = "Spraak", modifier = Modifier.align(Alignment.Center).size(30.dp))
            }
        }
        if (debounced.length < 2 && query.isBlank()) {
            CategoryGrid(results)
            return@Column
        }
        LazyColumn(modifier = Modifier.focusRequester(results).focusGroup(), contentPadding = PaddingValues(bottom = 48.dp)) {
            if (shows.isNotEmpty()) item {
                ContentRow("Series", shows) { s -> ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) } }
            }
            if (movies.isNotEmpty()) item {
                ContentRow("Films", movies) { m -> MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) } }
            }
            if (channels.isNotEmpty()) item {
                ContentRow("Zenders", channels) { ch ->
                    PosterCard(ch.logo, ch.label) {
                        Nav.open(Overlay.Player(PlayItem("live:${ch.id}", ch.name, "Live", ch.url, ch.logo, true)))
                    }
                }
            }
        }
    }
}

private data class Tile(val key: String, val label: String, val sub: String?, val items: List<Any>)

private fun yearOf(m: Movie): Int? = (TitleCleaner.clean(m.name).year ?: m.year)?.take(4)?.toIntOrNull()

/** Zoeken zonder tekst: een raster met categorieën (Trending, Populair, genres, decennia). */
@Composable
private fun CategoryGrid(requester: FocusRequester) {
    val showMissing = Repo.sbool("show_missing", false)
    val decades by produceState(emptyList<Tile>(), Repo.uniqueMovies) {
        value = withContext(Dispatchers.Default) {
            val list = Repo.moviesUnique.mapNotNull { m -> yearOf(m)?.let { m to it } }
            listOf(
                Tile("old", "Oude klassiekers", "voor 1980", list.filter { it.second < 1980 }.sortedByDescending { it.first.rating }.map { it.first }.take(80)),
                Tile("80", "Jaren 80", "Films", list.filter { it.second in 1980..1989 }.sortedByDescending { it.first.rating }.map { it.first }.take(80)),
                Tile("90", "Jaren 90", "Films", list.filter { it.second in 1990..1999 }.sortedByDescending { it.first.rating }.map { it.first }.take(80)),
            ).filter { it.items.isNotEmpty() }
        }
    }
    val tiles = remember(Repo.movieCols, Repo.showCols, Repo.trendingMovies, Repo.trendingShows, decades, showMissing) {
        fun mv(id: String) = Repo.movieCols[id].orEmpty().filter { showMissing || !it.id.startsWith("tmdb:") }
        fun sh(id: String) = Repo.showCols[id].orEmpty().filter { showMissing || !it.id.startsWith("tmdb:") }
        buildList {
            add(Tile("ts", "Trending series", null, Repo.trendingShows))
            add(Tile("pm", "Populaire films", null, mv("popular")))
            add(Tile("tm", "Trending films", null, Repo.trendingMovies))
            add(Tile("trm", "Hoogst beoordeelde films", null, mv("top")))
            add(Tile("trs", "Hoogst beoordeelde series", null, sh("top")))
            add(Tile("ps", "Populaire series", null, sh("popular")))
            add(Tile("np", "Nu in de bioscoop", null, mv("new")))
            add(Tile("ot", "Nu op tv", "Series", sh("new")))
            addAll(decades)
            Collections.movies.filter { it.id.startsWith("g") }.forEach { add(Tile("m${it.id}", it.label, "Films", mv(it.id))) }
            Collections.shows.filter { it.id.startsWith("g") }.forEach { add(Tile("s${it.id}", it.label, "Series", sh(it.id))) }
        }.filter { it.items.isNotEmpty() }
    }
    if (tiles.isEmpty()) {
        EmptyState("Typ om te zoeken in je films, series en zenders.")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        modifier = Modifier.fillMaxSize().focusRequester(requester).focusGroup(),
        contentPadding = PaddingValues(start = 64.dp, end = 64.dp, top = 12.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(tiles, key = { it.key }) { t -> TileCard(t) }
    }
}

@Composable
private fun TileCard(t: Tile) {
    val first = t.items.firstOrNull()
    val isMovie = first is Movie
    val name = when (first) { is Movie -> first.name; is Show -> first.name; else -> "" }
    val meta = if (first != null) rememberMeta(isMovie, name) else null
    val fallback = when (first) { is Movie -> first.poster; is Show -> first.cover; else -> null }
    FocusSurface(
        onClick = { Nav.open(Overlay.Collection(t.label + (t.sub?.let { " · $it" } ?: ""), t.items)) },
        modifier = Modifier.fillMaxWidth().height(116.dp),
        shape = RoundedCornerShape(17.dp),
        focusedScale = 1.08f,
    ) {
        AsyncImage(model = meta?.backdrop ?: fallback, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x22000000), 1f to Color(0xCC000000))))
        androidx.compose.foundation.layout.Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            TvText(t.label, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 2)
            if (t.sub != null) TvText(t.sub, fontSize = 12.sp, color = Color(0xFFD6DDD6))
        }
    }
}

/** Alle titels van een categorie in een raster. */
@Composable
fun CollectionScreen(title: String, list: List<Any>) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { fr.requestFocus() } }
    Column(Modifier.fillMaxSize().padding(top = 60.dp)) {
        TvText(title, fontSize = 32.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 64.dp, bottom = 12.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.fillMaxSize().focusRequester(fr).focusGroup(),
            contentPadding = PaddingValues(start = 64.dp, end = 64.dp, top = 8.dp, bottom = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(list.size) { i ->
                when (val x = list[i]) {
                    is Movie -> MoviePoster(x) { Nav.open(Overlay.MovieDetail(x)) }
                    is Show -> ShowPoster(x) { Nav.open(Overlay.ShowDetail(x)) }
                }
            }
        }
    }
}
