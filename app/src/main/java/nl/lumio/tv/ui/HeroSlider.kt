package nl.lumio.tv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import nl.lumio.tv.data.Movie
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.Show
import nl.lumio.tv.data.TitleCleaner

/** Eén suggestie in de slider: een film of een serie uit je eigen playlist. */
private class Slide(val movie: Movie?, val show: Show?) {
    val isMovie get() = movie != null
    val name get() = movie?.name ?: show?.name.orEmpty()
    val image get() = movie?.poster ?: show?.cover
    val favKey get() = if (movie != null) "m:${movie.id}" else "s:${show!!.id}"
    val rating get() = movie?.rating ?: show?.rating ?: 0.0
    val plot get() = show?.plot
}

/** Suggesties: trending titels die echt in je playlist staan, films en series om en om. Zonder TMDB-sleutel de nieuwste met poster. */
@Composable
private fun rememberSlides(): List<Slide> {
    val c = Repo.catalog
    return remember(c.movies, c.shows, Repo.trendingMovies, Repo.trendingShows) {
        val m = Repo.trendingMovies.filter { !it.id.startsWith("tmdb:") }.map { Slide(it, null) }
        val s = Repo.trendingShows.filter { !it.id.startsWith("tmdb:") }.map { Slide(null, it) }
        val mixed = buildList {
            var i = 0
            while (i < m.size || i < s.size) {
                if (i < m.size) add(m[i])
                if (i < s.size) add(s[i])
                i++
            }
        }.take(12)
        mixed.ifEmpty {
            (c.movies.filter { it.poster != null }.take(3).map { Slide(it, null) } + c.shows.filter { it.cover != null }.take(3).map { Slide(null, it) })
        }
    }
}

/** Hoogte van de slide, gemeten vanaf de bovenkant van het scherm. Het achterliggende deel loopt tot achter het menu. */
private val HeroHeight = 500.dp
private val TopPad = 110.dp

@Composable
fun HeroSlider() {
    val all = rememberSlides()
    // Zorg dat van alle kandidaten de TMDB-gegevens geladen worden.
    LaunchedEffect(all) { all.forEach { runCatching { Repo.ensureMeta(it.isMovie, it.name) } } }
    // Alleen slides tonen die compleet zijn: beschrijving, score en een groot beeld.
    val slides = all.filter { sl ->
        val m = Repo.metas[Repo.metaKey(sl.isMovie, sl.name)]
        val ov = (m?.overview?.takeIf { it.isNotBlank() } ?: sl.plot).orEmpty()
        val rt = m?.rating?.takeIf { it > 0 } ?: sl.rating
        val img = m?.backdrop ?: sl.image
        ov.isNotBlank() && rt > 0 && img != null
    }.take(6)
    if (slides.isEmpty()) return
    var index by remember { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf(false) }
    val safe = index.coerceIn(0, slides.size - 1)
    fun go(d: Int) { index = (safe + d + slides.size) % slides.size }

    // Wisselt elke 9 seconden vanzelf, behalve terwijl je de knoppen gebruikt.
    LaunchedEffect(slides, safe, focused) {
        if (slides.size > 1 && !focused) {
            delay(9000)
            index = (safe + 1) % slides.size
        }
    }

    // De lijst begint 110dp van boven; de slide schuift daarom omhoog zodat hij het hele scherm bovenin vult.
    Box(Modifier.fillMaxWidth().height(HeroHeight - TopPad)) {
        Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).offset(y = -TopPad)) {
            Box(Modifier.fillMaxWidth().height(HeroHeight)) {
                Crossfade(targetState = slides[safe], animationSpec = tween(600), label = "hero") { sl ->
                    SlideContent(sl, safe, slides.size, onPrev = { go(-1) }, onNext = { go(1) }, onFocus = { focused = it })
                }
            }
        }
    }
}

