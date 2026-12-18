package nl.lumio.tv.ui

import androidx.compose.foundation.background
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
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().background(Color(0xB3000000)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(620.dp).background(Color(0xF2262A2D), RoundedCornerShape(28.dp)).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Update beschikbaar", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text("Versie ${info.name} (nu: ${BuildConfig.VERSION_NAME})", fontSize = 18.sp, color = Color(0xFF9AA3A9), modifier = Modifier.padding(top = 6.dp))
            val p = Updater.progress
            if (p != null) {
                Text("Downloaden… ${(p * 100).toInt()}%", fontSize = 20.sp, modifier = Modifier.padding(top = 22.dp))
                Column(Modifier.padding(top = 12.dp).fillMaxWidth().height(8.dp).background(Color(0x33FFFFFF), RoundedCornerShape(4.dp))) {
                    Column(Modifier.fillMaxWidth(p).height(8.dp).background(Color.White, RoundedCornerShape(4.dp))) {}
                }
            } else {
                Updater.message?.let { Text(it, fontSize = 17.sp, color = Color(0xFFFFB74D), modifier = Modifier.padding(top = 16.dp)) }
                Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    FocusSurface(
                        onClick = { scope.launch { Updater.install() } },
                        modifier = Modifier.focusRequester(fr),
                        shape = RoundedCornerShape(26.dp),
                        container = Color.White,
                        focusedContainer = Color.White,
                        focusedScale = 1.06f,
                        showBorder = false,
                    ) {
                        Text("Downloaden en installeren", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
                    }
                    FocusSurface(
                        onClick = { Updater.dialog = false },
                        shape = RoundedCornerShape(26.dp),
                        container = Color(0x33FFFFFF),
                        focusedContainer = Color.White,
                        focusedContent = Color.Black,
                        focusedScale = 1.06f,
                        showBorder = false,
                    ) {
                        Text("Later", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
                    }
                }
            }
        }
    }
    LaunchedEffect(busy) { if (!busy) runCatching { fr.requestFocus() } }
}
