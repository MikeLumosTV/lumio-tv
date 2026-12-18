package nl.lumio.tv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import nl.lumio.tv.BuildConfig
import nl.lumio.tv.data.Updater

/** Meldt bij het opstarten dat er een nieuwe versie is, met knoppen om te downloaden en te installeren. */
@Composable
fun UpdateDialog() {
    val info = Updater.available ?: return
    if (!Updater.dialog) return
    val scope = rememberCoroutineScope()
    val fr = remember { FocusRequester() }
    val busy = Updater.progress != null
    androidx.activity.compose.BackHandler(enabled = !busy) { Updater.dialog = false }
    // Nieuwigheden uit de tekst van de GitHub-release: regels met een streepje of sterretje.
    val notes = remember(info.code) {
        info.notes.lines()
            .map { it.trim() }
            .filter { it.startsWith("-") || it.startsWith("*") || it.startsWith("•") }
            .map { it.trimStart('-', '*', '•', ' ').replace("**", "").replace("`", "").trim() }
            .filter { it.isNotBlank() }
            .take(8)
            .ifEmpty { listOf("Diverse verbeteringen") }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF585B7C))) {
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0x33FFFFFF), Color.Transparent), center = androidx.compose.ui.geometry.Offset(340f, 380f), radius = 700f)))
        Column(Modifier.align(Alignment.CenterStart).padding(start = 100.dp).width(520.dp)) {
            Text("NIEUWE VERSIE", fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = Color(0xFFE8C97A))
            Text("Lumio", fontSize = 84.sp, fontWeight = FontWeight.Bold)
            Text(info.name, fontSize = 40.sp, fontWeight = FontWeight.Medium, color = Color(0xFFD4D8E6))
            Text(
                listOfNotNull("Jouw versie: ${BuildConfig.VERSION_NAME}", if (info.size > 0) "Grootte: ${info.size / 1_000_000} MB" else null).joinToString(" · "),
                fontSize = 17.sp, color = Color(0xFFC9CED1), modifier = Modifier.padding(top = 10.dp),
            )
            val p = Updater.progress
            if (p != null) {
                Text("Downloaden… ${(p * 100).toInt()}%", fontSize = 20.sp, modifier = Modifier.padding(top = 56.dp))
                Box(Modifier.padding(top = 12.dp).width(380.dp).height(8.dp).background(Color(0x33FFFFFF), RoundedCornerShape(4.dp))) {
                    Box(Modifier.fillMaxWidth(p).height(8.dp).background(Color.White, RoundedCornerShape(4.dp)))
                }
            } else {
                Updater.message?.let { Text(it, fontSize = 16.sp, color = Color(0xFFFFB74D), modifier = Modifier.padding(top = 20.dp)) }
                Row(Modifier.padding(top = if (Updater.message != null) 16.dp else 56.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FocusSurface(
                        onClick = { scope.launch { Updater.install() } },
                        modifier = Modifier.width(220.dp).focusRequester(fr),
                        shape = RoundedCornerShape(24.dp),
                        container = Color.White,
                        focusedContainer = Color.White,
                        focusedScale = 1.06f,
                        showBorder = true,
                    ) {
                        Text("Installeren", color = Color(0xFF2B2F4A), fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    }
                    FocusSurface(
                        onClick = { Updater.ignore(); Updater.dialog = false },
                        modifier = Modifier.width(160.dp),
                        shape = RoundedCornerShape(24.dp),
                        container = Color(0x29FFFFFF),
                        focusedContainer = Color.White,
                        focusedContent = Color.Black,
                        focusedScale = 1.06f,
                        showBorder = false,
                    ) {
                        Text("Negeer", fontSize = 19.sp, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    }
                }
            }
        }
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 100.dp)
                .width(480.dp)
                .background(Color(0x1AFFFFFF), RoundedCornerShape(26.dp))
                .padding(horizontal = 34.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("WAT IS ER NIEUW", fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = Color(0xFFE8C97A))
            notes.forEach { n -> Text("•  $n", fontSize = 18.sp, lineHeight = 24.sp, color = Color(0xFFE0E3EE)) }
        }
    }
    LaunchedEffect(busy) { if (!busy) runCatching { fr.requestFocus() } }
}

/** Rechtsboven, op de plek van de datum: er is een nieuwe versie. Drukken geeft meer info; daaronder Negeer en Installeren. */
@Composable
fun UpdateBadge() {
    val info = Updater.available ?: return
    val scope = rememberCoroutineScope()
    val p = Updater.progress
    Column(Modifier.offset(y = 26.dp), horizontalAlignment = Alignment.End) {
        FocusSurface(
            onClick = { Updater.dialog = true },
            shape = RoundedCornerShape(16.dp),
            container = Color.Transparent,
            focusedContainer = Color(0x33FFFFFF),
            focusedScale = 1.03f,
            showBorder = false,
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (p != null) "Downloaden… ${(p * 100).toInt()}%" else "Update beschikbaar", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Text(
                        Updater.message ?: "Versie ${info.name} (nu ${BuildConfig.VERSION_NAME})",
                        fontSize = 14.sp, color = Color(0xFFC9CED1), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(250.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(52.dp)) {
                        val st = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        val inset = 2.dp.toPx()
                        val sz = Size(size.width - inset * 2, size.height - inset * 2)
                        drawArc(Color(0x59FFFFFF), 0f, 360f, false, androidx.compose.ui.geometry.Offset(inset, inset), sz, style = st)
                        drawArc(Color.White, -90f, (p ?: 0.25f) * 360f, false, androidx.compose.ui.geometry.Offset(inset, inset), sz, style = st)
                    }
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(26.dp))
                }
            }
        }
        if (p == null) {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusSurface(
                    onClick = { Updater.ignore() },
                    shape = RoundedCornerShape(22.dp),
                    container = Color(0x29FFFFFF),
                    focusedContainer = Color.White,
                    focusedContent = Color.Black,
                    focusedScale = 1.06f,
                    showBorder = false,
                ) {
                    Text("Negeer", fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 22.dp, vertical = 9.dp))
                }
                FocusSurface(
                    onClick = { scope.launch { Updater.install() } },
                    shape = RoundedCornerShape(22.dp),
                    container = Color.White,
                    focusedContainer = Color.White,
                    focusedContent = Color.Black,
                    focusedScale = 1.08f,
                    showBorder = true,
                ) {
                    Text("Installeren", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2B2F4A), modifier = Modifier.padding(horizontal = 22.dp, vertical = 9.dp))
                }
            }
        }
    }
}
