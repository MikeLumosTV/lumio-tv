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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Login
import androidx.compose.foundation.layout.RowScope
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import nl.lumio.tv.data.WatchItem

val ProfileColors = listOf(
    Color(0xFFE5484D), Color(0xFFF76B15), Color(0xFFE5A400), Color(0xFF30A46C),
    Color(0xFF0091FF), Color(0xFF8E4EC6), Color(0xFFE93D82), Color(0xFF7C8A93),
)

fun Profile.tint(): Color = ProfileColors[color.coerceIn(0, ProfileColors.lastIndex)]

private const val MAX_PROFILES = 5

// ---- Welkomstpagina ---------------------------------------------------------------------------

/** Wand met bewegende posters; doet niets zolang er geen posters zijn. */
@Composable
fun PosterWall(posters: List<String>, modifier: Modifier = Modifier, tilt: Float = -12f, zoom: Float = 1.5f, cols: Int = 8, corner: Int = 10, fade: Boolean = false) {
    if (posters.size < 12) return
    Box(modifier.fillMaxSize().clipToBounds()) {
        Row(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = tilt
                    scaleX = zoom
                    scaleY = zoom
                },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            repeat(cols) { col -> WallColumn(posters, col, Modifier.weight(1f).padding(top = if (col % 2 == 1 && fade) 30.dp else 0.dp), corner) }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    if (fade) Brush.verticalGradient(0f to Color(0x1A000000), 0.45f to Color(0x4D000000), 0.7f to Color(0xE617141A), 1f to Color(0xFF17141A))
                    else Brush.verticalGradient(0f to Color(0xA6000000), 0.5f to Color(0x80000000), 1f to Color(0xE6000000)),
                ),
        )
    }
}

@Composable
private fun WallColumn(posters: List<String>, col: Int, modifier: Modifier, corner: Int = 10) {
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
                    .clip(RoundedCornerShape(corner.dp)),
            )
        }
    }
}

@Composable
fun WelcomeScreen() {
    LaunchedEffect(Unit) { Repo.loadWall() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Color(0xFF17141A))) {
        PosterWall(Repo.wallPosters, tilt = 0f, zoom = 1.04f, cols = 6, corner = 16, fade = true)
        // Zachte gloed onderin: oranje rechts van het midden, blauw helemaal rechts.
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 230.dp).size(340.dp, 240.dp).background(Brush.radialGradient(listOf(Color(0x8CE16E28), Color.Transparent))))
        Box(Modifier.align(Alignment.BottomEnd).size(320.dp, 260.dp).background(Brush.radialGradient(listOf(Color(0x734664D2), Color.Transparent))))
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Welkom bij Lumio", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(
                "Een nieuwe manier om je eigen\nplaylists te bekijken.",
                fontSize = 18.sp,
                color = Color(0xFFE3E9E3),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(28.dp))
            FocusSurface(
                onClick = { Nav.addingPlaylist = true },
                modifier = Modifier.width(331.dp).focusRequester(focus),
                shape = RoundedCornerShape(30.dp),
                container = Color.White,
                focusedContainer = Color.White,
                focusedContent = Color.Black,
                focusedScale = 1.05f,
            ) {
                Text("Playlist toevoegen", color = Color.Black, fontSize = 19.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp))
            }
        }
        Text(
            "Posters en gegevens komen van TMDB. Deze app wordt niet gesteund of gecertificeerd door TMDB.",
            fontSize = 11.sp,
            color = MutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp, start = 64.dp, end = 64.dp),
        )
    }
}

// ---- Profielen --------------------------------------------------------------------------------

