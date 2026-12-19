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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.ui.graphics.vector.path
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
        shape = RoundedCornerShape(21.dp),
        container = if (active) Color(0x24FFFFFF) else Color.Transparent,
        focusedContainer = Color(0x40FFFFFF),
        focusedScale = 1.04f,
        showBorder = false,
    ) {
        Text(label, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = if (active) Color.White else Color(0xFFD0D3E0), modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp))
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

/** Omlijnd afspeeldriehoekje met ronde hoeken, zoals in het voorbeeld. */
internal val PlayOutlineIcon: androidx.compose.ui.graphics.vector.ImageVector = androidx.compose.ui.graphics.vector.ImageVector.Builder(
    name = "PlayOutline", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).apply {
    path(
        stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 2.4f,
        strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
    ) {
        moveTo(7f, 4.8f); lineTo(19.2f, 12f); lineTo(7f, 19.2f); close()
    }
}.build()

@Composable
private fun PlayButton(modifier: Modifier = Modifier, label: String, progress: Float? = null, fillWidth: Boolean = false, showIcon: Boolean = true, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.height(43.dp).holdToMenu(onLong, onClick),
        shape = RoundedCornerShape(22.dp),
        container = Color.White,
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.06f,
        showBorder = false,
    ) {
        Row(
            Modifier
                .padding(horizontal = 24.dp)
                .fillMaxHeight()
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showIcon) Icon(PlayOutlineIcon, contentDescription = null, tint = Color(0xFF2B2F4A), modifier = Modifier.size(24.dp))
            Text(label, color = Color(0xFF2B2F4A), fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = if (showIcon) 8.dp else 0.dp))
        }
        // Voortgang van wat je al keek: een dun streepje onderin de knop.
        if (progress != null) {
            Box(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 5.dp).fillMaxWidth(0.82f).height(3.dp).background(Color(0x332B2F4A), RoundedCornerShape(2.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(Color(0xFF2B2F4A), RoundedCornerShape(2.dp)))
            }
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

/** Beschrijving van maximaal drie regels; met OK op de tekst open je de volledige beschrijving. */
@Composable
private fun Overview(text: String, width: androidx.compose.ui.unit.Dp = 640.dp, topPad: androidx.compose.ui.unit.Dp = 18.dp, onMore: () -> Unit) {
    if (text.isEmpty()) return
    // Drie regels grijze tekst; met OK op de tekst open je de volledige beschrijving.
    FocusSurface(
        onClick = onMore,
        modifier = Modifier.padding(top = topPad).width(width),
        shape = RoundedCornerShape(8.dp),
        container = Color.Transparent,
        focusedContainer = Color(0x22FFFFFF),
        focusedScale = 1f,
        showBorder = false,
    ) {
        Text(
            text,
            fontSize = 18.sp,
            lineHeight = 26.sp,
            color = Color(0xFFB9BCCB),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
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
    var srcMenu by remember { mutableStateOf(false) }
    fun playVersion(v: Movie, start: Long) = Nav.open(
        Overlay.Player(PlayItem("movie:${v.id}", title, "", v.url, meta?.poster ?: v.poster, false, start, meta?.tmdbId)),
    )
    val playMovie = { start: Long ->
        val last = versions.firstOrNull { v -> resume?.key == "movie:${v.id}" }
        when {
            last != null && start > 0 && Repo.sbool("src_resume", true) -> playVersion(last, start)
            Repo.sget("src_mode", "manual") == "first" || versions.isEmpty() -> playVersion(versions.firstOrNull() ?: movie, if (last == versions.firstOrNull()) start else 0L)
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
    val dim by androidx.compose.animation.core.animateFloatAsState(0f, androidx.compose.animation.core.tween(300), label = "dim")

    // Eerste scherm: achtergrond met logo, knoppen en info onderaan. Naar beneden scrollen toont cast en meer.
    Box(Modifier.fillMaxSize()) {
        BlurredBackdrop(meta?.backdrop ?: movie.poster, scrolled)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF2585B7C), 0.5f to Color(0xB3585B7C), 1f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Color(0xFF1B1B1D).copy(alpha = dim)))
        androidx.compose.foundation.lazy.LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            item {
                Box(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                    Column(Modifier.align(Alignment.TopStart).padding(start = 67.dp, top = 58.dp).width(780.dp)) {
                        Text(title, fontSize = 40.sp, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val yearLine = listOfNotNull(
                            meta?.year ?: cleaned.year,
                            meta?.runtime?.takeIf { it > 0 }?.let { "${it / 60} u, ${it % 60} m" },
                            meta?.seasons?.let { if (it == 1) "1 seizoen" else "$it seizoenen" },
                        ).joinToString("  ·  ")
                        if (yearLine.isNotEmpty()) Text(yearLine, fontSize = 18.sp, color = Color(0xFFB4B8C8), modifier = Modifier.padding(top = 6.dp))
                        Overview(overview) { showMore = true }
                        InfoGrid(meta?.genres?.firstOrNull(), meta)
                        Row(Modifier.padding(top = 29.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (movie.id.startsWith("tmdb:")) {
                                Text("Niet beschikbaar in je playlist", fontSize = 20.sp, color = Color(0xFFFFB74D))
                            } else {
                                val seenMovie = meta?.tmdbId?.let { Repo.isWatchedMovie(it) } == true
                                // Op automatisch: Afspelen ingedrukt houden geeft een menu om toch zelf een bron te kiezen.
                                val longPlay: (() -> Unit)? = if (versions.isNotEmpty() && Repo.sget("src_mode", "manual") == "first") ({ srcMenu = true }) else null
                                PlayButton(Modifier.focusRequester(focus), label = if (resume != null) "Hervat" else if (seenMovie) "Opnieuw afspelen" else "Afspelen", onLong = longPlay) {
                                    playMovie(resume?.positionMs ?: 0L)
                                }
                            }
                            FavButton("m:${movie.id}")
                            meta?.tmdbId?.let { tid ->
                                // Is de film al bekeken, dan staat dat bij de afspeelknop ("Opnieuw afspelen"): geen aparte groene knop meer.
                                if (!Repo.isWatchedMovie(tid)) {
                                    ActionPill(Icons.Outlined.CheckCircle, "Bekeken?") { Repo.setWatchedMovie(tid, true) }
                                }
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
                                            }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 56.dp)) {
                    Row(Modifier.padding(horizontal = 56.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        tabs.forEachIndexed { i, (key, label) ->
                            DetailTab(label, key == activeTab) { tab = key }
                            
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 21.dp).height(250.dp)) {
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
                }
            }
        }
        if (picker) {
            SourcePicker(title, meta?.logo, versions.map { Sources.choice(it.name, it.url, it.id) }, { idx ->
                picker = false
                val v = versions[idx]
                playVersion(v, if (resume?.key == "movie:${v.id}") resume.positionMs else 0L)
            }, { picker = false }, meta?.poster ?: movie.poster)
        }
        if (srcMenu) SourceMenu({ srcMenu = false }) { srcMenu = false; picker = true }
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
    var menuTarget by remember { mutableStateOf<Pair<Episode, Long>?>(null) }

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
            Repo.sget("src_mode", "manual") == "first" || versions.isEmpty() -> playIn(versions.firstOrNull() ?: show, ep, start)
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
    val dim by androidx.compose.animation.core.animateFloatAsState(0f, androidx.compose.animation.core.tween(300), label = "dim")

    Box(Modifier.fillMaxSize()) {
        BlurredBackdrop(meta?.backdrop ?: show.cover, scrolled)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF2585B7C), 0.5f to Color(0xB3585B7C), 1f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Color(0xFF1B1B1D).copy(alpha = dim)))
        androidx.compose.foundation.lazy.LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            item {
                Box(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                    Column(Modifier.align(Alignment.TopStart).padding(start = 67.dp, top = 58.dp).width(780.dp)) {
                        Text(title, fontSize = 40.sp, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val yearLine = listOfNotNull(
                            meta?.year ?: cleaned.year,
                            meta?.runtime?.takeIf { it > 0 }?.let { "${it / 60} u, ${it % 60} m" },
                            meta?.seasons?.let { if (it == 1) "1 seizoen" else "$it seizoenen" },
                        ).joinToString("  ·  ")
                        if (yearLine.isNotEmpty()) Text(yearLine, fontSize = 18.sp, color = Color(0xFFB4B8C8), modifier = Modifier.padding(top = 6.dp))
                        Overview(overview) { showMore = true }
                        InfoGrid(meta?.genres?.firstOrNull(), meta)
                        val eps = episodes
                        val firstEp = eps?.firstOrNull()
                        val resumeEp = resume?.let { r -> eps?.firstOrNull { "ep:${it.id}" == r.key } }
                        Row(Modifier.padding(top = 29.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            val target = resumeEp ?: firstEp
                            val longPlay: (() -> Unit)? = if (versions.isNotEmpty() && target != null && Repo.sget("src_mode", "manual") == "first") ({ menuTarget = target to (if (resumeEp != null) resume?.positionMs ?: 0L else 0L) }) else null
                            if (resume != null && resumeEp != null) {
                                PlayButton(Modifier.focusRequester(focus), label = "Hervat ${resume.subtitle}", onLong = longPlay) { playEpisode(resumeEp, resume.positionMs) }
                            } else if (firstEp != null) {
                                PlayButton(Modifier.focusRequester(focus), label = (if (Repo.showWatched(meta)) "Opnieuw afspelen" else "Afspelen") + " S${firstEp.season} · E${firstEp.number}", onLong = longPlay) { playEpisode(firstEp) }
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
                                            }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 56.dp)) {
                    val seriesTabs = seasons.map { "s$it" to "Seizoen $it" } + buildList {
                        if (cast.isNotEmpty()) add("cast" to "Maker en cast")
                        if (similar.isNotEmpty()) add("similar" to "Vergelijkbare titels")
                        if (info.isNotEmpty()) add("info" to "Informatie")
                    }
                    val activeKey = extra ?: "s$season"
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 56.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                    Box(Modifier.fillMaxWidth().padding(top = 21.dp).height(290.dp)) {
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
                            else -> {
                            val seasonEps = eps.filter { it.season == season }
                            val upcoming = remember(epMeta, seasonEps.size) { if (seasonEps.isEmpty()) null else upcomingEpisode(epMeta, seasonEps.maxOf { it.number }) }
                            LazyRow(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 67.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(26.dp),
                            ) {
                                items(seasonEps, key = { it.id }) { ep ->
                                    val progress = Repo.continueWatching.firstOrNull { it.key == "ep:${ep.id}" }
                                    EpisodeCard(ep, epMeta[ep.number], progress?.let { it.positionMs.toFloat() / it.durationMs }, Repo.isWatchedEp(meta?.tmdbId, ep.season, ep.number)) {
                                        playEpisode(ep, progress?.positionMs ?: 0L)
                                    }
                                }
                                // De eerstvolgende aflevering die nog moet verschijnen, met datum en een tijdelijke achtergrond.
                                upcoming?.let { (num, em) -> item(key = "upcoming") { UpcomingCard(num, em, meta?.backdrop) } }
                            }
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
            }, { pending = null }, meta?.poster ?: show.cover)
        }
        menuTarget?.let { mt -> SourceMenu({ menuTarget = null }) { menuTarget = null; pending = mt } }
        if (showMore) OverviewDialog(title, overview) { showMore = false }
    }
}

@Composable
private fun EpisodeCard(ep: Episode, em: EpMeta?, progress: Float?, watched: Boolean, onClick: () -> Unit) {
    val name = em?.name?.ifBlank { null } ?: ep.title
    val overview = em?.overview?.ifBlank { null } ?: ep.plot.orEmpty()
    val still = em?.still ?: ep.image
    Column(Modifier.width(314.dp)) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            shape = RoundedCornerShape(17.dp),
            focusedScale = 1.04f,
        ) {
            AsyncImage(
                model = still,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (watched) {
                SeenBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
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

/** Eerstvolgende aflevering (na de laatste in je playlist) waarvan de uitzenddatum vandaag of later is. */
private fun upcomingEpisode(m: Map<Int, EpMeta>, lastNumber: Int): Pair<Int, EpMeta>? {
    val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    return m.entries
        .filter { it.key > lastNumber && !it.value.airDate.isNullOrBlank() && it.value.airDate.orEmpty() >= today }
        .minByOrNull { it.key }
        ?.let { it.key to it.value }
}

@Composable
private fun UpcomingCard(num: Int, em: EpMeta, backdrop: String?) {
    val nl = java.util.Locale("nl", "NL")
    val parsed = remember(em.airDate) { try { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(em.airDate.orEmpty()) } catch (e: Exception) { null } }
    val short = parsed?.let { java.text.SimpleDateFormat("EEE d MMM", nl).format(it).replaceFirstChar { c -> c.uppercase() } }.orEmpty()
    val name = em.name.ifBlank { null } ?: "Aflevering $num"
    Column(Modifier.width(314.dp)) {
        FocusSurface(
            onClick = {},
            modifier = Modifier.fillMaxWidth().height(176.dp),
            shape = RoundedCornerShape(17.dp),
            focusedScale = 1.04f,
        ) {
            AsyncImage(model = em.still ?: backdrop, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color(0x99282C46)))
            Box(
                Modifier.fillMaxSize().androidx_dashed(),
            )
            Row(
                Modifier.align(Alignment.TopStart).padding(14.dp).background(Color(0xD9141628), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(short, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 7.dp))
            }
        }
        Text("$num. $name", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Color(0xFFE8C97A), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        if (em.overview.isNotBlank()) {
            Text(em.overview, fontSize = 15.sp, color = MutedText, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private fun Modifier.androidx_dashed(): Modifier = this.drawBehind {
    drawRoundRect(
        color = Color(0x99FFFFFF),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(17.dp.toPx()),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(18f, 12f))),
    )
}

@Composable
private fun ActionPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean = false, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 36.dp, fill: Boolean = false, outline: Boolean = false, showIcon: Boolean = true, showLabel: Boolean = true, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.height(height).then(if (outline) Modifier.border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(height / 2)) else Modifier),
        shape = RoundedCornerShape(18.dp),
        container = if (active) Color(0xCC2E7D32) else Color(0x1FFFFFFF),
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.06f,
        showBorder = false,
    ) {
        Row(Modifier.padding(horizontal = 22.dp).fillMaxHeight().then(if (fill) Modifier.fillMaxWidth() else Modifier), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (showIcon) Icon(icon, contentDescription = label, modifier = Modifier.size(if (showLabel) 20.dp else 24.dp))
            if (showLabel) Text(label, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = if (showIcon) 8.dp else 0.dp))
        }
    }
}

@Composable
private fun FavButton(key: String, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 36.dp, fill: Boolean = false, iconOnly: Boolean = false) {
    val fav = key in Repo.favorites
    ActionPill(if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Favoriet", fav, modifier, height, fill, iconOnly, true, !iconOnly) { Repo.toggleFav(key) }
}

/** Scores met een logo ervoor. Staat er een bestand score_imdb, score_rt, score_metacritic of score_tmdb (png) in res/drawable, dan wordt dat getoond; anders een eigen pictogram. */
@Composable
private fun ScoreLogo(name: String, fallback: @Composable () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val id = remember(name) { ctx.resources.getIdentifier(name, "drawable", ctx.packageName) }
    if (id != 0) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id),
            contentDescription = name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(42.dp),
        )
    } else fallback()
}

@Composable
private fun ImdbMark() = ScoreLogo("score_imdb") {
    Box(Modifier.size(42.dp).background(Color(0xFFF5C518), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
        Text("IMDb", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
    }
}

@Composable
private fun TomatoMark() = ScoreLogo("score_rt") {
    androidx.compose.foundation.Canvas(Modifier.size(42.dp)) {
        drawCircle(Color(0xFFFA320A), radius = size.minDimension * 0.44f, center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.58f))
        drawRect(Color(0xFF2E9B3A), topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.38f, size.height * 0.04f), size = androidx.compose.ui.geometry.Size(size.width * 0.24f, size.height * 0.22f))
    }
}

@Composable
private fun TmdbMark() = ScoreLogo("score_tmdb") {
    Box(Modifier.size(42.dp).background(Color(0xFF01B4E4), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
        Text("TMDB", color = Color(0xFF0D253F), fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
    }
}

private fun genreEmoji(g: String): String {
    val k = g.lowercase()
    return when {
        k.contains("actie") || k.contains("action") -> "🔥"
        k.contains("avontuur") || k.contains("adventure") -> "🧭"
        k.contains("animatie") || k.contains("animation") -> "🎨"
        k.contains("komedie") || k.contains("comedy") -> "😂"
        k.contains("misdaad") || k.contains("crime") -> "🕵️"
        k.contains("documentaire") || k.contains("documentary") -> "🎥"
        k.contains("drama") -> "🎭"
        k.contains("familie") || k.contains("family") -> "👨‍👩‍👧"
        k.contains("fantasy") -> "🧙"
        k.contains("geschiedenis") || k.contains("history") -> "🏛️"
        k.contains("horror") -> "😱"
        k.contains("muziek") || k.contains("music") -> "🎵"
        k.contains("mysterie") || k.contains("mystery") -> "🔍"
        k.contains("romant") -> "❤️"
        k.contains("science") || k.contains("sci-fi") -> "🚀"
        k.contains("thriller") || k.contains("spannend") -> "😰"
        k.contains("oorlog") || k.contains("war") -> "🎖️"
        k.contains("western") -> "🤠"
        k.contains("kinder") || k.contains("kids") -> "🧸"
        k.contains("reality") || k.contains("talk") -> "📺"
        else -> "🎬"
    }
}

/** Eén kolom zoals op de voorbeeldpagina: grijs label, pictogram in het midden, waarde eronder. */
@Composable
private fun InfoCell(label: String, value: String, icon: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 67.dp)) {
        Text(label, fontSize = 17.sp, color = Color(0xFFB4B8C8))
        Box(Modifier.padding(vertical = 4.dp).height(28.dp), contentAlignment = Alignment.Center) { icon() }
        Text(value, fontSize = 17.sp, color = Color(0xFFD0D3E0), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
    }
}

private fun ratedLabel(r: String): String = when (r.uppercase()) {
    "TV-MA", "R", "NC-17" -> "Volwassenen"
    "TV-14", "PG-13" -> "Tieners"
    "TV-PG", "PG" -> "Ouderlijk toezicht"
    "TV-G", "G" -> "Alle leeftijden"
    "TV-Y", "TV-Y7" -> "Kinderen"
    "AL" -> "Alle leeftijden"
    else -> r.toIntOrNull()?.let { "Vanaf $it jaar" } ?: ""
}

@Composable
private fun InfoGrid(genre: String?, meta: nl.lumio.tv.data.Meta?) {
    val rated = (meta?.rated?.takeIf { it != "-" && it.isNotBlank() } ?: meta?.cert?.takeIf { it != "-" && it.isNotBlank() })?.let { if (it.toIntOrNull() != null) "$it+" else it }
    Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.Top) {
        if (!genre.isNullOrBlank()) InfoCell("Genre", genre) { Text(genreEmoji(genre), fontSize = 24.sp) }
        if (rated != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 67.dp)) {
                Text("Leeftijd", fontSize = 17.sp, color = Color(0xFFB4B8C8))
                Text(rated, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp).height(28.dp))
                val d = ratedLabel(rated.removeSuffix("+"))
                if (d.isNotEmpty()) Text(d, fontSize = 17.sp, color = Color(0xFFD0D3E0))
            }
        }
    }
}

@Composable
private fun MetaMark() = ScoreLogo("score_metacritic") {
    Box(
        Modifier.size(42.dp).background(Color(0xFF111111), androidx.compose.foundation.shape.CircleShape)
            .border(3.dp, Color(0xFFF5C518), androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("m", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp) }
}

@Composable
private fun ScoreItem(icon: @Composable () -> Unit, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        icon()
        Column {
            Text(value, fontSize = 26.sp, fontWeight = FontWeight.Medium)
            Text(label, fontSize = 13.sp, color = Color(0xFFB4B8C8))
        }
    }
}

/** Rij SCORES: Tomatometer, Metascore, IMDb en TMDB. Een score die (nog) niet bekend is staat als streepje. */
@Composable
private fun ScoresRow(meta: nl.lumio.tv.data.Meta?) {
    val imdb = meta?.imdb?.takeIf { it > 0 }
    val rt = meta?.rt?.takeIf { it > 0 }
    val ms = meta?.metascore?.takeIf { it > 0 }
    val tm = meta?.rating?.takeIf { it > 0 }
    if (meta == null) return
    Text("SCORES", fontSize = 16.sp, letterSpacing = 0.5.sp, color = Color(0xFFC4C7D6), modifier = Modifier.padding(top = 26.dp, bottom = 10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(46.dp), verticalAlignment = Alignment.CenterVertically) {
        ScoreItem({ TomatoMark() }, rt?.let { "$it%" } ?: "–", "Tomatometer")
        ScoreItem({ MetaMark() }, ms?.toString() ?: "–", "Metascore")
        ScoreItem({ ImdbMark() }, imdb?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "–", "IMDb")
        ScoreItem({ TmdbMark() }, tm?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "–", "TMDB")
    }
    if (Repo.omdbKey.isBlank()) {
        Text("Tomatometer, Metascore en IMDb ontbreken: er is nog geen OMDb-sleutel ingesteld.", fontSize = 14.sp, color = Color(0xFFAAB0B4), modifier = Modifier.padding(top = 10.dp))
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
