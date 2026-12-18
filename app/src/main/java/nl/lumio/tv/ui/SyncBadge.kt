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
import androidx.compose.foundation.layout.widthIn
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

/** Status van het bijwerken. Staat in de menubalk op de plek van datum en "playlist actief" (zie TopBar) en vervangt die zolang er gewerkt wordt. */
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
    // Tijdens het uitfaden is de status al leeg; onthoud daarom de laatste tekst en stand.
    var shown by remember { androidx.compose.runtime.mutableStateOf("") }
    var doneShown by remember { androidx.compose.runtime.mutableStateOf(false) }
    if (text != null) {
        shown = text
        doneShown = done
    }
    val progress by animateFloatAsState(Repo.syncProgress, tween(350), label = "sync")
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart), label = "angle")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.End) {
            Text(if (doneShown) "Bijgewerkt" else shown, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            if (!doneShown) Text(if (shown.contains("gids")) "Programmagegevens laden" else "Films, series en live-tv laden", fontSize = 14.sp, color = Color(0xFFC9CED1))
        }
        Box(Modifier.width(14.dp))
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            if (doneShown) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = Color(0xFF7FE0B0), modifier = Modifier.size(34.dp))
            } else {
                // Dunne ring met kleurverloop; de ring draait langzaam rond terwijl hij zich vult.
                Canvas(Modifier.size(50.dp).rotate(angle)) {
                    val w = 3.dp.toPx()
                    val arcSize = Size(size.width - w, size.height - w)
                    val tl = Offset(w / 2, w / 2)
                    drawArc(Color(0x26FFFFFF), 0f, 360f, false, tl, arcSize, style = Stroke(w))
                    val brush = androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color(0xFF7FE0B0), Color(0xFF5AA8FF), Color(0xFF7FE0B0)), center = Offset(size.width / 2, size.height / 2))
                    drawArc(brush, -90f, 360f * progress.coerceIn(0.05f, 1f), false, tl, arcSize, style = Stroke(w, cap = StrokeCap.Round))
                }
                Text("${(progress * 100).toInt()}%", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** Melding op de plek van de datum als de playlist bijna verloopt: dagenring en verloopdatum. Verdwijnt na 10 seconden vanzelf. */
@Composable
fun ExpiryStatus(modifier: Modifier = Modifier) {
    val text = Repo.expiryNotice
    // Tijdens het uitfaden is de melding al leeg; onthoud daarom de laatste gegevens.
    var shown by remember { androidx.compose.runtime.mutableStateOf("") }
    var date by remember { androidx.compose.runtime.mutableStateOf("") }
    var days by remember { androidx.compose.runtime.mutableStateOf(0) }
    var urgent by remember { androidx.compose.runtime.mutableStateOf(false) }
    if (text != null) {
        shown = text
        date = Repo.expiryDate
        days = Repo.expiryDays
        urgent = Repo.expiryUrgent
    }
    val accent = if (urgent) Color(0xFFFF6B5E) else Color(0xFFFFC857)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.End) {
            Text(shown, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 250.dp))
            Text(date, fontSize = 13.sp, color = Color(0xFFC9CED1), maxLines = 1)
        }
        Box(Modifier.width(14.dp))
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(50.dp)) {
                val w = 3.dp.toPx()
                val arcSize = Size(size.width - w, size.height - w)
                val tl = Offset(w / 2, w / 2)
                drawArc(Color(0x33FFFFFF), 0f, 360f, false, tl, arcSize, style = Stroke(w))
                drawArc(accent, -90f, 360f * (days / 30f).coerceIn(0.03f, 1f), false, tl, arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
            Text("$days", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Melding over het abonnement van de Lumio-app zelf: alleen tekst, op de plek van de datum. Verdwijnt na 10 seconden. */
@Composable
fun AppAccountStatus(modifier: Modifier = Modifier) {
    val text = Repo.appExpiryNotice
    var shown by remember { androidx.compose.runtime.mutableStateOf("") }
    var date by remember { androidx.compose.runtime.mutableStateOf("") }
    var days by remember { androidx.compose.runtime.mutableStateOf(0) }
    if (text != null) {
        shown = text
        date = Repo.appExpiryDate
        days = Repo.appExpiryDays
    }
    val accent = if (days <= 3) Color(0xFFFF6B5E) else Color(0xFFFFC857)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.End) {
            Text(shown, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 250.dp))
            Text(date, fontSize = 13.sp, color = Color(0xFFC9CED1), maxLines = 1)
        }
        Box(Modifier.width(14.dp))
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(50.dp)) {
                val w = 3.dp.toPx()
                val arcSize = Size(size.width - w, size.height - w)
                val tl = Offset(w / 2, w / 2)
                drawArc(Color(0x33FFFFFF), 0f, 360f, false, tl, arcSize, style = Stroke(w))
                drawArc(accent, -90f, 360f * (days / 30f).coerceIn(0.03f, 1f), false, tl, arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
            Text("$days", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
