package nl.lumio.tv.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import nl.lumio.tv.data.Repo

val BgTop = Color(0xFF1B261C)
val BgBottom = Color(0xFF050706)
val Accent = Color(0xFF7CE08A)

val AppBackground = Brush.verticalGradient(listOf(BgTop, BgBottom))

@Composable
fun LumioTheme(content: @Composable () -> Unit) {
    // Het ontwerp is gemaakt op 1280x720; schaal alles zodat het op elke tv (1080p/4K, elke dichtheid) er hetzelfde uitziet.
    val dm = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics
    val scale = minOf(dm.widthPixels / 1280f, dm.heightPixels / 720f) * 0.85f // iets kleiner: alles paste te groot
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(scale, 1f),
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Accent,
                onPrimary = Color.Black,
                background = BgBottom,
                onBackground = Color.White,
                surface = Color(0xFF1A221B),
                onSurface = Color.White,
            ),
        ) {
            // Tekst zonder eigen kleur is anders zwart op de donkere achtergrond.
            // Staan quicksand_regular/medium/bold (ttf) in res/font, dan gebruikt de hele app dat lettertype; anders het standaardlettertype.
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val family = androidx.compose.runtime.remember {
                fun f(name: String, w: androidx.compose.ui.text.font.FontWeight): androidx.compose.ui.text.font.Font? =
                    ctx.resources.getIdentifier(name, "font", ctx.packageName).takeIf { it != 0 }?.let { androidx.compose.ui.text.font.Font(it, w) }
                listOfNotNull(
                    f("quicksand_regular", androidx.compose.ui.text.font.FontWeight.Normal),
                    f("quicksand_medium", androidx.compose.ui.text.font.FontWeight.Medium),
                    f("quicksand_bold", androidx.compose.ui.text.font.FontWeight.Bold),
                ).takeIf { it.isNotEmpty() }?.let { androidx.compose.ui.text.font.FontFamily(it) }
            }
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.tv.material3.LocalContentColor provides Color.White,
            ) {
                if (family != null) {
                    androidx.tv.material3.ProvideTextStyle(androidx.compose.ui.text.TextStyle(fontFamily = family)) { content() }
                } else content()
            }
        }
    }
}

private val Blobs = listOf(
    Color(0xFF2E7D6B), Color(0xFF3B5BA5), Color(0xFF8E3B6E), Color(0xFFB4672F),
)

/** Langzaam bewegende, vervaagde kleurvlakken. Met `Repo.dynamicBg` uit is het een vast verloop. */
@Composable
fun DynamicBackground(modifier: Modifier = Modifier) {
    if (!Repo.dynamicBg) {
        Box(modifier.fillMaxSize().background(AppBackground))
        return
    }
    // Vast verloop in plaats van bewegende vlakken: een voortdurend bewegende achtergrond kost op een tv elke beeld extra rekenwerk.
    val a = 0.5f
    val b = 0.5f
    Canvas(modifier.fillMaxSize().background(Color(0xFF070A08))) {
        val w = size.width
        val h = size.height
        val r = w * 0.55f
        val centers = listOf(
            Offset(w * (0.15f + 0.35f * a), h * (0.20f + 0.25f * b)),
            Offset(w * (0.85f - 0.30f * b), h * (0.25f + 0.30f * a)),
            Offset(w * (0.30f + 0.40f * b), h * (0.90f - 0.25f * a)),
            Offset(w * (0.90f - 0.35f * a), h * (0.85f - 0.20f * b)),
        )
        centers.forEachIndexed { i, c ->
            drawCircle(
                brush = Brush.radialGradient(listOf(Blobs[i].copy(alpha = 0.55f), Color.Transparent), center = c, radius = r),
                radius = r,
                center = c,
            )
        }
        drawRect(Color(0x66000000))
    }
}

/** Achtergrond voor de hele app: de wazige hero-slide als die er is, anders de bewegende kleurvlakken. */
@Composable
fun AmbientBackground() {
    DynamicBackground()
    val url = Repo.ambient?.takeIf { Repo.ambientOn } ?: return
    val ctx = LocalContext.current
    Crossfade(targetState = url, animationSpec = androidx.compose.animation.core.tween(600), label = "ambient") { u ->
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(u).size(16, 9).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x80000000), 1f to Color(0xCC000000))))
        }
    }
}

/** Achtergrond van Live TV: een rustige kleur die zacht van tint wisselt met de zender of map waar je op staat. */
@Composable
fun LiveBackground(seed: String) {
    val hue = ((seed.hashCode().toLong() and 0x7fffffffL) % 360L).toFloat()
    val base by androidx.compose.animation.animateColorAsState(Color.hsv(hue, 0.55f, 0.30f), androidx.compose.animation.core.tween(900), label = "liveBase")
    val glow by androidx.compose.animation.animateColorAsState(Color.hsv((hue + 40f) % 360f, 0.60f, 0.55f), androidx.compose.animation.core.tween(900), label = "liveGlow")
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(base, Color(0xFF070A08))))
        drawCircle(
            brush = Brush.radialGradient(listOf(glow.copy(alpha = 0.45f), Color.Transparent), center = Offset(size.width * 0.78f, size.height * 0.18f), radius = size.width * 0.55f),
            radius = size.width * 0.55f,
            center = Offset(size.width * 0.78f, size.height * 0.18f),
        )
    }
}
