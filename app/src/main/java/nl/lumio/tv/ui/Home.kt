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
import androidx.compose.ui.draw.clip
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
            delay(15000)
            if (System.currentTimeMillis() - Nav.spotlightAt > 25000) {
                i = (i + 1) % featured.size
                val m = featured[i]
                Nav.spotlight = Spot(true, m.name, m.poster)
            }
        }
    }
    val spot = Nav.spotlight ?: first?.let { Spot(true, it.name, it.poster) }
    val rows = Repo.rowPrefs("home", rememberRowDefs("home"))
    Box(Modifier.fillMaxSize()) {
        // Schermvullende achtergrond met titelinfo; wisselt zacht mee met de poster waar je op staat.
        if (spot != null) {
            androidx.compose.animation.Crossfade(
                targetState = spot,
                animationSpec = androidx.compose.animation.core.tween(900),
                label = "spotlight",
            ) { sp -> SpotlightInfo(sp) }
        }
        LazyColumn(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(410.dp)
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
                    ContentRow("Trending Series", Repo.trendingShows.withIndex().toList(), chevron = true) { (i, s) ->
                        ShowPoster(s, rank = i + 1) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
                "trendingMovies" -> if (Repo.trendingMovies.isNotEmpty()) {
                    ContentRow("Trending Films", Repo.trendingMovies.withIndex().toList(), chevron = true) { (i, m) ->
                        MoviePoster(m, rank = i + 1) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                "recentMovies" -> if (c.movies.isNotEmpty()) {
                    ContentRow("Recent toegevoegd · Films", Repo.moviesUnique.take(30), chevron = true) { m ->
                        MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                "recentShows" -> if (c.shows.isNotEmpty()) {
                    ContentRow("Recent toegevoegd · Series", Repo.showsUnique.take(30), chevron = true) { s ->
                        ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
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
            Nav.open(Overlay.Player(PlayItem(w.key, w.title, w.subtitle, w.url, w.image, false, w.positionMs)))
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
        meta?.runtime?.let { "$it min" },
    ).joinToString(" · ")
    val backdropUrl = meta?.backdrop ?: sp.fallback
    LaunchedEffect(backdropUrl) { if (backdropUrl != null) Repo.ambient = backdropUrl }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tintRaw by remember(backdropUrl) { mutableStateOf(Color(0xFF060908)) }
    val tint by androidx.compose.animation.animateColorAsState(tintRaw, androidx.compose.animation.core.tween(600), label = "tint")
    Box(Modifier.fillMaxSize().background(tint)) {
        AsyncImage(
            model = coil.request.ImageRequest.Builder(ctx).data(backdropUrl).allowHardware(false).crossfade(true).build(),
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
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xE6000000), 0.5f to Color(0x80000000), 0.85f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66000000), 0.35f to Color.Transparent, 0.6f to tint.copy(alpha = 0.7f), 0.8f to tint)))
        Column(
            modifier = Modifier.align(Alignment.TopStart).padding(start = 64.dp, top = 100.dp).width(640.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            if (meta?.logo != null) {
                AsyncImage(
                    model = meta.logo,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier.height(84.dp).width(340.dp),
                )
            } else {
                Text(title, fontSize = 44.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (metaLine.isNotEmpty()) Text(metaLine, fontSize = 20.sp, color = Color(0xFFE3E9E3), modifier = Modifier.padding(top = 8.dp))
            if (meta != null && meta.rating > 0) {
                Row(
                    modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x1FFFFFFF)).padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("TMDB", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Color(0xFF5AB0E0))
                    Spacer(Modifier.width(8.dp))
                    Text(formatRating(meta.rating), fontSize = 17.sp)
                }
            }
            val overview = meta?.overview.orEmpty()
            if (overview.isNotEmpty()) {
                Text(overview, fontSize = 21.sp, color = Color(0xFFD3DAD3), maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
