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
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.unit.coerceIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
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
import kotlinx.coroutines.sync.withLock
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

/** Haalt stilstaande beelden uit de film voor het voorbeeldwolkje bij het spoelen. Werkt alleen als de bron dat toelaat; anders blijft het bij de tijd. */
private class ThumbLoader(url: String) {
    private val cache = android.util.LruCache<Long, android.graphics.Bitmap>(60)
    private val mutex = kotlinx.coroutines.sync.Mutex()
    private var retriever: android.media.MediaMetadataRetriever? = null
    private var failed = false
    private val clean: String
    private val headers = HashMap<String, String>()

    init {
        val parsed = android.net.Uri.parse(url)
        parsed.userInfo?.takeIf { it.isNotBlank() }?.let {
            headers["Authorization"] = "Basic " + android.util.Base64.encodeToString(it.toByteArray(), android.util.Base64.NO_WRAP)
        }
        headers["User-Agent"] = USER_AGENT
        clean = if (parsed.userInfo != null) parsed.buildUpon().encodedAuthority(parsed.host + (if (parsed.port != -1) ":" + parsed.port else "")).build().toString() else url
    }

    fun cached(ms: Long): android.graphics.Bitmap? = cache.get(ms / 10_000)

    suspend fun load(ms: Long): android.graphics.Bitmap? {
        cached(ms)?.let { return it }
        if (failed) return null
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                cached(ms)?.let { return@withLock it }
                runCatching {
                    val r = retriever ?: android.media.MediaMetadataRetriever().also { it.setDataSource(clean, headers); retriever = it }
                    val raw = r.getFrameAtTime((ms / 10_000) * 10_000 * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    raw?.let {
                        val w = 320
                        val h = (it.height * (w.toFloat() / it.width)).toInt().coerceAtLeast(1)
                        val b = android.graphics.Bitmap.createScaledBitmap(it, w, h, true)
                        if (b !== it) it.recycle()
                        cache.put(ms / 10_000, b)
                        b
                    }
                }.getOrElse { failed = true; null }
            }
        }
    }

    fun release() {
        runCatching { retriever?.release() }
        retriever = null
    }
}

/** Leeftijdsvakje voor het label: een getal (6, 12, 16, 18) of AL. Null als de leeftijd onbekend is. */
private fun ageBadge(m: nl.lumio.tv.data.Meta?): String? {
    val raw = (m?.cert?.takeIf { it != "-" && it.isNotBlank() } ?: m?.rated?.takeIf { it != "-" && it.isNotBlank() }) ?: return null
    raw.toIntOrNull()?.let { return it.toString() }
    return when (raw.uppercase()) {
        "TV-MA", "R", "NC-17" -> "18"
        "TV-14" -> "14"
        "PG-13" -> "12"
        "PG", "TV-PG" -> "6"
        "G", "TV-G", "AL", "TV-Y", "TV-Y7" -> "AL"
        else -> null
    }
}

