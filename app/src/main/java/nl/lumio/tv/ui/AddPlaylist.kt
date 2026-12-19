package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.Source

/** Eerste keer playlist toevoegen: eerst kiezen welk soort, daarna de gegevens invullen. */
@Composable
fun AddPlaylistFlow(onClose: () -> Unit) {
    var type by remember { mutableStateOf<String?>(null) }
    BackHandler { if (type != null) type = null else onClose() }
    val t = type
    // Zachte paarsgrijze achtergrond, zoals de voorbeeldpagina.
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF585B7C), Color(0xFF585B7C))))) {
        if (t == null) ProtocolChooser { type = it } else AddPlaylistForm(t, onClose)
    }
}

@Composable
private fun ProtocolChooser(onPick: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(Modifier.fillMaxSize().padding(start = 64.dp, end = 64.dp, top = 40.dp, bottom = 40.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color(0xFFD6DBDD))
            Text("Laten we beginnen", fontSize = 34.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 18.dp))
            Text(
                "Koppel je eigen IPTV-playlist om te beginnen met kijken.",
                fontSize = 19.sp,
                color = Color(0xFFB8C0C4),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp, start = 40.dp, end = 40.dp),
            )
        }
        Column(Modifier.width(560.dp).fillMaxHeight().padding(top = 40.dp)) {
            Text("IPTV PROTOCOLLEN", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB8C0C4), modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProtocolRow("Xtream", "Xtream", "Aanbevolen", Color(0xFF4DB391), Modifier.focusRequester(focus)) { onPick("xtream") }
                ProtocolRow("M3U", "M3U", "Alleen live-tv", Color(0xFF4DB4DE), Modifier) { onPick("m3u") }
            }
            Text("CLOUD PROTOCOLLEN", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB8C0C4), modifier = Modifier.padding(start = 6.dp, top = 22.dp, bottom = 10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProtocolRow("FTP", "FTP", "Binnenkort beschikbaar", Color(0xFF6C55D6), Modifier, enabled = false) {}
                ProtocolRow("DAV", "WebDAV", "Films vanuit je cloud, bijvoorbeeld Nextcloud", Color(0xFFA25C95), Modifier) { onPick("webdav") }
            }
        }
    }
}

/** Gekleurd vierkantje met een lichte map erin en een korte naam, zoals op de voorbeeldpagina. */
@Composable
internal fun FolderTile(label: String, tint: Color, size: androidx.compose.ui.unit.Dp = 58.dp) {
    Box(Modifier.size(size).background(tint, RoundedCornerShape(size * 0.16f)), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val r = androidx.compose.ui.geometry.CornerRadius(w * 0.09f, w * 0.09f)
            val folder = androidx.compose.ui.graphics.lerp(tint, Color.White, 0.9f)
            drawRoundRect(folder.copy(alpha = 0.9f), topLeft = androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.15f), size = androidx.compose.ui.geometry.Size(w * 0.40f, h * 0.22f), cornerRadius = r)
            drawRoundRect(folder, topLeft = androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.25f), size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.62f), cornerRadius = r)
        }
        Text(
            label,
            fontSize = (size.value * 0.17f).sp,
            fontWeight = FontWeight.Medium,
            color = androidx.compose.ui.graphics.lerp(tint, Color.White, 0.1f).copy(alpha = 0.9f),
            maxLines = 1,
            modifier = Modifier.padding(top = size * 0.20f),
        )
    }
}

@Composable
private fun ProtocolRow(tag: String, title: String, subtitle: String, tint: Color, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.55f),
        shape = RoundedCornerShape(16.dp),
        container = Color(0x2EFFFFFF),
        focusedContainer = Color(0xF2FFFFFF),
        focusedContent = Color.Black,
        focusedScale = 1.03f,
        showBorder = false,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            FolderTile(tag, tint, 58.dp)
            Column(Modifier.padding(start = 16.dp)) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, fontSize = 16.sp, color = androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.65f))
            }
        }
    }
}

