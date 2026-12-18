package nl.lumio.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
    container: Color = Color(0x22FFFFFF),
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
            focusedBorder = if (showBorder) Border(BorderStroke(3.dp, Color.White), shape = shape) else Border.None,
        ),
        content = content,
    )
}

/** Haalt TMDB-gegevens op voor een IPTV-titel. Geeft null zolang er niets is (of geen sleutel). */
@Composable
fun rememberMeta(movie: Boolean, name: String): Meta? {
    val key = remember(movie, name) { Repo.metaKey(movie, name) }
    LaunchedEffect(key, Repo.tmdbKey) { Repo.ensureMeta(movie, name) }
    return Repo.metas[key]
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

@Composable
fun PosterCard(
    image: String?,
    title: String,
    subtitle: String? = null,
    progress: Float? = null,
    rank: Int? = null,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Column(Modifier.width(150.dp)) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .onFocusChanged { if (it.hasFocus) onFocused?.invoke() },
        ) {
            AsyncImage(
                model = image,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (rank != null) RankNumber(rank, Modifier.align(Alignment.TopStart).padding(start = 8.dp))
            if (progress != null) ProgressBar(progress, Modifier.align(Alignment.BottomStart))
        }
        val showTitle = Repo.sbool("po_title", true)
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
    onClick: () -> Unit,
) {
    Column(Modifier.width(266.dp)) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            AsyncImage(
                model = image,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (progress != null) ProgressBar(progress, Modifier.align(Alignment.BottomStart))
        }
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp),
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 17.sp,
                color = MutedText,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

@Composable
fun MoviePoster(m: Movie, rank: Int? = null, onClick: () -> Unit) {
    val meta = rememberMeta(true, m.name)
    PosterCard(
        image = meta?.poster ?: m.poster,
        title = if (Repo.sbool("clean_titles", true)) meta?.title ?: TitleCleaner.clean(m.name).title else m.name,
        subtitle = meta?.year,
        rank = rank,
        onFocused = { Nav.spotlight = Spot(true, m.name, m.poster); Nav.spotlightAt = System.currentTimeMillis() },
        onClick = onClick,
    )
}

@Composable
fun ShowPoster(s: Show, rank: Int? = null, onClick: () -> Unit) {
    val meta = rememberMeta(false, s.name)
    PosterCard(
        image = meta?.poster ?: s.cover,
        title = if (Repo.sbool("clean_titles", true)) meta?.title ?: TitleCleaner.clean(s.name).title else s.name,
        subtitle = meta?.year,
        rank = rank,
        onFocused = { Nav.spotlight = Spot(false, s.name, s.cover); Nav.spotlightAt = System.currentTimeMillis() },
        onClick = onClick,
    )
}

@Composable
fun SectionTitle(text: String, chevron: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text = text, fontSize = 26.sp, fontWeight = FontWeight.Medium)
        if (chevron) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MutedText, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
fun <T> ContentRow(
    title: String,
    items: List<T>,
    chevron: Boolean = false,
    card: @Composable (T) -> Unit,
) {
    Column(Modifier.padding(top = 12.dp)) {
        SectionTitle(title, chevron, Modifier.padding(start = 64.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 64.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(items) { card(it) }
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