/** Waar de titel over gaat. Echte kijkwijzer-pictogrammen zitten niet in de gegevens, dus we leiden het af uit de genres. */
private fun contentTags(m: nl.lumio.tv.data.Meta?): List<String> {
    val g = m?.genres.orEmpty().map { it.lowercase() }
    val out = mutableListOf<String>()
    fun has(vararg k: String) = g.any { x -> k.any { x.contains(it) } }
    if (has("misdaad", "crime")) out += "Misdaad"
    if (has("horror")) out += "Angst"
    if (has("oorlog", "war", "actie", "action")) out += "Geweld"
    if (has("thriller", "mysterie", "mystery")) out += "Spanning"
    if (has("romantiek", "romance")) out += "Romantiek"
    if (out.isEmpty()) out += m?.genres.orEmpty().take(2)
    return out.take(3)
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
    var buffering by remember { mutableStateOf(true) }
    var chips by remember { mutableStateOf<List<String>>(emptyList()) }
    var rootFocused by remember { mutableStateOf(false) }
    val rootFocus = remember { FocusRequester() }
    val clockFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    // Spoelen met voorbeeldwolkje, intro overslaan en de volgende aflevering.
    var scrub by remember { mutableStateOf<Long?>(null) }
    var thumb by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val thumbs = remember(item.key) { if (!item.isLive && Repo.sbool("scrub_thumbs", true)) ThumbLoader(item.url) else null }
    DisposableEffect(thumbs) { onDispose { thumbs?.release() } }
    val btnFocus = remember { FocusRequester() }
    var wantButtons by remember { mutableStateOf(false) }
    var badgeShow by remember { mutableStateOf(false) }
    var introDismissed by remember { mutableStateOf(false) }
    var next by remember { mutableStateOf<nl.lumio.tv.data.Episode?>(null) }
    var nextDismissed by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    LaunchedEffect(item.key) { next = Repo.nextEpisode(item) }
    LaunchedEffect(wantButtons) {
        if (wantButtons) {
            delay(80)
            runCatching { btnFocus.requestFocus() }
            wantButtons = false
        }
    }
    // Eerste keer starten: linksboven tijdelijk een label met leeftijd en inhoud.
    LaunchedEffect(item.key) {
        if (!item.isLive && Repo.firstStart(item.title)) {
            delay(1200)
            badgeShow = true
            delay(7000)
            badgeShow = false
        }
    }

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
            buffering = exo.playbackState == Player.STATE_BUFFERING || exo.playbackState == Player.STATE_IDLE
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

    fun goNext() {
        val n = next ?: return
        if (advanced) return
        advanced = true
        val ni = PlayItem("ep:${n.id}", item.title, "S${n.season} · E${n.number}", n.url, item.image, false, 0L, item.tmdb, n.season, n.number)
        if (Nav.stack.isNotEmpty()) Nav.stack.removeAt(Nav.stack.lastIndex)
        Nav.open(Overlay.Player(ni))
    }
    val nextOffer = next != null && !nextDismissed && dur > 0 && pos >= dur * 9 / 10
    val introOffer = !item.isLive && item.episode > 0 && !introDismissed && !nextOffer && pos in 3_000L..200_000L
    BackHandler(enabled = nextOffer && menu == null) { nextDismissed = true }
    LaunchedEffect(introOffer) { if (introOffer) { delay(12_000); introDismissed = true } }
    LaunchedEffect(exo) {
        while (true) {
            delay(500)
            if (exo.playbackState == Player.STATE_ENDED && next != null && Repo.sbool("p_autonext", true)) goNext()
        }
    }
    LaunchedEffect(scrub) {
        val s = scrub ?: return@LaunchedEffect
        delay(800)
        exo.seekTo(s)
        scrub = null
    }
    LaunchedEffect(scrub?.div(10_000)) {
        val s = scrub ?: run { thumb = null; return@LaunchedEffect }
        val t = thumbs ?: return@LaunchedEffect
        thumb = t.cached(s)
        if (thumb == null) {
            delay(250)
            t.load(s)?.let { thumb = it }
        }
    }
    fun scrubBy(deltaMs: Long) {
        if (item.isLive) return
        val base = scrub ?: exo.currentPosition
        scrub = (base + deltaMs).coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
    }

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
                    Key.MediaFastForward -> { scrubBy(30_000); poke(); true }
                    Key.MediaRewind -> { scrubBy(-30_000); poke(); true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> if (rootFocused) {
                        if (nextOffer) goNext()
                        else if (introOffer) { exo.seekTo(exo.currentPosition + 85_000); introDismissed = true; poke() }
                        else toggle()
                        true
                    } else false
                    Key.DirectionLeft, Key.DirectionRight -> if (rootFocused) {
                        val rc = ev.nativeKeyEvent.repeatCount
                        val step = if (rc >= 12) 60_000L else if (rc >= 4) 30_000L else 10_000L
                        scrubBy(if (ev.key == Key.DirectionLeft) -step else step)
                        poke(); true
                    } else { poke(); false }
                    Key.DirectionDown -> if (rootFocused) { poke(); wantButtons = true; true } else { poke(); false }
                    Key.DirectionUp -> { poke(); false }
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
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
        )

        if (visible || menu != null || scrub != null) {
            // Zachte verlopen boven en onder, zodat tekst leesbaar blijft op elk beeld.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0f to Color(0x66141428), 0.2f to Color.Transparent, 0.5f to Color.Transparent, 1f to Color(0xEB141428))),
            )
            Column(Modifier.align(Alignment.TopEnd).padding(end = 64.dp, top = 40.dp), horizontalAlignment = Alignment.End) {
                Text(clockFmt.format(Date()), fontSize = 26.sp, fontWeight = FontWeight.Medium)
                if (!item.isLive && dur > 0) {
                    Text("Afgelopen om " + clockFmt.format(Date(System.currentTimeMillis() + (dur - pos).coerceAtLeast(0))), fontSize = 15.sp, color = Color(0xFFE6DDF0))
                }
            }

            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 64.dp, end = 64.dp, bottom = 44.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontSize = 38.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        if (item.subtitle.isNotBlank()) {
                            Text(item.subtitle, fontSize = 20.sp, color = Color(0xFFE6DDF0), modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (item.isLive) {
                                Text(
                                    "LIVE",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.background(Color(0xFFE53935), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 3.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            chips.forEach { c ->
                                Text(
                                    c,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .background(Color(0x29FFFFFF), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionUp) { runCatching { rootFocus.requestFocus() }; true } else false
                        },
                    ) {
                        PlayerIcon(Icons.Outlined.Subtitles, "Ondertitels", Modifier.focusRequester(btnFocus)) { menu = "subs"; poke() }
                        PlayerIcon(Icons.Outlined.GraphicEq, "Audio") { menu = "audio"; poke() }
                        PlayerIcon(Icons.Outlined.MoreHoriz, "Info") { menu = "info"; poke() }
                    }
                }
                if (!item.isLive) {
                    val shown = scrub ?: pos
                    val f = if (dur > 0) (shown.toFloat() / dur).coerceIn(0f, 1f) else 0f
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 18.dp).height(18.dp)) {
                        val w = maxWidth
                        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x4DFFFFFF)))
                        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
                        Box(Modifier.align(Alignment.CenterStart).offset(x = (w * f - 9.dp).coerceIn(0.dp, w - 18.dp)).size(18.dp).background(Color.White, CircleShape))
                        if (scrub != null) {
                            // Voorbeeldwolkje boven de lijn: stilstaand beeld (als de bron dat toelaat) en de tijd.
                            Column(
                                Modifier.align(Alignment.TopStart).offset(x = (w * f - 85.dp).coerceIn(0.dp, w - 170.dp), y = (-110).dp).requiredSize(width = 170.dp, height = 100.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xCC2A2E4A)).border(2.dp, Color.White, RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    thumb?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                                    Text(
                                        fmtTime(shown),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth().background(Color(0x99141428)).padding(vertical = 3.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(fmtTime(shown), fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text("-" + fmtTime((dur - shown).coerceAtLeast(0)), fontSize = 18.sp, color = Color(0xFFE6DDF0))
                    }
                }
            }
            if (!playing && menu == null && scrub == null) {
                Box(
                    Modifier.align(Alignment.Center).size(76.dp).background(Color(0x33FFFFFF), CircleShape).border(1.dp, Color(0x59FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Pause, contentDescription = "Gepauzeerd", modifier = Modifier.size(38.dp))
                }
            }
        }

        // Eigen laadindicator in glasstijl (in plaats van het standaard draaiende icoontje).
        if (buffering && error == null && menu == null) GlassLoader(Modifier.align(Alignment.Center))

        // Label linksboven bij de eerste start: leeftijd en inhoud, verdwijnt na een paar seconden.
        AnimatedVisibility(
            visible = badgeShow && menu == null,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 64.dp, top = 40.dp),
            enter = fadeIn(androidx.compose.animation.core.tween(500)) + slideInHorizontally(androidx.compose.animation.core.tween(500)) { -it / 3 },
            exit = fadeOut(androidx.compose.animation.core.tween(600)) + slideOutHorizontally(androidx.compose.animation.core.tween(600)) { -it / 3 },
        ) {
            val bm = remember(item.tmdb) { if (item.tmdb == null) null else Repo.metas.values.firstOrNull { it.tmdbId == item.tmdb } }
            val ageTxt = ageBadge(bm)
            val tags = contentTags(bm)
            Row(
                Modifier.background(Color(0x4D282038), RoundedCornerShape(18.dp)).border(1.dp, Color(0x59FFFFFF), RoundedCornerShape(18.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (ageTxt != null) {
                    Box(Modifier.size(56.dp).background(Color.White, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Text(ageTxt, fontSize = if (ageTxt.length > 2) 20.sp else 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFF222222))
                    }
                    Spacer(Modifier.width(14.dp))
                }
                Column(Modifier.widthIn(max = 420.dp)) {
                    Text(item.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    val line = listOfNotNull(if (item.season > 0) "Serie" else "Film", bm?.year, tags.joinToString(" · ").ifBlank { null }).joinToString(" · ")
                    Text(line, fontSize = 15.sp, color = Color(0xFFE6DDF0), maxLines = 1, modifier = Modifier.padding(end = 6.dp))
                }
            }
        }

        // Intro overslaan: een zwevende knop in de eerste minuten van een aflevering. OK drukt erop.
        if (introOffer && menu == null) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(end = 64.dp, bottom = if (visible) 190.dp else 80.dp).background(Color(0x40FFFFFF), RoundedCornerShape(26.dp)).border(1.dp, Color(0x59FFFFFF), RoundedCornerShape(26.dp)).padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Intro overslaan", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("  OK", fontSize = 14.sp, color = Color(0xCCFFFFFF))
            }
        }

        // Hierna: vanaf 90% een kaartje met de volgende aflevering. OK speelt hem meteen, Terug sluit het kaartje.
        val nn = next
        if (nextOffer && nn != null && menu == null) {
            Row(
                Modifier.align(Alignment.TopEnd).padding(end = 64.dp, top = 84.dp).width(380.dp).background(Color(0x4D282038), RoundedCornerShape(20.dp)).border(1.dp, Color(0x59FFFFFF), RoundedCornerShape(20.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(width = 120.dp, height = 72.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x33FFFFFF))) {
                    val img = nn.image ?: item.image
                    if (img != null) coil.compose.AsyncImage(model = img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Column(Modifier.padding(start = 14.dp)) {
                    Text("HIERNA", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE6DDF0))
                    Text("S${nn.season} · E${nn.number}", fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("over ${fmtTime((dur - pos).coerceAtLeast(0))} · OK = nu", fontSize = 13.sp, color = Color(0xFFE6DDF0), maxLines = 1)
                }
            }
        }

        if (menu != null) {
            val type = if (menu == "subs") C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO
            Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.CenterEnd) {
                // Glazen paneel aan de rechterkant.
                Column(
                    Modifier
                        .padding(end = 48.dp)
                        .width(460.dp)
                        .background(Color(0xCC282038), RoundedCornerShape(28.dp))
                        .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(28.dp))
                        .padding(20.dp),
                ) {
                    val title = when (menu) {
                        "subs" -> "Ondertitels"
                        "audio" -> "Audio"
                        else -> "Info"
                    }
                    Text(title, fontSize = 28.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 10.dp, bottom = 12.dp))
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
                                Modifier.height((opts.size.coerceAtMost(5) * 66 + 20).dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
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
private fun PlayerIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.padding(horizontal = 5.dp).size(50.dp),
        shape = CircleShape,
        container = Color(0x29FFFFFF),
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


/** Glazen laadindicator: een doorzichtige ronde plaat met een zacht gloeiende, draaiende boog. */
@Composable
private fun GlassLoader(modifier: Modifier = Modifier) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "laden")
    val angle by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.LinearEasing)),
        label = "hoek",
    )
    val pulse by t.animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1400), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "puls",
    )
    Box(
        modifier
            .size(88.dp)
            .background(Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color(0x14FFFFFF))), CircleShape)
            .border(1.dp, Color(0x59FFFFFF), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(52.dp)) {
            val w = 5.dp.toPx()
            // Zachte glans achter de boog
            drawCircle(Color(0x14FFFFFF), radius = size.minDimension / 2 * pulse)
            drawCircle(Color(0x26FFFFFF), radius = size.minDimension / 2 - w / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            rotate(angle) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color(0x00FFFFFF), Color.White)),
                    startAngle = 0f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }
    }
}