@Composable
private fun SlideContent(sl: Slide, pos: Int, total: Int, onPrev: () -> Unit, onNext: () -> Unit, onFocus: (Boolean) -> Unit) {
    val meta = rememberMeta(sl.isMovie, sl.name)
    val cleaned = remember(sl.name) { TitleCleaner.clean(sl.name) }
    val title = meta?.title ?: cleaned.title
    val overview = (meta?.overview?.takeIf { it.isNotBlank() } ?: sl.plot).orEmpty()
    val line = listOfNotNull(
        meta?.year ?: cleaned.year,
        meta?.genres?.firstOrNull(),
        meta?.seasons?.let { if (it == 1) "1 seizoen" else "$it seizoenen" },
        meta?.runtime?.takeIf { it > 0 }?.let { "${it / 60} u, ${it % 60} m" },
        (meta?.rating ?: sl.rating).takeIf { it > 0 }?.let { "⭐ " + String.format(java.util.Locale.US, "%.1f", it).replace('.', ',') },
    ).joinToString("  ·  ")
    val bg = Color(0xFF585B7C)

    Box(Modifier.fillMaxSize()) {
        // Beeld en tinten samen in één laag; onderaan lost die laag zelf op in doorzicht. Zo loopt de slide mooi over
        // in de achtergrond, wat die ook is, in plaats van te eindigen op een vaste kleur.
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black, 0.8f to Color(0x80000000), 1f to Color.Transparent),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                },
        ) {
            AsyncImage(
                model = meta?.backdrop ?: sl.image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
            // Links donker voor de tekst.
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xEB3C4064), 0.4f to Color(0x8C3C4064), 0.75f to Color.Transparent)))
            // Boven iets donkerder voor menu en datum.
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x8C282C48), 0.18f to Color.Transparent)))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 72.dp, bottom = 36.dp).width(560.dp)) {
            Text("AANBEVOLEN VOOR JOU", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE8C97A), letterSpacing = 2.sp)
            var titleLines by remember(title) { mutableIntStateOf(1) }
            Text(title, fontSize = 42.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, onTextLayout = { titleLines = it.lineCount }, modifier = Modifier.padding(top = 8.dp))
            if (line.isNotEmpty()) Text(line, fontSize = 16.sp, color = Color(0xFFE0E3EE), modifier = Modifier.padding(top = 8.dp))
            if (overview.isNotEmpty()) {
                Text(overview, fontSize = 17.sp, lineHeight = 24.sp, color = Color(0xFFD4D8E6), maxLines = if (titleLines > 1) 1 else 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp))
            }
        
            Row(
                Modifier.padding(top = 18.dp).onFocusChanged { onFocus(it.hasFocus) },
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val open = { if (sl.movie != null) Nav.open(Overlay.MovieDetail(sl.movie)) else Nav.open(Overlay.ShowDetail(sl.show!!)) }
                FocusSurface(
                    onClick = open,
                    modifier = Modifier.onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionLeft) { onPrev(); true } else false
                    },
                    shape = RoundedCornerShape(22.dp),
                    container = Color.White,
                    focusedContainer = Color.White,
                    focusedContent = Color(0xFF2B2F4A),
                    focusedScale = 1.06f,
                    showBorder = false,
                ) {
                    Row(Modifier.height(43.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(PlayOutlineIcon, contentDescription = null, tint = Color(0xFF2B2F4A), modifier = Modifier.size(24.dp))
                        Text("Afspelen", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Color(0xFF2B2F4A))
                    }
                }
                val fav = sl.favKey in Repo.favorites
                FocusSurface(
                    onClick = { Repo.toggleFav(sl.favKey) },
                    modifier = Modifier.onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight) { onNext(); true } else false
                    },
                    shape = RoundedCornerShape(18.dp),
                    container = Color(0x2EFFFFFF),
                    focusedContainer = Color(0x66FFFFFF),
                    focusedScale = 1.06f,
                    showBorder = false,
                ) {
                    Row(Modifier.height(36.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(if (fav) "Favoriet" else "Favoriet maken", fontSize = 18.sp)
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(end = 72.dp, top = 440.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until total) {
                Box(
                    Modifier
                        .height(8.dp)
                        .width(if (i == pos) 26.dp else 8.dp)
                        .clip(CircleShape)
                        .background(if (i == pos) Color.White else Color(0x73FFFFFF)),
                )
            }
        }
    }
}
