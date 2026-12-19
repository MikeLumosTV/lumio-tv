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
import androidx.compose.foundation.lazy.items
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.width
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

    Column(Modifier.fillMaxSize().padding(top = 168.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        // Zendergids: zoekt in de programma's van de eerste zenders (komt uit de gidscache, wordt zo nodig aangevuld).
        val epgHits by produceState(emptyList<Pair<nl.lumio.tv.data.Channel, nl.lumio.tv.data.EpgItem>>(), debounced, c) {
            value = emptyList()
            if (debounced.length < 2) return@produceState
            val now = System.currentTimeMillis() / 1000
            val found = java.util.concurrent.ConcurrentLinkedQueue<Pair<nl.lumio.tv.data.Channel, nl.lumio.tv.data.EpgItem>>()
            kotlinx.coroutines.coroutineScope {
                c.channels.take(60).map { ch ->
                    launch {
                        Repo.epg(ch, 3).filter { it.end > now && it.title.contains(debounced, ignoreCase = true) }.forEach { found.add(ch to it) }
                        value = found.sortedBy { it.second.start }.take(12)
                    }
                }
            }
        }
        var filter by remember { mutableStateOf(0) }
        val showMovies = filter == 0 || filter == 1
        val showShows = filter == 0 || filter == 2
        val showLive = filter == 0 || filter == 3
        val showGuide = filter == 0 || filter == 4
        // Beste resultaat: eerst een exacte titel, dan een titel die ermee begint, daarna de hoogste waardering.
        val best: Any? = remember(movies, shows, filter, debounced) {
            fun rank(n: String): Int {
                val t = TitleCleaner.clean(n).title
                return if (t.equals(debounced, true)) 0 else if (t.startsWith(debounced, true)) 1 else 2
            }
            val cands = buildList<Triple<Any, Int, Double>> {
                if (showMovies) movies.forEach { add(Triple(it, rank(it.name), it.rating)) }
                if (showShows) shows.forEach { add(Triple(it, rank(it.name), it.rating)) }
            }
            cands.minWithOrNull(compareBy<Triple<Any, Int, Double>> { it.second }.thenByDescending { it.third })?.first
        }
        LazyColumn(modifier = Modifier.focusRequester(results).focusGroup(), contentPadding = PaddingValues(bottom = 48.dp)) {
            item {
                Row(Modifier.padding(horizontal = 64.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Alles" to movies.size + shows.size + channels.size + epgHits.size, "Films" to movies.size, "Series" to shows.size, "Live TV" to channels.size, "TV Gids" to epgHits.size)
                        .forEachIndexed { i, (label, n) ->
                            FocusSurface(
                                onClick = { filter = i },
                                shape = RoundedCornerShape(19.dp),
                                container = if (filter == i) Color.White else Color(0x24FFFFFF),
                                focusedContainer = Color.White,
                                focusedContent = Color(0xFF222222),
                                focusedScale = 1.05f,
                                showBorder = false,
                            ) {
                                Row(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                                    TvText(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (filter == i) Color(0xFF222222) else Color.Unspecified)
                                    TvText("  $n", fontSize = 16.sp, color = if (filter == i) Color(0x99222222) else Color(0x99FFFFFF))
                                }
                            }
                        }
                }
            }
            if (best != null) item {
                Column(Modifier.padding(top = 10.dp)) {
                    TvText("BESTE RESULTAAT", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD4D8E6), modifier = Modifier.padding(horizontal = 64.dp, vertical = 6.dp))
                    BestResultCard(best)
                }
            }
            if (showGuide && epgHits.isNotEmpty()) item {
                Column(Modifier.padding(top = 14.dp)) {
                    TvText("OP TV \u00b7 NU EN STRAKS", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD4D8E6), modifier = Modifier.padding(horizontal = 64.dp, vertical = 6.dp))
                    androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 64.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(epgHits.size) { i -> EpgHitCard(epgHits[i].first, epgHits[i].second) }
                    }
                }
            }
            if (showShows && shows.isNotEmpty()) item {
                ContentRow("Series", shows) { s -> ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) } }
            }
            if (showMovies && movies.isNotEmpty()) item {
                ContentRow("Films", movies) { m -> MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) } }
            }
            if (showLive && channels.isNotEmpty()) item {
                ContentRow("Zenders", channels) { ch ->
                    PosterCard(ch.logo, ch.label) {
                        Nav.open(Overlay.Player(PlayItem("live:${ch.id}", ch.name, "Live", ch.url, ch.logo, true)))
                    }
                }
            }
        }
    }
}

