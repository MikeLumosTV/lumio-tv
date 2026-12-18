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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import nl.lumio.tv.data.Movie
import nl.lumio.tv.data.PlayItem
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.TitleCleaner
import nl.lumio.tv.data.WatchItem

data class Spot(val movie: Boolean, val name: String, val fallback: String?)

@Composable
fun HomeScreen() {
    val c = Repo.catalog
    val first = remember(c.movies, Repo.trendingMovies) {
        (Repo.trendingMovies.ifEmpty { c.movies.filter { it.poster != null } }).firstOrNull()
    }
    val featured = remember(c.movies, Repo.trendingMovies) {
        Repo.trendingMovies.ifEmpty { c.movies.filter { it.poster != null }.take(6) }.take(6)
    }
    // Elke 15 seconden wisselt de slide vanzelf; staat je focus net op een poster, dan wacht hij 25 seconden.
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
    val rows = Repo.rowPrefs("home", rememberRowDefs("home"))
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Terwijl je naar een andere rij scrolt, wordt de achtergrond even wazig en zoomt zacht in.
    // Alleen bij een andere rij (omlaag of omhoog), niet als je naar een andere film in dezelfde rij gaat.
    var scrolling by remember { mutableStateOf(false) }
    val firstRow = listState.firstVisibleItemIndex
    var lastRow by remember { mutableIntStateOf(firstRow) }
    LaunchedEffect(firstRow) {
        if (firstRow != lastRow) {
            lastRow = firstRow
            scrolling = true
            delay(700)
            scrolling = false
        }
    }
    val blurR by androidx.compose.animation.core.animateDpAsState(if (scrolling) 24.dp else 0.dp, androidx.compose.animation.core.tween(380), label = "bgBlur")
    val zoom by androidx.compose.animation.core.animateFloatAsState(if (scrolling) 1.07f else 1f, androidx.compose.animation.core.tween(600), label = "bgZoom")
    Box(Modifier.fillMaxSize()) {
        // Schermvullende achtergrond met titelinfo; wisselt zacht mee met de poster waar je op staat.
        val shownSpot = spot
        if (shownSpot != null) {
            androidx.compose.animation.Crossfade(
                targetState = shownSpot,
                animationSpec = androidx.compose.animation.core.tween(700),
                label = "spotlight",
            ) { sp -> SpotlightInfo(sp, blurR, zoom) }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(330.dp)
                .focusRequester(Nav.contentFocus)
                .focusGroup(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
        items(rows.filter { it.visible }, key = { it.id }) { p ->
            when (p.id) {
                "continue" -> if (Repo.continueWatching.isNotEmpty()) {
                    ContentRow("Verder kijken", Repo.continueWatching.toList()) { w -> WatchCard(w) }
                }
                "trendingShows" -> if (Repo.trendingShows.isNotEmpty()) {
                    ContentRow("Trending Series", Repo.trendingShows.withIndex().toList(), chevron = true, onMore = { Nav.open(Overlay.Collection("Trending Series", Repo.trendingShows)) }) { (i, s) ->
                        ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
                "trendingMovies" -> if (Repo.trendingMovies.isNotEmpty()) {
                    ContentRow("Trending Films", Repo.trendingMovies.withIndex().toList(), chevron = true, onMore = { Nav.open(Overlay.Collection("Trending Films", Repo.trendingMovies)) }) { (i, m) ->
                        MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                "recentMovies" -> if (c.movies.isNotEmpty()) {
                    ContentRow("Recent toegevoegd · Films", Repo.moviesUnique.take(30), chevron = true, onMore = { Nav.open(Overlay.Collection("Recent toegevoegd · Films", Repo.moviesUnique.take(300))) }) { m ->
                        MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                "recentShows" -> if (c.shows.isNotEmpty()) {
                    ContentRow("Recent toegevoegd · Series", Repo.showsUnique.take(30), chevron = true, onMore = { Nav.open(Overlay.Collection("Recent toegevoegd · Series", Repo.showsUnique.take(300))) }) { s ->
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
        item { ManageButton("home") }
        }
    }
}

@Composable
private fun WatchCard(w: WatchItem) {
    val isMovie = w.key.startsWith("movie:")
    val meta = rememberMeta(isMovie, w.title)
    val rest = ((w.durationMs - w.positionMs) / 60000).toInt()
    val subtitle = listOfNotNull(w.subtitle.ifBlank { null }, "nog $rest min").joinToString(" · ")
    LandscapeCard(
        image = meta?.backdrop ?: w.image,
        title = meta?.title ?: w.title,
        subtitle = subtitle,
        progress = w.positionMs.toFloat() / w.durationMs,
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
private fun SpotlightInfo(sp: Spot, blurRadius: androidx.compose.ui.unit.Dp = 0.dp, zoom: Float = 1f) {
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
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { scaleX = zoom; scaleY = zoom }
                .blur(blurRadius, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded),
        ) {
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
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 64.dp, bottom = 396.dp).width(680.dp),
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
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.width(6.dp))
        Text(value, fontSize = 21.sp)
    }
}
