package nl.lumio.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import nl.lumio.tv.data.Movie
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.Show
import nl.lumio.tv.data.TitleCleaner

/** Een bron = één versie van dezelfde titel; badges worden uit de naam gehaald. */
class SourceChoice(val name: String, val container: String?, val badges: List<String>, val codec: String?, val playlist: String)

object Sources {
    private fun key(name: String, year: String?): String {
        val c = TitleCleaner.clean(name)
        return TitleCleaner.norm(c.title) + (year ?: c.year ?: "")
    }

    fun movieVersions(m: Movie): List<Movie> {
        val k = key(m.name, m.year)
        val all = Repo.movieIdx[k].orEmpty()
        return if (all.any { it.id == m.id }) all else listOf(m) + all
    }

    fun showVersions(s: Show): List<Show> {
        val k = key(s.name, null)
        val all = Repo.showIdx[k].orEmpty()
        return if (all.any { it.id == s.id }) all else listOf(s) + all
    }

    /** 4 = 4K, 3 = 1080p, 2 = 720p/HD, 1 = SD, 0 = onbekend. */
    fun quality(name: String): Int {
        val n = name.uppercase()
        return when {
            Regex("""2160|\b4K\b|UHD""").containsMatchIn(n) -> 4
            Regex("""1080|\bFHD\b""").containsMatchIn(n) -> 3
            Regex("""\b720|\bHD\b""").containsMatchIn(n) -> 2
            Regex("""\b480|\bSD\b""").containsMatchIn(n) -> 1
            else -> 0
        }
    }

    /** Sorteert volgens de instelling: servervolgorde (zoals aangeleverd) of op kwaliteit (beste eerst). */
    fun <T> sort(list: List<T>, name: (T) -> String): List<T> =
        if (Repo.sget("src_sort", "server") == "quality") list.sortedByDescending { quality(name(it)) } else list

    private fun has(n: String, re: String) = Regex(re).containsMatchIn(n)

    /** Haalt resolutie, HDR, audio, taal en codec uit de titel; container uit de url. */
    fun choice(name: String, url: String? = null, itemId: String = ""): SourceChoice {
        val n = name.uppercase()
        val b = mutableListOf<String>()
        when (quality(name)) { 4 -> b += "4K"; 3 -> b += "1080p"; 2 -> b += "720p"; 1 -> b += "SD" }
        when {
            has(n, """DOLBY ?VISION|\bDV\b""") -> b += "Dolby Vision"
            has(n, """HDR10\+""") -> b += "HDR10+"
            has(n, """\bHDR""") -> b += "HDR"
            quality(name) >= 3 -> b += "SDR"
        }
        when {
            has(n, """ATMOS""") -> b += "Dolby Atmos"
            has(n, """DDP|DD\+|EAC3|E-AC-3|DOLBY ?DIGITAL ?PLUS""") -> b += "Dolby Digital+ 5.1"
            has(n, """\bAC3|DOLBY ?DIGITAL|\bDD\b""") -> b += "Dolby Digital 5.1"
            has(n, """DTS-?HD""") -> b += "DTS-HD"
            has(n, """\bDTS""") -> b += "DTS"
            has(n, """\bAAC""") -> b += "AAC"
            has(n, """TRUEHD""") -> b += "TrueHD"
        }
        if (has(n, """MULTI""")) b += "Multi"
        else if (has(n, """DUTCH|\bNL\b|NLSUB|NL ?SUB""")) b += "NL"
        else if (has(n, """\bEN\b|ENGLISH""")) b += "EN"
        val codec = when {
            has(n, """HEVC|H\.?265|X265""") -> "HEVC"
            has(n, """H\.?264|X264|AVC""") -> "H.264"
            has(n, """AV1""") -> "AV1"
            else -> null
        }
        val ext = url?.substringBefore('?')?.substringAfterLast('.', "")?.lowercase()
        val container = ext?.takeIf { it.length in 2..4 && it.all { c -> c.isLetterOrDigit() } }?.uppercase()
        return SourceChoice(name.trim(), container, b.distinct(), codec, Repo.sourceName(Repo.sourceOf(itemId)))
    }

    fun movieCategory(m: Movie) = Repo.catName(Repo.catalog.movieCategories.firstOrNull { it.id == m.categoryId }?.name)
    fun showCategory(s: Show) = Repo.catName(Repo.catalog.showCategories.firstOrNull { it.id == s.categoryId }?.name)
}

