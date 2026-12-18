package nl.lumio.tv.ui

import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import nl.lumio.tv.data.Repo

/** Klein balkje rechtsboven: draaiend bolletje + percentage tijdens het bijwerken; verdwijnt vanzelf als het klaar is. */
@Composable
fun SyncBadge(modifier: Modifier = Modifier) {
    val text = Repo.syncText
    val done = Repo.syncDone
    LaunchedEffect(done, text) {
        if (done && text != null) {
            delay(1800)
            Repo.syncText = null
            Repo.syncDone = false
        }
    }
    var shown by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    if (text != null) shown = text
    AnimatedVisibility(
        visible = text != null,
        modifier = modifier,
        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { -it / 2 },
        exit = fadeOut(tween(400)) + slideOutVertically(tween(400)) { -it / 2 },
    ) {
        val progress by animateFloatAsState(Repo.syncProgress, tween(350), label = "sync")
        // Zelfde stijl als de menubalk: donkere pil, ronde voortgang links, naam en percentage rechts.
        Row(
            Modifier
                .background(Color(0x59000000), RoundedCornerShape(26.dp))
                .padding(start = 10.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                if (done) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = Color(0xFF34C759), modifier = Modifier.size(28.dp))
                } else {
                    Canvas(Modifier.size(30.dp)) {
                        val w = 4.dp.toPx()
                        val arcSize = Size(size.width - w, size.height - w)
                        drawArc(Color(0x33FFFFFF), 0f, 360f, false, Offset(w / 2, w / 2), arcSize, style = Stroke(w))
                        drawArc(Color.White, -90f, 360f * progress.coerceIn(0.03f, 1f), false, Offset(w / 2, w / 2), arcSize, style = Stroke(w, cap = StrokeCap.Round))
                    }
                }
            }
            Box(Modifier.width(12.dp))
            Text(
                if (done) "Bijgewerkt" else shown,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
            if (!done) {
                Text(
                    "${(progress * 100).toInt()}%",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFBFC6C9),
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}

/** Melding rechtsboven als de playlist bijna verloopt; verdwijnt na een paar seconden vanzelf. */
@Composable
fun ExpiryBadge(modifier: Modifier = Modifier) {
    val text = Repo.expiryNotice
    LaunchedEffect(text) {
        if (text != null) {
            delay(10_000)
            Repo.expiryNotice = null
        }
    }
    var shown by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    if (text != null) shown = text
    val accent = if (Repo.expiryUrgent) Color(0xFFFF6B5E) else Color(0xFFFFC857)
    AnimatedVisibility(
        visible = text != null,
        modifier = modifier,
        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { -it / 2 },
        exit = fadeOut(tween(400)) + slideOutVertically(tween(400)) { -it / 2 },
    ) {
        Row(
            Modifier
                .background(Color(0x59000000), RoundedCornerShape(26.dp))
                .padding(start = 10.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp).background(accent.copy(alpha = 0.22f), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Box(Modifier.width(12.dp))
            androidx.compose.foundation.layout.Column {
                Text(shown, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(Repo.expiryDate, fontSize = 14.sp, color = Color(0xFF9AA3A9))
            }
        }
    }
}
