package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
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

/** Avatars om uit te kiezen, per groep. De kleur volgt de plek in de lijst. */
private val AvatarGroups = listOf(
    "Dieren" to listOf("🐻", "🐮", "🐷", "🦉", "🐘", "🦊", "🐼", "🐨", "🦁", "🐯", "🐸", "🐵", "🐰", "🐶", "🐱", "🦄"),
    "Gezichten" to listOf("😀", "😎", "🤓", "🥳", "😇", "🤠", "🧐", "😺", "🤖", "👻", "🧙", "🦸"),
    "Overig" to listOf("🚀", "⚽", "🎮", "🎬", "🍿", "🎸", "🌈", "⭐", "🔥", "💎", "🌙", "🍀"),
)

/** Rondje met de gekozen avatar, of de beginletter als er nog geen avatar is. */
@Composable
fun ProfileAvatar(p: Profile?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(p?.tint() ?: Color(0xFF8A6A4A), CircleShape), contentAlignment = Alignment.Center) {
        val glyph = p?.avatar?.ifBlank { null } ?: (p?.name?.take(1)?.uppercase() ?: "L")
        Text(glyph, fontSize = (size.value * 0.46f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ProfileScreen() {
    var editing by remember { mutableStateOf<Profile?>(null) }
    var creating by remember { mutableStateOf(Repo.profiles.isEmpty()) }
    val editorOpen = creating || editing != null
    val canLeave = Repo.activeProfile != null && !editorOpen
    BackHandler(enabled = canLeave) { Repo.profilePicked = true }

    Box(Modifier.fillMaxSize()) {
        if (!editorOpen) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (Repo.profiles.isEmpty()) "Maak je eerste profiel" else "Wie kijkt er?",
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text("Selecteer een profiel om verder te gaan", fontSize = 21.sp, color = Color(0xFFC9CED1), modifier = Modifier.padding(top = 10.dp))
                Row(Modifier.padding(top = 56.dp), horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.Top) {
                    Repo.profiles.forEachIndexed { i, p ->
                        ProfileTile(
                            p = p,
                            label = p.name,
                            primary = i == 0,
                            onLong = { editing = p },
                        ) {
                            Repo.selectProfile(p)
                            Nav.stack.clear()
                            Nav.tab = NavTab.Start
                        }
                    }
                    if (Repo.profiles.size < MAX_PROFILES) {
                        ProfileTile(p = null, label = "Profiel toevoegen", primary = false, onLong = null) { creating = true }
                    }
                }
            }
            if (Repo.profiles.isNotEmpty()) {
                Text(
                    "Houd ingedrukt om het profiel te beheren",
                    fontSize = 19.sp,
                    color = Color(0xFFC9CED1),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp),
                )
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
private fun ProfileTile(p: Profile?, label: String, primary: Boolean, onLong: (() -> Unit)?, onClick: () -> Unit) {
    Column(Modifier.width(180.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FocusSurface(
            onClick = onClick,
            onLongClick = onLong,
            modifier = Modifier.size(140.dp),
            shape = CircleShape,
            container = p?.tint() ?: Color(0x33FFFFFF),
            focusedContainer = p?.tint() ?: Color(0x55FFFFFF),
            focusedScale = 1.12f,
        ) {
            if (p != null) {
                Text(p.avatar.ifBlank { p.name.take(1).uppercase() }, fontSize = 64.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            } else {
                Icon(Icons.Outlined.Add, contentDescription = label, modifier = Modifier.align(Alignment.Center).size(56.dp))
            }
        }
        Text(label, fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 16.dp))
        if (primary) Text("PRIMAIR", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF5C518), modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun ProfileEditor(profile: Profile?, onClose: () -> Unit) {
    BackHandler { onClose() }
    var name by remember { mutableStateOf(profile?.name.orEmpty()) }
    var kids by remember { mutableStateOf(profile?.kids ?: false) }
    var avatar by remember { mutableStateOf(profile?.avatar.orEmpty()) }
    var group by remember { mutableStateOf<String?>(null) }
    val all = remember { AvatarGroups.flatMap { it.second } }
    fun colorFor(a: String): Int = if (a.isBlank()) (profile?.color ?: (Repo.profiles.size % ProfileColors.size)) else all.indexOf(a).coerceAtLeast(0) % ProfileColors.size
    val color = colorFor(avatar)
    val preview = Profile("", name, color, kids, avatar)
    val shown = if (group == null) all else AvatarGroups.firstOrNull { it.first == group }?.second.orEmpty()
    fun save() {
        if (name.isNotBlank()) {
            if (profile == null) Repo.addProfile(name, color, kids, avatar) else Repo.updateProfile(profile, name, color, kids, avatar)
            onClose()
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 56.dp, vertical = 44.dp)
            .background(Color(0x1FFFFFFF), RoundedCornerShape(28.dp))
            .padding(32.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (profile == null) "Profiel maken" else "Profiel bewerken", fontSize = 32.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (profile != null && Repo.profiles.size > 1) {
                    EditorButton("Verwijderen", primary = false, danger = true) {
                        Repo.deleteProfile(profile)
                        onClose()
                    }
                }
                EditorButton("Annuleren", primary = false) { onClose() }
                EditorButton(if (profile == null) "Maken" else "Bewaren", primary = true) { save() }
            }
        }
        Row(Modifier.padding(top = 28.dp).fillMaxWidth()) {
            Column(Modifier.width(330.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ProfileAvatar(preview, 140.dp)
                Text("Profielnaam", fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 14.dp, bottom = 10.dp))
                Field("Profielnaam", name) { name = it.take(20) }
                FocusSurface(
                    onClick = { kids = !kids },
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    container = Color(0x22FFFFFF),
                    focusedContainer = Color.White,
                    focusedContent = Color.Black,
                    focusedScale = 1.02f,
                    showBorder = false,
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Kinderprofiel", fontSize = 20.sp, modifier = Modifier.weight(1f))
                        AndroidSwitch(kids)
                    }
                }
            }
            Box(Modifier.padding(horizontal = 28.dp).width(1.dp).height(300.dp).background(Color(0x33FFFFFF)))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Avatar kiezen", fontSize = 22.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf<String?>(null) .plus(AvatarGroups.map { it.first }).forEach { g ->
                        val on = g == group
                        FocusSurface(
                            onClick = { group = g },
                            shape = RoundedCornerShape(20.dp),
                            container = if (on) Color(0x55FFFFFF) else Color(0x22FFFFFF),
                            focusedContainer = Color.White,
                            focusedContent = Color.Black,
                            focusedScale = 1.05f,
                            showBorder = false,
                        ) {
                            Text(g ?: "Alle", fontSize = 18.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp))
                        }
                    }
                }
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(6),
                    modifier = Modifier.padding(top = 16.dp).height(300.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shown.size) { i ->
                        val a = shown[i]
                        val c = ProfileColors[all.indexOf(a).coerceAtLeast(0) % ProfileColors.size]
                        FocusSurface(
                            onClick = { avatar = a },
                            modifier = Modifier.size(76.dp),
                            shape = CircleShape,
                            container = c,
                            focusedContainer = c,
                            focusedScale = 1.12f,
                        ) {
                            Text(a, fontSize = 36.sp, modifier = Modifier.align(Alignment.Center))
                            if (a == avatar) {
                                Box(Modifier.align(Alignment.BottomEnd).size(22.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Check, contentDescription = "Gekozen", tint = Color.Black, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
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
