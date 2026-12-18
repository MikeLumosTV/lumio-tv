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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
                    Brush.horizontalGradient(
                        0f to Color(0xCC0A0F0B),
                        0.55f to Color(0x660A0F0B),
                        1f to Color(0x1A0A0F0B),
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
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        ScoreBadge("IMDb", meta?.imdb, Color(0xFFF5C518))
        ScoreBadge("TMDB", meta?.rating?.takeIf { it > 0 }, Color(0xFF5AB0E0))
        ScoreBadge("RT", meta?.rt?.toDouble(), Color(0xFFFA320A), percent = true)
        if (detailLine.isNotEmpty()) Text(detailLine, fontSize = 20.sp)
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
            .padding(top = 14.dp)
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
    LaunchedEffect(meta?.tmdbId) { Repo.ensureScores(true, movie.name) }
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
        Overlay.Player(PlayItem("movie:${v.id}", title, "", v.url, meta?.poster ?: v.poster, false, start)),
    )
    val playMovie = { start: Long ->
        val last = versions.firstOrNull { v -> resume?.key == "movie:${v.id}" }
        when {
            last != null && start > 0 && Repo.sbool("src_resume", true) -> playVersion(last, start)
            versions.size <= 1 || Repo.sget("src_mode", "manual") == "first" -> playVersion(versions.firstOrNull() ?: movie, if (last == versions.firstOrNull()) start else 0L)
            else -> picker = true
        }
    }
    val source = Repo.catalog.movieCategories.firstOrNull { it.id == movie.categoryId }?.name
    val info = listOfNotNull(source?.let { "Bron" to it }) + meta?.info.orEmpty()

    var tab by remember { mutableStateOf("cast") }
    val cast = meta?.cast.orEmpty()
    val tabs = buildList {
        if (cast.isNotEmpty()) add("cast" to "Cast")
        if (info.isNotEmpty()) add("info" to "Informatie")
    }
    val activeTab = if (tabs.any { it.first == tab }) tab else tabs.firstOrNull()?.first

    // Zelfde opbouw als de seriepagina: boven titel, beschrijving en knop; onderaan een plank met Cast en Informatie.
    Box(Modifier.fillMaxSize()) {
        Backdrop(meta?.backdrop ?: movie.poster)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 48.dp, top = 36.dp)) {
                TitleBlock(meta, title, line)
                Overview(overview) { showMore = true }
                Spacer(Modifier.height(14.dp))
                if (movie.id.startsWith("tmdb:")) {
                    Text("Niet beschikbaar in je playlist", fontSize = 20.sp, color = Color(0xFFFFB74D))
                } else PlayButton(Modifier.focusRequester(focus), label = if (resume != null) "Hervat" else "Afspelen") {
                    playMovie(resume?.positionMs ?: 0L)
                }
                if (resume != null) {
                    Box(
                        Modifier
                            .padding(top = 6.dp, start = 12.dp)
                            .width(190.dp)
                            .height(4.dp)
                            .background(Color(0x55FFFFFF), RoundedCornerShape(2.dp)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(resume.positionMs.toFloat() / resume.durationMs)
                                .background(Color.White, RoundedCornerShape(2.dp)),
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            LazyRow(contentPadding = PaddingValues(horizontal = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs) { (key, label) ->
                    FocusSurface(
                        onClick = { tab = key },
                        shape = RoundedCornerShape(10.dp),
                        container = Color.Transparent,
                        focusedContainer = Color(0x33FFFFFF),
                        focusedScale = 1.04f,
                        showBorder = false,
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            Text(
                                label,
                                fontSize = 26.sp,
                                fontWeight = if (key == activeTab) FontWeight.Bold else FontWeight.Medium,
                                color = if (key == activeTab) Color.White else MutedText,
                            )
                            Box(
                                Modifier
                                    .padding(top = 2.dp)
                                    .height(3.dp)
                                    .fillMaxWidth()
                                    .background(if (key == activeTab) Color.White else Color.Transparent, RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(286.dp).background(ShelfColor)) {
                when (activeTab) {
                    "cast" -> LazyRow(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        items(cast) { c -> CastCard(c) }
                    }
                    "info" -> InfoRow(info)
                    else -> EmptyState("Geen extra informatie beschikbaar.")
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
        modifier = Modifier.width(132.dp),
        shape = RoundedCornerShape(16.dp),
        container = Color.Transparent,
        focusedContainer = Color(0x26FFFFFF),
        focusedScale = 1.05f,
        showBorder = false,
    ) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(104.dp).background(Color(0xFF2A2F2C), androidx.compose.foundation.shape.CircleShape)) {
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
    Row(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 22.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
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
    LaunchedEffect(meta?.tmdbId) { Repo.ensureScores(false, show.name) }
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
                PlayItem("ep:${ep.id}", title, "S${ep.season} · E${ep.number}", ep.url, meta?.poster ?: show.cover, false, start),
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

    Box(Modifier.fillMaxSize()) {
        Backdrop(meta?.backdrop ?: show.cover)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 48.dp, top = 36.dp)) {
                TitleBlock(meta, title, line)
                Overview(overview) { showMore = true }
                Spacer(Modifier.height(14.dp))
                val eps = episodes
                val firstEp = eps?.firstOrNull()
                val resumeEp = resume?.let { r -> eps?.firstOrNull { "ep:${it.id}" == r.key } }
                if (resume != null && resumeEp != null) {
                    PlayButton(Modifier.focusRequester(focus), label = "Hervat ${resume.subtitle}") { playEpisode(resumeEp, resume.positionMs) }
                    Box(
                        Modifier
                            .padding(top = 6.dp, start = 12.dp)
                            .width(190.dp)
                            .height(4.dp)
                            .background(Color(0x55FFFFFF), RoundedCornerShape(2.dp)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(resume.positionMs.toFloat() / resume.durationMs)
                                .background(Color.White, RoundedCornerShape(2.dp)),
                        )
                    }
                } else if (firstEp != null) {
                    PlayButton(Modifier.focusRequester(focus), label = "Afspelen S${firstEp.season} · E${firstEp.number}") { playEpisode(firstEp) }
                }
            }
            Spacer(Modifier.weight(1f))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(seasons) { s ->
                    FocusSurface(
                        onClick = { season = s },
                        shape = RoundedCornerShape(10.dp),
                        container = Color.Transparent,
                        focusedContainer = Color(0x33FFFFFF),
                        focusedScale = 1.04f,
                        showBorder = false,
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            Text(
                                "Seizoen $s",
                                fontSize = 26.sp,
                                fontWeight = if (s == season) FontWeight.Bold else FontWeight.Medium,
                                color = if (s == season) Color.White else MutedText,
                            )
                            Box(
                                Modifier
                                    .padding(top = 2.dp)
                                    .height(3.dp)
                                    .fillMaxWidth()
                                    .background(if (s == season) Color.White else Color.Transparent, RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(286.dp).background(ShelfColor)) {
                val eps = episodes
                when {
                    error != null -> EmptyState(error.orEmpty())
                    eps == null -> EmptyState("Afleveringen laden…")
                    else -> LazyRow(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        items(eps.filter { it.season == season }, key = { it.id }) { ep ->
                            val progress = Repo.continueWatching.firstOrNull { it.key == "ep:${ep.id}" }
                            EpisodeCard(ep, epMeta[ep.number], progress?.let { it.positionMs.toFloat() / it.durationMs }) {
                                playEpisode(ep, progress?.positionMs ?: 0L)
                            }
                        }
                    }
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
private fun EpisodeCard(ep: Episode, em: EpMeta?, progress: Float?, onClick: () -> Unit) {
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
