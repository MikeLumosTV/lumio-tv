package nl.lumio.tv.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import nl.lumio.tv.data.PlayItem
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.USER_AGENT
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmtTime(ms: Long): String {
    val s = (ms.coerceAtLeast(0) / 1000).toInt()
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
}

private data class TrackOpt(val label: String, val groupIndex: Int = -1, val trackIndex: Int = -1, val selected: Boolean = false)

private fun trackOptions(exo: ExoPlayer, type: Int): List<TrackOpt> {
    val out = mutableListOf<TrackOpt>()
    val groups = exo.currentTracks.groups
    if (type == C.TRACK_TYPE_TEXT) {
        out += TrackOpt("Uit", selected = exo.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) || groups.none { it.type == type && it.isSelected })
    }
    groups.forEachIndexed { gi, g ->
        if (g.type != type) return@forEachIndexed
        for (ti in 0 until g.length) {
            val f = g.getTrackFormat(ti)
            val lang = f.language?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale("nl")) }?.ifBlank { null }
            val label = f.label ?: lang ?: "Spoor ${out.size + 1}"
            out += TrackOpt(label, groupIndex = gi, trackIndex = ti, selected = g.isTrackSelected(ti) && !exo.trackSelectionParameters.disabledTrackTypes.contains(type))
        }
    }
    return out
}

