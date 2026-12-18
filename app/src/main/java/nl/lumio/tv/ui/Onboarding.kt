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
import androidx.compose.foundation.border
import androidx.tv.material3.LocalContentColor
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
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
    "Film" to listOf("🎬", "🍿", "🎥", "🎭", "🏆", "📺", "🎤", "🎧", "📼", "🎦", "🌟", "🎩"),
    "Helden" to listOf("🦸", "🦹", "🥷", "🧙", "🧛", "🧞", "🧜", "🤠", "👮", "🧝", "🧚", "🤴"),
    "Monsters" to listOf("👻", "🧟", "👽", "🤖", "🦖", "🐉", "💀", "🎃", "🐺", "🦇", "🦈", "👹"),
    "Genres" to listOf("🚀", "😂", "😱", "💘", "🚗", "🌊", "🧸", "🎸", "🔍", "🌴", "🏰", "🎪"),
)

private fun avatarBrush(c: Color) = Brush.linearGradient(
    listOf(androidx.compose.ui.graphics.lerp(c, Color.White, 0.22f), androidx.compose.ui.graphics.lerp(c, Color.Black, 0.38f)),
)

/** Rondje met de gekozen avatar, of de beginletter als er nog geen avatar is. */
@Composable
fun ProfileAvatar(p: Profile?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(avatarBrush(p?.tint() ?: Color(0xFF8A6A4A))),
        contentAlignment = Alignment.Center,
    ) {
        val glyph = p?.avatar?.ifBlank { null } ?: (p?.name?.take(1)?.uppercase() ?: "L")
        Text(glyph, fontSize = (size.value * 0.46f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ProfileScreen() {
    var editing by remember { mutableStateOf<Profile?>(null) }
    var menu by remember { mutableStateOf<Profile?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(Repo.profiles.isEmpty()) }
    val editorOpen = creating || editing != null
    val canLeave = Repo.activeProfile != null && !editorOpen && menu == null
    BackHandler(enabled = canLeave) { Repo.profilePicked = true }
    BackHandler(enabled = menu != null) { menu = null; confirmDelete = false }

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
                            onLong = { menu = p; confirmDelete = false },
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
        val m = menu
        if (m != null && !editorOpen) {
            Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier
                        .width(420.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF1A1D1F))
                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(28.dp))
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProfileAvatar(m, 96.dp)
                    Text(m.name, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    MenuAction("Bewerken", Icons.Outlined.Edit) { editing = m; menu = null }
                    if (Repo.profiles.size < MAX_PROFILES) {
                        MenuAction("Dupliceren", Icons.Outlined.ContentCopy) {
                            Repo.duplicateProfile(m)
                            menu = null
                        }
                    }
                    if (Repo.profiles.size > 1) {
                        MenuAction(if (confirmDelete) "Zeker weten? Druk nogmaals" else "Verwijderen", Icons.Outlined.Delete, danger = true) {
                            if (confirmDelete) {
                                Repo.deleteProfile(m)
                                menu = null
                                confirmDelete = false
                            } else confirmDelete = true
                        }
                    }
                    MenuAction("Sluiten", null) { menu = null; confirmDelete = false }
                }
            }
        }
    }
}

@Composable
private fun MenuAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, danger: Boolean = false, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        container = Color(0x1FFFFFFF),
        focusedContainer = Color.White,
        focusedContent = if (danger) Color(0xFFC62828) else Color.Black,
        focusedScale = 1.03f,
        showBorder = false,
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = if (danger) Color(0xFFFF8A80) else LocalContentColor.current)
            Text(label, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = if (danger) Color(0xFFFF8A80) else Color.Unspecified)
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
    val panel = RoundedCornerShape(32.dp)
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 64.dp, vertical = 40.dp)
            .clip(panel)
            .background(Color(0x99000000))
            .border(1.dp, Color(0x26FFFFFF), panel)
            .padding(horizontal = 44.dp, vertical = 32.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (profile == null) "Profiel maken" else "Profiel bewerken", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text("Kies een avatar en geef je profiel een naam", fontSize = 18.sp, color = Color(0xFFB8C0C4), modifier = Modifier.padding(top = 4.dp))
            }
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
        Box(Modifier.padding(top = 22.dp).fillMaxWidth().height(1.dp).background(Color(0x22FFFFFF)))
        Row(Modifier.padding(top = 26.dp).fillMaxWidth()) {
            Column(Modifier.width(340.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(196.dp).border(3.dp, Color(0x44FFFFFF), CircleShape).padding(9.dp), contentAlignment = Alignment.Center) {
                    ProfileAvatar(preview, 172.dp)
                }
                Text(
                    name.ifBlank { "Jouw naam" },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (name.isBlank()) Color(0xFF8A9499) else Color.White,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 14.dp, bottom = 14.dp),
                )
                Field("Profielnaam", name) { name = it.take(20) }
                FocusSurface(
                    onClick = { kids = !kids },
                    modifier = Modifier.padding(top = 14.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    container = Color(0x22FFFFFF),
                    focusedContainer = Color.White,
                    focusedContent = Color.Black,
                    focusedScale = 1.02f,
                    showBorder = false,
                ) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Kinderprofiel", fontSize = 20.sp, fontWeight = FontWeight.Medium)
                            Text("Voor jonge kijkers", fontSize = 14.sp, color = LocalContentColor.current.copy(alpha = 0.6f))
                        }
                        AndroidSwitch(kids)
                    }
                }
            }
            Box(Modifier.padding(horizontal = 32.dp).width(1.dp).height(380.dp).background(Color(0x22FFFFFF)))
            Column(Modifier.weight(1f)) {
                Text("Kies een avatar", fontSize = 22.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf<String?>(null).plus(AvatarGroups.map { it.first }).forEach { g ->
                        val on = g == group
                        FocusSurface(
                            onClick = { group = g },
                            shape = RoundedCornerShape(20.dp),
                            container = if (on) Color.White else Color(0x22FFFFFF),
                            focusedContainer = Color.White,
                            focusedContent = Color.Black,
                            focusedScale = 1.05f,
                            showBorder = false,
                        ) {
                            Text(
                                g ?: "Alle",
                                fontSize = 18.sp,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                color = if (on) Color.Black else Color.Unspecified,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(6),
                    modifier = Modifier.padding(top = 14.dp).height(340.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shown.size) { i ->
                        val a = shown[i]
                        val c = ProfileColors[all.indexOf(a).coerceAtLeast(0) % ProfileColors.size]
                        FocusSurface(
                            onClick = { avatar = a },
                            modifier = Modifier.size(84.dp),
                            shape = CircleShape,
                            container = Color.Transparent,
                            focusedContainer = Color.Transparent,
                            focusedScale = 1.12f,
                        ) {
                            Box(Modifier.fillMaxSize().clip(CircleShape).background(avatarBrush(c)), contentAlignment = Alignment.Center) {
                                Text(a, fontSize = 40.sp)
                            }
                            if (a == avatar) {
                                Box(Modifier.fillMaxSize().border(4.dp, Color.White, CircleShape))
                                Box(Modifier.align(Alignment.BottomEnd).size(26.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Check, contentDescription = "Gekozen", tint = Color.Black, modifier = Modifier.size(18.dp))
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