/** Avatars om uit te kiezen, per groep. De kleur volgt de plek in de lijst. */
private val AvatarGroups = listOf(
    "Figuren" to (1..18).map { "img:avatar_%02d".format(it) },
    "Film" to listOf("🎬", "🍿", "🎥", "🎭", "🏆", "📺", "🎤", "🎧", "📼", "🎦", "🌟", "🎩"),
    "Helden" to listOf("🦸", "🦹", "🥷", "🧙", "🧛", "🧞", "🧜", "🤠", "👮", "🧝", "🧚", "🤴"),
    "Monsters" to listOf("👻", "🧟", "👽", "🤖", "🦖", "🐉", "💀", "🎃", "🐺", "🦇", "🦈", "👹"),
    "Genres" to listOf("🚀", "😂", "😱", "💘", "🚗", "🌊", "🧸", "🎸", "🔍", "🌴", "🏰", "🎪"),
)

private fun avatarBrush(c: Color) = Brush.linearGradient(
    listOf(androidx.compose.ui.graphics.lerp(c, Color.White, 0.22f), androidx.compose.ui.graphics.lerp(c, Color.Black, 0.38f)),
)

/** De afbeelding bij een avatar als die "img:naam" is (een 3D-figuur uit res/drawable), anders null (dan is het een emoji of letter). */
@Composable
fun avatarPainter(a: String?): androidx.compose.ui.graphics.painter.Painter? {
    if (a == null || !a.startsWith("img:")) return null
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val id = remember(a) { ctx.resources.getIdentifier(a.removePrefix("img:"), "drawable", ctx.packageName) }
    return if (id != 0) androidx.compose.ui.res.painterResource(id) else null
}

