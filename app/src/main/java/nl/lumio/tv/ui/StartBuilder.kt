package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.RowDef
import nl.lumio.tv.data.RowPref

/** Een kant-en-klare indeling van Start. `ids == null` betekent: de standaardindeling. */
private class StartTemplate(val name: String, val desc: String, val ids: ((List<RowDef>) -> List<String>)?)

private val DefaultHomeIds = listOf("continue", "favorites", "trendingShows", "trendingMovies", "recentMovies", "recentShows")

private fun templates(): List<StartTemplate> = listOf(
    StartTemplate("Standaard", "Alles op een rij", null),
    StartTemplate("Bioscoop", "Films eerst") { d ->
        listOf("continue", "favorites", "trendingMovies", "recentMovies") + d.map { it.id }.filter { it.startsWith("mcol:") && !it.startsWith("mcol:g") }
    },
    StartTemplate("Serieverslaafd", "Series eerst") { d ->
        listOf("continue", "trendingShows", "recentShows") + d.map { it.id }.filter { it.startsWith("scol:") && !it.startsWith("scol:g") } + "favorites"
    },
    StartTemplate("Minimaal", "Rustig en kort") { _ -> listOf("continue", "favorites") },
)

private fun templateIds(t: StartTemplate, defs: List<RowDef>): List<String> {
    val have = defs.map { it.id }.toSet()
    return (t.ids?.invoke(defs) ?: DefaultHomeIds).filter { it in have }
}

private fun applyTemplate(t: StartTemplate, defs: List<RowDef>) {
    val ids = t.ids
    if (ids == null) {
        Repo.resetRowPrefs("home")
        return
    }
    val chosen = templateIds(t, defs)
    val list = chosen.map { RowPref(it, true) } + defs.map { it.id }.filter { it !in chosen }.map { RowPref(it, false) }
    Repo.saveRowPrefs("home", list)
}

private fun rowColor(id: String): Color = when {
    id == "continue" -> Color(0xFFE8C97A)
    id == "favorites" -> Color(0xFFF28BA8)
    id == "trendingShows" -> Color(0xFF8FB8FF)
    id == "trendingMovies" -> Color(0xFFFFB27A)
    id == "recentMovies" -> Color(0xFF9EE0B0)
    id == "recentShows" -> Color(0xFFC6A2F0)
    id.startsWith("mcol:g") || id.startsWith("scol:g") -> Color(0xFFFF8A80)
    id.startsWith("mcol:") || id.startsWith("scol:") -> Color(0xFF7FD6D6)
    else -> Color(0xFFB0B5C8)
}

/** Aanpassen van Start in twee stappen: eerst een template, dan de rijen zelf. */
@Composable
fun StartBuilder() {
    val defs = rememberRowDefs("home")
    val labels = remember(defs) { defs.associate { it.id to it.label } }
    var step by remember { mutableStateOf(1) }
    BackHandler(enabled = step == 2) { step = 1 }
    Crossfade(targetState = step, animationSpec = androidx.compose.animation.core.tween(300), label = "startbuilder") { s ->
        if (s == 1) TemplateStep(defs, labels, onNext = { step = 2 }) else RowsStep(defs, labels, onBack = { step = 1 })
    }
}

@Composable
private fun TemplateStep(defs: List<RowDef>, labels: Map<String, String>, onNext: () -> Unit) {
    val list = remember { templates() }
    var selected by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().padding(start = 72.dp, end = 72.dp, top = 44.dp, bottom = 36.dp)) {
        Text("Kies een template voor Start", fontSize = 34.sp, fontWeight = FontWeight.Medium)
        Text("Je kunt daarna nog alles aanpassen", fontSize = 18.sp, color = Color(0xFFD4D8E6), modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            list.forEachIndexed { i, t ->
                TemplateCard(t, templateIds(t, defs), labels, i == selected) { selected = i }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BuilderButton("Toepassen", primary = true, modifier = Modifier.width(240.dp)) {
                applyTemplate(list[selected], defs)
                onNext()
            }
            BuilderButton("Zelf aanpassen", primary = false) { onNext() }
        }
    }
}

