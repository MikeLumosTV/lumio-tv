package nl.lumio.tv.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import nl.lumio.tv.data.Channel
import nl.lumio.tv.data.USER_AGENT

/** Kleine live-preview van een zender. Wordt vrijgegeven zodra hij uit beeld gaat. */
@OptIn(UnstableApi::class)
@Composable
fun LivePreview(ch: Channel, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var url by remember { mutableStateOf(ch.url) }
    var triedTs by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var firstFrame by remember { mutableStateOf(false) }

    val exo = remember {
        val ds = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ds))
            .build()
    }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { firstFrame = true }
            override fun onPlayerError(e: PlaybackException) {
                if (url.endsWith(".m3u8") && !triedTs) {
                    triedTs = true
                    url = url.removeSuffix(".m3u8") + ".ts"
                } else {
                    failed = true
                }
            }
        }
        exo.addListener(listener)
        onDispose {
            exo.removeListener(listener)
            exo.release()
        }
    }

    LaunchedEffect(ch.id) {
        triedTs = false
        failed = false
        firstFrame = false
        url = ch.url
    }
    LaunchedEffect(url) {
        exo.setMediaItem(MediaItem.fromUri(url))
        exo.prepare()
        exo.playWhenReady = true
    }

    Box(modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                PlayerView(context).apply {
                    player = exo
                    useController = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
        )
        // Tot het eerste beeld er is: geen laadcirkel, maar een rustig wachtbeeld met het zenderlogo.
        if (!firstFrame && !failed) {
            Box(Modifier.fillMaxSize().background(Color(0xFF3A3D5C)), contentAlignment = Alignment.Center) {
                if (ch.logo != null) {
                    coil.compose.AsyncImage(model = ch.logo, contentDescription = ch.name, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.size(width = 140.dp, height = 70.dp))
                }
            }
        }
        if (failed) {
            Text("Preview niet beschikbaar", fontSize = 16.sp, color = Color(0xFFDDDDDD), modifier = Modifier.align(Alignment.Center))
        }
    }
}
