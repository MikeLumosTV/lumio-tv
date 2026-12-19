package nl.lumio.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import nl.lumio.tv.data.Meta
import nl.lumio.tv.data.Movie
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.Show
import nl.lumio.tv.data.TitleCleaner
import java.util.Locale

val MutedText = Color(0xFF9AA59B)
private val NlLocale = Locale("nl", "NL")

fun formatRating(r: Double): String = String.format(NlLocale, "%.1f", r)

/** Klikbaar vlak met focusrand en zoomeffect: de basis van alle kaarten en knoppen. */
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    container: Color = Color(0x1FFFFFFF),
    focusedContainer: Color = Color(0x44FFFFFF),
    focusedScale: Float = 1.06f,
    showBorder: Boolean = true,
    focusedContent: Color = Color.White,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = container,
            contentColor = Color.White,
            focusedContainerColor = focusedContainer,
            focusedContentColor = focusedContent,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = focusedScale),
        border = ClickableSurfaceDefaults.border(
            // Glas: een doorzichtig vlak krijgt een dunne lichte rand, ook als het niet geselecteerd is.
            border = if (container.alpha in 0.02f..0.9f) Border(BorderStroke(1.dp, Color(0x38FFFFFF)), shape = shape) else Border.None,
            focusedBorder = if (showBorder) Border(BorderStroke(3.dp, Color.White), shape = shape) else Border.None,
        ),
        content = content,
    )
}

private class HoldState { var job: kotlinx.coroutines.Job? = null; var fired = false }

/**
 * Lang indrukken van OK/Enter, ook als de afstandsbediening geen toetsherhaling stuurt: na een halve seconde
 * gaat [onLong] af, korter indrukken is gewoon een klik. Zonder [onLong] verandert er niets.
 */
@Composable
fun Modifier.holdToMenu(onLong: (() -> Unit)?, onClick: () -> Unit): Modifier {
    if (onLong == null) return this
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val curLong by androidx.compose.runtime.rememberUpdatedState(onLong)
    val curClick by androidx.compose.runtime.rememberUpdatedState(onClick)
    val state = remember { HoldState() }
    return this.onPreviewKeyEvent { ev ->
        val k = ev.key
        if (k != androidx.compose.ui.input.key.Key.DirectionCenter && k != androidx.compose.ui.input.key.Key.Enter && k != androidx.compose.ui.input.key.Key.NumPadEnter) {
            return@onPreviewKeyEvent false
        }
        when (ev.type) {
            androidx.compose.ui.input.key.KeyEventType.KeyDown -> {
                if (ev.nativeKeyEvent.repeatCount == 0) {
                    state.job?.cancel()
                    state.fired = false
                    state.job = scope.launch {
                        kotlinx.coroutines.delay(550)
                        state.fired = true
                        curLong()
                    }
                }
                true
            }
            androidx.compose.ui.input.key.KeyEventType.KeyUp -> {
                val wasFired = state.fired
                state.job?.cancel()
                state.job = null
                state.fired = false
                if (!wasFired) curClick()
                true
            }
            else -> false
        }
    }
}

/** Haalt TMDB-gegevens op voor een IPTV-titel. Geeft null zolang er niets is (of geen sleutel). */
@Composable
fun rememberMeta(movie: Boolean, name: String): Meta? {
    val key = remember(movie, name) { Repo.metaKey(movie, name) }
    LaunchedEffect(key, Repo.tmdbKey) { Repo.ensureMeta(movie, name) }
    // Alleen herschrijven als de gegevens van deze titel veranderen, niet bij elke nieuwe titel in de lijst.
    val meta by remember(key) { androidx.compose.runtime.derivedStateOf { Repo.metas[key] } }
    return meta
}

@Composable
private fun RankNumber(rank: Int, modifier: Modifier) {
    Text(
        text = rank.toString(),
        fontSize = 34.sp,
        fontWeight = FontWeight.Bold,
        style = TextStyle(shadow = Shadow(Color(0xCC000000), Offset(0f, 2f), 8f)),
        modifier = modifier,
    )
}

private val BadgeColors = listOf(Color.White, Color(0xFF3F51B5), Color(0xFFB26A00), Color(0xFF00897B), Color(0xFF8E24AA), Color(0xFFD81B60))

