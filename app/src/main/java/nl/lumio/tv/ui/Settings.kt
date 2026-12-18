package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.tv.material3.LocalContentColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.Source
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pagina's en hun "terug"-bestemming. null = hoofdmenu Instellingen. */
private val Parents = mapOf(
    "add" to "connections",
    "xtream" to "add",
    "m3u" to "add",
    "edit" to "account",
    "account" to "connections",
    "account_info" to "account",
    "epg_sources" to "account",
    "themes" to "appearance",
)

@Composable
fun SettingsScreen() {
    val page = Nav.settingsPage
    val cur = page ?: "connections"
    BackHandler(enabled = page != null) { Nav.settingsPage = Parents[page] }
    val back = { Nav.settingsPage = Parents[page] }
    // Hoofdscherm: links het merk met versie, rechts de lijst met rubrieken. Een rubriek opent over de volle breedte.
    if (page == null) {
        Row(Modifier.fillMaxSize().padding(top = 96.dp, start = 64.dp, end = 64.dp)) {
            SettingsBrand(Modifier.weight(1f).fillMaxHeight())
            SettingsHub(Modifier.width(560.dp))
        }
        return
    }
    // Ook een rubriek houdt dezelfde indeling als het hoofdscherm: links het merk, rechts de inhoud.
    Row(Modifier.fillMaxSize().padding(top = 96.dp, start = 64.dp, end = 64.dp)) {
        SettingsBrand(Modifier.weight(1f).fillMaxHeight())
        Box(Modifier.width(if (cur == "xtream" || cur == "m3u" || cur == "edit") 680.dp else 560.dp).fillMaxHeight()) {
        when (cur) {
            "connections" -> ConnectionsPage(back)
            "add" -> AddAccountPage(back)
            "xtream" -> ConnectionScreen(initialType = "xtream", inPane = true, onConnected = { Nav.settingsPage = "connections" }) { back() }
            "m3u" -> ConnectionScreen(initialType = "m3u", inPane = true, onConnected = { Nav.settingsPage = "connections" }) { back() }
            "edit" -> ConnectionScreen(inPane = true, onConnected = { Nav.settingsPage = "account" }) { back() }
            "account" -> AccountPage(back)
            "account_info" -> AccountInfoPage(back)
            "epg_sources" -> EpgSourcesPage(back)
            "themes" -> ThemesPage(back)
            "content" -> ContentPage(back)
            "storage" -> StoragePage(back)
            "player" -> PlayerSettingsPage(back)
            "subtitles" -> SubtitlesPage(back)
            "sync" -> SyncPage(back)
            "notifications" -> NotificationsPage(back)
            "about" -> AboutPage(back)
            "appearance" -> AppearancePage(back)
        }
        }
    }
}

/** Het merk links op elk instellingenscherm: naam, abonnement en versie. */
@Composable
private fun SettingsBrand(modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Lumio", fontSize = 88.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp)
        Text(
            Repo.subscriptionText()?.let { "$it ✨" } ?: "Al je live-tv, films en series op één plek",
            fontSize = 17.sp,
            modifier = Modifier.padding(top = 12.dp).background(Color(0x1AFFFFFF), RoundedCornerShape(16.dp)).padding(horizontal = 20.dp, vertical = 5.dp),
        )
        Text("Versie ${nl.lumio.tv.BuildConfig.VERSION_NAME}", fontSize = 16.sp, color = Color(0xFF8E9498), modifier = Modifier.padding(top = 14.dp))
    }
}

private val TopOfPage = mapOf(
    "add" to "connections", "xtream" to "connections", "m3u" to "connections", "edit" to "connections",
    "account" to "connections", "account_info" to "connections", "epg_sources" to "connections",
    "themes" to "appearance",
)
private fun topOf(p: String) = TopOfPage[p] ?: p

private class RailItem(val page: String?, val icon: ImageVector, val label: String, val value: String? = null)

