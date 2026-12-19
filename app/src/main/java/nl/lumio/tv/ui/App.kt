package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import nl.lumio.tv.data.Repo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private var startupDone = false

@Composable
fun LumioApp() {
    val top = Nav.stack.lastOrNull()
    BackHandler(enabled = top != null) { Nav.back() }
    LaunchedEffect(Repo.profilePicked, nl.lumio.tv.data.Sync.version) {
        if (Repo.profilePicked) runCatching { nl.lumio.tv.data.Sync.pullAll() }
    }
    // Noodrem: nooit langer dan 30 seconden op het laadscherm blijven hangen.
    LaunchedEffect(Unit) { delay(30_000); Repo.startReady = true }
    LaunchedEffect(Unit) {
        Nav.tab = when (Repo.sget("startpage", "start")) {
            "live" -> NavTab.Live
            "films" -> NavTab.Films
            "series" -> NavTab.Series
            else -> NavTab.Start
        }
        // Alleen bij de eerste start van de app laden; een herstart van het scherm (bijv. na een externe speler) niet opnieuw.
        if (!startupDone) {
            startupDone = true
            if (Repo.source != null) {
                Repo.load()
                Repo.prepareStart()
                if (Repo.error == null) Repo.refreshEpg()
            } else Repo.startReady = true
            if (Repo.sbool("auto_update", true)) nl.lumio.tv.data.Updater.check()
        }
        // Automatisch vernieuwen volgens de instelling per playlist (nooit handmatig).
        while (true) {
            kotlinx.coroutines.delay(60_000)
            if (Repo.source == null || Repo.loading || Nav.stack.lastOrNull() is Overlay.Player) continue
            val now = System.currentTimeMillis()
            fun due(stamp: String, key: String) =
                Repo.autoInterval(key)?.let { now - (Repo.sget(stamp, "0").toLongOrNull() ?: 0L) >= it } == true
            if (due("last_content", "auto_content")) {
                Repo.sput("last_content", now.toString())
                Repo.load()
                if (Repo.error == null) Repo.refreshEpg()
            } else if (due("last_epg", "auto_epg")) {
                Repo.sput("last_epg", now.toString())
                Repo.refreshEpg()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Op Live TV hoort geen filmachtergrond: daar staat een eigen kleurvlak.
        // Eén achtergrondkleur voor alle schermen (blauwpaars, zoals Live in het voorbeeld); alleen de profielkeuze heeft een eigen vlak.
        val bgBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF585B7C))
        Box(Modifier.fillMaxSize().background(bgBrush))
        if (Nav.addingPlaylist) {
            AddPlaylistFlow { Nav.addingPlaylist = false }
            return@Box
        }
        if (Repo.source == null) {
            WelcomeScreen()
            return@Box
        }
        if (!Repo.profilePicked) {
            ProfileScreen()
            return@Box
        }
        // Na het kiezen van een profiel: pas Start tonen als alles geladen is.
        if (!Repo.startReady) {
            StartLoading()
            return@Box
        }
        androidx.compose.animation.AnimatedContent(
            targetState = top,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240)) togetherWith
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(110))
            },
            label = "schermen",
        ) { t ->
            Box(Modifier.fillMaxSize()) {
                when (t) {
                    is Overlay.Player -> PlayerScreen(t.item)
                    is Overlay.MovieDetail -> MovieDetailScreen(t.movie)
                    is Overlay.ShowDetail -> ShowDetailScreen(t.show)
                    is Overlay.ManageRows -> ManageRowsScreen(t.screen)
                    Overlay.ManageContent -> ManageContentScreen()
                    is Overlay.Collection -> CollectionScreen(t.title, t.items)
                    is Overlay.Search -> {
                        SearchScreen()
                        TopBar(searchActive = true, modifier = Modifier.align(Alignment.TopCenter))
                    }
                    null -> {
                        val needsSetup = Repo.source == null && Nav.tab != NavTab.Settings
                        when {
                            needsSetup -> EmptyState("Voeg eerst je bron toe bij Instellingen › Verbindingen.")
                            else -> when (Nav.tab) {
                                NavTab.Start -> HomeScreen()
                                NavTab.Live -> LiveScreen()
                                NavTab.Series -> ShowsScreen()
                                NavTab.Films -> MoviesScreen()
                                NavTab.Settings -> SettingsScreen()
                            }
                        }
                        TopBar(searchActive = false, modifier = Modifier.align(Alignment.TopCenter))
                        // Terug op Start (bijvoorbeeld vanuit een film): de focus hoort bij de rijen te staan, niet bij het profielicoon.
                        if (Nav.tab == NavTab.Start) {
                            LaunchedEffect(Unit) {
                                delay(250)
                                runCatching { Nav.contentFocus.requestFocus() }
                            }
                        }
                        if (Repo.error != null && Nav.tab != NavTab.Settings) {
                            Text(
                                Repo.error.orEmpty(),
                                fontSize = 16.sp,
                                color = Color(0xFFFF8A80),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                            )
                        }
                    }
                }
            }
        }
        if (top !is Overlay.Player) UpdateDialog()
    }
}

