package nl.lumio.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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

/** Lijst met bronnen in een grote kaart: titel, containertype en badges voor kwaliteit, geluid en taal. */
@Composable
fun SourcePicker(title: String, logo: String?, choices: List<SourceChoice>, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var all by remember { mutableStateOf(Repo.sbool("src_all", true) || choices.size <= 3) }
    val shown = if (all) choices.size else 3
    val fr = remember { FocusRequester() }
    androidx.activity.compose.BackHandler { onDismiss() }
    Box(Modifier.fillMaxSize().background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .width(520.dp)
                .heightIn(max = 400.dp)
                .background(Color(0xF21F2123), RoundedCornerShape(22.dp))
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Kies bron", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            if (logo != null) {
                coil.compose.AsyncImage(
                    model = logo,
                    contentDescription = title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.width(220.dp).height(52.dp).padding(bottom = 8.dp),
                )
            } else {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(bottom = 8.dp))
            }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                choices.take(shown).forEachIndexed { i, c ->
                    FocusSurface(
                        onClick = { onPick(i) },
                        modifier = Modifier.fillMaxWidth().then(if (i == 0) Modifier.focusRequester(fr) else Modifier),
                        shape = RoundedCornerShape(14.dp),
                        container = Color(0x14FFFFFF),
                        focusedContainer = Color.White,
                        focusedContent = Color.Black,
                        focusedScale = 1.01f,
                        showBorder = false,
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
                            Text(c.playlist, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text(c.name, fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = LocalContentColor.current.copy(alpha = 0.7f))
                            if (c.container != null) Text(c.container, fontSize = 12.sp, color = LocalContentColor.current.copy(alpha = 0.5f))
                            Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                c.badges.forEach { Badge(it) }
                                if (c.codec != null) Text(c.codec, fontSize = 13.sp, color = LocalContentColor.current.copy(alpha = 0.8f))
                            }
                        }
                    }
                    Box(Modifier.height(6.dp))
                }
                if (!all) {
                    FocusSurface(
                        onClick = { all = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        container = Color(0x14FFFFFF),
                        focusedContainer = Color.White,
                        focusedContent = Color.Black,
                        focusedScale = 1.01f,
                        showBorder = false,
                    ) {
                        Text("Alle ${choices.size} versies tonen", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp))
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
}

/** Kleine omrande label, zoals 4K, HDR of Dolby Atmos. */
@Composable
private fun Badge(text: String) {
    Box(
        Modifier
            .border(1.dp, LocalContentColor.current.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) { Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
}
