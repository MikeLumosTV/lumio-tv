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
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.onFocusChanged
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
private var introShown = false

@Composable
fun LumioApp() {
    val top = Nav.stack.lastOrNull()
    BackHandler(enabled = top != null) { Nav.back() }
    var intro by remember { mutableStateOf(!introShown) }
    var confirmExit by remember { mutableStateOf(false) }
    // Terug op een hoofdpagina gaat eerst naar Start; pas daar vraagt de app of je wilt afsluiten.
    BackHandler(enabled = top == null && Repo.profilePicked && !intro && !confirmExit && !Nav.addingPlaylist) {
        if (Nav.tab == NavTab.Start) confirmExit = true else { Nav.settingsPage = null; Nav.tab = NavTab.Start }
    }
    LaunchedEffect(Repo.profilePicked, nl.lumio.tv.data.Sync.version) {
        if (Repo.profilePicked) runCatching { nl.lumio.tv.data.Sync.pullAll() }
    }
    // Terug uit een film-, serie- of andere pagina: het menu is altijd zichtbaar.
    LaunchedEffect(top) { Nav.barHidden = false }
    // Na het kiezen van een profiel wachten we hooguit 3 seconden op het voorladen.
    LaunchedEffect(Repo.profilePicked) { if (Repo.profilePicked) { delay(3_000); Repo.startReady = true } }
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
        GlassBackground()
        if (intro) {
            // Opstartscherm; bij automatisch inloggen blijft het staan tot Start klaar is.
            LumioIntro(ready = !Repo.profilePicked || Repo.startReady) { introShown = true; intro = false }
            return@Box
        }
        if (Nav.addingPlaylist) {
            AddPlaylistFlow { Nav.addingPlaylist = false }
            return@Box
        }
        if (Repo.source == null) {
            WelcomeScreen()
            return@Box
        }
        // Na het kiezen van een profiel: pas Start tonen als alles geladen is.
        // Geen laadscherm: alles wordt al tijdens de profielkeuze voorgeladen. Is dat nog niet klaar, dan blijft hooguit
        // heel even de effen achtergrond staan (maximaal 3 seconden) en verschijnt Start daarna alsnog.
        val stage = if (!Repo.profilePicked) 0 else if (!Repo.startReady) 1 else 2
        androidx.compose.animation.AnimatedContent(
            targetState = stage,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val fade = androidx.compose.animation.core.tween<Float>(520, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                if (targetState > initialState) {
                    // Profiel gekozen: het profielscherm vervaagt en zweeft iets naar je toe, Start komt zacht binnen.
                    (androidx.compose.animation.fadeIn(fade, 0f) + androidx.compose.animation.scaleIn(fade, initialScale = 0.94f))
                        .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(320)) + androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(420), targetScale = 1.08f))
                } else {
                    (androidx.compose.animation.fadeIn(fade, 0f) + androidx.compose.animation.scaleIn(fade, initialScale = 1.06f))
                        .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(320)) + androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(420), targetScale = 0.94f))
                }
            },
            label = "profielnaarstart",
        ) { st ->
        if (st == 0) { ProfileScreen() } else if (st == 1) { Box(Modifier.fillMaxSize()) } else {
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
                    is Overlay.ManageRows -> if (t.screen == "home" || t.screen == "films" || t.screen == "series") StartBuilder(t.screen) else ManageRowsScreen(t.screen)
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
        }
        }
        if (confirmExit) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            ExitDialog(onStay = { confirmExit = false }) {
                var c: android.content.Context? = ctx
                while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
                (c as? android.app.Activity)?.finishAffinity()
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
    "films" to NavEntry(NavTab.Films, Icons.Outlined.Movie, "Films"),
    "series" to NavEntry(NavTab.Series, Icons.Outlined.VideoLibrary, "Series"),
    "live" to NavEntry(NavTab.Live, Icons.Outlined.Tv, "Live TV"),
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
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun TopBar(searchActive: Boolean, modifier: Modifier = Modifier) {
    // Wie van onder naar boven scrolt komt in het menu uit (op het actieve tabblad), niet bij het profiel.
    val menuEntry = remember { androidx.compose.ui.focus.FocusRequester() }
    val hasSel = searchActive || menuEntries().any { it.tab != null && it.tab == Nav.tab }
    val hide by androidx.compose.animation.core.animateFloatAsState(if (Nav.barHidden) 1f else 0f, androidx.compose.animation.core.tween(260), label = "balk")
    Box(modifier.fillMaxWidth().focusProperties { enter = { if (hasSel) menuEntry else androidx.compose.ui.focus.FocusRequester.Default } }.focusGroup().onFocusChanged { if (it.hasFocus) Nav.barHidden = false }.graphicsLayer { translationY = -hide * 170.dp.toPx(); alpha = 1f - hide }.padding(top = 26.dp)) {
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
                    // Blauw thema: vaste blauwe balk. Frosted glass: een doorzichtige donkere glaslaag, zodat de kleurvlakken zichtbaar blijven.
                    if (Repo.sget("theme", "blue") == "frosted_glass") androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to Color(0xB33A3E62),
                        0.72f to Color(0x803A3E62),
                        1f to Color(0x003A3E62),
                    ) else androidx.compose.ui.graphics.Brush.verticalGradient(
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
                    modifier = if (selected) Modifier.focusRequester(menuEntry) else Modifier,
                    onClick = {
                        if (e.tab == null) {
                            if (Nav.stack.lastOrNull() !is Overlay.Search) Nav.open(Overlay.Search)
                        } else {
                            Nav.stack.clear()
                            // Het instellingenmenu opent altijd op de hoofdpagina.
                            if (e.tab == NavTab.Settings) Nav.settingsPage = null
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


/** Opstartscherm: het Lumio-woord komt zacht binnen met een dun laadlijntje; de achtergrond volgt het thema. */
@Composable
private fun LumioIntro(ready: Boolean, onDone: () -> Unit) {
    val enter = remember { androidx.compose.animation.core.Animatable(0f) }
    val line = remember { androidx.compose.animation.core.Animatable(0f) }
    val out = remember { androidx.compose.animation.core.Animatable(1f) }
    var minDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch { enter.animateTo(1f, androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
        launch { line.animateTo(1f, androidx.compose.animation.core.tween(1700, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
        delay(2300)
        minDone = true
    }
    LaunchedEffect(minDone, ready) {
        if (minDone && ready) {
            out.animateTo(0f, androidx.compose.animation.core.tween(450))
            onDone()
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.graphicsLayer {
                alpha = enter.value * out.value
                val s = 0.92f + 0.08f * enter.value
                scaleX = s
                scaleY = s
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Lumio", fontSize = 96.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp)
            Box(Modifier.padding(top = 26.dp).width(140.dp).height(4.dp).background(Color(0x4DFFFFFF), RoundedCornerShape(2.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(line.value).background(Color.White, RoundedCornerShape(2.dp)))
            }
        }
    }
}

/** Afsluitmelding: scherm gedimd, groot logo en twee knoppen. Blijven heeft de focus, zodat je niet per ongeluk afsluit. */
@Composable
private fun ExitDialog(onStay: () -> Unit, onExit: () -> Unit) {
    val stay = remember { androidx.compose.ui.focus.FocusRequester() }
    BackHandler { onStay() }
    Box(Modifier.fillMaxSize().background(Color(0x99141628)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Lumio", fontSize = 72.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp)
            Text("Tot de volgende keer!", fontSize = 22.sp, color = Color(0xFFD4D8E6), modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 36.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FocusSurface(
                    onClick = onExit,
                    shape = RoundedCornerShape(26.dp),
                    container = Color(0x33FFFFFF),
                    focusedContainer = Color.White,
                    focusedContent = Color(0xFF2B2F4A),
                    focusedScale = 1.06f,
                    showBorder = false,
                ) { Text("Afsluiten", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 34.dp, vertical = 12.dp)) }
                FocusSurface(
                    onClick = onStay,
                    modifier = Modifier.focusRequester(stay),
                    shape = RoundedCornerShape(26.dp),
                    container = Color(0x33FFFFFF),
                    focusedContainer = Color.White,
                    focusedContent = Color(0xFF2B2F4A),
                    focusedScale = 1.06f,
                    showBorder = false,
                ) { Text("Blijven", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 34.dp, vertical = 12.dp)) }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { stay.requestFocus() } }
}