/** Grote kaart voor het beste zoekresultaat; drukken opent de film- of seriepagina. */
@Composable
private fun BestResultCard(item: Any) {
    val movie = item as? Movie
    val show = item as? Show
    val name = movie?.name ?: show?.name ?: return
    val meta = rememberMeta(movie != null, name)
    val title = if (Repo.sbool("clean_titles", true)) meta?.title ?: TitleCleaner.clean(name).title else name
    val year = meta?.year
    val score = (meta?.rating ?: movie?.rating ?: show?.rating)?.takeIf { it > 0 }
    val line = listOfNotNull(if (movie != null) "Film" else "Serie", year, score?.let { "\u2605 " + String.format(java.util.Locale("nl", "NL"), "%.1f", it) }).joinToString(" \u00b7 ")
    val overview = meta?.overview?.takeIf { it.isNotBlank() } ?: show?.plot.orEmpty()
    val img = meta?.backdrop ?: meta?.poster ?: movie?.poster ?: show?.cover
    FocusSurface(
        onClick = { if (movie != null) Nav.open(Overlay.MovieDetail(movie)) else if (show != null) Nav.open(Overlay.ShowDetail(show)) },
        modifier = Modifier.padding(horizontal = 64.dp).fillMaxWidth().height(190.dp),
        shape = RoundedCornerShape(20.dp),
        container = Color(0xFF2A2E4A),
        focusedContainer = Color(0xFF2A2E4A),
        focusedScale = 1.02f,
    ) {
        if (img != null) AsyncImage(model = img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF21E223C), 0.45f to Color(0xD91E223C), 1f to Color(0x151E223C))))
        Column(Modifier.align(Alignment.CenterStart).padding(start = 32.dp, end = 360.dp)) {
            TvText(line, fontSize = 16.sp, color = Color(0xFFC9CED8))
            TvText(title, fontSize = 44.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))
            if (overview.isNotBlank()) TvText(overview, fontSize = 16.sp, color = Color(0xFFD4D8E6), maxLines = 2)
        }
    }
}

/** Programma uit de zendergids: zenderlogo, titel, tijd, en "NU LIVE" of de starttijd. Drukken speelt de zender af. */
@Composable
private fun EpgHitCard(ch: nl.lumio.tv.data.Channel, e: nl.lumio.tv.data.EpgItem) {
    val now = System.currentTimeMillis() / 1000
    val live = e.start <= now
    val fmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
    val dayFmt = remember { java.text.SimpleDateFormat("EEE HH:mm", java.util.Locale("nl", "NL")) }
    val startTxt = if (e.start - now < 12 * 3600) fmt.format(java.util.Date(e.start * 1000)) else dayFmt.format(java.util.Date(e.start * 1000))
    FocusSurface(
        onClick = { Nav.open(Overlay.Player(PlayItem("live:${ch.id}", ch.name, "Live", ch.url, ch.logo, true))) },
        modifier = Modifier.width(430.dp).height(72.dp),
        shape = RoundedCornerShape(16.dp),
        container = Color(0x24FFFFFF),
        focusedContainer = Color(0x40FFFFFF),
        focusedScale = 1.04f,
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(46.dp).background(Color(0x40000000), RoundedCornerShape(10.dp))) {
                if (ch.logo != null) AsyncImage(model = ch.logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(5.dp))
            }
            Column(Modifier.weight(1f)) {
                TvText(e.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                TvText(ch.label + " \u00b7 " + fmt.format(java.util.Date(e.start * 1000)) + "\u2013" + fmt.format(java.util.Date(e.end * 1000)), fontSize = 14.sp, color = Color(0xFFC9CED8), maxLines = 1)
            }
            Box(Modifier.background(if (live) Color(0xFFE5484D) else Color(0x33FFFFFF), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                TvText(if (live) "NU LIVE" else startTxt, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
