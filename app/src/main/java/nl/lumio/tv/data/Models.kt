package nl.lumio.tv.data

data class Category(val id: String, val name: String, val sourceId: String = "")

data class Channel(
    val id: String,
    val name: String,
    val logo: String?,
    val categoryId: String,
    val url: String,
    val epgId: String?,
)

data class Movie(
    val id: String,
    val name: String,
    val poster: String?,
    val rating: Double,
    val categoryId: String,
    val url: String,
    val added: Long,
    val year: String?,
)

data class Show(
    val id: String,
    val name: String,
    val cover: String?,
    val rating: Double,
    val categoryId: String,
    val plot: String?,
    val added: Long,
)

data class Episode(
    val id: String,
    val title: String,
    val season: Int,
    val number: Int,
    val url: String,
    val plot: String?,
    val image: String?,
)

data class EpgItem(
    val title: String,
    val start: Long, // epoch seconds
    val end: Long,   // epoch seconds
    val description: String,
)

data class Source(
    val type: String, // "xtream" of "m3u"
    val server: String,
    val username: String,
    val password: String,
    val m3uUrl: String,
    val name: String = "",
    val id: String = "p1",
)

data class Catalog(
    val liveCategories: List<Category> = emptyList(),
    val channels: List<Channel> = emptyList(),
    val movieCategories: List<Category> = emptyList(),
    val movies: List<Movie> = emptyList(),
    val showCategories: List<Category> = emptyList(),
    val shows: List<Show> = emptyList(),
)

/** Wat de speler moet afspelen. */
data class PlayItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val image: String?,
    val isLive: Boolean,
    val startMs: Long = 0L,
    val tmdb: Int? = null,
    val season: Int = 0,
    val episode: Int = 0,
)

/** Een item in "Verder kijken". */
data class WatchItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val image: String?,
    val positionMs: Long,
    val durationMs: Long,
    val tmdb: Int? = null,
    val season: Int = 0,
    val episode: Int = 0,
)

/** Een kijkprofiel (zoals bij Netflix). `color` is een index in de kleurenlijst van de UI. */
data class Profile(val id: String, val name: String, val color: Int, val kids: Boolean = false, val avatar: String = "")

/** Een rij die je kunt tonen of verbergen op Home, Films of Series. */
data class RowDef(val id: String, val label: String)

data class RowPref(val id: String, val visible: Boolean)

/** Accountgegevens van de Xtream-server (voor Instellingen > Verbindingen > Accountgegevens). */
data class AccountInfo(
    val status: String,
    val createdAt: Long?,   // seconden sinds 1970
    val expiresAt: Long?,   // null = onbeperkt
    val activeConnections: Int,
    val maxConnections: Int,
    val formats: List<String>,
)
