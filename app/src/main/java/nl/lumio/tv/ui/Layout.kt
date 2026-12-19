package nl.lumio.tv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.RowDef
import nl.lumio.tv.data.RowPref

/** Naam van een eigen categorie op Start; genres krijgen "· Films" of "· Series" erachter. */
fun homeLabel(movie: Boolean, id: String): String {
    val spec = (if (movie) nl.lumio.tv.data.Collections.movies else nl.lumio.tv.data.Collections.shows).firstOrNull { it.id == id }
    val label = spec?.label ?: id
    return if (id.startsWith("g")) label + if (movie) " · Films" else " · Series" else label
}

/** Alle rijen die een scherm kan tonen. `screen` is "home", "films" of "series". */
fun rowDefs(screen: String): List<RowDef> = when (screen) {
    "home" -> listOf(
        RowDef("continue", "Verder kijken"),
        RowDef("favorites", "Favorieten"),
        RowDef("trendingShows", "Trending Series"),
        RowDef("trendingMovies", "Trending Films"),
        RowDef("recentMovies", "Recent toegevoegd · Films"),
        RowDef("recentShows", "Recent toegevoegd · Series"),
    ) + nl.lumio.tv.data.Collections.movies.filter { it.id in Repo.movieCols }.map { RowDef("mcol:${it.id}", homeLabel(true, it.id)) } +
        nl.lumio.tv.data.Collections.shows.filter { it.id in Repo.showCols }.map { RowDef("scol:${it.id}", homeLabel(false, it.id)) }
    "menu" -> listOf(
        RowDef("live", "Live TV"),
        RowDef("series", "Series"),
        RowDef("films", "Films"),
    )
    "live" -> {
        val c = Repo.catalog
        val have = c.channels.map { it.categoryId }.toSet()
        c.liveCategories.filter { it.id in have }.map { RowDef("cat:${it.id}", Repo.catLabel("cat:${it.id}", it.name)) }
    }
    // Eigen categorieën, los van de mappen in je playlist.
    "films" -> {
        val have = Repo.catalog.movies.map { it.categoryId }.toSet()
        listOf(RowDef("trending", "Trending Films"), RowDef("recent", "Recent toegevoegd")) +
            nl.lumio.tv.data.Collections.movies.filter { it.id in Repo.movieCols }.map { RowDef("col:${it.id}", it.label) } +
            Repo.catalog.movieCategories.filter { it.id in have }.map { RowDef("pl:${it.id}", Repo.catName(it.name) ?: it.name) }
    }
    else -> {
        val have = Repo.catalog.shows.map { it.categoryId }.toSet()
        listOf(RowDef("trending", "Trending Series"), RowDef("recent", "Recent toegevoegd")) +
            nl.lumio.tv.data.Collections.shows.filter { it.id in Repo.showCols }.map { RowDef("col:${it.id}", it.label) } +
            Repo.catalog.showCategories.filter { it.id in have }.map { RowDef("pl:${it.id}", Repo.catName(it.name) ?: it.name) }
    }
}

@Composable
fun rememberRowDefs(screen: String): List<RowDef> = remember(screen, Repo.catalog, Repo.movieCols, Repo.showCols, Repo.settings.toMap()) { rowDefs(screen) }