@Composable
private fun SettingsHub(modifier: Modifier) {
    val groups = listOf(
        "MEDIA" to listOf(
            RailItem("connections", Icons.Outlined.Link, "Verbindingen"),
            RailItem("content", Icons.Outlined.Sync, "Inhoud"),
            RailItem("storage", Icons.Outlined.Storage, "Opslag"),
        ),
        "AFSPEELOPTIES" to listOf(
            RailItem("player", Icons.Outlined.Tv, "Speler"),
            RailItem("subtitles", Icons.Outlined.Subtitles, "Ondertitels"),
            RailItem("sync", Icons.Outlined.Sync, "Synchronisatie"),
        ),
        "PERSONALISATIE" to listOf(
            RailItem(null, Icons.Outlined.Group, "Profielen wisselen", Repo.activeProfile?.name),
            RailItem("appearance", Icons.Outlined.AutoFixHigh, "Uiterlijk"),
            RailItem("notifications", Icons.Outlined.Notifications, "Meldingen"),
        ),
        "OVER" to listOf(RailItem("about", Icons.Outlined.Info, "Over Lumio TV")),
    )
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Column(
        modifier
            .fillMaxHeight()
            .focusRequester(Nav.contentFocus)
            .focusGroup()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        groups.forEachIndexed { gi, (title, items) ->
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB8BCC0), modifier = Modifier.padding(start = 8.dp, top = if (gi == 0) 0.dp else 14.dp, bottom = 2.dp))
            items.forEachIndexed { ii, it ->
                FocusSurface(
                    onClick = { if (it.page == null) Repo.profilePicked = false else Nav.settingsPage = it.page },
                    modifier = Modifier.fillMaxWidth().then(if (gi == 0 && ii == 0) Modifier.focusRequester(first) else Modifier),
                    shape = RoundedCornerShape(14.dp),
                    container = Color(0x26FFFFFF),
                    focusedContainer = Color(0xF2FFFFFF),
                    focusedContent = Color.Black,
                    focusedScale = 1.02f,
                    showBorder = false,
                ) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(it.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                        Text(it.label, fontSize = 20.sp, modifier = Modifier.padding(start = 14.dp).weight(1f))
                        if (it.value != null) Text(it.value, fontSize = 16.sp, color = LocalContentColor.current.copy(alpha = 0.55f), modifier = Modifier.padding(end = 10.dp))
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

// ---- Verbindingen -----------------------------------------------------------------------

@Composable
private fun ConnectionsPage(back: () -> Unit) {
    val online = Repo.error == null && !Repo.loading
    fun status(src: nl.lumio.tv.data.Source) = (if (online) "Online" else if (Repo.loading) "Laden…" else "Fout") +
        " · " + (when (src.type) { "m3u" -> "M3U, alleen live"; "webdav" -> "WebDAV"; else -> "Xtream" })
    var confirm by remember { mutableStateOf(false) }
    SettingsPage(
        "Verbindingen", back,
        listOf(
            SSection("ACCOUNTS", buildList {
                Repo.sources.forEach { src ->
                    add(SNav(Icons.Outlined.AccountCircle, Repo.sourceName(src.id), sub = status(src)) { Repo.editingId = src.id; Nav.settingsPage = "account" })
                }
                add(SNav(Icons.Outlined.AddCircleOutline, "Account toevoegen") { Repo.editingId = null; Nav.settingsPage = "add" })
            }),
            SSection("NETWERK", listOf(
                SNav(Icons.Outlined.Public, "Proxy", sub = "Uit", value = "Binnenkort") {},
            )),
            SSection(null, listOf(
                SNav(Icons.Outlined.Delete, if (confirm) "Weet je het zeker? Druk nogmaals" else "Alles verwijderen", danger = true, chevron = false) {
                    if (confirm) { Repo.clearSource(); Nav.settingsPage = null } else confirm = true
                },
            )),
        ),
    )
}

@Composable
private fun AddAccountPage(back: () -> Unit) {
    SettingsPage(
        "Account toevoegen", back,
        listOf(
            SSection("IPTV", listOf(
                SNav(Icons.Outlined.AccountCircle, "Xtream", chevron = false) { Nav.settingsPage = "xtream" },
                SNav(Icons.Outlined.FormatListBulleted, "M3U", chevron = false) { Nav.settingsPage = "m3u" },
            )),
            SSection("MEDIASERVERS", listOf(
                SNav(Icons.Outlined.Dns, "Emby", value = "Binnenkort", chevron = false) {},
                SNav(Icons.Outlined.AccountCircle, "Emby Connect", value = "Binnenkort", chevron = false) {},
                SNav(Icons.Outlined.Tv, "Jellyfin", value = "Binnenkort", chevron = false) {},
                SNav(Icons.Outlined.ViewList, "Plex", value = "Binnenkort", chevron = false) {},
                SNav(Icons.Outlined.Storage, "Silo", value = "Binnenkort", chevron = false) {},
            )),
        ),
    )
}

// ---- Inhoud -----------------------------------------------------------------------------

private fun lastStamp(key: String): String {
    val t = Repo.sget(key, "0").toLongOrNull() ?: 0L
    if (t == 0L) return "Nog niet vernieuwd"
    val sameDay = SimpleDateFormat("yyyyMMdd", Locale.US).let { it.format(Date(t)) == it.format(Date()) }
    val f = SimpleDateFormat(if (sameDay) "'vandaag,' HH:mm" else "d MMM, HH:mm", Locale("nl", "NL"))
    return "Laatst bijgewerkt: " + f.format(Date(t))
}

@Composable
private fun ContentPage(back: () -> Unit) {
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<String?>(null) }
    val refresh = RefreshOptions
    val sortTv = listOf("default" to "Standaard", "az" to "A-Z", "playlist" to "Volgorde playlist")
    val sortFav = listOf("default" to "Standaard volgorde", "az" to "A-Z", "recent" to "Recent gebruikt")
    val sortVod = listOf("default" to "Standaard", "az" to "A-Z", "added" to "Recent toegevoegd", "rating" to "Beoordeling")
    SettingsPage(
        "Inhoud", back,
        listOf(
            SSection("BIJGEWERKT & EPG", listOf(
                SNav(Icons.Outlined.Sync, "Inhoud laatst bijgewerkt", sub = lastStamp("last_content"), chevron = false) {},
                SNav(Icons.Outlined.CalendarMonth, "EPG laatst bijgewerkt", sub = lastStamp("last_epg"), chevron = false) {},
                sPick("EPG verschuiving", "epg_shift", "0", listOf("-2" to "-2 uur", "-1" to "-1 uur", "0" to "Geen verschuiving", "1" to "+1 uur", "2" to "+2 uur"), Icons.Outlined.History),
                sPick("Zenders zonder EPG", "no_epg", "show", listOf("show" to "Tonen", "hide" to "Verbergen"), Icons.Outlined.Tv),
            )),
            SSection("BEWERKEN", listOf(
                SNav(Icons.Outlined.Tune, "Inhoud bewerken", sub = "Mappen aan of uit zetten en sorteren") { Nav.open(Overlay.ManageContent) },
                sToggle("Titels opschonen", "clean_titles", true, sub = "Haalt 4K, 8K, landcodes, symbolen en losse streepjes uit namen van films, series, zenders en categorieën."),
                SNav(Icons.Outlined.ViewList, "Overzicht bewerken") { Nav.open(Overlay.ManageRows("home")) },
                SNav(Icons.Outlined.Tv, "24/7-zenders", value = "Binnenkort") {},
            )),
            SSection("AUTOMATISCH VERNIEUWEN", listOf(
                sPick("Inhoud automatisch vernieuwen", "auto_content", "start", refresh),
                sPick("EPG automatisch vernieuwen", "auto_epg", "start", refresh),
                sToggle("Voortgangsmelding", "auto_notify", false),
            )),
            SSection("LIVE TV SORTERING", listOf(
                sPick("Zenders", "sort_tv", "default", sortTv),
                sPick("Favorieten", "sort_tv_fav", "default", sortFav),
                sPick("Categorieën", "sort_tv_cat", "default", sortTv),
            )),
            SSection("TITELS DIE JE MIST", listOf(
                sToggle("Titels tonen die niet in je playlist staan", "show_missing", false),
            ), footer = "Aan: populaire titels die je playlist niet heeft verschijnen toch in de categorieën, maar zijn niet af te spelen. Uit: je ziet alleen wat je kunt kijken."),
            SSection("FILMS/SERIES SORTERING", listOf(
                sPick("Titels", "sort_vod", "default", sortVod),
                sPick("Favorieten", "sort_vod_fav", "default", sortFav),
                sPick("Categorieën", "sort_vod_cat", "default", sortTv),
                sToggle("Anime verbergen", "hide_anime", false),
                sToggle("Adult verbergen", "hide_adult", false),
            )),
        ),
        note = note,
    )
}

@Composable
private fun StoragePage(back: () -> Unit) {
    var note by remember { mutableStateOf<String?>(null) }
    SettingsPage(
        "Opslag", back,
        listOf(SSection("OPSCHONEN", listOf(
            SNav(Icons.Outlined.Delete, "Cache en kijkgeschiedenis wissen", sub = "Wist TMDB-gegevens en je voortgang voor dit profiel", chevron = false) {
                Repo.clearCaches()
                note = "Gewist."
            },
        ))),
        note = note,
    )
}

// ---- Afspeelopties ----------------------------------------------------------------------

@Composable
private fun PlayerSettingsPage(back: () -> Unit) {
    SettingsPage(
        "Speler", back,
        listOf(
            SSection("VIDEOPLAYER", listOf(
                sPick("Live TV", "player_live", "internal", PlayerChoices),
                sPick("Films en series", "player_vod", "internal", PlayerChoices),
            ), footer = "Ingebouwd werkt het best: alleen daarmee worden Verder kijken, kijkstatus en de opties hieronder gebruikt. VLC of een andere speler moet op je TV geïnstalleerd zijn."),
            SSection("BRONNEN", listOf(
                sPick("Bronkeuze", "src_mode", "manual", listOf("manual" to "Handmatig", "first" to "Eerste bron afspelen")),
                sPick("Versies sorteren op", "src_sort", "server", listOf("server" to "Servervolgorde", "quality" to "Kwaliteit")),
                sToggle("Alle versies direct tonen", "src_all", true),
                sToggle("Hervatten met laatste bron", "src_resume", true),
                sToggle("Verder kijken direct afspelen", "src_continue", true),
            )),
            SSection("AFSPELEN", listOf(
                sPick("Beeldverhouding", "p_aspect", "fit", listOf("fit" to "Aanpassen", "fill" to "Vullen", "orig" to "Origineel")),
                sPick("Decoder", "p_decoder", "auto", listOf("auto" to "Automatisch", "hw" to "Hardware", "sw" to "Software")),
                sPick("Buffer", "p_buffer", "normal", listOf("short" to "Kort", "normal" to "Normaal", "long" to "Lang")),
                sPick("Spoelen", "p_seek", "10", listOf("10" to "10 seconden", "15" to "15 seconden", "30" to "30 seconden")),
            )),
            SSection("SERIES", listOf(
                sToggle("Volgende aflevering automatisch starten", "p_autonext", true),
                sToggle("Hervatten waar je gebleven was", "p_resume", true),
            )),
            SSection("INFO IN DE SPELER", listOf(
                sToggle("Streaminfo tonen (resolutie, HDR, fps)", "p_info", true),
                sToggle("Klok tonen", "p_clock", true),
            )),
        ),
    )
}

private fun subColor(k: String) = when (k) {
    "yellow" -> Color(0xFFFFE066)
    "green" -> Color(0xFF7CE38B)
    "cyan" -> Color(0xFF6FE0F0)
    else -> Color.White
}

@Composable
private fun SubtitlesPage(back: () -> Unit) {
    val size = Repo.sget("s_size", "26").toIntOrNull() ?: 26
    val bg = when (Repo.sget("s_bg", "none")) {
        "half" -> Color(0x99000000)
        "black" -> Color.Black
        else -> Color.Transparent
    }
    val family = when (Repo.sget("s_font", "system")) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        "sans" -> FontFamily.SansSerif
        else -> FontFamily.Default
    }
    SettingsPage(
        "Ondertitels", back,
        listOf(
            SSection("WEERGAVE", listOf(
                sToggle("Systeemstijl gebruiken", "s_system", false, sub = "Volgt de stijl uit Android-instellingen > Ondertiteling."),
                sPick("Lettertype", "s_font", "system", listOf("system" to "Systeem", "sans" to "Sans-serif", "serif" to "Serif", "mono" to "Monospace")),
                sStep("Lettergrootte", "s_size", 26, 16, 60, 2, "px"),
                sPick("Tekstkleur", "s_color", "white", listOf("white" to "Wit", "yellow" to "Geel", "green" to "Groen", "cyan" to "Cyaan")),
                sPick("Achtergrond", "s_bg", "none", listOf("none" to "Geen", "half" to "Half doorzichtig", "black" to "Zwart")),
                sPick("Rand", "s_edge", "off", listOf("off" to "Uit", "thin" to "Dun", "thick" to "Dik")),
            )),
            SSection("TAAL", listOf(
                sPick("Voorkeurstaal ondertitels", "s_lang", "off", listOf("off" to "Uit", "nl" to "Nederlands", "en" to "Engels", "auto" to "Automatisch")),
                sPick("Voorkeurstaal audio", "a_lang", "orig", listOf("orig" to "Origineel", "nl" to "Nederlands", "en" to "Engels")),
            )),
        ),
        header = {
            Box(
                Modifier.fillMaxWidth().height(150.dp).background(Color(0xFF10131E), RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    "Voorbeeld van de ondertiteling",
                    fontSize = size.sp,
                    fontFamily = family,
                    color = subColor(Repo.sget("s_color", "white")),
                    modifier = Modifier.padding(bottom = 18.dp).background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        },
    )
}

@Composable
private fun SyncPage(back: () -> Unit) {
    val scope = rememberCoroutineScope()
    var pair by remember { mutableStateOf<nl.lumio.tv.data.PairInfo?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val Sync = nl.lumio.tv.data.Sync
    val v = Sync.version

    LaunchedEffect(pair?.deviceCode) {
        val p = pair ?: return@LaunchedEffect
        while (System.currentTimeMillis() < p.expiresAt) {
            kotlinx.coroutines.delay(p.interval.coerceAtLeast(3) * 1000L)
            val r = Sync.poll(p)
            if (r == "ok") {
                pair = null
                note = "${Sync.label(p.service)} is gekoppeld."
                return@LaunchedEffect
            }
            if (r != "pending") {
                pair = null
                note = r
                return@LaunchedEffect
            }
        }
        pair = null
        note = "De code is verlopen. Probeer het opnieuw."
    }

    fun row(service: String, sub: String) = SNav(
        Icons.Outlined.Link, Sync.label(service),
        sub = if (Sync.connected(service)) "Gekoppeld · druk om te ontkoppelen" else sub,
        value = if (Sync.connected(service)) "Aan" else null,
        chevron = false,
        badge = if (service == nl.lumio.tv.data.Sync.TRAKT) "t" to Color(0xFFED1C24) else "S" to Color(0xFF1CA7C9),
    ) {
        note = null
        when {
            Sync.connected(service) -> { Sync.disconnect(service); note = "${Sync.label(service)} is ontkoppeld." }
            !Sync.configured(service) -> note = "${Sync.label(service)} is nog niet ingesteld in deze build (API-sleutel ontbreekt)."
            else -> scope.launch {
                val p = Sync.begin(service)
                if (p == null) note = "Koppelen mislukt. Controleer je internetverbinding." else pair = p
            }
        }
    }

    SettingsPage(
        "Synchronisatie", back,
        listOf(
            SSection("KOPPELEN MET EEN CODE", listOf(
                row(nl.lumio.tv.data.Sync.TRAKT, "Kijkgeschiedenis en lijsten bijhouden"),
                row(nl.lumio.tv.data.Sync.SIMKL, "Kijkgeschiedenis en lijsten bijhouden"),
            )),
        ),
        note = null,
        header = {
            if (pair == null) note?.let { msg ->
                val ok = msg.endsWith("gekoppeld.") && !msg.contains("ont")
                Row(
                    Modifier.fillMaxWidth().background(if (ok) Color(0x3329A745) else Color(0x1FFFFFFF), RoundedCornerShape(20.dp)).padding(horizontal = 22.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (ok) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(28.dp).padding(end = 10.dp))
                    Text(msg, fontSize = 20.sp)
                }
            }
            pair?.let { p ->
                Column(Modifier.fillMaxWidth().background(Color(0x1FFFFFFF), RoundedCornerShape(24.dp)).padding(24.dp)) {
                    Text("${Sync.label(p.service)} koppelen", fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    Text("Ga op je telefoon of computer naar", fontSize = 18.sp, color = MutedText, modifier = Modifier.padding(top = 10.dp))
                    Text(p.url, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("en voer deze code in:", fontSize = 18.sp, color = MutedText, modifier = Modifier.padding(top = 10.dp))
                    Text(p.code, fontSize = 48.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp)
                    Text("Deze pagina wacht tot je klaar bent.", fontSize = 16.sp, color = MutedText, modifier = Modifier.padding(top = 8.dp))
                    FocusSurface(
                        onClick = { pair = null; note = "Koppelen geannuleerd." },
                        modifier = Modifier.padding(top = 14.dp),
                        shape = RoundedCornerShape(20.dp),
                        container = Color(0x26FFFFFF),
                        focusedContainer = Color.White,
                        focusedContent = Color.Black,
                        showBorder = false,
                    ) { Text("Annuleren", fontSize = 18.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)) }
                }
            }
        },
    )
}

@Composable
private fun NotificationsPage(back: () -> Unit) {
    SettingsPage(
        "Meldingen", back,
        listOf(SSection(null, listOf(
            sToggle("Inhoud vernieuwd", "n_refresh", true),
            sToggle("Playlist bijna verlopen", "n_expiry", true, sub = "Toont bij het opstarten een melding rechtsboven."),
            sPick("Waarschuwen vanaf", "n_expiry_days", "7", listOf("3" to "3 dagen", "7" to "7 dagen", "14" to "14 dagen")),
            SPick(
                "Testmelding Lumio-abonnement", null,
                listOf("off" to "Uit", "7" to "Over 7 dagen", "3" to "Over 3 dagen", "1" to "Morgen"),
                { Repo.sget("lic_test", "off") },
                { Repo.sput("lic_test", it); Repo.showAppExpiryTest(it) },
            ),
        ))),
    )
}

// ---- Uiterlijk --------------------------------------------------------------------------

@Composable
private fun AppearancePage(back: () -> Unit) {
    SettingsPage(
        "Uiterlijk", back,
        listOf(
            SSection("ALGEMEEN", listOf(
                sPick("App-taal", "lang", "nl", listOf("nl" to "Nederlands")),
                sPick("Opstartpagina", "startpage", "start", listOf("start" to "Start", "live" to "Live TV", "films" to "Films", "series" to "Series")),
                sPick("Tijdnotatie", "timefmt", "24", listOf("24" to "24-uurs (13:00)", "12" to "12-uurs (1:00 PM)")),
            )),
            SSection("THEMA'S", listOf(
                SNav(Icons.Outlined.Palette, "Kleurthema", value = themeLabel(Repo.sget("theme", "frosted_dynamic"))) { Nav.settingsPage = "themes" },
            )),
            SSection("MENU EN INDELING", listOf(
                SNav(Icons.Outlined.Tune, "Menu aanpassen") { Nav.open(Overlay.ManageRows("menu")) },
                SNav(Icons.Outlined.Tune, "Start aanpassen") { Nav.open(Overlay.ManageRows("home")) },
                SNav(Icons.Outlined.Tune, "Films aanpassen") { Nav.open(Overlay.ManageRows("films")) },
                SNav(Icons.Outlined.Tune, "Series aanpassen") { Nav.open(Overlay.ManageRows("series")) },
            )),
            SSection("LIVE TV", listOf(
                SPick("Live TV startweergave", null, listOf("list" to "Lijst met preview", "guide" to "TV-gids"), { Repo.liveView }, { Repo.saveLiveView(it) }),
                sToggle("Kanaalnamen verbergen", "l_hidenames", false),
                sPick("Gidsstijl", "l_guidestyle", "colors", listOf("colors" to "Zenderkleuren", "plain" to "Eenvoudig")),
                sToggle("Recent bekeken bovenaan tonen", "l_recent_top", false),
                sToggle("Logo's tonen zoals aangeleverd", "l_logos_raw", false),
                sToggle("Streaminfo bij zendernaam", "l_streaminfo", true),
            )),
            SSection("START", listOf(
                sToggle("Verder kijken samenvoegen", "h_merge_continue", false),
                sToggle("Favorieten samenvoegen", "h_merge_fav", false),
                sToggle("Sport in hero", "h_sport_hero", false),
                sToggle("Sport-icoon op Start", "h_sport_icon", true),
            )),
            SSection("GROEPEN", listOf(
                SNav(Icons.Outlined.ViewList, "Eigen rijen met widgets", value = "Binnenkort") {},
            )),
            SSection("POSTERWEERGAVE", listOf(
                sToggle("Titel onder poster tonen", "po_title", false),
                sToggle("Bekeken-vinkje tonen", "po_check", true),
                sPick("Score", "po_score", "none", listOf("none" to "Geen", "tmdb" to "TMDB", "imdb" to "IMDb")),
            ), footer = "Geldt voor alle film- en serieposters. De scores op de detailpagina blijven altijd zichtbaar."),
            SSection("SCORE-LINKS", listOf(
                sToggle("Links openen in apps", "sc_apps", true),
            ), footer = "Tik op IMDB of TMDB voor meer informatie. Staat dit aan, dan opent de pagina in de app als die geïnstalleerd is, anders in de browser."),
        ),
    )
}

@Composable
internal fun ConnectionScreen(initialType: String? = null, inPane: Boolean = false, onConnected: (() -> Unit)? = null, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val current = Repo.sources.firstOrNull { it.id == Repo.editingId }
    var plName by remember { mutableStateOf(current?.name.orEmpty()) }
    var nameMissing by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(initialType ?: current?.type ?: "xtream") }
    var server by remember { mutableStateOf(current?.server.orEmpty()) }
    var user by remember { mutableStateOf(current?.username.orEmpty()) }
    var pass by remember { mutableStateOf(current?.password.orEmpty()) }
    var m3u by remember { mutableStateOf(current?.m3uUrl.orEmpty()) }
    var status by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = if (inPane) 0.dp else 100.dp, start = if (inPane) 12.dp else 160.dp, end = if (inPane) 72.dp else 160.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Verbindingen", fontSize = 32.sp, fontWeight = FontWeight.Medium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TypeChip("Xtream Codes", type == "xtream") { type = "xtream" }
            TypeChip("M3U-lijst", type == "m3u") { type = "m3u" }
        }
        Field("Naam van de playlist (verplicht, bijvoorbeeld Stream)", plName) { plName = it; nameMissing = false }
        if (type == "xtream") {
            Field("Server (bijvoorbeeld http://host:poort)", server) { server = it }
            Field("Gebruikersnaam", user) { user = it }
            Field("Wachtwoord", pass, password = true) { pass = it }
        } else {
            Field("Adres van de M3U-lijst", m3u) { m3u = it }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FocusSurface(
                onClick = onClick@{
                    if (plName.isBlank()) { nameMissing = true; status = null; return@onClick }
                    Repo.saveSource(Source(type, server.trim(), user.trim(), pass, m3u.trim(), plName.trim(), current?.id ?: Repo.newSourceId().also { Repo.editingId = it }))
                    status = "Verbinden…"
                    scope.launch {
                        Repo.load()
                        status = Repo.error ?: "Verbonden. ${Repo.catalog.channels.size} zenders, ${Repo.catalog.movies.size} films, ${Repo.catalog.shows.size} series."
                        if (Repo.error == null) onConnected?.invoke()
                    }
                },
                shape = RoundedCornerShape(26.dp),
                container = Color.White,
                focusedContainer = Color.White,
            ) {
                Text("Opslaan en verbinden", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 26.dp, vertical = 12.dp))
            }
            Spacer(Modifier.width(20.dp))
            if (nameMissing) {
                Text("Geef de playlist eerst een naam.", fontSize = 18.sp, color = Color(0xFFFF8A80))
            } else if (status != null) {
                Text(status.orEmpty(), fontSize = 18.sp, color = if (Repo.error != null) Color(0xFFFF8A80) else Color(0xFF7FCF8C))
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun TypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        container = if (selected) Color(0x66FFFFFF) else Color(0x22FFFFFF),
    ) {
        Text(label, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp))
    }
}

@Composable
internal fun Field(label: String, value: String, password: Boolean = false, onChange: (String) -> Unit) {
    androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
        androidx.compose.material3.OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { androidx.compose.material3.Text(label) },
            singleLine = true,
            visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---- Thema's ----------------------------------------------------------------------------

private val Themes = listOf(
    "red" to "Rood", "gold" to "Goud", "neon" to "Neon", "retro" to "Retro", "blue" to "Blauw",
    "frosted_dynamic" to "Frosted glass (dynamisch)", "frosted_static" to "Frosted glass (statisch)", "frosted_light" to "Frosted glass (licht)",
    "kids_sheep" to "Kinderen: Schaap", "kids_rainbow" to "Kinderen: Regenboog",
)

private fun themeLabel(k: String) = Themes.firstOrNull { it.first == k }?.second ?: "Frosted glass (dynamisch)"

@Composable
private fun ThemesPage(back: () -> Unit) {
    val cur = Repo.sget("theme", "frosted_dynamic")
    fun item(icon: androidx.compose.ui.graphics.vector.ImageVector, key: String, label: String) =
        SNav(icon, label, chevron = false, checked = cur == key) {
            Repo.sput("theme", key)
            if (key == "frosted_dynamic") Repo.saveDynamicBg(true)
            if (key == "frosted_static") Repo.saveDynamicBg(false)
        }
    SettingsPage(
        "Thema's", back,
        listOf(
            SSection("KLEUR", listOf(
                item(Icons.Outlined.LocalFireDepartment, "red", "Rood"),
                item(Icons.Outlined.WbSunny, "gold", "Goud"),
                item(Icons.Outlined.FlashOn, "neon", "Neon"),
                item(Icons.Outlined.WbTwilight, "retro", "Retro"),
                item(Icons.Outlined.WaterDrop, "blue", "Blauw"),
            )),
            SSection("FROSTED GLASS", listOf(
                item(Icons.Outlined.Layers, "frosted_dynamic", "Dynamisch"),
                item(Icons.Outlined.Layers, "frosted_static", "Statisch"),
                item(Icons.Outlined.Layers, "frosted_light", "Licht"),
            )),
            SSection("KINDEREN", listOf(
                item(Icons.Outlined.ChildCare, "kids_sheep", "Schaap"),
                item(Icons.Outlined.ChildCare, "kids_rainbow", "Regenboog"),
            )),
        ),
        note = "Dynamisch en Statisch werken al. De kleurthema's volgen in een volgende versie.",
    )
}

// ---- Account (Xtream) ---------------------------------------------------------------------

@Composable
private fun AccountPage(back: () -> Unit) {
    val scope = rememberCoroutineScope()
    val src = Repo.sources.firstOrNull { it.id == Repo.editingId }
    var confirm by remember { mutableStateOf(false) }
    SettingsPage(
        "Account bewerken", back,
        listOf(
            SSection(null, listOf(
                SNav(null, src?.let { Repo.sourceName(it.id) } ?: "Playlist", chevron = false) {},
                SNav(null, when (src?.type) { "m3u" -> "M3U-lijst"; "webdav" -> "WebDAV"; else -> "Xtream" }, chevron = false) {},
                SNav(null, src?.username?.ifBlank { null } ?: "Geen gebruikersnaam", chevron = false) {},
                SNav(null, (if (src?.type == "m3u") src.m3uUrl else src?.server).orEmpty().ifBlank { "Geen adres" }, chevron = false) {},
                SNav(Icons.Outlined.Edit, "Verbindingsgegevens wijzigen") { Nav.settingsPage = "edit" },
            )),
            SSection(null, listOf(
                SNav(Icons.Outlined.Badge, "Accountgegevens") { Nav.settingsPage = "account_info" },
            )),
            SSection("EPG", listOf(
                SNav(Icons.Outlined.CalendarMonth, "EPG-bronnen", value = "1") { Nav.settingsPage = "epg_sources" },
            )),
            SSection("ZICHTBAARHEID", listOf(
                sToggle("Account ingeschakeld", "acc_on", true),
                sToggle("Live TV", "acc_live", true),
                sToggle("Films en series", "acc_vod", true),
            )),
            SSection("VERNIEUWEN", listOf(
                sPick("Automatisch vernieuwen", "auto_content", "start", RefreshOptions),
            ), footer = "Geldt alleen voor deze playlist. Vernieuwen gebeurt automatisch; handmatig synchroniseren kan niet."),
            SSection(null, listOf(
                SNav(Icons.Outlined.Settings, "Geavanceerd", value = "Binnenkort") {},
            )),
            SSection(null, listOf(
                SNav(Icons.Outlined.CheckCircle, "Opslaan", chevron = false) { back() },
                SNav(Icons.Outlined.Delete, if (confirm) "Weet je het zeker? Druk nogmaals" else "Account verwijderen", danger = true, chevron = false) {
                    if (confirm) {
                        src?.let { Repo.removeSource(it.id) }
                        Nav.settingsPage = if (Repo.sources.isEmpty()) null else "connections"
                    } else confirm = true
                },
            )),
        ),
    )
}

val RefreshOptions = listOf("start" to "Bij iedere start", "1h" to "Elk uur", "3h" to "Elke 3 uur", "6h" to "Elke 6 uur")

private val DateFmt = SimpleDateFormat("d MMM yyyy", Locale("nl", "NL"))

@Composable
private fun AccountInfoPage(back: () -> Unit) {
    val src = Repo.sources.firstOrNull { it.id == Repo.editingId }
    val a = Repo.accounts[src?.id]
    fun d(sec: Long?) = if (sec == null) "Onbeperkt" else DateFmt.format(Date(sec * 1000))
    val daysLeft = a?.expiresAt?.let { ((it * 1000 - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0) }
    val nf = java.text.NumberFormat.getInstance(Locale("nl", "NL"))
    val rows = if (a == null) {
        listOf(SNav(null, "Status", value = if (src?.type == "m3u") "Geen accountinfo bij M3U" else "Nog niet geladen", chevron = false) {})
    } else listOf(
        SNav(null, "Status", value = if (a.status.equals("Active", true)) "Actief" else a.status, chevron = false) {},
        SNav(null, "Aangemaakt op", value = a.createdAt?.let { d(it) } ?: "Onbekend", chevron = false) {},
        SNav(null, "Verloopt op", value = d(a.expiresAt), chevron = false) {},
        SNav(null, "Nog actief", value = daysLeft?.let { "$it dagen" } ?: "Onbeperkt", chevron = false) {},
        SNav(null, "Actieve verbindingen", value = a.activeConnections.toString(), chevron = false) {},
        SNav(null, "Maximum verbindingen", value = a.maxConnections.toString(), chevron = false) {},
        SNav(null, "Uitvoerformaten", value = a.formats.joinToString(", ").ifBlank { "Onbekend" }, chevron = false) {},
    ) + listOf(
        SNav(null, "Zenders", value = nf.format(Repo.catalog.channels.count { Repo.sourceOf(it.id) == src?.id }), chevron = false) {},
        SNav(null, "Films", value = nf.format(Repo.catalog.movies.count { Repo.sourceOf(it.id) == src?.id }), chevron = false) {},
        SNav(null, "Series", value = nf.format(Repo.catalog.shows.count { Repo.sourceOf(it.id) == src?.id }), chevron = false) {},
    )
    SettingsPage("Accountgegevens", back, listOf(SSection(if (src?.type == "m3u") "M3U" else "XTREAM", rows)))
}

@Composable
private fun EpgSourcesPage(back: () -> Unit) {
    SettingsPage(
        "EPG-bronnen beheren", back,
        listOf(
            SSection("BRONNEN", listOf(SNav(Icons.Outlined.CellTower, "Provider", value = "Aan", chevron = false) {})),
            SSection("BRON TOEVOEGEN", listOf(SNav(Icons.Outlined.AddLink, "Aangepast", value = "Binnenkort") {})),
            SSection("BEHEER", listOf(
                SNav(Icons.Outlined.Undo, "Standaardinstellingen herstellen", danger = true, chevron = false) {},
                SNav(Icons.Outlined.CheckCircle, "Opslaan", chevron = false) { back() },
            )),
        ),
        note = "Alleen de EPG van je provider wordt gebruikt. Eigen EPG-bronnen volgen later.",
    )
}

val PlayerChoices = listOf("internal" to "Ingebouwde speler", "vlc" to "VLC", "chooser" to "Andere speler kiezen")

@Composable
private fun AboutPage(back: () -> Unit) {
    val scope = rememberCoroutineScope()
    val u = nl.lumio.tv.data.Updater.available
    SettingsPage(
        "Over", back,
        listOf(
            SSection(null, listOf(
                SNav(Icons.Outlined.Info, "Lumio TV", value = "Versie ${nl.lumio.tv.BuildConfig.VERSION_NAME}", chevron = false) {},
                SNav(Icons.Outlined.Info, "Versienummer", value = "${nl.lumio.tv.BuildConfig.VERSION_NAME} (build ${nl.lumio.tv.BuildConfig.VERSION_CODE})", chevron = false) {},
                SNav(Icons.Outlined.Tv, "Android-versie", value = android.os.Build.VERSION.RELEASE, chevron = false) {},
            )),
            SSection("UPDATES", buildList {
                add(sToggle("Automatisch op updates controleren", "auto_update", true))
                if (u != null) {
                    add(SNav(Icons.Outlined.Download, "Versie ${u.name} installeren", sub = "Downloaden en installeren") { nl.lumio.tv.data.Updater.dialog = true })
                } else {
                    add(SNav(Icons.Outlined.Sync, "Controleren op updates", sub = if (nl.lumio.tv.data.Updater.checking) "Bezig met controleren…" else nl.lumio.tv.data.Updater.message, chevron = false) {
                        scope.launch { nl.lumio.tv.data.Updater.check(userAsked = true) }
                    })
                }
            }),
        ),
        note = "Lumio bevat zelf geen zenders of content. Titels, posters en scores komen van TMDB. Deze app wordt niet gesteund of gecertificeerd door TMDB.",
    )
}
