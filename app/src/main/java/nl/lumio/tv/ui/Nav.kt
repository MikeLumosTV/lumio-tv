package nl.lumio.tv.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import nl.lumio.tv.data.Movie
import nl.lumio.tv.data.PlayItem
import nl.lumio.tv.data.Repo
import nl.lumio.tv.data.Show

enum class NavTab(val label: String) {
    Start("Start"),
    Live("Live"),
    Films("Films"),
    Series("Series"),
    Settings("Instellingen"),
}

sealed interface Overlay {
    data class Player(val item: PlayItem) : Overlay
    data class MovieDetail(val movie: Movie) : Overlay
    data class ShowDetail(val show: Show) : Overlay
    data object Search : Overlay
    data class ManageRows(val screen: String) : Overlay
    data object ManageContent : Overlay
    data class Collection(val title: String, val items: List<Any>) : Overlay
}

object Nav {
    var tab by mutableStateOf(NavTab.Start)
    var addingPlaylist by mutableStateOf(false)
    /** Staat de Start-slide nog bovenaan in beeld? Dan krijgt de menubalk geen eigen achtergrond. */
    var heroAtTop by mutableStateOf(false)
    /** Menubalk ingeklapt zolang je naar beneden gescrold bent. */
    var barHidden by mutableStateOf(false)
    var settingsPage by mutableStateOf<String?>(null)
    val stack = mutableStateListOf<Overlay>()
    /** Zit op de lijst met rijen van het huidige scherm; het menu stuurt de focus hierheen bij "omlaag". */
    var spotlight by mutableStateOf<Spot?>(null)
    var spotlightAt = 0L
    val contentFocus = androidx.compose.ui.focus.FocusRequester()

    fun open(o: Overlay) {
        if (o is Overlay.Player && launchExternal(o.item)) return
        stack.add(o)
    }

    /** Start een externe speler (VLC of een zelf gekozen app) als dat in de instellingen staat. Geeft true als dat gelukt is. */
    private fun launchExternal(item: PlayItem): Boolean {
        val choice = Repo.sget(if (item.isLive) "player_live" else "player_vod", "internal")
        if (choice == "internal") return false
        val ctx = Repo.appContext
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.url), if (item.isLive) "application/x-mpegURL" else "video/*")
            putExtra("title", item.title)
            if (item.startMs > 0) putExtra("position", item.startMs.toInt())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (choice == "vlc") setPackage("org.videolan.vlc")
        }
        return try {
            ctx.startActivity(if (choice == "vlc") intent else Intent.createChooser(intent, "Speel af met").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            Toast.makeText(ctx, "Die speler is niet gevonden, de ingebouwde speler wordt gebruikt.", Toast.LENGTH_LONG).show()
            false
        }
    }

    fun back(): Boolean {
        if (stack.isEmpty()) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun playMovie(m: Movie, startMs: Long = 0L) =
        open(Overlay.Player(PlayItem("movie:${m.id}", m.name, "", m.url, m.poster, false, startMs)))
}

/**
 * Menubalk bij scrollen: weg zodra je omlaag scrolt, direct terug zodra je omhoog scrolt of bovenaan bent.
 * [onTop] krijgt door of je helemaal bovenaan staat (bijvoorbeeld voor de achtergrond van de slide).
 */
suspend fun androidx.compose.foundation.lazy.LazyListState.trackMenuBar(topThreshold: Int, onTop: (Boolean) -> Unit = {}) {
    var last = 0
    var first = true
    val opened = android.os.SystemClock.uptimeMillis()
    // Bij het openen van een scherm (ook na terugkomen uit een film- of seriepagina) is het menu altijd zichtbaar.
    Nav.barHidden = false
    androidx.compose.runtime.snapshotFlow { Triple(firstVisibleItemIndex, firstVisibleItemScrollOffset, lastScrolledBackward) }.collect { (i, o, backward) ->
        val pos = i * 100_000 + o
        val top = i == 0 && o < topThreshold
        onTop(top)
        if (first) {
            first = false
            last = pos
        } else if (android.os.SystemClock.uptimeMillis() - opened < 1200) {
            // Net geopend (bijvoorbeeld via het menu naar Start): de eerste focus mag de lijst iets laten schuiven,
            // maar dat is geen reden om het menu weg te halen.
            Nav.barHidden = false
            last = pos
        } else if (top || backward) {
            // Bovenaan, of de laatste echte scrollbeweging ging omhoog: menu zichtbaar. Veranderingen door nieuwe plaatjes of
            // rijen die laden tellen niet als omlaag scrollen, dus het menu verdwijnt niet meer per ongeluk.
            Nav.barHidden = false
            last = pos
        } else if (pos - last >= 8) {
            Nav.barHidden = true
            last = pos
        } else if (last - pos >= 8) {
            last = pos
        }
    }
}
