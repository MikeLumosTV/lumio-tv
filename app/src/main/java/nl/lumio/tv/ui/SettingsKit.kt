package nl.lumio.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ArrowDropUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import nl.lumio.tv.data.Repo

/** Bouwstenen voor alle instellingenpagina's: een lijst met kaarten, elk met rijen. */
sealed interface SItem

/** Rij die naar een andere pagina of actie gaat (met pijltje rechts). */
class SNav(
    val icon: ImageVector?,
    val label: String,
    val sub: String? = null,
    val value: String? = null,
    val danger: Boolean = false,
    val chevron: Boolean = true,
    val checked: Boolean = false,
    val badge: Pair<String, Color>? = null,
    val onClick: () -> Unit,
) : SItem

/** Aan/uit-schakelaar. */
class SToggle(
    val label: String,
    val sub: String? = null,
    val icon: ImageVector? = null,
    val get: () -> Boolean,
    val set: (Boolean) -> Unit,
) : SItem

/** Keuzelijst; OK opent een klein menu met de opties (zoals de iPhone-versie). */
class SPick(
    val label: String,
    val icon: ImageVector? = null,
    val options: List<Pair<String, String>>,
    val get: () -> String,
    val set: (String) -> Unit,
) : SItem

/** Getal met min- en plusknop. */
class SStep(
    val label: String,
    val unit: String,
    val min: Int,
    val max: Int,
    val step: Int,
    val get: () -> Int,
    val set: (Int) -> Unit,
) : SItem

class SSection(val title: String?, val items: List<SItem>, val footer: String? = null)

// ---- Hulpfuncties voor bewaarde instellingen ----------------------------------------

fun sToggle(label: String, key: String, def: Boolean, sub: String? = null, icon: ImageVector? = null) =
    SToggle(label, sub, icon, { Repo.sbool(key, def) }, { Repo.sput(key, it.toString()) })

fun sPick(label: String, key: String, def: String, options: List<Pair<String, String>>, icon: ImageVector? = null) =
    SPick(label, icon, options, { Repo.sget(key, def) }, { Repo.sput(key, it) })

fun sStep(label: String, key: String, def: Int, min: Int, max: Int, step: Int, unit: String) =
    SStep(label, unit, min, max, step, { Repo.sget(key, def.toString()).toIntOrNull() ?: def }, { Repo.sput(key, it.toString()) })

// ---- Pagina ---------------------------------------------------------------------------

@Composable
fun SettingsPage(
    title: String,
    onBack: (() -> Unit)?,
    sections: List<SSection>,
    note: String? = null,
    header: (@Composable () -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // Terug gaat met de Terug-knop van de afstandsbediening; geen pijltje op het scherm.
        Text(title, fontSize = 32.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 12.dp, bottom = 14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            header?.invoke()
            sections.forEach { sec ->
                Column {
                    SettingsCard(sec.title) { sec.items.forEach { RenderItem(it) } }
                    if (sec.footer != null) {
                        Text(sec.footer, fontSize = 16.sp, color = MutedText, modifier = Modifier.padding(start = 18.dp, top = 8.dp, end = 18.dp))
                    }
                }
            }
        }
        if (note != null) {
            Text(note, fontSize = 17.sp, color = MutedText, modifier = Modifier.fillMaxWidth().padding(top = 20.dp, start = 12.dp, end = 72.dp))
        }
        Box(Modifier.height(48.dp))
    }
}

@Composable
fun SettingsCard(title: String?, content: @Composable () -> Unit) {
    // Zoals op het hoofdscherm: een kopje en daaronder losse, afgeronde rijen.
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB8BCC0), modifier = Modifier.padding(start = 8.dp, top = 6.dp))
        }
        content()
    }
}