@Composable
private fun TemplateCard(t: StartTemplate, ids: List<String>, labels: Map<String, String>, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.width(268.dp).height(370.dp).then(if (selected) Modifier.border(3.dp, Color.White, shape) else Modifier),
        shape = shape,
        container = if (selected) Color(0x47FFFFFF) else Color(0x1FFFFFFF),
        focusedContainer = Color(0x59FFFFFF),
        focusedScale = 1.04f,
        showBorder = true,
    ) {
        Column(Modifier.padding(16.dp)) {
            MiniStart(ids, Modifier.fillMaxWidth().height(138.dp))
            Text(t.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
            Text(t.desc, fontSize = 16.sp, color = Color(0xFFD4D8E6), modifier = Modifier.padding(top = 2.dp))
            Text(
                ids.take(4).joinToString(" · ") { labels[it] ?: it },
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = Color(0xFFC9CEDE),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        if (selected) {
            Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(28.dp).background(Color(0xFF7FE0B0), CircleShape), contentAlignment = Alignment.Center) {
                Text("✓", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D2538))
            }
        }
    }
}

/** Klein voorbeeld van Start: slide bovenaan, daaronder de eerste rijen. */
@Composable
private fun MiniStart(ids: List<String>, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF3D4166))) {
        Box(Modifier.fillMaxWidth().weight(0.34f).background(Brush.horizontalGradient(listOf(Color(0xFF7A5C8C), Color(0xFF4C5F8F)))))
        Column(Modifier.fillMaxWidth().weight(0.66f).padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            ids.take(3).forEach { id ->
                val c = rowColor(id)
                Column(Modifier.fillMaxWidth().weight(1f)) {
                    Box(Modifier.width(56.dp).height(3.dp).background(c, RoundedCornerShape(2.dp)))
                    Row(Modifier.fillMaxWidth().weight(1f).padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(6) { i ->
                            Box(Modifier.weight(1f).fillMaxHeight().background(c.copy(alpha = 0.62f - i * 0.07f), RoundedCornerShape(3.dp)))
                        }
                    }
                }
            }
        }
    }
}

private class AvailEntry(val header: String?, val id: String?, val index: Int)

private fun categoryOf(id: String): Int = when {
    id == "favorites" || id == "continue" || id == "trendingMovies" || id == "trendingShows" -> 0
    id.startsWith("mcol:g") || id.startsWith("scol:g") -> 3
    id.startsWith("mcol:") || id == "recentMovies" -> 1
    id.startsWith("scol:") || id == "recentShows" -> 2
    else -> 1
}

private val CategoryNames = listOf("⭐ Aanbevolen", "🎬 Films", "📺 Series", "🏷️ Genres")

