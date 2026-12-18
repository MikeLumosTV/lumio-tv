package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import nl.lumio.tv.data.Channel
import nl.lumio.tv.data.EpgItem
import nl.lumio.tv.data.PlayItem
import nl.lumio.tv.data.Repo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class FolderDef(val key: String, val title: String, val channels: List<Channel>)

private val TimeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
private val DayKeyFmt = SimpleDateFormat("yyyyMMdd", Locale.US)

private fun fmtTime(sec: Long) = TimeFmt.format(Date(sec * 1000))

/** Eerste keer OK: preview in beeld. Nogmaals OK op dezelfde zender: volledig scherm. */
private fun openChannel(ch: Channel) {
    if (Repo.liveSelected == ch.id) {
        Nav.open(Overlay.Player(PlayItem("live:${ch.id}", ch.label, "Live", ch.url, ch.logo, true)))
    } else {
        Repo.liveSelected = ch.id
    }
}

private fun leftOpensSidebar(ev: androidx.compose.ui.input.key.KeyEvent): Boolean {
    if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft && !Repo.liveSidebar) {
        Repo.liveSidebar = true
        return true
    }
    return false
}

@Composable
private fun rememberNowSec(): Long {
    val now by produceState(System.currentTimeMillis() / 1000) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis() / 1000
        }
    }
    return now
}

@Composable
private fun rememberEpg(ch: Channel?): List<EpgItem>? {
    val epg by produceState<List<EpgItem>?>(null, ch?.id) {
        value = null
        value = if (ch == null) emptyList() else Repo.epg(ch, 24).sortedBy { it.start }
    }
    return epg
}