/** Knop onderaan Home, Films en Series om de rijen aan te passen. */
@Composable
fun ManageButton(screen: String) {
    Box(Modifier.fillMaxWidth().padding(top = 28.dp), contentAlignment = Alignment.Center) {
        FocusSurface(
            onClick = { Nav.open(Overlay.ManageRows(screen)) },
            shape = RoundedCornerShape(26.dp),
            container = Color(0x33FFFFFF),
            focusedContainer = Color.White,
            focusedContent = Color.Black,
            focusedScale = 1.06f,
            showBorder = false,
        ) {
            Row(Modifier.padding(horizontal = 28.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(24.dp))
                Text("Beheren", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
}

@Composable
fun ManageRowsScreen(screen: String) {
    val defs = rememberRowDefs(screen)
    val labels = remember(defs) { defs.associate { it.id to it.label } }
    val prefs = Repo.rowPrefs(screen, defs)
    val title = when (screen) {
        "home" -> "Start aanpassen"
        "menu" -> "Menu aanpassen"
        "films" -> "Films aanpassen"
        "live" -> "Live TV aanpassen"
        else -> "Series aanpassen"
    }

    fun move(i: Int, delta: Int) {
        val j = i + delta
        if (j !in prefs.indices) return
        val l = prefs.toMutableList()
        val t = l[i]
        l[i] = l[j]
        l[j] = t
        Repo.saveRowPrefs(screen, l)
    }

    fun toggle(i: Int) {
        val l = prefs.toMutableList()
        l[i] = l[i].copy(visible = !l[i].visible)
        Repo.saveRowPrefs(screen, l)
    }

    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 24.dp, start = 280.dp, end = 280.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text(
            if (screen == "menu") "Kies welke onderdelen je in het menu ziet. Start, zoeken en instellingen blijven altijd staan." else "Kies welke rijen je ziet en in welke volgorde.",
            fontSize = 18.sp,
            color = MutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(Modifier.padding(top = 18.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PillButton("Klaar", primary = true) { Nav.back() }
            PillButton("Standaard herstellen", primary = false) { Repo.resetRowPrefs(screen) }
        }
        if (screen == "menu") {
            Text("VOORBEELD", fontSize = 13.sp, letterSpacing = 2.sp, color = MutedText, modifier = Modifier.padding(bottom = 8.dp))
            MenuPreview()
            Spacer8H()
        }
        LazyColumn(Modifier.height(if (screen == "menu") 230.dp else 430.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(prefs.size, key = { prefs[it].id }) { i ->
                val p = prefs[i]
                ManageRow(
                    label = labels[p.id] ?: p.id,
                    pref = p,
                    canUp = i > 0,
                    canDown = i < prefs.lastIndex,
                    onToggle = { toggle(i) },
                    onUp = { move(i, -1) },
                    onDown = { move(i, 1) },
                )
            }
        }
    }
}

@Composable
private fun ManageRow(label: String, pref: RowPref, canUp: Boolean, canDown: Boolean, onToggle: () -> Unit, onUp: () -> Unit, onDown: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 22.sp,
            color = if (pref.visible) Color.White else Color(0xFF7A857B),
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        PillButton(if (pref.visible) "Aan" else "Uit", primary = pref.visible, minWidth = 100, onClick = onToggle)
        Spacer8()
        ArrowButton(Icons.Outlined.KeyboardArrowUp, "Omhoog", canUp, onUp)
        Spacer8()
        ArrowButton(Icons.Outlined.KeyboardArrowDown, "Omlaag", canDown, onDown)
    }
}

@Composable
private fun Spacer8H() {
    Box(Modifier.height(18.dp))
}

@Composable
private fun Spacer8() {
    Box(Modifier.width(8.dp))
}

@Composable
private fun ArrowButton(icon: ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    FocusSurface(
        onClick = { if (enabled) onClick() },
        modifier = Modifier.size(46.dp),
        shape = RoundedCornerShape(23.dp),
        container = Color(0x33FFFFFF),
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.1f,
        showBorder = false,
    ) {
        Icon(
            icon,
            contentDescription = desc,
            modifier = Modifier.align(Alignment.Center).size(28.dp),
            tint = if (enabled) androidx.tv.material3.LocalContentColor.current else Color(0x55FFFFFF),
        )
    }
}

@Composable
private fun PillButton(label: String, primary: Boolean, minWidth: Int = 0, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = if (minWidth > 0) Modifier.width(minWidth.dp) else Modifier,
        shape = RoundedCornerShape(24.dp),
        container = if (primary) Color.White else Color(0x33FFFFFF),
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.06f,
        showBorder = false,
    ) {
        Text(
            label,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            color = if (primary) Color.Black else Color.Unspecified,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = if (minWidth > 0) 6.dp else 24.dp, vertical = 10.dp).then(if (minWidth > 0) Modifier.fillMaxWidth() else Modifier),
        )
    }
}

/** Categorieën zoals je ze ziet: met jouw zichtbaarheid en de gekozen sortering (handmatig, A-Z of volgorde playlist). */
fun catPrefs(screen: String, defs: List<RowDef>): List<RowPref> {
    val prefs = Repo.rowPrefs(screen, defs)
    val labels = defs.associate { it.id to it.label }
    return when (Repo.sget(if (screen == "live") "sort_tv_cat" else "sort_vod_cat", "manual")) {
        "az" -> prefs.sortedWith(compareBy({ p: RowPref -> p.id != "trending" }, { p: RowPref -> (labels[p.id] ?: p.id).lowercase() }))
        "playlist" -> defs.map { d -> RowPref(d.id, prefs.firstOrNull { it.id == d.id }?.visible ?: true) }
        else -> prefs
    }
}

/** Inhoud bewerken: per playlist de mappen van Live TV, Films en Series aan of uit zetten en de volgorde bepalen. */
@Composable
fun ManageContentScreen() {
    var tab by remember { mutableStateOf("live") }
    val screen = if (tab == "series") "series" else tab
    val prefix = if (tab == "live") "cat:" else "pl:"
    val defs = rememberRowDefs(screen).filter { it.id.startsWith(prefix) }
    val labels = remember(defs) { defs.associate { it.id to it.label } }
    val full = Repo.rowPrefs(screen, rememberRowDefs(screen))
    val shown = full.filter { it.id in labels }
    fun sidOf(id: String) = Repo.sourceOf(id.removePrefix(prefix))
    val groups = Repo.sources.map { it.id }.map { sid -> sid to shown.filter { sidOf(it.id) == sid } }.filter { it.second.isNotEmpty() }

    /** Verplaatst een map binnen zijn eigen playlist. */
    fun move(id: String, delta: Int) {
        val group = shown.filter { sidOf(it.id) == sidOf(id) }
        val k = group.indexOfFirst { it.id == id }
        val other = group.getOrNull(k + delta) ?: return
        val l = full.toMutableList()
        val a = l.indexOfFirst { it.id == id }
        val b = l.indexOfFirst { it.id == other.id }
        val t = l[a]; l[a] = l[b]; l[b] = t
        Repo.saveRowPrefs(screen, l)
    }
    fun toggle(id: String) {
        Repo.saveRowPrefs(screen, full.map { if (it.id == id) it.copy(visible = !it.visible) else it })
    }

    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 24.dp, start = 180.dp, end = 180.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Inhoud bewerken", fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text("Zet de mappen uit je playlist aan of uit en bepaal de volgorde. Mappen van Films en Series verschijnen als rij op die pagina.", fontSize = 18.sp, color = MutedText, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Live TV", tab == "live") { tab = "live" }
            PillButton("Films", tab == "films") { tab = "films" }
            PillButton("Series", tab == "series") { tab = "series" }
            PillButton("Klaar", false) { Nav.back() }
            PillButton("Herstellen", false) {
                if (tab == "live") Repo.resetRowPrefs("live") else Repo.saveRowPrefs(screen, full.filterNot { it.id.startsWith("pl:") })
            }
        }
        if (shown.isEmpty()) {
            Text("Geen mappen gevonden. Controleer je verbinding.", fontSize = 18.sp, color = MutedText)
        }
        LazyColumn(Modifier.height(400.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { (sid, list) ->
                item(key = "h$tab$sid") {
                    Text(Repo.sourceName(sid), fontSize = 17.sp, fontWeight = FontWeight.Medium, color = MutedText, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
                }
                items(list.size, key = { list[it].id }) { i ->
                    val p = list[i]
                    ManageRow(
                        label = labels[p.id] ?: p.id,
                        pref = p,
                        canUp = i > 0,
                        canDown = i < list.lastIndex,
                        onToggle = { toggle(p.id) },
                        onUp = { move(p.id, -1) },
                        onDown = { move(p.id, 1) },
                    )
                }
            }
        }
    }
}
