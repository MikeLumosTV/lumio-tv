package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import nl.lumio.tv.data.EpMeta
import nl.lumio.tv.data.Episode
import nl.lumio.tv.data.Meta
import nl.lumio.tv.data.Movie
import nl.lumio.tv.data.PlayItem
import kotlinx.coroutines.launch
import nl.lumio.tv.data.CastMember
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.Show
import nl.lumio.tv.data.TitleCleaner
import nl.lumio.tv.data.Tmdb
import java.text.SimpleDateFormat
import java.util.Locale

private val ShelfColor = Color(0xFF141414)

/** De achtergrond wordt zacht wazig zodra je naar beneden scrolt (cast, afleveringen). */
@Composable
private fun BlurredBackdrop(url: String?, blurred: Boolean) {
    val radius by androidx.compose.animation.core.animateDpAsState(
        if (blurred) 24.dp else 0.dp,
        androidx.compose.animation.core.tween(450),
        label = "blur",
    )
    Box(Modifier.fillMaxSize().blur(radius, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)) { Backdrop(url) }
}

@Composable
private fun Backdrop(url: String?) {
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopEnd,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x33000000),
                        0.4f to Color.Transparent,
                        0.65f to Color(0x66000000),
                        1f to Color(0xE6000000),
                    ),
                ),
        )
    }
}

@Composable
private fun TitleBlock(meta: Meta?, title: String, detailLine: String) {
    if (meta?.logo != null) {
        AsyncImage(
            model = meta.logo,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
            modifier = Modifier
                .height(96.dp)
                .width(440.dp),
        )
    } else {
        Text(title, fontSize = 52.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(700.dp))
    }
    Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        ScoreBadge("IMDb", meta?.imdb, Color(0xFFF5C518))
        ScoreBadge("TMDB", meta?.rating?.takeIf { it > 0 }, Color(0xFF5AB0E0))
        ScoreBadge("RT", meta?.rt?.toDouble(), Color(0xFFFA320A), percent = true)
        if (detailLine.isNotEmpty()) Text(detailLine, fontSize = 20.sp)
    }
}

@Composable
private fun DetailTab(label: String, active: Boolean, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        container = Color.Transparent,
        focusedContainer = Color(0x33FFFFFF),
        focusedScale = 1.04f,
        showBorder = false,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Text(label, fontSize = 24.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) Color.White else MutedText)
            Box(Modifier.padding(top = 2.dp).height(3.dp).fillMaxWidth().background(if (active) Color.White else Color.Transparent, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun SimilarRow(movies: List<Movie>, shows: List<Show>) {
    LazyRow(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 64.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(movies) { m -> MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) } }
        items(shows) { sh -> ShowPoster(sh) { Nav.open(Overlay.ShowDetail(sh)) } }
    }
}

