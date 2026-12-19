package nl.lumio.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import nl.lumio.tv.data.Movie
import nl.lumio.tv.data.PlayItem
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.TitleCleaner
import nl.lumio.tv.data.WatchItem

data class Spot(val movie: Boolean, val name: String, val fallback: String?)

/** De schermvullende achtergrond met titelinfo. Staat apart, zodat een andere poster alleen deze laag opnieuw tekent en niet alle rijen. */
@Composable
private fun SpotlightLayer() {
    val c = Repo.catalog
    val first = remember(c.movies, Repo.trendingMovies) {
        (Repo.trendingMovies.ifEmpty { c.movies.filter { it.poster != null } }).firstOrNull()
    }
    val featured = remember(c.movies, Repo.trendingMovies) {
        Repo.trendingMovies.ifEmpty { c.movies.filter { it.poster != null }.take(6) }.take(6)
    }
    // De slide wisselt elke 25 seconden vanzelf; staat je focus net op een poster, dan wacht hij 40 seconden.
    LaunchedEffect(featured) {
        var i = 0
        while (featured.size > 1) {
            delay(25000)
            if (System.currentTimeMillis() - Nav.spotlightAt > 40000) {
                i = (i + 1) % featured.size
                val m = featured[i]
                Nav.spotlight = Spot(true, m.name, m.poster)
            }
        }
    }
    // Even wachten tot je focus stilstaat; zo hoeft de achtergrond niet bij elke poster opnieuw te laden.
    val target = Nav.spotlight ?: first?.let { Spot(true, it.name, it.poster) }
    var spot by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (spot == null) spot = target else {
            delay(280)
            spot = target
        }
    }
    val shownSpot = spot
    if (shownSpot != null) {
        androidx.compose.animation.Crossfade(
            targetState = shownSpot,
            animationSpec = androidx.compose.animation.core.tween(700),
            label = "spotlight",
        ) { sp -> SpotlightInfo(sp) }
    }
}