/** Rondje met de gekozen avatar, of de beginletter als er nog geen avatar is. */
@Composable
fun ProfileAvatar(p: Profile?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val img = avatarPainter(p?.avatar)
    if (img != null) {
        androidx.compose.foundation.Image(img, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = modifier.size(size).clip(CircleShape))
        return
    }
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
    var focusedP by remember { mutableStateOf<Profile?>(Repo.profiles.firstOrNull()) }
    var creating by remember { mutableStateOf(Repo.profiles.isEmpty()) }
    val editorOpen = creating || editing != null
    val canLeave = Repo.activeProfile != null && !editorOpen && menu == null
    BackHandler(enabled = canLeave) { Repo.profilePicked = true }
    BackHandler(enabled = menu != null) { menu = null; confirmDelete = false }

    Box(Modifier.fillMaxSize()) {
        androidx.compose.animation.AnimatedContent(
            targetState = editorOpen,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val spec = androidx.compose.animation.core.tween<Float>(520, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                val slide = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(520, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                val t = if (targetState) {
                    (androidx.compose.animation.slideInHorizontally(slide) { it / 3 } + androidx.compose.animation.fadeIn(spec) + androidx.compose.animation.scaleIn(spec, initialScale = 0.94f))
                        .togetherWith(androidx.compose.animation.slideOutHorizontally(slide) { -it / 4 } + androidx.compose.animation.fadeOut(spec) + androidx.compose.animation.scaleOut(spec, targetScale = 1.04f))
                } else {
                    (androidx.compose.animation.slideInHorizontally(slide) { -it / 4 } + androidx.compose.animation.fadeIn(spec) + androidx.compose.animation.scaleIn(spec, initialScale = 1.04f))
                        .togetherWith(androidx.compose.animation.slideOutHorizontally(slide) { it / 3 } + androidx.compose.animation.fadeOut(spec) + androidx.compose.animation.scaleOut(spec, targetScale = 0.94f))
                }
                t.using(androidx.compose.animation.SizeTransform(clip = false))
            },
            label = "profielpagina",
        ) { open ->
        Box(Modifier.fillMaxSize()) {
        if (!open) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.SolidColor(Color(0xFF585B7C))))
            // Achtergrond: wat het gekozen profiel als laatste keek.
            val watching = remember(focusedP) { focusedP?.let { Repo.watchingFor(it) }.orEmpty() }
            // Geen Verder kijken? Dan tonen we de nieuwste en populairste films en series als alternatief.
            var newest by remember { mutableStateOf<List<WatchItem>>(emptyList()) }
            LaunchedEffect(Unit) { newest = Repo.newestFor() }
            val fallback = watching.isEmpty()
            val items = if (fallback) newest else watching
            var idx by remember { mutableStateOf(0) }
            // Alles uit Verder kijken van het gekozen profiel, om de 10 seconden de volgende titel.
            LaunchedEffect(focusedP?.id, items.size) {
                idx = 0
                if (items.size > 1) while (true) {
                    kotlinx.coroutines.delay(10_000)
                    idx = (idx + 1) % items.size
                }
            }
            val last = items.getOrNull(idx)
            androidx.compose.animation.Crossfade(targetState = last?.let { Repo.backdropFor(it) }, animationSpec = androidx.compose.animation.core.tween(700), label = "profielachtergrond") { img ->
                if (img != null) {
                    AsyncImage(model = img, contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
                }
            }
            if (last != null) {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(0f to Color(0xEB3C4064), 0.55f to Color(0x663C4064), 0.85f to Color.Transparent),
                    ),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0f to Color(0x66585B7C), 0.3f to Color.Transparent, 0.6f to Color(0x66585B7C), 1f to Color(0xF2585B7C)),
                    ),
                )
            }
            Text(
                if (Repo.profiles.isEmpty()) "Maak je eerste profiel" else "Wie kijkt er?",
                fontSize = 34.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 72.dp, top = 80.dp),
            )
            if (last != null && focusedP != null) {
                Box(Modifier.align(Alignment.TopStart).padding(start = 72.dp, top = 205.dp).width(600.dp)) {
                    androidx.compose.animation.Crossfade(targetState = last, animationSpec = androidx.compose.animation.core.tween(500), label = "profieltitel") { l ->
                        Column {
                            Text(if (fallback) "Nieuw om te kijken:" else "${focusedP!!.name} kijkt nu verder:", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xFFE8C97A))
                            Text(l.title, fontSize = 44.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                            val m = Repo.metaFor(l)
                            val infoLine = listOfNotNull(
                                l.subtitle.ifBlank { null },
                                m?.year,
                                m?.genres?.take(2)?.joinToString(", ")?.ifBlank { null },
                                m?.runtime?.takeIf { it > 0 }?.let { "${it / 60} u ${it % 60} m" },
                                m?.rating?.takeIf { it > 0 }?.let { "⭐ " + String.format(java.util.Locale("nl", "NL"), "%.1f", it) },
                            ).joinToString(" · ")
                            if (infoLine.isNotBlank()) Text(infoLine, fontSize = 17.sp, color = Color(0xFFD4D8E6), maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                            val ov = m?.overview.orEmpty()
                            if (ov.isNotBlank()) Text(ov, fontSize = 17.sp, lineHeight = 25.sp, color = Color(0xFFE0E3EE), maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp))
                            if (l.durationMs > 1 && l.positionMs > 0) {
                                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.width(200.dp).height(6.dp).background(Color(0x4DFFFFFF), RoundedCornerShape(3.dp))) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth((l.positionMs.toFloat() / l.durationMs).coerceIn(0f, 1f)).background(Color.White, RoundedCornerShape(3.dp)))
                                    }
                                    Text("nog ${((l.durationMs - l.positionMs) / 60000).coerceAtLeast(1)} min", fontSize = 15.sp, color = Color(0xFFD4D8E6))
                                }
                            } else if (!fallback) Text("Volgende aflevering", fontSize = 15.sp, color = Color(0xFFD4D8E6), modifier = Modifier.padding(top = 14.dp))
                            if (items.size > 1) {
                                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items.indices.forEach { i ->
                                        Box(Modifier.size(if (i == idx) 20.dp else 8.dp, 8.dp).background(if (i == idx) Color.White else Color(0x66FFFFFF), RoundedCornerShape(4.dp)))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.align(Alignment.BottomStart).padding(start = 64.dp, bottom = 72.dp),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Repo.profiles.forEach { p ->
                    ProfileTile(
                        p = p,
                        label = p.name,
                        auto = Repo.autoProfileId == p.id,
                        onFocus = { focusedP = p },
                        onLong = { menu = p; confirmDelete = false },
                    ) {
                        Repo.selectProfile(p)
                        Nav.stack.clear()
                        Nav.tab = NavTab.Start
                    }
                }
                if (Repo.profiles.size < MAX_PROFILES) {
                    ProfileTile(p = null, label = "Profiel toevoegen", auto = false, onFocus = {}, onLong = null) { creating = true }
                }
            }
            if (Repo.profiles.isNotEmpty()) {
                Text(
                    "Houd ingedrukt om het profiel te beheren",
                    fontSize = 15.sp,
                    color = Color(0x99C9CED1),
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 72.dp, bottom = 28.dp),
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
        val m = menu
        if (m != null && !editorOpen) {
            val idx = Repo.profiles.indexOfFirst { it.id == m.id }.coerceAtLeast(0)
            val first = remember { FocusRequester() }
            LaunchedEffect(m.id) { runCatching { first.requestFocus() } }
            // Dropdown boven het gekozen profiel.
            Box(Modifier.fillMaxSize().background(Color(0x55000000)))
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = (64 + idx * 124).dp, bottom = 196.dp)
                    .width(320.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF3C4064))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val isAuto = Repo.autoProfileId == m.id
                MenuAction(
                    "Automatisch inloggen",
                    if (isAuto) Icons.Outlined.Check else Icons.Outlined.Login,
                    value = if (isAuto) "Aan" else "Uit",
                    modifier = Modifier.focusRequester(first),
                ) { Repo.setAutoProfile(m, !isAuto) }
                MenuAction("Bewerken", Icons.Outlined.Edit) { editing = m; menu = null }
                if (Repo.profiles.size > 1) {
                    MenuAction(if (confirmDelete) "Zeker weten? Druk nogmaals" else "Verwijderen", Icons.Outlined.Delete, danger = true) {
                        if (confirmDelete) {
                            Repo.deleteProfile(m)
                            menu = null
                            confirmDelete = false
                        } else confirmDelete = true
                    }
                }
            }
        }
    }
}