@Composable
private fun PlayButton(modifier: Modifier = Modifier, label: String, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(26.dp),
        container = Color.White,
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.06f,
    ) {
        Row(
            Modifier
                .padding(horizontal = 26.dp)
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.Black)
            Text(label, color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun ScoreBadge(label: String, value: Double?, color: Color, percent: Boolean = false) {
    if (value == null || value <= 0.0) return
    Row(
        Modifier
            .background(Color(0x33FFFFFF), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.width(8.dp))
        Text(if (percent) "${value.toInt()}%" else formatRating(value), fontSize = 18.sp)
    }
}

/** Beschrijving van maximaal drie regels met een MEER-knop die de volledige tekst toont. */
@Composable
private fun Overview(text: String, onMore: () -> Unit) {
    if (text.isEmpty()) return
    Text(
        text,
        fontSize = 20.sp,
        lineHeight = 27.sp,
        color = Color(0xFFE3E9E3),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(top = 18.dp)
            .width(720.dp),
    )
    if (text.length > 170) {
        FocusSurface(
            onClick = onMore,
            modifier = Modifier.padding(top = 6.dp),
            shape = RoundedCornerShape(14.dp),
            container = Color(0x33FFFFFF),
            focusedContainer = Color.White,
            focusedContent = Color.Black,
            focusedScale = 1.06f,
            showBorder = false,
        ) {
            Text("MEER", fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp))
        }
    }
}

@Composable
private fun OverviewDialog(title: String, text: String, onClose: () -> Unit) {
    BackHandler { onClose() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    FocusSurface(
        onClick = onClose,
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focus),
        shape = RoundedCornerShape(0.dp),
        container = Color(0xF2000000),
        focusedContainer = Color(0xF2000000),
        focusedScale = 1f,
        showBorder = false,
    ) {
        Column(
            Modifier
                .align(Alignment.Center)
                .width(760.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(text, fontSize = 22.sp, lineHeight = 33.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
        }
    }
}

// ---- Film -----------------------------------------------------------------------------------

@Composable
fun MovieDetailScreen(movie: Movie) {
    val meta = rememberMeta(true, movie.name)
    LaunchedEffect(meta?.tmdbId) {
        Repo.upgradeMeta(true, movie.name)
        Repo.ensureScores(true, movie.name)
    }
    val cleaned = remember(movie.name) { TitleCleaner.clean(movie.name) }
    val title = meta?.title ?: cleaned.title
    val line = listOfNotNull(
        meta?.year ?: cleaned.year,
        meta?.genres?.take(3)?.joinToString(" · ")?.ifBlank { null },
        meta?.runtime?.let { "$it min" },
    ).joinToString(" · ")
    val overview = meta?.overview.orEmpty()
    var showMore by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val versions = remember(movie.id, Repo.catalog, Repo.sget("src_sort", "server")) { Sources.sort(Sources.movieVersions(movie)) { it.name } }
    val resume = versions.firstNotNullOfOrNull { v -> Repo.continueWatching.firstOrNull { it.key == "movie:${v.id}" } }
    var picker by remember { mutableStateOf(false) }
    fun playVersion(v: Movie, start: Long) = Nav.open(
        Overlay.Player(PlayItem("movie:${v.id}", title, "", v.url, meta?.poster ?: v.poster, false, start, meta?.tmdbId)),
    )
    val playMovie = { start: Long ->
        val last = versions.firstOrNull { v -> resume?.key == "movie:${v.id}" }
        when {
            last != null && start > 0 && Repo.sbool("src_resume", true) -> playVersion(last, start)
            versions.size <= 1 || Repo.sget("src_mode", "manual") == "first" -> playVersion(versions.firstOrNull() ?: movie, if (last == versions.firstOrNull()) start else 0L)
            else -> picker = true
        }
    }
    val source = Repo.catName(Repo.catalog.movieCategories.firstOrNull { it.id == movie.categoryId }?.name)
    val info = listOfNotNull(source?.let { "Bron" to it }) + meta?.info.orEmpty()

    var tab by remember { mutableStateOf("cast") }
    val cast = meta?.cast.orEmpty()
    val similar by androidx.compose.runtime.produceState<List<Movie>>(emptyList(), meta?.tmdbId) {
        val id = meta?.tmdbId
        value = if (id == null) emptyList() else Tmdb.list(true, "movie/$id/recommendations", "", 1)
            .mapNotNull { Repo.movieTitleIdx[TitleCleaner.norm(it.title)] ?: Repo.movieTitleIdx[TitleCleaner.norm(it.original)] }
            .filter { it.id != movie.id }.distinctBy { it.id }.take(20)
    }
    val trailer by androidx.compose.runtime.produceState<String?>(null, meta?.tmdbId) {
        val id = meta?.tmdbId
        value = if (id == null) null else Tmdb.trailerKey(true, id)
    }
    val tabs = buildList {
        if (cast.isNotEmpty()) add("cast" to "Maker en cast")
        if (similar.isNotEmpty()) add("similar" to "Vergelijkbare titels")
        if (info.isNotEmpty()) add("info" to "Informatie")
    }
    val activeTab = if (tabs.any { it.first == tab }) tab else tabs.firstOrNull()?.first
    val director = info.firstOrNull { it.first == "Regisseur" }?.second
    val country = info.firstOrNull { it.first == "Productielanden" }?.second?.substringBefore(",")
    val lang = info.firstOrNull { it.first == "Oorspronkelijke taal" }?.second
    val studios = info.firstOrNull { it.first == "Uitgever" }?.second?.split(",")?.map { it.trim() }.orEmpty()
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrolled = state.firstVisibleItemIndex > 0
    val dim by androidx.compose.animation.core.animateFloatAsState(if (scrolled) 0.66f else 0f, androidx.compose.animation.core.tween(300), label = "dim")

    // Eerste scherm: achtergrond met logo, knoppen en info onderaan. Naar beneden scrollen toont cast en meer.
    Box(Modifier.fillMaxSize()) {
        BlurredBackdrop(meta?.backdrop ?: movie.poster, scrolled)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF2262A38), 0.5f to Color(0xB3262A38), 1f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Color(0xFF1B1B1D).copy(alpha = dim)))
        androidx.compose.foundation.lazy.LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            item {
                Box(Modifier.fillParentMaxHeight().fillMaxWidth()) {
                    Column(Modifier.align(Alignment.TopStart).padding(start = 64.dp, top = 72.dp).width(780.dp)) {
                        Text(title, fontSize = 42.sp, fontWeight = FontWeight.Light, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val yearLine = listOfNotNull(
                            meta?.year ?: cleaned.year,
                            meta?.runtime?.takeIf { it > 0 }?.let { "${it / 60} u, ${it % 60} m" },
                            meta?.seasons?.let { if (it == 1) "1 seizoen" else "$it seizoenen" },
                        ).joinToString("  ·  ")
                        if (yearLine.isNotEmpty()) Text(yearLine, fontSize = 20.sp, color = Color(0xFFAAB0B4), modifier = Modifier.padding(top = 8.dp))
                        Overview(overview) { showMore = true }
                        InfoGrid(meta?.genres?.firstOrNull(), meta)
                        Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (movie.id.startsWith("tmdb:")) {
                                Text("Niet beschikbaar in je playlist", fontSize = 20.sp, color = Color(0xFFFFB74D))
                            } else {
                                PlayButton(Modifier.focusRequester(focus), label = if (resume != null) "Hervat" else "Afspelen") {
                                    playMovie(resume?.positionMs ?: 0L)
                                }
                            }
                            FavButton("m:${movie.id}")
                            meta?.tmdbId?.let { tid ->
                                val seen = Repo.isWatchedMovie(tid)
                                ActionPill(if (seen) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle, if (seen) "Bekeken" else "Bekeken?", seen) { Repo.setWatchedMovie(tid, !seen) }
                            }
                            if (trailer != null) {
                                ActionPill(Icons.Outlined.VideoLibrary, "Trailer") {
                                    runCatching {
                                        Repo.appContext.startActivity(
                                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=$trailer"))
                                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }
                            }
                        }
                        ScoresRow(meta)
                        if (resume != null) {
                            Box(Modifier.padding(top = 10.dp).width(200.dp).height(4.dp).background(Color(0x55FFFFFF), RoundedCornerShape(2.dp))) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth(resume.positionMs.toFloat() / resume.durationMs).background(Color.White, RoundedCornerShape(2.dp)))
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 36.dp, bottom = 56.dp)) {
                    Row(Modifier.padding(horizontal = 50.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        tabs.forEachIndexed { i, (key, label) ->
                            DetailTab(label, key == activeTab) { tab = key }
                            if (i < tabs.lastIndex) Text("|", fontSize = 24.sp, color = MutedText)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(250.dp)) {
                        when (activeTab) {
                            "cast" -> androidx.compose.foundation.lazy.LazyRow(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 56.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(22.dp),
                            ) { items(cast) { c -> CastCard(c) } }
                            "info" -> InfoRow(info)
                            "similar" -> SimilarRow(similar, emptyList())
                            else -> EmptyState("Geen extra informatie beschikbaar.")
                        }
                    }
                    ProductionBlock(meta?.studios.orEmpty(), studios)
                }
            }
        }
        if (picker) {
            SourcePicker(title, meta?.logo, versions.map { Sources.choice(it.name, it.url, it.id) }, { idx ->
                picker = false
                val v = versions[idx]
                playVersion(v, if (resume?.key == "movie:${v.id}") resume.positionMs else 0L)
            }) { picker = false }
        }
        if (showMore) OverviewDialog(title, overview) { showMore = false }
    }
}

/** Acteur: ronde foto, naam en rol. Focusbaar zodat je met de pijltjes door de cast kunt lopen. */
@Composable
private fun CastCard(c: CastMember) {
    FocusSurface(
        onClick = {},
        modifier = Modifier.width(150.dp),
        shape = RoundedCornerShape(16.dp),
        container = Color.Transparent,
        focusedContainer = Color(0x26FFFFFF),
        focusedScale = 1.05f,
        showBorder = false,
    ) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(128.dp).background(Color(0xFF2A2F2C), androidx.compose.foundation.shape.CircleShape)) {
                if (c.photo != null) {
                    AsyncImage(
                        model = c.photo,
                        contentDescription = c.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.CircleShape),
                    )
                }
            }
            Text(c.name, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            if (c.role.isNotBlank()) Text(c.role, fontSize = 14.sp, color = MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun InfoRow(info: List<Pair<String, String>>) {
    Row(Modifier.fillMaxSize().padding(horizontal = 64.dp, vertical = 22.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        info.chunked(4).forEach { col ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                col.forEach { (label, value) ->
                    Column {
                        Text(label, fontSize = 15.sp, color = MutedText)
                        Text(value, fontSize = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPanel(info: List<Pair<String, String>>) {
    Column(Modifier.fillMaxWidth().background(ShelfColor).padding(horizontal = 48.dp, vertical = 28.dp)) {
        Text("Informatie", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            info.chunked(3).forEach { col ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    col.forEach { (label, value) ->
                        Column {
                            Text(label, fontSize = 16.sp, color = MutedText)
                            Text(value, fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

// ---- Serie ----------------------------------------------------------------------------------

private val AirFmtIn = SimpleDateFormat("yyyy-MM-dd", Locale.US)
private val AirFmtOut = SimpleDateFormat("d MMM yyyy", Locale("nl", "NL"))

private fun prettyDate(s: String?): String? =
    s?.let { try { AirFmtOut.format(AirFmtIn.parse(it)!!) } catch (e: Exception) { null } }

@Composable
fun ShowDetailScreen(show: Show) {
    val meta = rememberMeta(false, show.name)
    LaunchedEffect(meta?.tmdbId) {
        Repo.upgradeMeta(false, show.name)
        Repo.ensureScores(false, show.name)
    }
    val cleaned = remember(show.name) { TitleCleaner.clean(show.name) }
    val title = meta?.title ?: cleaned.title
    val line = listOfNotNull(
        meta?.year ?: cleaned.year,
        meta?.genres?.take(3)?.joinToString(" · ")?.ifBlank { null },
        meta?.seasons?.let { if (it == 1) "1 seizoen" else "$it seizoenen" },
    ).joinToString(" · ")
    val overview = (meta?.overview?.ifBlank { null } ?: show.plot).orEmpty()
    var showMore by remember { mutableStateOf(false) }

    var episodes by remember { mutableStateOf<List<Episode>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var extra by remember { mutableStateOf<String?>(null) }
    val cast = meta?.cast.orEmpty()
    val info = listOfNotNull(Repo.catName(Repo.catalog.showCategories.firstOrNull { it.id == show.categoryId }?.name)?.let { "Bron" to it }) + meta?.info.orEmpty()
    val similar by androidx.compose.runtime.produceState<List<Show>>(emptyList(), meta?.tmdbId) {
        val id = meta?.tmdbId
        value = if (id == null) emptyList() else Tmdb.list(false, "tv/$id/recommendations", "", 1)
            .mapNotNull { Repo.showTitleIdx[TitleCleaner.norm(it.title)] ?: Repo.showTitleIdx[TitleCleaner.norm(it.original)] }
            .filter { it.id != show.id }.distinctBy { it.id }.take(20)
    }
    LaunchedEffect(show.id) {
        try {
            episodes = if (show.id.startsWith("tmdb:")) emptyList() else Repo.episodes(show)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Afleveringen laden mislukt"
        }
    }
    val seasons = remember(episodes) { episodes?.map { it.season }?.distinct().orEmpty() }
    var season by remember { mutableIntStateOf(-1) }
    val resume = Repo.continueWatching.firstOrNull { it.key.startsWith("ep:") && it.title == title }
    LaunchedEffect(seasons) {
        if (season !in seasons && seasons.isNotEmpty()) {
            val resumeSeason = resume?.subtitle?.substringAfter("S", "")?.substringBefore(" ")?.toIntOrNull()
            season = if (resumeSeason != null && resumeSeason in seasons) resumeSeason else seasons.first()
        }
    }

    var epMeta by remember { mutableStateOf<Map<Int, EpMeta>>(emptyMap()) }
    val tmdbId = meta?.tmdbId
    LaunchedEffect(tmdbId, season) {
        epMeta = if (tmdbId != null && season >= 0 && Repo.tmdbKey.isNotBlank()) Tmdb.season(tmdbId, season) else emptyMap()
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(episodes) { if (episodes != null) runCatching { focus.requestFocus() } }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val versions = remember(show.id, Repo.catalog, Repo.sget("src_sort", "server")) { Sources.sort(Sources.showVersions(show)) { it.name } }
    var pending by remember { mutableStateOf<Pair<Episode, Long>?>(null) }

    fun open(ep: Episode, start: Long) {
        Nav.open(
            Overlay.Player(
                PlayItem("ep:${ep.id}", title, "S${ep.season} · E${ep.number}", ep.url, meta?.poster ?: show.cover, false, start, meta?.tmdbId, ep.season, ep.number),
            ),
        )
    }

    /** Speelt de aflevering af in de gekozen versie; bij een andere versie zoeken we dezelfde aflevering daar op. */
    fun playIn(v: Show, ep: Episode, start: Long) {
        if (v.id == show.id) {
            open(ep, start)
        } else {
            scope.launch {
                val eps = runCatching { Repo.episodes(v) }.getOrNull()
                val match = eps?.firstOrNull { it.season == ep.season && it.number == ep.number }
                if (match != null) open(match, 0L) else open(ep, start)
            }
        }
    }

    fun playEpisode(ep: Episode, start: Long = 0L) {
        when {
            start > 0 && Repo.sbool("src_resume", true) -> open(ep, start)
            versions.size <= 1 || Repo.sget("src_mode", "manual") == "first" -> playIn(versions.firstOrNull() ?: show, ep, start)
            else -> pending = ep to start
        }
    }

    val trailer by androidx.compose.runtime.produceState<String?>(null, meta?.tmdbId) {
        val id = meta?.tmdbId
        value = if (id == null) null else Tmdb.trailerKey(false, id)
    }
    val creator = info.firstOrNull { it.first == "Regisseur" }?.second
    val country = info.firstOrNull { it.first == "Productielanden" }?.second?.substringBefore(",")
    val lang = info.firstOrNull { it.first == "Oorspronkelijke taal" }?.second
    val studios = info.firstOrNull { it.first == "Uitgever" }?.second?.split(",")?.map { it.trim() }.orEmpty()
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrolled = state.firstVisibleItemIndex > 0
    val dim by androidx.compose.animation.core.animateFloatAsState(if (scrolled) 0.66f else 0f, androidx.compose.animation.core.tween(300), label = "dim")

    Box(Modifier.fillMaxSize()) {
        BlurredBackdrop(meta?.backdrop ?: show.cover, scrolled)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF2262A38), 0.5f to Color(0xB3262A38), 1f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Color(0xFF1B1B1D).copy(alpha = dim)))
        androidx.compose.foundation.lazy.LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            item {
                Box(Modifier.fillParentMaxHeight().fillMaxWidth()) {
                    Column(Modifier.align(Alignment.TopStart).padding(start = 64.dp, top = 72.dp).width(780.dp)) {
                        Text(title, fontSize = 42.sp, fontWeight = FontWeight.Light, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val yearLine = listOfNotNull(
                            meta?.year ?: cleaned.year,
                            meta?.runtime?.takeIf { it > 0 }?.let { "${it / 60} u, ${it % 60} m" },
                            meta?.seasons?.let { if (it == 1) "1 seizoen" else "$it seizoenen" },
                        ).joinToString("  ·  ")
                        if (yearLine.isNotEmpty()) Text(yearLine, fontSize = 20.sp, color = Color(0xFFAAB0B4), modifier = Modifier.padding(top = 8.dp))
                        Overview(overview) { showMore = true }
                        InfoGrid(meta?.genres?.firstOrNull(), meta)
                        val eps = episodes
                        val firstEp = eps?.firstOrNull()
                        val resumeEp = resume?.let { r -> eps?.firstOrNull { "ep:${it.id}" == r.key } }
                        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (resume != null && resumeEp != null) {
                                PlayButton(Modifier.focusRequester(focus), label = "Hervat ${resume.subtitle}") { playEpisode(resumeEp, resume.positionMs) }
                            } else if (firstEp != null) {
                                PlayButton(Modifier.focusRequester(focus), label = "Afspelen S${firstEp.season} · E${firstEp.number}") { playEpisode(firstEp) }
                            } else if (show.id.startsWith("tmdb:")) {
                                Text("Niet beschikbaar in je playlist", fontSize = 20.sp, color = Color(0xFFFFB74D))
                            }
                            FavButton("s:${show.id}")
                            if (trailer != null) {
                                ActionPill(Icons.Outlined.VideoLibrary, "Trailer") {
                                    runCatching {
                                        Repo.appContext.startActivity(
                                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=$trailer"))
                                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }
                            }
                        }
                        ScoresRow(meta)
                        if (resume != null && resumeEp != null) {
                            Box(Modifier.padding(top = 10.dp).width(200.dp).height(4.dp).background(Color(0x55FFFFFF), RoundedCornerShape(2.dp))) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth(resume.positionMs.toFloat() / resume.durationMs).background(Color.White, RoundedCornerShape(2.dp)))
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 36.dp, bottom = 56.dp)) {
                    val seriesTabs = seasons.map { "s$it" to "Seizoen $it" } + buildList {
                        if (cast.isNotEmpty()) add("cast" to "Maker en cast")
                        if (similar.isNotEmpty()) add("similar" to "Vergelijkbare titels")
                        if (info.isNotEmpty()) add("info" to "Informatie")
                    }
                    val activeKey = extra ?: "s$season"
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 50.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(seriesTabs) { (key, label) ->
                            DetailTab(label, key == activeKey) {
                                if (key.startsWith("s") && key.drop(1).toIntOrNull() != null) {
                                    extra = null
                                    season = key.drop(1).toInt()
                                } else {
                                    extra = key
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(290.dp)) {
                        val eps = episodes
                        when {
                            extra == "cast" -> LazyRow(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 56.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(22.dp),
                            ) { items(cast) { c -> CastCard(c) } }
                            extra == "info" -> InfoRow(info)
                            extra == "similar" -> SimilarRow(emptyList(), similar)
                            error != null -> EmptyState(error.orEmpty())
                            eps == null -> EmptyState("Afleveringen laden…")
                            else -> LazyRow(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 64.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                items(eps.filter { it.season == season }, key = { it.id }) { ep ->
                                    val progress = Repo.continueWatching.firstOrNull { it.key == "ep:${ep.id}" }
                                    EpisodeCard(ep, epMeta[ep.number], progress?.let { it.positionMs.toFloat() / it.durationMs }, Repo.isWatchedEp(meta?.tmdbId, ep.season, ep.number)) {
                                        playEpisode(ep, progress?.positionMs ?: 0L)
                                    }
                                }
                            }
                        }
                    }
                    ProductionBlock(meta?.studios.orEmpty(), studios)
                }
            }
        }
        pending?.let { (ep, start) ->
            SourcePicker(title, meta?.logo, versions.map { Sources.choice(it.name, null, it.id) }, { idx ->
                pending = null
                playIn(versions[idx], ep, start)
            }) { pending = null }
        }
        if (showMore) OverviewDialog(title, overview) { showMore = false }
    }
}

@Composable
private fun EpisodeCard(ep: Episode, em: EpMeta?, progress: Float?, watched: Boolean, onClick: () -> Unit) {
    val name = em?.name?.ifBlank { null } ?: ep.title
    val overview = em?.overview?.ifBlank { null } ?: ep.plot.orEmpty()
    val still = em?.still ?: ep.image
    Column(Modifier.width(320.dp)) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            shape = RoundedCornerShape(10.dp),
            focusedScale = 1.04f,
        ) {
            AsyncImage(
                model = still,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (watched) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "Bekeken",
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp)
                        .background(Color(0xCC000000), androidx.compose.foundation.shape.CircleShape),
                )
            }
            if (progress != null) ProgressBar(progress, Modifier.align(Alignment.BottomStart))
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${ep.number}. $name", fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            prettyDate(em?.airDate)?.let { Text(it, fontSize = 14.sp, color = MutedText, modifier = Modifier.padding(start = 8.dp)) }
        }
        if (overview.isNotEmpty()) {
            Text(overview, fontSize = 15.sp, color = MutedText, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun ActionPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.height(52.dp),
        shape = RoundedCornerShape(26.dp),
        container = if (active) Color(0xCC2E7D32) else Color(0x33FFFFFF),
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.06f,
        showBorder = false,
    ) {
        Row(Modifier.padding(horizontal = 24.dp).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(label, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun FavButton(key: String) {
    val fav = key in Repo.favorites
    ActionPill(if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Favoriet", fav) { Repo.toggleFav(key) }
}

/** Scores met een logo ervoor. Staat er een bestand score_imdb, score_rt of score_tmdb (png) in res/drawable, dan wordt dat getoond; anders een eigen pictogram. */
@Composable
private fun ScoreLogo(name: String, fallback: @Composable () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val id = remember(name) { ctx.resources.getIdentifier(name, "drawable", ctx.packageName) }
    if (id != 0) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id),
            contentDescription = name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(46.dp),
        )
    } else fallback()
}

@Composable
private fun ImdbMark() = ScoreLogo("score_imdb") {
    Box(Modifier.size(46.dp).background(Color(0xFFF5C518), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
        Text("IMDb", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

@Composable
private fun TomatoMark() = ScoreLogo("score_rt") {
    androidx.compose.foundation.Canvas(Modifier.size(46.dp)) {
        drawCircle(Color(0xFFFA320A), radius = size.minDimension * 0.44f, center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.58f))
        drawRect(Color(0xFF2E9B3A), topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.38f, size.height * 0.04f), size = androidx.compose.ui.geometry.Size(size.width * 0.24f, size.height * 0.22f))
    }
}

@Composable
private fun TmdbMark() = ScoreLogo("score_tmdb") {
    Box(Modifier.size(46.dp).background(Color(0xFF01B4E4), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
        Text("TMDB", color = Color(0xFF0D253F), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
    }
}

private fun genreIcon(g: String): androidx.compose.ui.graphics.vector.ImageVector {
    val k = g.lowercase()
    return when {
        k.contains("actie") || k.contains("action") -> Icons.Filled.LocalFireDepartment
        k.contains("komedie") || k.contains("comedy") -> Icons.Filled.SentimentVerySatisfied
        k.contains("romant") || k.contains("drama") -> Icons.Filled.Favorite
        else -> Icons.Filled.Movie
    }
}

/** Eén kolom zoals op de voorbeeldpagina: grijs label, pictogram in het midden, waarde eronder. */
@Composable
private fun InfoCell(label: String, value: String, icon: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 90.dp)) {
        Text(label, fontSize = 17.sp, color = Color(0xFFAAB0B4))
        Box(Modifier.padding(vertical = 8.dp).height(34.dp), contentAlignment = Alignment.Center) { icon() }
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
    }
}

private fun ratedLabel(r: String): String = when (r.uppercase()) {
    "TV-MA", "R", "NC-17" -> "Volwassenen"
    "TV-14", "PG-13" -> "Tieners"
    "TV-PG", "PG" -> "Ouderlijk toezicht"
    "TV-G", "G" -> "Alle leeftijden"
    "TV-Y", "TV-Y7" -> "Kinderen"
    else -> ""
}

@Composable
private fun InfoGrid(genre: String?, meta: nl.lumio.tv.data.Meta?) {
    val rated = meta?.rated?.takeIf { it != "-" && it.isNotBlank() }
    Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(34.dp), verticalAlignment = Alignment.Top) {
        if (!genre.isNullOrBlank()) InfoCell("Genre", genre) { Icon(genreIcon(genre), contentDescription = null, tint = Color(0xFFF59A23), modifier = Modifier.size(30.dp)) }
        if (rated != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 110.dp)) {
                Text("Leeftijd", fontSize = 17.sp, color = Color(0xFFAAB0B4))
                Text(rated, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                val d = ratedLabel(rated)
                if (d.isNotEmpty()) Text(d, fontSize = 17.sp, color = Color(0xFFAAB0B4))
            }
        }
    }
}

@Composable
private fun MetaMark() = Box(
    Modifier.size(46.dp).background(Color(0xFF111111), androidx.compose.foundation.shape.CircleShape)
        .border(4.dp, Color(0xFFF5C518), androidx.compose.foundation.shape.CircleShape),
    contentAlignment = Alignment.Center,
) { Text("m", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp) }

@Composable
private fun ScoreItem(icon: @Composable () -> Unit, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        icon()
        Column {
            Text(value, fontSize = 28.sp, fontWeight = FontWeight.Medium)
            Text(label, fontSize = 14.sp, color = Color(0xFFD2D5E0))
        }
    }
}

/** Rij SCORES: Rotten Tomatoes, Metascore, IMDb en TMDB, alleen de scores die bekend zijn. */
@Composable
private fun ScoresRow(meta: nl.lumio.tv.data.Meta?) {
    val imdb = meta?.imdb?.takeIf { it > 0 }
    val rt = meta?.rt?.takeIf { it > 0 }
    val ms = meta?.metascore?.takeIf { it > 0 }
    val tm = meta?.rating?.takeIf { it > 0 }
    if (imdb == null && rt == null && ms == null && tm == null) return
    Text("SCORES", fontSize = 16.sp, letterSpacing = 1.sp, color = Color(0xFFD3D6E0), modifier = Modifier.padding(top = 26.dp, bottom = 10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.CenterVertically) {
        if (rt != null) ScoreItem({ TomatoMark() }, "$rt%", "Tomatometer")
        if (ms != null) ScoreItem({ MetaMark() }, "$ms", "Metascore")
        if (imdb != null) ScoreItem({ ImdbMark() }, String.format(java.util.Locale.US, "%.1f", imdb), "IMDb")
        if (tm != null) ScoreItem({ TmdbMark() }, String.format(java.util.Locale.US, "%.1f", tm), "TMDB")
    }
}

/** Kolommen zoals Genre, Bron en Duur boven de knoppen. */
@Composable
private fun InfoColumns(items: List<Pair<String, String?>>) {
    val shown = items.filter { !it.second.isNullOrBlank() }.map { it.first to it.second.orEmpty() }
    if (shown.isEmpty()) return
    Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(44.dp)) {
        shown.forEach { (k, v) ->
            Column {
                Text(k, fontSize = 17.sp, color = Color(0xFFAAB0B4))
                Text(v, fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp).widthIn(max = 260.dp))
            }
        }
    }
}

/** Productiebedrijven als logo's op lichte tegels; zonder logo's terugval op tekst. */
@Composable
private fun ProductionBlock(logos: List<Pair<String, String?>>, names: List<String>) {
    if (logos.isEmpty() && names.isEmpty()) return
    Text("Productie", fontSize = 26.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 64.dp, top = 12.dp))
    Row(Modifier.padding(start = 64.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (logos.isNotEmpty()) {
            logos.forEach { (name, logo) ->
                FocusSurface(
                    onClick = {},
                    shape = RoundedCornerShape(14.dp),
                    container = Color(0xDDFFFFFF),
                    focusedContainer = Color.White,
                    focusedScale = 1.06f,
                    showBorder = false,
                ) {
                    AsyncImage(
                        model = logo,
                        contentDescription = name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp).size(width = 130.dp, height = 52.dp),
                    )
                }
            }
        } else {
            names.forEach { st ->
                FocusSurface(
                    onClick = {},
                    shape = RoundedCornerShape(10.dp),
                    container = Color(0x33FFFFFF),
                    focusedContainer = Color(0x66FFFFFF),
                    focusedScale = 1.04f,
                    showBorder = false,
                ) { Text(st, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) }
            }
        }
    }
}
