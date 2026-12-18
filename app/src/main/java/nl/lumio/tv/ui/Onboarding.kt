package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import nl.lumio.tv.data.Profile
import nl.lumio.tv.data.Repo

val ProfileColors = listOf(
    Color(0xFFE5484D), Color(0xFFF76B15), Color(0xFFE5A400), Color(0xFF30A46C),
    Color(0xFF0091FF), Color(0xFF8E4EC6), Color(0xFFE93D82), Color(0xFF7C8A93),
)

fun Profile.tint(): Color = ProfileColors[color.coerceIn(0, ProfileColors.lastIndex)]

private const val MAX_PROFILES = 5

// ---- Welkomstpagina ---------------------------------------------------------------------------

/** Wand met bewegende posters; doet niets zolang er geen posters zijn. */
@Composable
fun PosterWall(posters: List<String>, modifier: Modifier = Modifier) {
    if (posters.size < 12) return
    Box(modifier.fillMaxSize().clipToBounds()) {
        Row(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = -12f
                    scaleX = 1.5f
                    scaleY = 1.5f
                },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            repeat(8) { col -> WallColumn(posters, col, Modifier.weight(1f)) }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0f to Color(0xA6000000), 0.5f to Color(0x80000000), 1f to Color(0xE6000000))),
        )
    }
}

@Composable
private fun WallColumn(posters: List<String>, col: Int, modifier: Modifier) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = 1_000_000 + col * 3)
    val direction = if (col % 2 == 0) 1f else -1f
    val speed = 0.03f + 0.015f * (col % 4) // pixels per milliseconde
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) state.dispatchRawDelta(direction * speed * ((now - last) / 1_000_000f))
                last = now
            }
        }
    }
    LazyColumn(
        state = state,
        modifier = modifier,
        userScrollEnabled = false,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(count = Int.MAX_VALUE) { index ->
            AsyncImage(
                model = posters[(index + col * 5) % posters.size],
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp)),
            )
        }
    }
}

@Composable
fun WelcomeScreen() {
    LaunchedEffect(Unit) { Repo.loadWall() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(Modifier.fillMaxSize()) {
        PosterWall(Repo.wallPosters)
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("LUMIO", fontSize = 76.sp, fontWeight = FontWeight.Black, letterSpacing = 10.sp)
            Text(
                "Al je live-tv, films en series op één plek",
                fontSize = 24.sp,
                color = Color(0xFFE3E9E3),
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(40.dp))
            FocusSurface(
                onClick = { Nav.addingPlaylist = true },
                modifier = Modifier.focusRequester(focus),
                shape = RoundedCornerShape(32.dp),
                container = Color.White,
                focusedContainer = Color.White,
                focusedContent = Color.Black,
                focusedScale = 1.08f,
            ) {
                Row(Modifier.padding(horizontal = 34.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(28.dp))
                    Text("Playlist toevoegen", color = Color.Black, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
                }
            }
            Text(
                "Lumio bevat zelf geen zenders of content. Voeg je eigen playlist toe.",
                fontSize = 16.sp,
                color = MutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp),
            )
        }
        Text(
            "Titels, posters en scores komen van TMDB. Deze app wordt niet gesteund of gecertificeerd door TMDB.",
            fontSize = 13.sp,
            color = MutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp, start = 64.dp, end = 64.dp),
        )
    }
}

// ---- Profielen --------------------------------------------------------------------------------