@Composable
private fun AddPlaylistForm(type: String, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("Mijn playlist") }
    var server by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var m3u by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    // Eén playlist per keer toevoegen: opnieuw drukken (ook na een fout) werkt dezelfde playlist bij in plaats van een nieuwe te maken.
    var createdId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val tint = when (type) { "xtream" -> Color(0xFF4DB391); "webdav" -> Color(0xFFA25C95); else -> Color(0xFF4DB4DE) }
    val tag = when (type) { "xtream" -> "Xtream"; "webdav" -> "DAV"; else -> "M3U" }
    val title = when (type) { "xtream" -> "Xtream"; "webdav" -> "WebDAV"; else -> "M3U" }

    Column(Modifier.fillMaxSize().padding(start = 64.dp, end = 64.dp, top = 40.dp, bottom = 36.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                FolderTile(tag, tint, 96.dp)
                Text(title, fontSize = 34.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 18.dp))
            }
            Column(Modifier.width(560.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (type == "xtream" || type == "webdav") {
                    PillField("Server", if (type == "webdav") "https://cloud.voorbeeld.nl/remote.php/dav/files/naam/Films" else "http://host:poort", server) { server = it }
                    PillField("Gebruikersnaam", "", user) { user = it }
                    PillField("Wachtwoord", "", pass, password = true) { pass = it }
                } else {
                    PillField("URL", "https://…/lijst.m3u", m3u) { m3u = it }
                }
                PillField("Bijnaam", "Mijn playlist", name) { name = it }
            }
        }
        if (status != null) {
            Text(
                status.orEmpty(),
                fontSize = 18.sp,
                color = if (failed) Color(0xFFFF8A80) else Color(0xFF7FCF8C),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            )
        }
        FocusSurface(
            onClick = onClick@{
                val nm = name.trim().ifBlank { "Mijn playlist" }
                val ok = when (type) { "xtream" -> server.isNotBlank() && user.isNotBlank(); "webdav" -> server.isNotBlank(); else -> m3u.isNotBlank() }
                if (!ok) { failed = true; status = "Vul eerst de gegevens in."; return@onClick }
                if (busy) return@onClick
                busy = true
                val sid = createdId ?: Repo.newSourceId().also { createdId = it; Repo.editingId = it }
                Repo.saveSource(Source(type, server.trim(), user.trim(), pass, m3u.trim(), nm, sid))
                failed = false
                status = "Verbinden…"
                scope.launch {
                    Repo.load()
                    busy = false
                    if (!Repo.loadFailedFor(sid)) {
                        status = "Playlist toegevoegd"
                        onClose()
                    } else {
                        failed = true
                        status = Repo.error
                        // Mislukte verbinding: de playlist niet bewaren, anders blijft er een halve playlist achter.
                        Repo.removeSource(sid)
                        createdId = null
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            container = Color(0x66C9B5E0),
            focusedContainer = Color.White,
            focusedContent = Color.Black,
            focusedScale = 1.02f,
            showBorder = false,
        ) {
            Text("Playlist toevoegen", fontSize = 22.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
        }
    }
}

/** Afgerond invoerveld met het label erboven. */
@Composable
internal fun PillField(label: String, hint: String, value: String, password: Boolean = false, modifier: Modifier = Modifier, fieldFocus: androidx.compose.ui.focus.FocusRequester? = null, onChange: (String) -> Unit) {
    Column(modifier) {
        if (label.isNotEmpty()) Text(label, fontSize = 17.sp, color = Color(0xFFD6DBDD), modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp))
        androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
            androidx.compose.material3.TextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                placeholder = { androidx.compose.material3.Text(hint, color = Color(0xFF8A9499)) },
                shape = RoundedCornerShape(18.dp),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                colors = androidx.compose.material3.TextFieldDefaults.colors(
                    focusedContainerColor = Color(0x38FFFFFF),
                    unfocusedContainerColor = Color(0x26FFFFFF),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth().then(if (fieldFocus != null) Modifier.focusRequester(fieldFocus) else Modifier),
            )
        }
    }
}