/** Moer-icoon: zeshoek met een rond gat, in dezelfde lijnstijl als de andere menu-iconen. */
private val NutIcon: ImageVector = androidx.compose.ui.graphics.vector.ImageVector.Builder(
    name = "Nut", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).apply {
    path(
        stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 2f,
        strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
    ) {
        moveTo(12f, 2.5f); lineTo(20.2f, 7.25f); lineTo(20.2f, 16.75f)
        lineTo(12f, 21.5f); lineTo(3.8f, 16.75f); lineTo(3.8f, 7.25f); close()
    }
    path(stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 2f) {
        moveTo(12f, 8.5f); arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, 7f)
        arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, -7f); close()
    }
}.build()

private data class NavEntry(val tab: NavTab?, val icon: ImageVector, val label: String?)

private val START = NavEntry(NavTab.Start, Icons.Outlined.Home, "Start")
private val SEARCH = NavEntry(null, Icons.Outlined.Search, null)
private val SETTINGS = NavEntry(NavTab.Settings, NutIcon, null)
private val OPTIONAL = mapOf(
    "live" to NavEntry(NavTab.Live, Icons.Outlined.Tv, "Live TV"),
    "series" to NavEntry(NavTab.Series, Icons.Outlined.VideoLibrary, "Series"),
    "films" to NavEntry(NavTab.Films, Icons.Outlined.Movie, "Films"),
)

/** Start, zoeken en instellingen staan altijd in het menu; de rest bepaalt de gebruiker. */
private fun menuEntries(): List<NavEntry> = buildList {
    add(START)
    Repo.rowPrefs("menu", rowDefs("menu")).filter { it.visible }.forEach { p -> OPTIONAL[p.id]?.let { add(it) } }
    add(SEARCH)
    add(SETTINGS)
}