@Composable
fun HomeScreen() {
    val c = Repo.catalog
    val rows = Repo.rowPrefs("home", rememberRowDefs("home"))
    val visibleRows = remember(rows) { rows.filter { it.visible } }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var watchMenu by remember { mutableStateOf<Pair<WatchItem, androidx.compose.ui.geometry.Rect>?>(null) }
    androidx.activity.compose.BackHandler(enabled = watchMenu != null) { watchMenu = null }
    // Menubalk: weg zodra je naar beneden scrolt, terug als je weer bovenaan bent. snapshotFlow volgt de scrollstand echt live.
    LaunchedEffect(listState) { listState.trackMenuBar(120) { top -> Nav.heroAtTop = top } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { Nav.heroAtTop = false; Nav.barHidden = false } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(Nav.contentFocus)
                .focusGroup(),
            contentPadding = PaddingValues(top = 110.dp, bottom = 48.dp),
        ) {
        item(key = "hero") { Box(Modifier.onFocusChanged { if (it.hasFocus) scope.launch { runCatching { listState.animateScrollToItem(0) } } }) { HeroSlider() } }
        itemsIndexed(visibleRows, key = { _, p -> p.id }) { index, p ->
          // De rij waar je op staat schuift altijd helemaal naar boven in het vak; de rij erboven verdwijnt dan netjes.
          Box(Modifier.onFocusChanged {
              if (it.hasFocus) scope.launch {
                  // Rijen zonder inhoud (hoogte 0) tellen niet mee: de eerste echte rij hoort bij de bovenkant, met het menu erboven.
                  var t = index + 1
                  val sizes = listState.layoutInfo.visibleItemsInfo.associate { v -> v.index to v.size }
                  while (t - 1 >= 1 && sizes[t - 1] == 0) t--
                  runCatching { listState.animateScrollToItem(if (t <= 1) 0 else t) }
              }
          }) {
            when (p.id) {
                "continue" -> {
                    if (Repo.continueWatching.isNotEmpty()) {
                        ContentRow("Verder kijken", Repo.continueWatching.toList()) { w -> WatchCard(w) { r -> watchMenu = w to r } }
                    }
                }
                "favorites" -> {
                    val favItems = remember(Repo.favorites.toList(), c.movies, c.shows) {
                        Repo.favorites.mapNotNull { k ->
                            when {
                                k.startsWith("m:") -> c.movies.firstOrNull { "m:${it.id}" == k }
                                k.startsWith("s:") -> c.shows.firstOrNull { "s:${it.id}" == k }
                                else -> null
                            }
                        }
                    }
                    if (favItems.isNotEmpty()) {
                        ContentRow("Favorieten", favItems) { x ->
                            when (x) {
                                is Movie -> MoviePoster(x) { Nav.open(Overlay.MovieDetail(x)) }
                                is nl.lumio.tv.data.Show -> ShowPoster(x) { Nav.open(Overlay.ShowDetail(x)) }
                                else -> {}
                            }
                        }
                    }
                }
                "trendingShows" -> if (Repo.trendingShows.isNotEmpty()) {
                    ContentRow("Trending Series", remember(Repo.trendingShows) { Repo.trendingShows.withIndex().toList() }, chevron = true, onMore = { Nav.open(Overlay.Collection("Trending Series", Repo.trendingShows)) }) { (i, s) ->
                        ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
                "trendingMovies" -> if (Repo.trendingMovies.isNotEmpty()) {
                    ContentRow("Trending Films", remember(Repo.trendingMovies) { Repo.trendingMovies.withIndex().toList() }, chevron = true, onMore = { Nav.open(Overlay.Collection("Trending Films", Repo.trendingMovies)) }) { (i, m) ->
                        MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                "recentMovies" -> if (c.movies.isNotEmpty()) {
                    ContentRow("Recent toegevoegd · Films", remember(Repo.moviesUnique) { Repo.moviesUnique.take(30) }, chevron = true, onMore = { Nav.open(Overlay.Collection("Recent toegevoegd · Films", Repo.moviesUnique.take(300))) }) { m ->
                        MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                "recentShows" -> if (c.shows.isNotEmpty()) {
                    ContentRow("Recent toegevoegd · Series", remember(Repo.showsUnique) { Repo.showsUnique.take(30) }, chevron = true, onMore = { Nav.open(Overlay.Collection("Recent toegevoegd · Series", Repo.showsUnique.take(300))) }) { s ->
                        ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
                else -> {
                    val noMissing = !Repo.sbool("show_missing", false)
                    if (p.id.startsWith("mcol:")) {
                        val id = p.id.removePrefix("mcol:")
                        val list = Repo.movieCols[id]?.filter { !(noMissing && it.id.startsWith("tmdb:")) }
                        if (!list.isNullOrEmpty()) {
                            val label = homeLabel(true, id)
                            ContentRow(label, list, chevron = true, onMore = { Nav.open(Overlay.Collection(label, list)) }) { m ->
                                MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                            }
                        }
                    } else if (p.id.startsWith("scol:")) {
                        val id = p.id.removePrefix("scol:")
                        val list = Repo.showCols[id]?.filter { !(noMissing && it.id.startsWith("tmdb:")) }
                        if (!list.isNullOrEmpty()) {
                            val label = homeLabel(false, id)
                            ContentRow(label, list, chevron = true, onMore = { Nav.open(Overlay.Collection(label, list)) }) { sh ->
                                ShowPoster(sh) { Nav.open(Overlay.ShowDetail(sh)) }
                            }
                        }
                    }
                }
            }
          }
        }
        item { ManageButton("home") }
        }
        watchMenu?.let { (w, r) -> WatchMenu(w, r) { watchMenu = null } }
    }
}

/** Dropdown bij lang indrukken van een kaart in Verder kijken. */
@Composable
private fun WatchMenu(w: WatchItem, bounds: androidx.compose.ui.geometry.Rect, onClose: () -> Unit) {
    val first = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(w.key) { runCatching { first.requestFocus() } }
    val c = Repo.catalog
    val isMovie = w.key.startsWith("movie:")
    val movie = if (isMovie) c.movies.firstOrNull { "movie:${it.id}" == w.key } else null
    val show = if (!isMovie) c.shows.firstOrNull { it.name == w.title } else null
    fun play(from: Long) {
        onClose()
        Nav.open(Overlay.Player(PlayItem(w.key, w.title, w.subtitle, w.url, w.image, false, from, w.tmdb, w.season, w.episode)))
    }
    var rootW by remember { mutableIntStateOf(0) }
    var menuW by remember { mutableIntStateOf(0) }
    var menuH by remember { mutableIntStateOf(0) }
    val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx() }
    // Dropdown boven de kaart, zoals bij het lang indrukken van een profiel; past hij daar niet, dan eronder.
    Box(Modifier.fillMaxSize().background(Color(0x55000000)).androidx_onSize { rootW = it.width }) {
        Column(
            Modifier
                .offset {
                    val x = bounds.left.toInt().coerceIn(0, (rootW - menuW).coerceAtLeast(0))
                    val above = bounds.top - menuH - gap
                    val y = if (above >= 0f) above else bounds.bottom + gap
                    androidx.compose.ui.unit.IntOffset(x, y.toInt())
                }
                .androidx_onSize { menuW = it.width; menuH = it.height }
                .width(320.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF3C4064))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MenuAction(if (w.positionMs > 0) "Hervatten" else "Afspelen", Icons.Filled.PlayArrow, modifier = Modifier.focusRequester(first)) { play(w.positionMs) }
            if (w.positionMs > 0) MenuAction("Vanaf begin", Icons.Outlined.Replay) { play(0L) }
            if (movie != null || show != null) {
                MenuAction("Meer info", Icons.Outlined.Info) {
                    onClose()
                    if (movie != null) Nav.open(Overlay.MovieDetail(movie)) else Nav.open(Overlay.ShowDetail(show!!))
                }
            }
            MenuAction("Verwijderen uit Verder kijken", Icons.Outlined.Delete, danger = true) {
                Repo.removeProgress(w.key)
                onClose()
            }
        }
    }
}

/** Knoppen onder de titelinfo: naar de pagina van de titel en als favoriet bewaren. Bereik je met omhoog vanaf de eerste rij. */
@Composable
private fun SpotlightActions(modifier: Modifier) {
    val sp = Nav.spotlight ?: Repo.trendingMovies.firstOrNull()?.let { Spot(true, it.name, it.poster) } ?: return
    val c = Repo.catalog
    val movie = if (sp.movie) c.movies.firstOrNull { it.name == sp.name } else null
    val show = if (!sp.movie) c.shows.firstOrNull { it.name == sp.name } else null
    if (movie == null && show == null) return
    val favKey = if (movie != null) "m:${movie.id}" else "s:${show!!.id}"
    val fav = favKey in Repo.favorites
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        FocusSurface(
            onClick = { if (movie != null) Nav.open(Overlay.MovieDetail(movie)) else Nav.open(Overlay.ShowDetail(show!!)) },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
            container = Color.White,
            focusedContainer = Color.White,
            focusedContent = Color.Black,
            focusedScale = 1.06f,
            showBorder = true,
        ) {
            Row(Modifier.padding(horizontal = 28.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(26.dp))
                Text("Bekijken", fontSize = 21.sp, fontWeight = FontWeight.Medium, color = Color.Black)
            }
        }
        FocusSurface(
            onClick = { Repo.toggleFav(favKey) },
            modifier = Modifier.size(52.dp),
            shape = CircleShape,
            container = Color(0x66000000),
            focusedContainer = Color.White,
            focusedContent = Color.Black,
            focusedScale = 1.1f,
            showBorder = false,
        ) {
            Icon(
                if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = "Favoriet",
                modifier = Modifier.align(Alignment.Center).size(26.dp),
            )
        }
    }
}

@Composable
private fun WatchCard(w: WatchItem, onLong: (androidx.compose.ui.geometry.Rect) -> Unit) {
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val isMovie = w.key.startsWith("movie:")
    val meta = rememberMeta(isMovie, w.title)
    val rest = ((w.durationMs - w.positionMs) / 60000).toInt()
    val isNext = w.positionMs == 0L
    val subtitle = listOfNotNull(w.subtitle.ifBlank { null }, if (isNext) "volgende aflevering" else "nog $rest min").joinToString(" · ")
    LandscapeCard(
        image = meta?.backdrop ?: w.image,
        title = meta?.title ?: w.title,
        subtitle = subtitle,
        progress = if (isNext) null else w.positionMs.toFloat() / w.durationMs,
        logo = meta?.logo,
        onLongClick = { onLong(bounds) },
        modifier = Modifier.onGloballyPositioned { bounds = it.boundsInRoot() },
    ) {
        val movie = if (w.key.startsWith("movie:")) Repo.catalog.movies.firstOrNull { "movie:${it.id}" == w.key } else null
        if (movie != null && !Repo.sbool("src_continue", true)) {
            Nav.open(Overlay.MovieDetail(movie)) // eerst naar de filmpagina, met bronkeuze
        } else {
            Nav.open(Overlay.Player(PlayItem(w.key, w.title, w.subtitle, w.url, w.image, false, w.positionMs, w.tmdb, w.season, w.episode)))
        }
    }
}

@Composable
private fun SpotlightInfo(sp: Spot) {
    val meta = rememberMeta(sp.movie, sp.name)
    val cleaned = remember(sp.name) { TitleCleaner.clean(sp.name) }
    val title = if (Repo.sbool("clean_titles", true)) meta?.title ?: cleaned.title else sp.name
    val year = meta?.year ?: cleaned.year
    val metaLine = listOfNotNull(
        if (sp.movie) "Film" else "Serie",
        meta?.genres?.take(2)?.joinToString(", ")?.ifBlank { null },
        year,
        meta?.runtime?.takeIf { it > 0 }?.let { "${it / 60} u, ${it % 60} m".replace("0 u, ", "") },
    ).joinToString("  •  ")
    val backdropUrl = meta?.backdrop ?: sp.fallback
    LaunchedEffect(backdropUrl) { if (backdropUrl != null) Repo.ambient = backdropUrl }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tintRaw by remember(backdropUrl) { mutableStateOf(Color(0xFF060908)) }
    val tint by androidx.compose.animation.animateColorAsState(tintRaw, androidx.compose.animation.core.tween(600), label = "tint")
    Box(Modifier.fillMaxSize().background(tint)) {
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                model = coil.request.ImageRequest.Builder(ctx).data(backdropUrl).size(960, 540).allowHardware(false).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopEnd,
                onSuccess = { st ->
                    val bmp = (st.result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                    if (bmp != null) runCatching {
                        // Gemiddelde kleur van de onderste helft, donker gemaakt als achtergrondkleur.
                        val half = android.graphics.Bitmap.createBitmap(bmp, 0, bmp.height / 2, bmp.width, bmp.height / 2)
                        val px = android.graphics.Bitmap.createScaledBitmap(half, 1, 1, true).getPixel(0, 0)
                        val r = android.graphics.Color.red(px); val g = android.graphics.Color.green(px); val b = android.graphics.Color.blue(px)
                        tintRaw = Color((r * 0.32f).toInt().coerceIn(0, 255), (g * 0.32f).toInt().coerceIn(0, 255), (b * 0.32f).toInt().coerceIn(0, 255))
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xD9000000), 0.45f to Color(0x80000000), 0.8f to Color.Transparent)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x55000000), 0.3f to Color.Transparent, 0.55f to Color.Transparent, 0.8f to tint.copy(alpha = 0.7f), 1f to tint)))
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 64.dp, bottom = 430.dp).width(680.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            if (meta?.logo != null) {
                AsyncImage(
                    model = meta.logo,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier.height(120.dp).width(420.dp),
                )
            } else {
                Text(title, fontSize = 56.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (metaLine.isNotEmpty()) Text(metaLine, fontSize = 22.sp, color = Color(0xFFE3E9E3), modifier = Modifier.padding(top = 14.dp))
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (meta?.imdb != null && meta.imdb > 0) ScoreChip("IMDb", formatRating(meta.imdb), Color(0xFFF5C518))
                if (meta?.rt != null && meta.rt > 0) ScoreChip("RT", "${meta.rt}%", Color(0xFFFA320A))
                if (meta != null && meta.rating > 0) ScoreChip("TMDB", formatRating(meta.rating), Color(0xFF5AB0E0))
            }
            val overview = meta?.overview.orEmpty()
            if (overview.isNotEmpty()) {
                Text(overview, fontSize = 21.sp, lineHeight = 30.sp, color = Color(0xFFE0E6E0), maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun ScoreChip(label: String, value: String, color: Color) {
    Row(
        Modifier.background(Color(0x73000000), androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.width(6.dp))
        Text(value, fontSize = 21.sp)
    }
}

private fun Modifier.androidx_onSize(block: (androidx.compose.ui.unit.IntSize) -> Unit): Modifier = this.onSizeChanged(block)