@Composable
private fun RenderItem(item: SItem) {
    when (item) {
        is SNav -> Shell(item.icon, item.label, item.sub, item.danger, item.onClick, item.badge) {
            if (item.value != null) Text(item.value, fontSize = 19.sp, color = LocalContentColor.current.copy(alpha = 0.55f), modifier = Modifier.padding(end = 8.dp))
            if (item.checked) Icon(Icons.Outlined.Check, contentDescription = "Gekozen", modifier = Modifier.size(28.dp))
            else if (item.chevron) Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(22.dp))
        }
        is SToggle -> {
            val on = item.get()
            Shell(item.icon, item.label, item.sub, false, { item.set(!on) }) {
                AndroidSwitch(on)
            }
        }
        is SPick -> {
            var open by remember { mutableStateOf(false) }
            val current = item.get()
            val shown = item.options.firstOrNull { it.first == current }?.second ?: current
            val fr = remember { FocusRequester() }
            androidx.activity.compose.BackHandler(enabled = open) { open = false }
            LaunchedEffect(open) { if (open) runCatching { fr.requestFocus() } }
            Column {
                Shell(item.icon, item.label, null, false, { open = !open }) {
                    Text(shown, fontSize = 18.sp, color = LocalContentColor.current.copy(alpha = 0.75f), modifier = Modifier.padding(end = 6.dp))
                    Icon(
                        if (open) Icons.Outlined.ArrowDropUp else Icons.Outlined.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = open,
                    enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 8.dp)
                            .background(Color(0x1FFFFFFF), RoundedCornerShape(18.dp))
                            .padding(6.dp),
                    ) {
                        item.options.forEach { (key, label) ->
                            FocusSurface(
                                onClick = { item.set(key); open = false },
                                modifier = Modifier.fillMaxWidth().height(44.dp).then(if (key == current) Modifier.focusRequester(fr) else Modifier),
                                shape = RoundedCornerShape(14.dp),
                                container = Color.Transparent,
                                focusedContainer = Color.White,
                                focusedContent = Color.Black,
                                focusedScale = 1f,
                                showBorder = false,
                            ) {
                                Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.width(30.dp)) {
                                        if (key == current) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                                    }
                                    Text(label, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        is SStep -> {
            val v = item.get()
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).background(Color(0x26FFFFFF), RoundedCornerShape(14.dp)).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(item.label, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Text("$v ${item.unit}", fontSize = 19.sp, color = Color(0xFF9AA3A9), modifier = Modifier.padding(end = 14.dp))
                StepButton("−") { item.set((v - item.step).coerceAtLeast(item.min)) }
                Box(Modifier.width(8.dp))
                StepButton("+") { item.set((v + item.step).coerceAtMost(item.max)) }
            }
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    FocusSurface(onClick = onClick, shape = RoundedCornerShape(20.dp), container = Color(0x26FFFFFF), focusedContainer = Color.White, focusedContent = Color.Black, focusedScale = 1.08f, showBorder = false) {
        Text(label, fontSize = 24.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.width(58.dp).padding(vertical = 6.dp))
    }
}

@Composable
private fun Shell(
    icon: ImageVector?,
    label: String,
    sub: String?,
    danger: Boolean,
    onClick: () -> Unit,
    badge: Pair<String, Color>? = null,
    trailing: @Composable () -> Unit,
) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = if (sub != null) 70.dp else 56.dp),
        shape = RoundedCornerShape(14.dp),
        container = Color(0x26FFFFFF),
        focusedContainer = Color(0xF2FFFFFF),
        focusedContent = Color.Black,
        focusedScale = 1.02f,
        showBorder = false,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                // Klein rond logo in de kleur van de dienst (eigen ontwerp: kleur en beginletter).
                Box(Modifier.size(34.dp).background(badge.second, CircleShape), contentAlignment = Alignment.Center) {
                    Text(badge.first, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Box(Modifier.width(20.dp))
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (danger) Color(0xFFFF6B6B) else LocalContentColor.current, modifier = Modifier.size(24.dp))
                Box(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 20.sp, color = if (danger) Color(0xFFFF6B6B) else Color.Unspecified)
                if (sub != null) Text(sub, fontSize = 15.sp, color = LocalContentColor.current.copy(alpha = 0.55f))
            }
            trailing()
        }
    }
}

@Composable
private fun PickerDialog(title: String, options: List<Pair<String, String>>, current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val fr = remember { FocusRequester() }
    val target = options.indexOfFirst { it.first == current }.coerceAtLeast(0)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(440.dp)
                .background(Color(0xF2262A2D), RoundedCornerShape(26.dp))
                .padding(12.dp),
        ) {
            Text(title, fontSize = 15.sp, letterSpacing = 2.sp, color = Color(0xFF9AA3A9), modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp))
            options.forEachIndexed { i, (key, label) ->
                FocusSurface(
                    onClick = { onPick(key) },
                    modifier = Modifier.fillMaxWidth().height(54.dp).then(if (i == target) Modifier.focusRequester(fr) else Modifier),
                    shape = RoundedCornerShape(16.dp),
                    container = Color.Transparent,
                    focusedContainer = Color.White,
                    focusedContent = Color.Black,
                    focusedScale = 1.02f,
                    showBorder = false,
                ) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(32.dp)) {
                            if (key == current) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(22.dp))
                        }
                        Text(label, fontSize = 21.sp)
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
}

/** Schakelaar in Material-stijl (Android): aan = wit spoor met donker bolletje en vinkje; uit = omlijnd met klein bolletje. */
@Composable
internal fun AndroidSwitch(on: Boolean) {
    val fg = LocalContentColor.current // wit, of zwart als de rij focus heeft
    val inverse = if (fg.red > 0.5f) Color(0xFF1B1F23) else Color.White
    val dim = fg.copy(alpha = 0.55f)
    Box(
        Modifier
            .width(52.dp)
            .height(32.dp)
            .background(if (on) fg else Color.Transparent, CircleShape)
            .border(2.dp, if (on) fg else dim, CircleShape),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(horizontal = if (on) 4.dp else 6.dp)
                .size(if (on) 24.dp else 16.dp)
                .background(if (on) inverse else dim, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (on) Icon(Icons.Outlined.Check, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        }
    }
}