/** Menubalk bovenaan: profiel links, pil met tabs in het midden, klok rechts. */
@Composable
fun TopBar(searchActive: Boolean, modifier: Modifier = Modifier) {
    val hide by androidx.compose.animation.core.animateFloatAsState(if (Nav.barHidden) 1f else 0f, androidx.compose.animation.core.tween(260), label = "balk")
    Box(modifier.fillMaxWidth().graphicsLayer { translationY = -hide * 170.dp.toPx(); alpha = 1f - hide }.padding(top = 26.dp)) {
        // Vaste achtergrond achter de menubalk: posters schuiven eronder door in plaats van eroverheen.
        // Bovenaan Start laat de slide de balk zelf achtergrond geven; zodra je scrolt komt de vaste achtergrond terug.
        val scrimAlpha by androidx.compose.animation.core.animateFloatAsState(if (Nav.heroAtTop) 0f else 1f, androidx.compose.animation.core.tween(250), label = "scrim")
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(y = (-26).dp)
                .fillMaxWidth()
                .height(124.dp)
                .graphicsLayer { alpha = scrimAlpha }
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to Color(0xFF585B7C),
                        0.72f to Color(0xFF585B7C),
                        1f to Color(0x00585B7C),
                    ),
                ),
        )
        val prof = Repo.activeProfile
        val topImg = avatarPainter(prof?.avatar)
        FocusSurface(
            onClick = { Repo.profilePicked = false },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 72.dp)
                .size(52.dp),
            shape = RoundedCornerShape(11.dp),
            container = if (topImg != null) Color(0xFFD9CFF2) else prof?.tint() ?: Color(0xFF8A6A4A),
            focusedContainer = if (topImg != null) Color(0xFFD9CFF2) else prof?.tint() ?: Color(0xFF8A6A4A),
            focusedScale = 1.12f,
            showBorder = false,
        ) {
            if (topImg != null) {
                androidx.compose.foundation.Image(topImg, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = 1.12f, scaleY = 1.12f))
            } else Text(prof?.avatar?.ifBlank { null } ?: prof?.name?.take(1)?.uppercase() ?: "L", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 136.dp)) {
            val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
            Text(if (hour < 12) "Goedemorgen," else if (hour < 18) "Goedemiddag," else "Goedenavond,", fontSize = 17.sp, color = Color(0xFFC9CED1))
            Text(prof?.name.orEmpty(), fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        // Rechtsboven: datum en "playlist actief", of tijdens het bijwerken de voortgang. Ze wisselen met een zachte overgang.
        // De updatemelding gaat nooit vanzelf weg: alleen Negeer of Installeren haalt hem weg, en andere meldingen schuiven er niet overheen.
        val topMode = if (nl.lumio.tv.data.Updater.showBadge) 4 else if (Repo.syncText != null) 1 else if (Repo.expiryNotice != null) 2 else if (Repo.appExpiryNotice != null) 3 else 0
        // De verloopmeldingen blijven 8 seconden staan en gaan dan vanzelf weg; daarna komt de datum terug.
        LaunchedEffect(topMode) {
            when (topMode) {
                2 -> { delay(8_000); Repo.expiryNotice = null }
                3 -> { delay(8_000); Repo.appExpiryNotice = null }
            }
        }
        androidx.compose.animation.AnimatedContent(
            targetState = topMode,
            transitionSpec = {
                (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(380)) { it / 2 } +
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(300, delayMillis = 120))) togetherWith
                    (androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(320)) { -it / 2 } +
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)))
            },
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 72.dp),
            label = "topRight"
        ) { mode ->
          if (mode == 1) SyncBadge() else if (mode == 2) ExpiryStatus() else if (mode == 3) AppAccountStatus() else if (mode == 4) UpdateBadge() else
        Column(horizontalAlignment = Alignment.End) {
            val date = remember { java.text.SimpleDateFormat("EEEE d MMM", java.util.Locale("nl", "NL")).format(java.util.Date()).replaceFirstChar { it.uppercase() } }
            Text(date, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            if (Repo.sources.isNotEmpty()) Text("${Repo.sources.size} playlist${if (Repo.sources.size == 1) "" else "s"} actief", fontSize = 14.sp, color = Color(0xFFC9CED1))
        }
        }
        Row(
            Modifier
                .align(Alignment.Center)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0x59000000))
                .padding(4.dp)
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                        runCatching { Nav.contentFocus.requestFocus(); true }.getOrDefault(false)
                    } else false
                },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            menuEntries().forEach { e ->
                val selected = if (e.tab == null) searchActive else (!searchActive && Nav.tab == e.tab)
                FocusSurface(
                    onClick = {
                        if (e.tab == null) {
                            if (Nav.stack.lastOrNull() !is Overlay.Search) Nav.open(Overlay.Search)
                        } else {
                            Nav.stack.clear()
                            Nav.tab = e.tab
                        }
                    },
                    shape = RoundedCornerShape(19.dp),
                    container = if (selected) Color(0x38FFFFFF) else Color.Transparent,
                    focusedContainer = Color.White,
                    focusedContent = Color.Black,
                    focusedScale = 1.04f,
                    showBorder = false,
                ) {
                    Row(
                        Modifier.padding(horizontal = if (e.label == null) 13.dp else 15.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(e.icon, contentDescription = e.label ?: "Zoeken of instellingen", modifier = Modifier.size(21.dp))
                        if (e.label != null) {
                            Text(e.label, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Clock(modifier: Modifier = Modifier) {
    val pattern = if (Repo.sget("timefmt", "24") == "12") "h:mm a" else "HH:mm"
    val fmt = remember(pattern) { SimpleDateFormat(pattern, Locale.getDefault()) }
    var now by remember { mutableStateOf(fmt.format(Date())) }
    LaunchedEffect(fmt) {
        while (true) {
            now = fmt.format(Date())
            delay(15_000)
        }
    }
    Text(now, fontSize = 28.sp, fontWeight = FontWeight.Medium, modifier = modifier)
}

/** Niet-bedienbaar voorbeeld van het menu; volgt direct de keuzes in "Menu aanpassen". */
@Composable
internal fun MenuPreview() {
    Row(
        Modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0x59000000))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        menuEntries().forEachIndexed { i, e ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(19.dp))
                    .background(if (i == 0) Color(0x38FFFFFF) else Color.Transparent)
                    .padding(horizontal = if (e.label == null) 13.dp else 15.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(e.icon, contentDescription = e.label, modifier = Modifier.size(21.dp))
                if (e.label != null) {
                    Text(e.label, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** Laadscherm tussen het kiezen van een profiel en Start. */
@Composable
private fun StartLoading() {
    val prof = Repo.activeProfile
    val img = avatarPainter(prof?.avatar)
    val progress by androidx.compose.animation.core.animateFloatAsState(Repo.syncProgress, androidx.compose.animation.core.tween(350), label = "laden")
    Box(Modifier.fillMaxSize().background(Color(0xFF585B7C)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (img != null) {
                androidx.compose.foundation.Image(img, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(150.dp).clip(androidx.compose.foundation.shape.CircleShape))
            }
            Text(if (prof != null) "Welkom terug, ${prof.name}" else "Lumio", fontSize = 34.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 22.dp))
            Text(Repo.syncText ?: "Start wordt voorbereid…", fontSize = 17.sp, color = Color(0xFFD4D8E6), modifier = Modifier.padding(top = 8.dp))
            Box(Modifier.padding(top = 26.dp).width(300.dp).height(6.dp).background(Color(0x33FFFFFF), RoundedCornerShape(3.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0.05f, 1f)).background(Color.White, RoundedCornerShape(3.dp)))
            }
        }
    }
}