@Composable
internal fun MenuAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, danger: Boolean = false, value: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        container = Color.Transparent,
        focusedContainer = Color.White,
        focusedContent = if (danger) Color(0xFFC62828) else Color.Black,
        focusedScale = 1.03f,
        showBorder = false,
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = if (danger) Color(0xFFFF8A80) else LocalContentColor.current)
            Text(label, fontSize = 19.sp, fontWeight = FontWeight.Medium, color = if (danger) Color(0xFFFF8A80) else Color.Unspecified, modifier = Modifier.weight(1f, fill = value == null))
            if (value != null) Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = LocalContentColor.current.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun ProfileTile(p: Profile?, label: String, auto: Boolean, onFocus: () -> Unit, onLong: (() -> Unit)?, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val size = if (p == null) 64.dp else 84.dp
    Column(Modifier.width(124.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(100.dp), contentAlignment = Alignment.Center) {
            FocusSurface(
                onClick = onClick,
                modifier = Modifier.size(size).holdToMenu(onLong, onClick).onFocusChanged { focused = it.hasFocus; if (it.hasFocus) onFocus() },
                shape = CircleShape,
                container = if (p == null) Color(0x59000000) else Color.Transparent,
                focusedContainer = if (p == null) Color(0x80000000) else Color.Transparent,
                focusedScale = 1.14f,
                showBorder = false,
            ) {
                if (p != null) {
                    val tileImg = avatarPainter(p.avatar)
                    if (tileImg != null) {
                        androidx.compose.foundation.Image(tileImg, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                    } else Box(
                        Modifier.fillMaxSize().clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFE8DEF8), Color(0xFFCFC2EA)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        val g = p.avatar.ifBlank { null } ?: p.name.take(1).uppercase()
                        Text(g, fontSize = (size.value * 0.46f).sp, fontWeight = FontWeight.Bold, color = Color(0xFF4A3A6A))
                    }
                    if (focused) Box(Modifier.fillMaxSize().border(3.dp, Color.White, CircleShape))
                } else {
                    Icon(Icons.Outlined.Add, contentDescription = label, modifier = Modifier.align(Alignment.Center).size(30.dp))
                }
            }
        }
        if (p != null) {
            Text(label, fontSize = 16.sp, fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium, color = if (focused) Color.White else Color(0xFFD0D3E0), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            if (auto) Text("Automatisch", fontSize = 12.sp, color = Color(0xFFE8C97A), maxLines = 1)
        }
    }
}

@Composable
private fun ProfileEditor(profile: Profile?, onClose: () -> Unit) {
    var picker by remember { mutableStateOf(false) }
    BackHandler { if (picker) picker = false else onClose() }
    var name by remember { mutableStateOf(profile?.name.orEmpty()) }
    val kids = profile?.kids ?: false // kinderprofielen bestaan voorlopig niet meer in het scherm
    var avatar by remember { mutableStateOf(profile?.avatar ?: AvatarGroups.first().second.first()) }
    var group by remember { mutableStateOf<String?>(null) }
    var missing by remember { mutableStateOf(false) }
    val all = remember { AvatarGroups.flatMap { it.second } }
    fun colorFor(a: String): Int = if (a.isBlank()) (profile?.color ?: (Repo.profiles.size % ProfileColors.size)) else all.indexOf(a).coerceAtLeast(0) % ProfileColors.size
    val color = colorFor(avatar)
    val preview = Profile("", name, color, kids, avatar)
    val shown = if (group == null) all else AvatarGroups.firstOrNull { it.first == group }?.second.orEmpty()
    var saved by remember { mutableStateOf(false) }
    fun save() {
        if (saved) return
        if (name.isBlank()) { missing = true; return }
        saved = true
        if (profile == null) Repo.addProfile(name, color, kids, avatar) else Repo.updateProfile(profile, name, color, kids, avatar)
        onClose()
    }
    if (picker) {
        Column(Modifier.fillMaxSize().padding(horizontal = 120.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Kies een avatar", fontSize = 34.sp, fontWeight = FontWeight.Light)
            Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        Text(g ?: "Alle", fontSize = 18.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) Color.Black else Color.Unspecified, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    }
                }
            }
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(6),
                modifier = Modifier.padding(top = 18.dp).fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(10.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(shown.size) { i ->
                    val a = shown[i]
                    val c = ProfileColors[all.indexOf(a).coerceAtLeast(0) % ProfileColors.size]
                    FocusSurface(
                        onClick = { avatar = a; picker = false },
                        modifier = Modifier.size(88.dp),
                        shape = CircleShape,
                        container = Color.Transparent,
                        focusedContainer = Color.Transparent,
                        focusedScale = 1.12f,
                    ) {
                        val gridImg = avatarPainter(a)
                        if (gridImg != null) {
                            androidx.compose.foundation.Image(gridImg, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                        } else Box(Modifier.fillMaxSize().clip(CircleShape).background(avatarBrush(c)), contentAlignment = Alignment.Center) {
                            Text(a, fontSize = 42.sp)
                        }
                        if (a == avatar) Box(Modifier.fillMaxSize().border(4.dp, Color.White, CircleShape))
                    }
                }
            }
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        // Zelfde sfeer als "Wie kijkt er?": zachte kleurovergang met een warme gloed rechts.
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2A3150), Color(0xFF4A3B5C), Color(0xFF7A4A5C)))))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0x73FFC48C), Color.Transparent), center = androidx.compose.ui.geometry.Offset(1000f, 330f), radius = 560f)))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF03C4064), 0.55f to Color(0x803C4064), 0.9f to Color.Transparent)))
        Text(
            if (profile == null) "Nieuw profiel" else "Profiel bewerken",
            fontSize = 34.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 72.dp, top = 70.dp),
        )
        // Grote voorbeeldfiguur rechts.
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val pop by androidx.compose.animation.core.animateFloatAsState(
            if (entered) 1f else 0.3f,
            androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 120f),
            label = "avatarpop",
        )
        Box(Modifier.align(Alignment.TopEnd).padding(end = 110.dp, top = 140.dp).graphicsLayer { scaleX = pop; scaleY = pop; alpha = pop.coerceIn(0f, 1f) }) {
            ProfileAvatar(preview, 300.dp, Modifier.shadow(24.dp, CircleShape))
        }
        Column(Modifier.align(Alignment.TopStart).padding(start = 72.dp, top = 160.dp).width(640.dp)) {
            Box(Modifier.width(420.dp)) {
                PillField("", "Typ een naam, bijv. Lisa", name) { name = it.take(20); missing = false }
            }
            if (missing) Text("Geef het profiel eerst een naam.", fontSize = 16.sp, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 4.dp))
            Text("of kies snel:", fontSize = 15.sp, color = Color(0xFFD4D8E6), modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Ik", "Partner", "Kinderen", "Gast", "Oma", "Opa").forEach { n ->
                    FocusSurface(
                        onClick = { name = n; missing = false },
                        shape = RoundedCornerShape(22.dp),
                        container = if (name == n) Color(0x59FFFFFF) else Color(0x29FFFFFF),
                        focusedContainer = Color.White,
                        focusedContent = Color.Black,
                        focusedScale = 1.08f,
                        showBorder = false,
                    ) {
                        Text(n, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                    }
                }
            }
            Text("Kies een figuur", fontSize = 15.sp, color = Color(0xFFD4D8E6), modifier = Modifier.padding(top = 26.dp))
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(AvatarGroups.first().second) { a ->
                    val on = a == avatar
                    FocusSurface(
                        onClick = { avatar = a },
                        modifier = Modifier.size(84.dp),
                        shape = CircleShape,
                        container = Color.Transparent,
                        focusedContainer = Color.Transparent,
                        focusedScale = 1.12f,
                        showBorder = false,
                    ) {
                        val img = avatarPainter(a)
                        if (img != null) androidx.compose.foundation.Image(img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape).graphicsLayer { alpha = if (on) 1f else 0.8f })
                        if (on) Box(Modifier.fillMaxSize().border(4.dp, Color.White, CircleShape))
                    }
                }
                item {
                    FocusSurface(
                        onClick = { picker = true },
                        modifier = Modifier.size(84.dp),
                        shape = CircleShape,
                        container = Color(0x59000000),
                        focusedContainer = Color(0x99000000),
                        focusedScale = 1.12f,
                        showBorder = false,
                    ) {
                        Text("Meer", fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.align(Alignment.Center))
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.BottomStart).padding(start = 72.dp, bottom = 44.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            FocusSurface(
                onClick = { save() },
                modifier = Modifier.width(220.dp),
                shape = RoundedCornerShape(26.dp),
                container = Color.White,
                focusedContainer = Color.White,
                focusedContent = Color.Black,
                focusedScale = 1.06f,
                showBorder = true,
            ) {
                Text("Opslaan", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2B2F4A), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp))
            }
            FocusSurface(
                onClick = { onClose() },
                shape = RoundedCornerShape(26.dp),
                container = Color.Transparent,
                focusedContainer = Color(0x40FFFFFF),
                focusedScale = 1.05f,
                showBorder = false,
            ) {
                Text("Annuleren", fontSize = 18.sp, color = Color(0xFFD4D8E6), modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp))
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