/** Bronnenscherm: links de poster, rechts alle versies met badges voor kwaliteit, beeld, geluid en taal. */
@Composable
fun SourcePicker(title: String, logo: String?, choices: List<SourceChoice>, onPick: (Int) -> Unit, onDismiss: () -> Unit, poster: String? = null) {
    val fr = remember { FocusRequester() }
    androidx.activity.compose.BackHandler { onDismiss() }
    Box(Modifier.fillMaxSize().background(Color(0xFA585B7C))) {
        Column(Modifier.fillMaxSize().padding(start = 80.dp, end = 80.dp, top = 48.dp, bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Kies een bron", fontSize = 36.sp, fontWeight = FontWeight.Medium)
            Text(
                title + "  ·  " + (if (choices.size == 1) "1 bron" else "${choices.size} bronnen"),
                fontSize = 18.sp,
                color = Color(0xFFD4D8E6),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
            )
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(56.dp)) {
                Box(Modifier.width(250.dp).align(Alignment.CenterVertically)) {
                    if (poster != null) {
                        coil.compose.AsyncImage(
                            model = poster,
                            contentDescription = title,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(16.dp)).border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(16.dp)),
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    choices.forEachIndexed { i, c ->
                        FocusSurface(
                            onClick = { onPick(i) },
                            modifier = Modifier.fillMaxWidth().then(if (i == 0) Modifier.focusRequester(fr) else Modifier),
                            shape = RoundedCornerShape(18.dp),
                            container = Color(0x29FFFFFF),
                            focusedContainer = Color.White,
                            focusedContent = Color(0xFF2B2F4A),
                            focusedScale = 1.02f,
                            showBorder = true,
                        ) {
                            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.playlist, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                                    val extra = listOfNotNull(c.codec, c.container).joinToString(" · ")
                                    if (extra.isNotEmpty()) Text(extra, fontSize = 15.sp, color = LocalContentColor.current.copy(alpha = 0.7f))
                                }
                                Text(c.name, fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = LocalContentColor.current.copy(alpha = 0.65f), modifier = Modifier.padding(top = 1.dp))
                                if (c.badges.isNotEmpty()) {
                                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        c.badges.forEach { Badge(it) }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
}

private val QualityBadges = setOf("4K", "1080p", "720p", "SD")

/** Symbool (kort, in het vakje) per badge; de tweede waarde is de uitleg, nu niet getoond. */
private fun badgeLook(b: String): Pair<String, String> = when (b) {
    "4K" -> "4K" to "Ultra HD"
    "1080p" -> "HD" to "1080p"
    "720p" -> "HD" to "720p"
    "SD" -> "SD" to "SD"
    "Dolby Vision" -> "DV" to "Dolby Vision"
    "HDR10+" -> "HDR+" to "HDR10+"
    "HDR" -> "HDR" to "HDR"
    "SDR" -> "SDR" to "SDR"
    "Dolby Atmos" -> "ATMOS" to "Dolby Atmos"
    "Dolby Digital+ 5.1" -> "DD+" to "Digital+ 5.1"
    "Dolby Digital 5.1" -> "DD" to "Digital 5.1"
    "DTS-HD" -> "DTS-HD" to "DTS-HD"
    "DTS" -> "DTS" to "DTS"
    "AAC" -> "AAC" to "AAC"
    "TrueHD" -> "THD" to "TrueHD"
    "Multi" -> "MULTI" to "Meertalig"
    "NL" -> "NL" to "Nederlands"
    "EN" -> "EN" to "Engels"
    else -> b.take(5).uppercase() to b
}

/** Vakje met een kort symbool, zoals 4K, DV, ATMOS of NL. Alleen het icoon, geen tekst, geen emoji. */
@Composable
private fun Badge(text: String) {
    val (glyph, _) = badgeLook(text)
    val quality = text in QualityBadges
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .then(if (quality) Modifier.background(LocalContentColor.current.copy(alpha = 0.22f), shape) else Modifier.border(1.5.dp, LocalContentColor.current.copy(alpha = 0.6f), shape))
            .padding(horizontal = 11.dp, vertical = 4.dp),
    ) { Text(glyph, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp) }
}

/** Klein menu bij Afspelen ingedrukt houden (bronkeuze op automatisch): alleen "Handmatig bron selecteren". */
@Composable
fun SourceMenu(onDismiss: () -> Unit, onManual: () -> Unit) {
    val fr = remember { FocusRequester() }
    androidx.activity.compose.BackHandler { onDismiss() }
    Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.CenterStart) {
        Column(
            Modifier
                .padding(start = 72.dp)
                .width(340.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xD9303456))
                .border(1.dp, Color(0x47FFFFFF), RoundedCornerShape(20.dp))
                .padding(10.dp),
        ) {
            MenuAction("Handmatig bron selecteren", null, modifier = Modifier.focusRequester(fr)) { onManual() }
        }
    }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
}