@Composable
private fun RowsStep(defs: List<RowDef>, labels: Map<String, String>, onBack: () -> Unit) {
    val prefs = Repo.rowPrefs("home", defs)
    val on = prefs.filter { it.visible }
    val off = prefs.filter { !it.visible }

    // Beschikbare rijen per categorie, met kopjes.
    val entries = ArrayList<AvailEntry>()
    run {
        var n = 0
        for (cat in CategoryNames.indices) {
            val inCat = off.filter { categoryOf(it.id) == cat }
            if (inCat.isEmpty()) continue
            entries.add(AvailEntry(CategoryNames[cat], null, -1))
            inCat.forEach { entries.add(AvailEntry(null, it.id, n++)) }
        }
    }
    val availCount = entries.count { it.id != null }

    val leftReq = remember { HashMap<Int, FocusRequester>() }
    val rightReq = remember { HashMap<Int, FocusRequester>() }
    val doneReq = remember { FocusRequester() }
    var target by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var tick by remember { mutableStateOf(0) }
    fun focusLater(left: Boolean, index: Int) {
        target = left to index
        tick++
    }
    LaunchedEffect(tick) {
        if (tick > 0) {
            delay(90)
            val t = target
            val ok = t != null && runCatching { (if (t.first) leftReq else rightReq)[t.second]!!.requestFocus() }.isSuccess
            if (!ok) runCatching { doneReq.requestFocus() }
        }
    }

    fun move(k: Int, d: Int) {
        val l = prefs.toMutableList()
        val vis = l.indices.filter { l[it].visible }
        val a = vis.getOrNull(k) ?: return
        val b = vis.getOrNull(k + d) ?: return
        val t = l[a]
        l[a] = l[b]
        l[b] = t
        Repo.saveRowPrefs("home", l)
    }
    fun remove(k: Int) {
        val l = prefs.toMutableList()
        val vis = l.indices.filter { l[it].visible }
        val a = vis.getOrNull(k) ?: return
        l[a] = l[a].copy(visible = false)
        Repo.saveRowPrefs("home", l)
        focusLater(true, minOf(k, vis.size - 2))
    }
    fun add(id: String, availIndex: Int) {
        val l = prefs.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        if (i < 0) return
        val item = l.removeAt(i).copy(visible = true)
        l.add(l.indexOfLast { it.visible } + 1, item)
        Repo.saveRowPrefs("home", l)
        focusLater(false, minOf(availIndex, availCount - 2))
    }

    Column(Modifier.fillMaxSize().padding(start = 72.dp, end = 72.dp, top = 30.dp, bottom = 34.dp)) {
        Box(Modifier.background(Color(0x2EFFFFFF), RoundedCornerShape(16.dp))) {
            Text("Stap 2 van 2", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
        }
        Text("Stel je Start samen", fontSize = 34.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 10.dp))
        Row(Modifier.weight(1f).padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            Column(Modifier.weight(1f)) {
                Text("OP START", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD4D8E6), modifier = Modifier.padding(bottom = 8.dp))
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(on.size, key = { on[it].id }) { k ->
                        val p = on[k]
                        Row(
                            Modifier.fillMaxWidth().height(52.dp).background(Color(0x1FFFFFFF), RoundedCornerShape(14.dp)).padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${k + 1}", fontSize = 18.sp, color = Color(0xFFD4D8E6), modifier = Modifier.width(30.dp))
                            Box(Modifier.size(12.dp).background(rowColor(p.id), CircleShape))
                            Text(labels[p.id] ?: p.id, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 12.dp))
                            SmallIconButton(Icons.Outlined.KeyboardArrowUp, "Omhoog", k > 0) { move(k, -1) }
                            Spacer(Modifier.width(6.dp))
                            SmallIconButton(Icons.Outlined.KeyboardArrowDown, "Omlaag", k < on.lastIndex) { move(k, 1) }
                            Spacer(Modifier.width(6.dp))
                            SmallIconButton(Icons.Outlined.Close, "Verwijderen", true, Modifier.focusRequester(leftReq.getOrPut(k) { FocusRequester() })) { remove(k) }
                        }
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text("BESCHIKBAAR", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD4D8E6), modifier = Modifier.padding(bottom = 8.dp))
                if (entries.isEmpty()) {
                    Text("Alle rijen staan al op Start.", fontSize = 18.sp, color = Color(0xFFD4D8E6))
                }
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(entries.size, key = { entries[it].header ?: entries[it].id ?: "x$it" }) { n ->
                        val e = entries[n]
                        if (e.header != null) {
                            Text(e.header, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE8C97A), modifier = Modifier.padding(top = if (n == 0) 0.dp else 8.dp))
                        } else if (e.id != null) {
                            FocusSurface(
                                onClick = { add(e.id, e.index) },
                                modifier = Modifier.fillMaxWidth().height(52.dp).focusRequester(rightReq.getOrPut(e.index) { FocusRequester() }),
                                shape = RoundedCornerShape(14.dp),
                                container = Color(0x1FFFFFFF),
                                focusedContainer = Color(0x59FFFFFF),
                                focusedScale = 1.02f,
                                showBorder = true,
                            ) {
                                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(12.dp).background(rowColor(e.id), CircleShape))
                                    Text(labels[e.id] ?: e.id, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                    Text("＋", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7FE0B0))
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BuilderButton("Klaar", primary = true, modifier = Modifier.width(240.dp).focusRequester(doneReq)) { Nav.back() }
            BuilderButton("Terug naar templates", primary = false) { onBack() }
        }
    }
}

@Composable
private fun SmallIconButton(icon: ImageVector, desc: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(
        onClick = { if (enabled) onClick() },
        modifier = modifier.size(38.dp),
        shape = CircleShape,
        container = Color(0x2EFFFFFF),
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.12f,
        showBorder = false,
    ) {
        Icon(
            icon,
            contentDescription = desc,
            modifier = Modifier.align(Alignment.Center).size(22.dp),
            tint = if (enabled) androidx.tv.material3.LocalContentColor.current else Color(0x55FFFFFF),
        )
    }
}

@Composable
private fun BuilderButton(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        container = if (primary) Color.White else Color(0x33FFFFFF),
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.06f,
        showBorder = true,
    ) {
        Text(
            label,
            fontSize = 19.sp,
            fontWeight = if (primary) FontWeight.Bold else FontWeight.Medium,
            color = if (primary) Color(0xFF2B2F4A) else Color.Unspecified,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.then(if (modifier == Modifier) Modifier.padding(horizontal = 24.dp) else Modifier.fillMaxWidth()).padding(vertical = 11.dp),
        )
    }
}
