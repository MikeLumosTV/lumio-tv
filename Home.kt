package nl.lumio.tv.ui

import androidx.compose.foundation.background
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

@Composable
fun HomeScreen() {
    val c = Repo.catalog
    val featured = remember(c.movies, Repo.trendingMovies) {
        Repo.trendingMovies.ifEmpty { c.movies.filter { it.poster != null }.take(6) }.take(6)
    }
    val rows = Repo.rowPrefs("home", rememberRowDefs("home"))
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        if (featured.isNotEmpty()) {
            item { Hero(featured) }
        } else {
            item { Spacer(Modifier.height(110.dp)) }
        }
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
                    ContentRow("Recent toegevoegd · Films", c.movies.take(30), chevron = true) { m ->
                        MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                "recentShows" -> if (c.shows.isNotEmpty()) {
                    ContentRow("Recent toegevoegd · Series", c.shows.take(30), chevron = true) { s ->
                        ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
            }
        }
        item { ManageButton("home") }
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
private fun Hero(list: List<Movie>) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(list) {
        while (true) {
            delay(8000)
            index = (index + 1) % list.size
        }
    }
    val movie = list[index.coerceIn(0, list.lastIndex)]
    val meta = rememberMeta(true, movie.name)
    val cleaned = remember(movie.name) { TitleCleaner.clean(movie.name) }
    val title = if (Repo.sbool("clean_titles", true)) meta?.title ?: cleaned.title else movie.name
    val year = meta?.year ?: cleaned.year
    val metaLine = listOfNotNull(
        year,
        meta?.genres?.take(3)?.joinToString(", ")?.ifBlank { null },
        meta?.runtime?.let { "$it min" },
    ).joinToString(" · ")
    val overview = meta?.overview.orEmpty()
    val backdropUrl = meta?.backdrop ?: movie.poster
    LaunchedEffect(backdropUrl) { if (backdropUrl != null) Repo.ambient = backdropUrl }

    FocusSurface(
        onClick = { Nav.open(Overlay.MovieDetail(movie)) },
        modifier = Modifier
            .fillMaxWidth()
            .height(400.dp),
        shape = RoundedCornerShape(0.dp),
        container = Color.Transparent,
        focusedContainer = Color.Transparent,
        focusedScale = 1f,
        showBorder = false,
    ) {
        AsyncImage(
            model = meta?.backdrop ?: movie.poster,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x99000000),
                        0.55f to Color(0x66000000),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .width(720.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (meta?.logo != null) {
                AsyncImage(
                    model = meta.logo,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(84.dp)
                        .width(380.dp),
                )
            } else {
                Text(title, fontSize = 48.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
            }
            if (metaLine.isNotEmpty()) {
                Text(metaLine, fontSize = 20.sp, color = Color(0xFFE3E9E3), modifier = Modifier.padding(top = 10.dp))
            }
            if (meta != null && meta.rating > 0) {
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x1FFFFFFF))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("TMDB", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Color(0xFF5AB0E0))
                    Spacer(Modifier.width(8.dp))
                    Text(formatRating(meta.rating), fontSize = 18.sp)
                }
            }
            if (overview.isNotEmpty()) {
                Text(
                    overview,
                    fontSize = 19.sp,
                    color = Color(0xFFD3DAD3),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                list.indices.forEach { i ->
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(if (i == index) 28.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (i == index) Color.White else Color(0xFF6B756C)),
                    )
                }
            }
        }
    }
}