private fun applyTrack(exo: ExoPlayer, type: Int, opt: TrackOpt) {
    val b = exo.trackSelectionParameters.buildUpon()
    if (opt.groupIndex < 0) {
        b.setTrackTypeDisabled(type, true)
    } else {
        val g = exo.currentTracks.groups[opt.groupIndex]
        b.setTrackTypeDisabled(type, false)
        b.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, opt.trackIndex))
    }
    exo.trackSelectionParameters = b.build()
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(item: PlayItem) {
    val ctx = LocalContext.current
    var url by remember { mutableStateOf(item.url) }
    var error by remember { mutableStateOf<String?>(null) }
    var triedTs by remember { mutableStateOf(false) }

    val exo = remember {
        val dataSource = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
        // Cloud-bronnen (WebDAV) bewaren de inlog in het adres; haal die eruit en stuur hem als kop mee.
        android.net.Uri.parse(item.url).userInfo?.takeIf { it.isNotBlank() }?.let { ui ->
            dataSource.setDefaultRequestProperties(
                mapOf("Authorization" to "Basic " + android.util.Base64.encodeToString(ui.toByteArray(), android.util.Base64.NO_WRAP)),
            )
        }
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .build()
    }

    LaunchedEffect(url) {
        error = null
        val parsed = android.net.Uri.parse(url)
        val clean = if (parsed.userInfo != null) parsed.buildUpon().encodedAuthority(parsed.host + (if (parsed.port != -1) ":" + parsed.port else "")).build() else parsed
        exo.setMediaItem(MediaItem.fromUri(clean), if (item.isLive) 0L else item.startMs)
        exo.prepare()
        exo.playWhenReady = true
    }

    LaunchedEffect(item.key) {
        if (item.isLive) Repo.addRecentChannel(item.key.removePrefix("live:"))
    }

    LaunchedEffect(exo) {
        while (true) {
            delay(10_000)
            if (exo.isPlaying) Repo.saveProgress(item, exo.currentPosition, exo.duration)
        }
    }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                // Sommige servers leveren live alleen als .ts: probeer dat één keer.
                if (item.isLive && url.endsWith(".m3u8") && !triedTs) {
                    triedTs = true
                    url = url.removeSuffix(".m3u8") + ".ts"
                } else {
                    error = "Afspelen mislukt (${e.errorCodeName})"
                }
            }
        }
        exo.addListener(listener)
        onDispose {
            exo.removeListener(listener)
            Repo.saveProgress(item, exo.currentPosition, exo.duration)
            exo.release()
        }
    }

    // ---- bediening --------------------------------------------------------------------------
    var stamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var visible by remember { mutableStateOf(true) }
    var menu by remember { mutableStateOf<String?>(null) } // "subs", "audio", "info"
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(true) }
    var chips by remember { mutableStateOf<List<String>>(emptyList()) }
    var rootFocused by remember { mutableStateOf(false) }
    val rootFocus = remember { FocusRequester() }
    val clockFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    fun poke() {
        stamp = System.currentTimeMillis()
        visible = true
    }

    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    LaunchedEffect(stamp, playing, menu) {
        if (playing && menu == null) {
            delay(4000)
            visible = false
            runCatching { rootFocus.requestFocus() }
        }
    }
    LaunchedEffect(exo) {
        while (true) {
            pos = exo.currentPosition
            dur = if (exo.duration == C.TIME_UNSET) 0L else exo.duration
            playing = exo.playWhenReady
            val list = mutableListOf<String>()
            val v = exo.videoFormat
            if (v != null) {
                if (v.height > 0) list += "${v.height}p"
                val t = v.colorInfo?.colorTransfer
                list += when (t) {
                    C.COLOR_TRANSFER_ST2084 -> "HDR10"
                    C.COLOR_TRANSFER_HLG -> "HLG"
                    else -> "SDR"
                }
                if (v.frameRate > 0f) list += "${Math.round(v.frameRate)} fps"
            }
            val a = exo.audioFormat
            if (a != null && a.channelCount > 0) {
                list += when (a.channelCount) {
                    1 -> "1.0"
                    2 -> "2.0"
                    6 -> "5.1"
                    8 -> "7.1"
                    else -> "${a.channelCount} kan."
                }
            }
            chips = list
            delay(500)
        }
    }

    BackHandler(enabled = menu != null) { menu = null }

    fun toggle() {
        exo.playWhenReady = !exo.playWhenReady
        poke()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onFocusChanged { rootFocused = it.isFocused }
            .focusRequester(rootFocus)
            .focusable()
            .onKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (ev.key) {
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> { toggle(); true }
                    Key.MediaFastForward -> { if (!item.isLive) exo.seekTo(exo.currentPosition + 30_000); poke(); true }
                    Key.MediaRewind -> { if (!item.isLive) exo.seekTo((exo.currentPosition - 30_000).coerceAtLeast(0)); poke(); true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> if (rootFocused) { toggle(); true } else false
                    Key.DirectionLeft -> if (rootFocused) { if (!item.isLive) exo.seekTo((exo.currentPosition - 10_000).coerceAtLeast(0)); poke(); true } else false
                    Key.DirectionRight -> if (rootFocused) { if (!item.isLive) exo.seekTo(exo.currentPosition + 10_000); poke(); true } else false
                    Key.DirectionUp, Key.DirectionDown -> { poke(); false }
                    else -> false
                }
            },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                PlayerView(context).apply {
                    player = exo
                    useController = false
                    keepScreenOn = true
                    isFocusable = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
        )

        if (visible || menu != null) {
            // Zachte verlopen boven en onder, zodat tekst leesbaar blijft op elk beeld.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0f to Color(0x99000000), 0.22f to Color.Transparent, 0.55f to Color.Transparent, 1f to Color(0xF2000000))),
            )
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = 64.dp, end = 64.dp, top = 40.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, fontSize = 34.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (item.subtitle.isNotBlank()) {
                        Text(item.subtitle, fontSize = 20.sp, color = Color(0xFFD0D0D0), modifier = Modifier.padding(top = 2.dp))
                    }
                }
                Text(clockFmt.format(Date()), fontSize = 28.sp, fontWeight = FontWeight.Medium)
            }

            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 64.dp, end = 64.dp, bottom = 48.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.isLive) {
                        Text(
                            "LIVE",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.background(Color(0xFFE53935), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 3.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                    }
                    chips.forEach { c ->
                        Text(
                            c,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .background(Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.background(Color(0x40000000), RoundedCornerShape(28.dp)).padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerIcon(Icons.Outlined.Subtitles, "Ondertitels") { menu = "subs"; poke() }
                        PlayerIcon(Icons.Outlined.GraphicEq, "Audio") { menu = "audio"; poke() }
                        PlayerIcon(Icons.Outlined.MoreHoriz, "Info") { menu = "info"; poke() }
                    }
                }
                if (!item.isLive) {
                    val f = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
                    Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtTime(pos), fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(84.dp))
                        Box(
                            Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x40FFFFFF)),
                        ) {
                            Box(Modifier.fillMaxWidth(f).fillMaxSize().background(Color.White))
                        }
                        Text("-" + fmtTime((dur - pos).coerceAtLeast(0)), fontSize = 20.sp, color = Color(0xFFD0D0D0), textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(96.dp))
                    }
                }
            }
            if (!playing && menu == null) {
                Box(
                    Modifier.align(Alignment.Center).size(96.dp).background(Color(0x66000000), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Pause, contentDescription = "Gepauzeerd", modifier = Modifier.size(52.dp))
                }
            }
        }

        if (menu != null) {
            val type = if (menu == "subs") C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO
            Box(Modifier.fillMaxSize().background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
                // Zelfde stijl als de instellingenpagina's: blauwpaars paneel met een zachte kaart en afgeronde rijen.
                Column(
                    Modifier
                        .width(600.dp)
                        .background(Color(0xFF585B7C), RoundedCornerShape(32.dp))
                        .padding(22.dp),
                ) {
                    val title = when (menu) {
                        "subs" -> "Ondertitels"
                        "audio" -> "Audio"
                        else -> "Info"
                    }
                    Text(title, fontSize = 30.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 10.dp, bottom = 14.dp))
                    if (menu == "info") {
                        val lines = buildList {
                            add(item.title)
                            if (item.subtitle.isNotBlank()) add(item.subtitle)
                            if (chips.isNotEmpty()) add(chips.joinToString(" · "))
                            add(if (item.isLive) "Live" else "Duur ${fmtTime(dur)}")
                        }
                        lines.forEach { Text(it, fontSize = 20.sp, color = Color(0xFFE3E5EE), modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)) }
                        val focus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { focus.requestFocus() }
                        MenuRow("Sluiten", false, Modifier.focusRequester(focus)) { menu = null }
                    } else {
                        val opts = remember(menu) { trackOptions(exo, type) }
                        val focus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                        if (opts.isEmpty() || (opts.size == 1 && type == C.TRACK_TYPE_TEXT)) {
                            Text("Geen sporen beschikbaar", fontSize = 20.sp, color = Color(0xFFD0D3E0), modifier = Modifier.padding(10.dp))
                            MenuRow("Sluiten", false, Modifier.focusRequester(focus)) { menu = null }
                        } else {
                            LazyColumn(
                                Modifier.height((opts.size.coerceAtMost(5) * 66 + 20).dp).background(Color(0x14FFFFFF), RoundedCornerShape(28.dp)),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(opts.size) { i ->
                                    val o = opts[i]
                                    MenuRow(o.label, o.selected, if (i == 0) Modifier.focusRequester(focus) else Modifier) {
                                        applyTrack(exo, type, o)
                                        menu = null
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (error != null) {
            Text(
                error.orEmpty(),
                fontSize = 22.sp,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xCC000000))
                    .padding(24.dp),
            )
        }
    }
}

@Composable
private fun PlayerIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 3.dp).size(46.dp),
        shape = CircleShape,
        container = Color.Transparent,
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.1f,
        showBorder = false,
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.align(Alignment.Center).size(26.dp))
    }
}

@Composable
private fun MenuRow(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(62.dp),
        shape = RoundedCornerShape(18.dp),
        container = Color.Transparent,
        focusedContainer = Color.White,
        focusedContent = Color.Black,
        focusedScale = 1.0f,
        showBorder = false,
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 22.sp, modifier = Modifier.weight(1f))
            if (selected) Text("✓", fontSize = 22.sp)
        }
    }
}