@Composable
fun LiveScreen() {
    val c = Repo.catalog
    if (c.channels.isEmpty()) {
        EmptyState("Geen zenders gevonden. Controleer je verbinding bij Instellingen.")
        return
    }
    val byCat = remember(c) { c.channels.groupBy { it.categoryId } }
    val byId = remember(c) { c.channels.associateBy { it.id } }
    val recentIds = Repo.recentChannelIds.toList()
    val catOrder = catPrefs("live", rememberRowDefs("live"))
    val names = Repo.settings.filterKeys { it.startsWith("catname_") }.toMap()
    val folders = remember(c, recentIds, catOrder, names) {
        buildList {
            add(FolderDef("recent", "Recent bekeken", recentIds.mapNotNull { byId[it] }))
            val cats = c.liveCategories.associateBy { "cat:${it.id}" }
            catOrder.filter { it.visible }.forEach { p ->
                val cat = cats[p.id] ?: return@forEach
                byCat[cat.id]?.let { add(FolderDef(p.id, Repo.catLabel(p.id, cat.name), it)) }
            }
        }
    }
    val savedFolder = Repo.liveFolder ?: Repo.sget("live_folder", "").ifBlank { null }
    val folder = folders.firstOrNull { it.key == savedFolder } ?: folders.getOrNull(1) ?: folders[0]
    val sidebar = Repo.liveSidebar
    val contentFocus = remember { FocusRequester() }
    val sideFocus = remember { FocusRequester() }
    var focusedId by remember { mutableStateOf<String?>(null) }
    val firstRun = remember { booleanArrayOf(true) }

    BackHandler(enabled = sidebar) { Repo.liveSidebar = false }
    LaunchedEffect(sidebar) {
        delay(80)
        if (sidebar) {
            runCatching { sideFocus.requestFocus() }
        } else if (!firstRun[0] || Repo.liveSelected != null) {
            runCatching { contentFocus.requestFocus() }
        }
        firstRun[0] = false
    }

    val selectedCh = Repo.liveSelected?.let { byId[it] }
    val shown = selectedCh ?: folder.channels.firstOrNull { it.id == focusedId } ?: folder.channels.firstOrNull()

    var menuFor by remember { mutableStateOf<FolderDef?>(null) }
    // TV-gids: begin direct met de laatst bekeken zender; zonder opgeslagen map staat de gids bij de map van die zender.
    LaunchedEffect(Unit) {
        if (Repo.liveView == "guide" && Repo.liveSelected == null) {
            Repo.recentChannelIds.firstOrNull()?.let { id ->
                val ch = byId[id]
                if (ch != null) {
                    val key = "cat:${ch.categoryId}"
                    if (savedFolder == null && folders.any { it.key == key }) Repo.liveFolder = key
                    Repo.liveSelected = id
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
    LiveBackground(shown?.id ?: folder.key)
    Row(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = sidebar,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
        ) {
            Sidebar(folders, folder.key, sideFocus, onLong = { if (it.key != "recent") menuFor = it }) { key ->
                Repo.liveFolder = key
                Repo.sput("live_folder", key)
                Repo.liveSelected = null
                Repo.liveSidebar = false
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (Repo.liveView == "guide") {
                GuideMode(folder, shown, selectedCh, contentFocus) { focusedId = it }
            } else {
                ListMode(folder, shown, selectedCh?.id, sidebar, contentFocus) { focusedId = it }
            }
        }
    }
    menuFor?.let { f -> FolderMenu(f) { menuFor = null } }
    }
}

/** Lang indrukken op een map: naam aanpassen of de map verbergen. */
@Composable
private fun FolderMenu(f: FolderDef, onClose: () -> Unit) {
    BackHandler { onClose() }
    var name by remember { mutableStateOf(f.title) }
    val fr = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(560.dp).background(Color(0xF2262A2D), RoundedCornerShape(28.dp)).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(f.title, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Field("Naam van de map", name) { name = it }
            FocusSurface(
                onClick = {
                    Repo.sput("catname_${f.key}", name.trim())
                    onClose()
                },
                modifier = Modifier.fillMaxWidth().focusRequester(fr),
                shape = RoundedCornerShape(20.dp),
                container = Color(0x22FFFFFF), focusedContainer = Color.White, focusedContent = Color.Black,
                focusedScale = 1.02f, showBorder = false,
            ) { Text("Naam bewaren", fontSize = 20.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
            FocusSurface(
                onClick = {
                    Repo.sput("catname_${f.key}", "")
                    onClose()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                container = Color(0x22FFFFFF), focusedContainer = Color.White, focusedContent = Color.Black,
                focusedScale = 1.02f, showBorder = false,
            ) { Text("Originele naam herstellen", fontSize = 20.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
            FocusSurface(
                onClick = {
                    val prefs = Repo.rowPrefs("live", rowDefs("live"))
                    Repo.saveRowPrefs("live", prefs.map { if (it.id == f.key) it.copy(visible = false) else it })
                    if (Repo.liveFolder == f.key) Repo.liveFolder = null
                    onClose()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                container = Color(0x22FFFFFF), focusedContainer = Color(0xFFFF8A80), focusedContent = Color.Black,
                focusedScale = 1.02f, showBorder = false,
            ) { Text("Map verbergen", fontSize = 20.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) }
            Text("Verborgen mappen zet je weer aan via Instellingen › Inhoud › Inhoud bewerken.", fontSize = 15.sp, color = MutedText)
        }
    }
    LaunchedEffect(Unit) { delay(100); runCatching { fr.requestFocus() } }
}

// ---- Mappen links -----------------------------------------------------------------------------

@Composable
private fun Sidebar(folders: List<FolderDef>, currentKey: String, focus: FocusRequester, onLong: (FolderDef) -> Unit, onPick: (String) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = folders.indexOfFirst { it.key == currentKey }.coerceAtLeast(0))
    LazyColumn(
        state = state,
        modifier = Modifier.width(300.dp).fillMaxHeight(),
        contentPadding = PaddingValues(start = 24.dp, end = 12.dp, top = 132.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(folders, key = { it.key }) { f ->
            val current = f.key == currentKey
            FocusSurface(
                onClick = { onPick(f.key) },
                onLongClick = { onLong(f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .then(if (current) Modifier.focusRequester(focus) else Modifier)
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionRight) {
                            Repo.liveSidebar = false
                            true
                        } else {
                            false
                        }
                    },
                shape = RoundedCornerShape(26.dp),
                container = if (current) Color(0x33FFFFFF) else Color.Transparent,
                focusedContainer = Color.White,
                focusedContent = Color.Black,
                focusedScale = 1.02f,
                showBorder = false,
            ) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (f.key == "recent") Icons.Outlined.History else Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(24.dp))
                    Text(
                        f.title.uppercase(),
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

// ---- Weergave 1: lijst met preview --------------------------------------------------------------

@Composable
private fun ListMode(
    folder: FolderDef,
    shown: Channel?,
    selectedId: String?,
    sidebar: Boolean,
    contentFocus: FocusRequester,
    onFocus: (String) -> Unit,
) {
    val now = rememberNowSec()
    val focusIdx = folder.channels.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = focusIdx)
    Row(Modifier.fillMaxSize().padding(top = 124.dp, start = if (sidebar) 8.dp else 48.dp, end = 48.dp, bottom = 16.dp)) {
        Column(Modifier.width(if (sidebar) 380.dp else 466.dp)) {
            Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(folder.title.uppercase(), fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MutedText, modifier = Modifier.padding(start = 6.dp).size(26.dp))
            }
            if (folder.channels.isEmpty()) {
                EmptyState("Nog geen zenders bekeken.")
            } else {
                LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    itemsIndexed(folder.channels, key = { _, ch -> ch.id }) { i, ch ->
                        ChannelRow(
                            ch = ch,
                            selected = ch.id == selectedId,
                            now = now,
                            modifier = if (i == focusIdx) Modifier.focusRequester(contentFocus) else Modifier,
                            onFocus = { onFocus(ch.id) },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(24.dp))
        if (shown != null) {
            RightPanel(shown, preview = selectedId != null, compact = sidebar, now = now, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ChannelRow(ch: Channel, selected: Boolean, now: Long, modifier: Modifier, onFocus: () -> Unit) {
    val epg = rememberEpg(ch)
    val current = epg?.firstOrNull { it.start <= now && it.end > now }
    FocusSurface(
        onClick = { openChannel(ch) },
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .onFocusChanged { if (it.hasFocus) onFocus() }
            .onPreviewKeyEvent { leftOpensSidebar(it) },
        shape = RoundedCornerShape(36.dp),
        container = if (selected) Color(0x4DFFFFFF) else Color(0x26FFFFFF),
        focusedContainer = Color(0x66FFFFFF),
        focusedScale = 1.02f,
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp, 48.dp), contentAlignment = Alignment.Center) {
                if (ch.logo != null) {
                    AsyncImage(model = ch.logo, contentDescription = ch.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(ch.label.uppercase(), fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    current?.title ?: if (epg == null) "" else "Live",
                    fontSize = 15.sp,
                    color = Color(0xFFD6DDD6),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (current != null) {
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                    Text(fmtTime(current.start) + " – " + fmtTime(current.end), fontSize = 13.sp, color = Color(0xFFD6DDD6), maxLines = 1)
                    Box(Modifier.padding(top = 6.dp).width(96.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x55FFFFFF))) {
                        val total = (current.end - current.start).coerceAtLeast(1)
                        Box(Modifier.fillMaxHeight().fillMaxWidth(((now - current.start).toFloat() / total).coerceIn(0f, 1f)).background(Color.White))
                    }
                }
            }
        }
    }
}

@Composable
private fun RightPanel(ch: Channel, preview: Boolean, compact: Boolean, now: Long, modifier: Modifier) {
    val epg = rememberEpg(ch)
    val items = epg.orEmpty()
    val current = items.firstOrNull { it.start <= now && it.end > now }
    val upcoming = items.filter { it.start >= (current?.end ?: now) }
    Column(
        modifier.fillMaxHeight().then(if (compact) Modifier.widthIn(max = 460.dp) else Modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PreviewBox(ch, preview, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        if (compact) {
            InfoCard(ch, current, epg == null, now, 3, Modifier.fillMaxWidth().weight(1f))
            UpNextCard(upcoming, now, Modifier.fillMaxWidth().weight(1f))
        } else {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoCard(ch, current, epg == null, now, 5, Modifier.weight(1.25f).fillMaxHeight())
                UpNextCard(upcoming, now, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun PreviewBox(ch: Channel, playing: Boolean, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFF0C0F0D))) {
        if (playing) {
            LivePreview(ch, Modifier.fillMaxSize())
        } else {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                if (ch.logo != null) AsyncImage(model = ch.logo, contentDescription = ch.name, contentScale = ContentScale.Fit, modifier = Modifier.size(120.dp, 60.dp))
                Text("Druk op OK voor een preview", fontSize = 15.sp, color = MutedText, modifier = Modifier.padding(top = 8.dp))
            }
        }
        Text(
            "LIVE",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .background(Color(0x99000000), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun InfoCard(ch: Channel, current: EpgItem?, loading: Boolean, now: Long, descLines: Int, modifier: Modifier) {
    Column(modifier.background(Color(0x33FFFFFF), RoundedCornerShape(18.dp)).padding(18.dp)) {
        Text(current?.title ?: ch.label, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val desc = when {
            current != null -> current.description
            loading -> "Programma laden…"
            else -> "Geen programma-informatie beschikbaar."
        }
        if (desc.isNotBlank()) {
            Text(desc, fontSize = 15.sp, lineHeight = 21.sp, color = Color(0xFFE3E9E3), maxLines = descLines, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.weight(1f))
        if (current != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fmtTime(current.start) + " – " + fmtTime(current.end), fontSize = 15.sp, color = Color(0xFFD6DDD6))
                Box(Modifier.padding(horizontal = 12.dp).weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x55FFFFFF))) {
                    val total = (current.end - current.start).coerceAtLeast(1)
                    Box(Modifier.fillMaxHeight().fillMaxWidth(((now - current.start).toFloat() / total).coerceIn(0f, 1f)).background(Color.White))
                }
                Text("${((current.end - now) / 60).coerceAtLeast(0)} min", fontSize = 15.sp, color = Color(0xFFD6DDD6))
            }
        }
    }
}

@Composable
private fun UpNextCard(upcoming: List<EpgItem>, now: Long, modifier: Modifier) {
    val today = DayKeyFmt.format(Date(now * 1000))
    Column(modifier.background(Color(0x33FFFFFF), RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text("STRAKS", fontSize = 13.sp, letterSpacing = 2.sp, color = MutedText, fontWeight = FontWeight.Medium)
        var shownTomorrow = false
        upcoming.take(4).forEach { p ->
            if (!shownTomorrow && DayKeyFmt.format(Date(p.start * 1000)) != today) {
                shownTomorrow = true
                Text("MORGEN", fontSize = 13.sp, letterSpacing = 2.sp, color = MutedText, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
            }
            Row(Modifier.padding(top = 6.dp)) {
                Text(fmtTime(p.start), fontSize = 15.sp, color = Color(0xFFD6DDD6), modifier = Modifier.width(56.dp))
                Text(p.title, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---- Weergave 2: TV-gids -------------------------------------------------------------------------

private val DP_PER_MIN: Dp = 5.3.dp
private val LOGO_W = 238.dp
private const val SPAN_MIN = 480
private val CELL = Color(0x33FFFFFF)
private val CELL_NOW = Color(0x40FFFFFF)

private val DateFmt = java.text.SimpleDateFormat("EEE d MMM", java.util.Locale("nl", "NL"))

@Composable
private fun GuideMode(
    folder: FolderDef,
    shown: Channel?,
    selected: Channel?,
    contentFocus: FocusRequester,
    onFocus: (String) -> Unit,
) {
    val now = rememberNowSec()
    val startSec = remember { System.currentTimeMillis() / 1000 / 1800 * 1800 - 3600 }
    val hScroll = rememberScrollState()
    val totalWidth = DP_PER_MIN * SPAN_MIN
    val epg = rememberEpg(shown)
    val current = epg?.firstOrNull { it.start <= now && it.end > now }
    val focusIdx = folder.channels.indexOfFirst { it.id == selected?.id }.coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = focusIdx)

    Column(Modifier.fillMaxSize().padding(top = 124.dp)) {
        // Bovenaan: live preview links, zender, programma en beschrijving rechts.
        Row(Modifier.fillMaxWidth().height(184.dp).padding(horizontal = 34.dp), verticalAlignment = Alignment.Top) {
            if (shown != null) {
                Column(Modifier.weight(1f)) {
                    Text(shown.label.uppercase(), fontSize = 18.sp, color = Color(0xFFC9CED1), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(current?.title ?: if (epg == null) "" else "Live", fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (current != null) {
                        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(fmtTime(current.start) + " – " + fmtTime(current.end), fontSize = 18.sp, color = Color(0xFFD6DDD6))
                            Box(Modifier.padding(horizontal = 12.dp).width(110.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x55FFFFFF))) {
                                val total = (current.end - current.start).coerceAtLeast(1)
                                Box(Modifier.fillMaxHeight().fillMaxWidth(((now - current.start).toFloat() / total).coerceIn(0f, 1f)).background(Color.White))
                            }
                            Text("${((current.end - now) / 60).coerceAtLeast(0)} min", fontSize = 18.sp, color = Color(0xFFD6DDD6))
                        }
                        if (current.description.isNotBlank()) {
                            Text(current.description, fontSize = 18.sp, color = Color(0xFFBFC6C9), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
                Spacer(Modifier.width(24.dp))
                PreviewBox(shown, selected != null, Modifier.width(300.dp).aspectRatio(16f / 9f))
            }
        }
        if (folder.channels.isEmpty()) {
            EmptyState("Nog geen zenders bekeken.")
            return@Column
        }
        // Tijdlijn: datum en huidige tijd links, halve uren rechts.
        Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.width(LOGO_W + 6.dp).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(DateFmt.format(Date(now * 1000)).replaceFirstChar { it.uppercase() }, fontSize = 17.sp, color = Color(0xFFC9CED1))
                Text(fmtTime(now), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
            }
            Box(Modifier.weight(1f).horizontalScroll(hScroll)) {
                Box(Modifier.width(totalWidth)) {
                    for (i in 0 until SPAN_MIN / 30) {
                        Text(fmtTime(startSec + i * 1800L), fontSize = 18.sp, color = Color(0xFFE3E7E9), modifier = Modifier.offset(x = DP_PER_MIN * (i * 30) + 10.dp))
                    }
                }
            }
        }
        LazyColumn(
            state = state,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            itemsIndexed(folder.channels, key = { _, ch -> ch.id }) { i, ch ->
                GuideRow(
                    ch = ch,
                    selected = ch.id == selected?.id,
                    startSec = startSec,
                    nowSec = now,
                    totalWidth = totalWidth,
                    hScroll = hScroll,
                    logoModifier = if (i == focusIdx) Modifier.focusRequester(contentFocus) else Modifier,
                    onFocus = { onFocus(ch.id) },
                )
            }
        }
    }
}

@Composable
private fun GuideRow(
    ch: Channel,
    selected: Boolean,
    startSec: Long,
    nowSec: Long,
    totalWidth: Dp,
    hScroll: androidx.compose.foundation.ScrollState,
    logoModifier: Modifier,
    onFocus: () -> Unit,
) {
    val epg = rememberEpg(ch)
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .onFocusChanged { if (it.hasFocus) onFocus() },
    ) {
        FocusSurface(
            onClick = { openChannel(ch) },
            modifier = logoModifier
                .size(LOGO_W, 54.dp)
                .onPreviewKeyEvent { leftOpensSidebar(it) },
            shape = RoundedCornerShape(14.dp),
            container = CELL,
            focusedContainer = Color.White,
            focusedContent = Color.Black,
            focusedScale = 1f,
            showBorder = false,
        ) {
            Row(Modifier.fillMaxSize().padding(start = 10.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    if (selected) androidx.tv.material3.Icon(Icons.Filled.PlayArrow, contentDescription = "Speelt nu", modifier = Modifier.size(22.dp))
                }
                Box(Modifier.padding(start = 6.dp).size(46.dp, 34.dp), contentAlignment = Alignment.Center) {
                    if (ch.logo != null) AsyncImage(model = ch.logo, contentDescription = ch.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                Text(ch.label.uppercase(), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f).fillMaxHeight().horizontalScroll(hScroll)) {
            Box(Modifier.width(totalWidth).fillMaxHeight()) {
                val items = epg.orEmpty().filter { it.end > startSec }.sortedBy { it.start }
                val spanDp = totalWidth.value
                var cursor = 0f
                if (items.isEmpty()) {
                    ProgramBlock(0.dp, totalWidth - 3.dp, if (epg == null) "…" else "Geen gids beschikbaar", "Druk op OK om live te kijken", 0f) { openChannel(ch) }
                } else {
                    items.forEach { p ->
                        val x0 = (((p.start - startSec).coerceAtLeast(0)) / 60f) * DP_PER_MIN.value
                        val x1 = (((p.end - startSec).coerceAtMost(SPAN_MIN * 60L)) / 60f) * DP_PER_MIN.value
                        val from = maxOf(x0, cursor)
                        if (from - cursor > 40f) {
                            ProgramBlock(cursor.dp, (from - cursor).dp - 3.dp, "Geen programma-informatie", "", 0f) { openChannel(ch) }
                        }
                        if (x1 - from > 20f) {
                            val isNow = p.start <= nowSec && p.end > nowSec
                            ProgramBlock(
                                x = from.dp,
                                width = (x1 - from).dp - 3.dp,
                                title = p.title.ifBlank { "Programma" },
                                time = fmtTime(p.start) + " - " + fmtTime(p.end),
                                progress = if (isNow) ((nowSec - p.start).toFloat() / (p.end - p.start).coerceAtLeast(1)).coerceIn(0f, 1f) else 0f,
                            ) { openChannel(ch) }
                            cursor = x1
                        }
                    }
                    if (spanDp - cursor > 40f) {
                        ProgramBlock(cursor.dp, (spanDp - cursor).dp - 3.dp, "Geen programma-informatie", "", 0f) { openChannel(ch) }
                    }
                }
                // Rode lijn op het huidige tijdstip.
                val nowX = ((nowSec - startSec) / 60f) * DP_PER_MIN.value
                if (nowX in 0f..spanDp) {
                    Box(Modifier.offset(x = nowX.dp).width(2.dp).fillMaxHeight().background(Color(0xFFFF5252)))
                }
            }
        }
    }
}

@Composable
private fun ProgramBlock(x: Dp, width: Dp, title: String, time: String, progress: Float, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .offset(x = x)
            .size(width, 54.dp),
        shape = RoundedCornerShape(14.dp),
        container = CELL,
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1f,
        showBorder = false,
    ) {
        // Het deel dat al gespeeld is, is iets lichter (zoals in de gids van NowSeen).
        if (progress > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(CELL_NOW))
        Column(Modifier.padding(horizontal = 12.dp, vertical = 5.dp)) {
            Text(title, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (time.isNotEmpty()) Text(time, fontSize = 14.sp, color = LocalContentColor.current.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