@Composable
fun ProfileScreen() {
    var manage by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Profile?>(null) }
    var creating by remember { mutableStateOf(Repo.profiles.isEmpty()) }
    val editorOpen = creating || editing != null
    val canLeave = Repo.activeProfile != null && !editorOpen
    BackHandler(enabled = canLeave) { Repo.profilePicked = true }

    Box(Modifier.fillMaxSize()) {
        if (!editorOpen) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    when {
                        manage -> "Profielen beheren"
                        Repo.profiles.isEmpty() -> "Maak je eerste profiel"
                        else -> "Wie kijkt er?"
                    },
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(Modifier.padding(top = 48.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                    Repo.profiles.forEach { p ->
                        ProfileTile(label = p.name, color = p.tint(), initial = p.name.take(1).uppercase(), editBadge = manage) {
                            if (manage) {
                                editing = p
                            } else {
                                Repo.selectProfile(p)
                                Nav.stack.clear()
                                Nav.tab = NavTab.Start
                            }
                        }
                    }
                    if (Repo.profiles.size < MAX_PROFILES) {
                        ProfileTile(label = "Profiel toevoegen", color = Color(0x33FFFFFF), initial = null, editBadge = false) { creating = true }
                    }
                }
                if (Repo.profiles.isNotEmpty()) {
                    FocusSurface(
                        onClick = { manage = !manage },
                        modifier = Modifier.padding(top = 56.dp),
                        shape = RoundedCornerShape(26.dp),
                        container = Color(0x33FFFFFF),
                        focusedContainer = Color.White,
                        focusedContent = Color.Black,
                        focusedScale = 1.06f,
                        showBorder = false,
                    ) {
                        Text(if (manage) "Klaar" else "Profielen beheren", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 28.dp, vertical = 11.dp))
                    }
                }
            }
        } else {
            ProfileEditor(editing) {
                creating = false
                editing = null
            }
        }
    }
}

@Composable
private fun ProfileTile(label: String, color: Color, initial: String?, editBadge: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier.size(150.dp),
            shape = CircleShape,
            container = color,
            focusedContainer = color,
            focusedScale = 1.12f,
        ) {
            if (initial != null) {
                Text(initial, fontSize = 64.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            } else {
                Icon(Icons.Outlined.Add, contentDescription = label, modifier = Modifier.align(Alignment.Center).size(64.dp))
            }
            if (editBadge) {
                Box(Modifier.fillMaxSize().background(Color(0x80000000)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Bewerken", modifier = Modifier.size(48.dp))
                }
            }
        }
        Text(label, fontSize = 22.sp, color = Color(0xFFE3E9E3), modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun ProfileEditor(profile: Profile?, onClose: () -> Unit) {
    BackHandler { onClose() }
    var name by remember { mutableStateOf(profile?.name.orEmpty()) }
    var kids by remember { mutableStateOf(profile?.kids ?: false) }
    // De kleur wordt automatisch gekozen; je hoeft hem niet meer te kiezen.
    val color = profile?.color ?: (Repo.profiles.size % ProfileColors.size)
    val tint = ProfileColors[color.coerceIn(0, ProfileColors.lastIndex)]
    fun save() {
        if (name.isNotBlank()) {
            if (profile == null) Repo.addProfile(name, color, kids) else Repo.updateProfile(profile, name, color, kids)
            onClose()
        }
    }
    Column(
        Modifier.fillMaxSize().padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (profile == null) "Profiel toevoegen" else "Profiel bewerken", fontSize = 32.sp, fontWeight = FontWeight.Medium)
        Box(
            Modifier.padding(top = 26.dp).size(150.dp).background(tint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(name.take(1).uppercase().ifBlank { "?" }, fontSize = 64.sp, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier
                .padding(top = 28.dp)
                .width(640.dp)
                .background(Color(0x14FFFFFF), RoundedCornerShape(28.dp))
                .padding(10.dp),
        ) {
            Text("NAAM", fontSize = 15.sp, letterSpacing = 2.sp, color = Color(0xFF9AA3A9), fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 18.dp, top = 10.dp, bottom = 8.dp))
            Box(Modifier.padding(horizontal = 8.dp)) { Field("Mijn profiel", name) { name = it.take(20) } }
            Box(Modifier.height(8.dp))
            FocusSurface(
                onClick = { kids = !kids },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                container = Color.Transparent,
                focusedContainer = Color.White,
                focusedContent = Color.Black,
                focusedScale = 1.02f,
                showBorder = false,
            ) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Kinderprofiel", fontSize = 22.sp, modifier = Modifier.weight(1f))
                    AndroidSwitch(kids)
                }
            }
        }
        Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            EditorButton("Bewaren", primary = true) { save() }
            EditorButton("Annuleren", primary = false) { onClose() }
            if (profile != null) {
                EditorButton("Verwijderen", primary = false, danger = true) {
                    Repo.deleteProfile(profile)
                    onClose()
                }
            }
        }
    }
}

@Composable
private fun EditorButton(label: String, primary: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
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
            color = when {
                primary -> Color.Black
                danger -> Color(0xFFFF8A80)
                else -> Color.Unspecified
            },
            modifier = Modifier.padding(horizontal = 26.dp, vertical = 11.dp),
        )
    }
}