@Composable
fun PosterCard(
    image: String?,
    title: String,
    subtitle: String? = null,
    progress: Float? = null,
    rank: Int? = null,
    badge: String? = null,
    wideImage: String? = null,
    logo: String? = null,
    watched: Boolean = false,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    // De poster waar je op staat wordt een breed kaartje met titellogo, zoals op Apple TV.
    var focused by remember { mutableStateOf(false) }
    val wide = false
    val w = 150.dp
    val label: String? = null
    Column(Modifier.width(w)) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(225.dp)
                .onFocusChanged {
                    focused = it.hasFocus
                    if (it.hasFocus) onFocused?.invoke()
                },
            shape = RoundedCornerShape(16.dp),
        ) {
            AsyncImage(
                model = if (wide) wideImage else image,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (wide && logo != null) {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color(0xAA000000))))
                AsyncImage(
                    model = logo,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp).width(200.dp).height(64.dp),
                )
            }
            if (label != null && !wide) {
                val tint = if (badge != null) Color(0xFFD32F2F) else BadgeColors[((rank ?: 1) - 1).coerceAtLeast(0) % BadgeColors.size]
                Text(
                    label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (tint == Color.White) Color.Black else Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .background(tint, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
            if (watched) {
                SeenBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
            if (progress != null) ProgressBar(progress, Modifier.align(Alignment.BottomStart))
        }
        val showTitle = Repo.sbool("po_title", false)
        if (showTitle) Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 17.sp,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp),
        )
        if (subtitle != null && showTitle) {
            Text(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp,
                color = MutedText,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .height(5.dp)
            .background(Color(0x55FFFFFF), RoundedCornerShape(3.dp)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(Color.White, RoundedCornerShape(3.dp)),
        )
    }
}

/** Liggende kaart (bijvoorbeeld voor Verder kijken). */
@Composable
fun LandscapeCard(
    image: String?,
    title: String,
    subtitle: String?,
    progress: Float? = null,
    logo: String? = null,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.width(280.dp).height(158.dp).holdToMenu(onLongClick, onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        AsyncImage(
            model = image,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0xE6000000))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 16.dp, bottom = 14.dp)) {
            if (logo != null) {
                AsyncImage(
                    model = logo,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier.width(130.dp).height(46.dp),
                )
            } else Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 19.sp, fontWeight = FontWeight.Medium)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                if (progress != null) {
                    Box(Modifier.padding(horizontal = 10.dp).width(70.dp).height(5.dp).background(Color(0x55FFFFFF), RoundedCornerShape(3.dp))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(Color.White, RoundedCornerShape(3.dp)))
                    }
                }
                if (subtitle != null) Text(text = subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, color = Color(0xFFD6DBDD))
            }
        }
    }
}

@Composable
fun MoviePoster(m: Movie, rank: Int? = null, badge: String? = null, onClick: () -> Unit) {
    val meta = rememberMeta(true, m.name)
    PosterCard(
        image = meta?.poster ?: m.poster,
        title = if (Repo.sbool("clean_titles", true)) meta?.title ?: TitleCleaner.clean(m.name).title else m.name,
        subtitle = meta?.year,
        rank = rank,
        badge = badge,
        wideImage = meta?.backdrop,
        logo = meta?.logo,
        watched = Repo.isWatchedMovie(meta?.tmdbId),
        onFocused = { Nav.spotlight = Spot(true, m.name, m.poster); Nav.spotlightAt = System.currentTimeMillis() },
        onClick = onClick,
    )
}

@Composable
fun ShowPoster(s: Show, rank: Int? = null, badge: String? = null, onClick: () -> Unit) {
    val meta = rememberMeta(false, s.name)
    PosterCard(
        image = meta?.poster ?: s.cover,
        title = if (Repo.sbool("clean_titles", true)) meta?.title ?: TitleCleaner.clean(s.name).title else s.name,
        subtitle = meta?.year,
        rank = rank,
        badge = badge,
        wideImage = meta?.backdrop,
        logo = meta?.logo,
        watched = Repo.showWatched(meta),
        onFocused = { Nav.spotlight = Spot(false, s.name, s.cover); Nav.spotlightAt = System.currentTimeMillis() },
        onClick = onClick,
    )
}

@Composable
fun SectionTitle(text: String, chevron: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text = text.uppercase(), fontSize = 19.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB8BCC0), letterSpacing = 1.sp)
        if (chevron) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = Color(0xFFB8BCC0), modifier = Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
fun <T> ContentRow(
    title: String,
    items: List<T>,
    chevron: Boolean = false,
    onMore: (() -> Unit)? = null,
    card: @Composable (T) -> Unit,
) {
    Column(Modifier.padding(top = 4.dp)) {
        SectionTitle(title, chevron, Modifier.padding(start = 64.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 64.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(items) { card(it) }
            if (onMore != null) item { MoreCard(onMore) }
        }
    }
}

@Composable
fun EmptyState(message: String) {
    Box(Modifier.fillMaxSize().padding(64.dp), contentAlignment = Alignment.Center) {
        Text(message, fontSize = 22.sp, color = MutedText, textAlign = TextAlign.Center)
    }
}

/** Zendernaam zoals getoond: opgeschoond (zonder 4K, HD, landcode) als "Titels opschonen" aanstaat. */
val nl.lumio.tv.data.Channel.label: String
    get() = if (Repo.sbool("clean_titles", true)) TitleCleaner.channel(name) else name

/** Laatste tegel van een rij: opent een pagina met alles uit die categorie. */
@Composable
fun MoreCard(onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.width(150.dp).aspectRatio(2f / 3f),
        shape = RoundedCornerShape(12.dp),
        container = Color(0x22FFFFFF),
        focusedContainer = Color.White,
        focusedContent = Color.Black,
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(44.dp))
            Text("Meer", fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
    }
}


/** "Gezien": doorzichtig rond bolletje met een wit vinkje en een witte rand, rechtsboven op een poster. */
@Composable
fun SeenBadge(modifier: Modifier = Modifier) {
    val circle = androidx.compose.foundation.shape.CircleShape
    Box(
        modifier
            .size(18.dp)
            .background(Color(0x40161A30), circle)
            .background(Color(0x38FFFFFF), circle)
            .border(1.2.dp, Color(0xD9FFFFFF), circle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = "Gezien",
            tint = Color.White,
            modifier = Modifier.size(11.dp),
        )
    }
}
