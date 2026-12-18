package nl.lumio.tv.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

data class Meta(
    val tmdbId: Int,
    val title: String,
    val overview: String,
    val poster: String?,
    val backdrop: String?,
    val logo: String?,
    val rating: Double,
    val year: String?,
    val genres: List<String>,
    val runtime: Int?,
    val seasons: Int?,
    val info: List<Pair<String, String>> = emptyList(),
    val imdbId: String? = null,
    val imdb: Double? = null,
    val rt: Int? = null,
    val metascore: Int? = null,
    val rated: String? = null,
    /** Kijkwijzer-/leeftijdsclassificatie van TMDB ("-" als onbekend); vangnet als OMDb geen leeftijd geeft. */
    val cert: String? = null,
    val cast: List<CastMember> = emptyList(),
    val studios: List<Pair<String, String?>> = emptyList(),
    val episodes: Int? = null,
    /** true als de studio-logo's al zijn opgehaald (oudere opgeslagen gegevens hebben die nog niet). */
    val studiosV: Boolean = false,
)

data class OmdbScores(val imdb: Double?, val rt: Int?, val metascore: Int?, val rated: String)

data class CastMember(val name: String, val role: String, val photo: String?)

data class EpMeta(val name: String, val overview: String, val still: String?, val runtime: Int?, val airDate: String? = null)

data class Trend(val id: Int, val title: String, val original: String, val year: String?, val poster: String? = null, val rating: Double = 0.0)

fun Meta.toJson(): JSONObject = JSONObject()
    .put("id", tmdbId).put("title", title).put("overview", overview)
    .put("poster", poster ?: JSONObject.NULL).put("backdrop", backdrop ?: JSONObject.NULL)
    .put("logo", logo ?: JSONObject.NULL).put("rating", rating)
    .put("year", year ?: JSONObject.NULL).put("genres", JSONArray(genres))
    .put("runtime", runtime ?: JSONObject.NULL).put("seasons", seasons ?: JSONObject.NULL).put("episodes", episodes ?: JSONObject.NULL).put("studiosV", studiosV)
    .put("imdbId", imdbId ?: JSONObject.NULL).put("imdb", imdb ?: JSONObject.NULL).put("rt", rt ?: JSONObject.NULL)
    .put("metascore", metascore ?: JSONObject.NULL).put("rated", rated ?: JSONObject.NULL).put("cert", cert ?: JSONObject.NULL)
    .put("cast", JSONArray().also { arr -> cast.forEach { arr.put(JSONArray().put(it.name).put(it.role).put(it.photo ?: "")) } })
    .put("studios", JSONArray().also { arr -> studios.forEach { arr.put(JSONArray().put(it.first).put(it.second ?: "")) } })
    .put("info", JSONArray().also { arr -> info.forEach { arr.put(JSONArray().put(it.first).put(it.second)) } })

fun metaFromJson(o: JSONObject): Meta {
    val g = o.optJSONArray("genres")
    return Meta(
        tmdbId = o.optInt("id"),
        title = o.optString("title"),
        overview = o.optString("overview"),
        poster = o.s("poster"),
        backdrop = o.s("backdrop"),
        logo = o.s("logo"),
        rating = o.optDouble("rating", 0.0),
        year = o.s("year"),
        genres = if (g == null) emptyList() else List(g.length()) { g.optString(it) },
        runtime = if (o.isNull("runtime")) null else o.optInt("runtime"),
        seasons = if (o.isNull("seasons")) null else o.optInt("seasons"),
        episodes = if (o.isNull("episodes")) null else o.optInt("episodes"),
        studiosV = o.optBoolean("studiosV", false),
        imdbId = o.s("imdbId"),
        imdb = if (o.isNull("imdb")) null else o.optDouble("imdb"),
        rt = if (o.isNull("rt")) null else o.optInt("rt"),
        metascore = if (o.isNull("metascore")) null else o.optInt("metascore"),
        rated = o.s("rated"),
        cert = o.s("cert"),
        cast = o.optJSONArray("cast")?.let { a -> List(a.length()) { i -> a.getJSONArray(i).let { CastMember(it.optString(0), it.optString(1), it.optString(2).ifBlank { null }) } } }.orEmpty(),
        studios = o.optJSONArray("studios")?.let { a -> List(a.length()) { i -> a.getJSONArray(i).let { it.optString(0) to it.optString(1).ifBlank { null } } } }.orEmpty(),
        info = o.optJSONArray("info")?.let { a -> List(a.length()) { i -> a.getJSONArray(i).let { it.optString(0) to it.optString(1) } } }.orEmpty(),
    )
}

object Tmdb {
    @Volatile
    var apiKey: String = ""

    private const val IMG = "https://image.tmdb.org/t/p/"
    private val permits = Semaphore(4)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Werkt met een v3 API-sleutel (32 tekens) of met een v4 Read Access Token (begint met eyJ…). */
    private fun get(path: String, query: String = ""): JSONObject {
        val key = apiKey.trim()
        val bearer = key.length > 40
        val url = buildString {
            append("https://api.themoviedb.org/3/").append(path).append("?language=nl-NL").append(query)
            if (!bearer) append("&api_key=").append(key)
        }
        val rb = Request.Builder().url(url).header("User-Agent", USER_AGENT)
        if (bearer) rb.header("Authorization", "Bearer $key")
        Repo.http.newCall(rb.build()).execute().use { r ->
            if (r.code == 401) throw IOException("TMDB-sleutel ongeldig")
            if (!r.isSuccessful) throw IOException("TMDB gaf code ${r.code}")
            return JSONObject(r.body?.string().orEmpty())
        }
    }

    private fun pickLogo(logos: JSONArray?): String? {
        if (logos == null) return null
        var best: String? = null
        var bestScore = -1
        for (i in 0 until logos.length()) {
            val l = logos.getJSONObject(i)
            val path = l.optString("file_path")
            if (!path.endsWith(".png")) continue
            val score = when (l.optString("iso_639_1")) {
                "nl" -> 3
                "en" -> 2
                "" , "null" -> 1
                else -> 0
            }
            if (score > bestScore) {
                bestScore = score
                best = path
            }
        }
        return best?.let { IMG + "w500" + it }
    }

    private fun parse(d: JSONObject, movie: Boolean): Meta {
        val g = d.optJSONArray("genres")
        val runtime = if (movie) d.optInt("runtime") else d.optJSONArray("episode_run_time")?.optInt(0) ?: 0
        return Meta(
            tmdbId = d.optInt("id"),
            title = d.optString(if (movie) "title" else "name"),
            overview = d.optString("overview"),
            poster = d.s("poster_path")?.let { IMG + "w342" + it },
            backdrop = d.s("backdrop_path")?.let { IMG + "w1280" + it },
            logo = pickLogo(d.optJSONObject("images")?.optJSONArray("logos")),
            rating = d.optDouble("vote_average", 0.0),
            year = d.optString(if (movie) "release_date" else "first_air_date").take(4).ifBlank { null },
            genres = if (g == null) emptyList() else List(g.length()) { g.getJSONObject(it).optString("name") },
            runtime = runtime.takeIf { it > 0 },
            seasons = d.optInt("number_of_seasons").takeIf { it > 0 },
            episodes = d.optInt("number_of_episodes").takeIf { it > 0 },
            studiosV = true,
            info = buildInfo(d, movie, runtime),
            imdbId = d.s("imdb_id") ?: d.optJSONObject("external_ids")?.s("imdb_id"),
            cert = certOf(d, movie),
            cast = castList(d),
            studios = d.optJSONArray("production_companies")?.let { a ->
                List(a.length()) { i -> a.getJSONObject(i).let { it.optString("name") to it.s("logo_path")?.let { p -> IMG + "w185" + p } } }
            }.orEmpty().filter { it.second != null }.take(4),
        )
    }

    /** Leeftijdsclassificatie: eerst Nederland (Kijkwijzer), anders Verenigde Staten; "-" als er geen is. */
    private fun certOf(d: JSONObject, movie: Boolean): String {
        fun pick(country: String): String? {
            if (movie) {
                val arr = d.optJSONObject("release_dates")?.optJSONArray("results") ?: return null
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    if (o.optString("iso_3166_1") != country) continue
                    val rd = o.optJSONArray("release_dates") ?: continue
                    for (j in 0 until rd.length()) rd.getJSONObject(j).optString("certification").takeIf { it.isNotBlank() }?.let { return it }
                }
            } else {
                val arr = d.optJSONObject("content_ratings")?.optJSONArray("results") ?: return null
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    if (o.optString("iso_3166_1") == country) o.optString("rating").takeIf { it.isNotBlank() }?.let { return it }
                }
            }
            return null
        }
        return pick("NL") ?: pick("US") ?: "-"
    }

    private fun names(a: JSONArray?, key: String = "name"): List<String> =
        if (a == null) emptyList() else List(a.length()) { a.getJSONObject(it).optString(key) }.filter { it.isNotBlank() }

    private fun castList(d: JSONObject): List<CastMember> {
        val arr = d.optJSONObject("credits")?.optJSONArray("cast") ?: return emptyList()
        return List(minOf(arr.length(), 16)) { arr.getJSONObject(it) }.map {
            CastMember(it.optString("name"), it.optString("character"), it.s("profile_path")?.let { p -> IMG + "w185" + p })
        }.filter { it.name.isNotBlank() }
    }

    private fun crew(d: JSONObject, jobs: Set<String>): String {
        val arr = d.optJSONObject("credits")?.optJSONArray("crew") ?: return ""
        val out = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val c = arr.getJSONObject(i)
            if (c.optString("job") in jobs) out += c.optString("name")
        }
        return out.take(4).joinToString(", ")
    }

    private fun buildInfo(d: JSONObject, movie: Boolean, runtime: Int): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        val genres = names(d.optJSONArray("genres")).joinToString(", ")
        if (genres.isNotEmpty()) out += "Genres" to genres
        val date = d.optString(if (movie) "release_date" else "first_air_date")
        if (date.isNotBlank()) out += "Releasedatum" to date
        val studios = names(d.optJSONArray("production_companies")).take(3).joinToString(", ")
        if (studios.isNotEmpty()) out += "Uitgever" to studios
        if (runtime > 0) out += "Speelduur" to (if (runtime >= 60) "${runtime / 60}u ${runtime % 60}m" else "${runtime}m")
        val lang = names(d.optJSONArray("spoken_languages"), "english_name").firstOrNull()
        if (lang != null) out += "Oorspronkelijke taal" to lang
        val countries = names(d.optJSONArray("production_countries")).joinToString(", ")
        if (countries.isNotEmpty()) out += "Productielanden" to countries
        val director = crew(d, setOf("Director"))
        if (director.isNotEmpty()) out += "Regisseur" to director
        val writers = crew(d, setOf("Screenplay", "Writer"))
        if (writers.isNotEmpty()) out += "Scenario" to writers
        val producers = crew(d, setOf("Producer"))
        if (producers.isNotEmpty()) out += "Producenten" to producers
        return out
    }

    private fun fetch(movie: Boolean, title: String, year: String?): Meta? {
        val kind = if (movie) "movie" else "tv"
        val yearParam = when {
            year == null -> ""
            movie -> "&year=$year"
            else -> "&first_air_date_year=$year"
        }
        var results = get("search/$kind", "&query=${enc(title)}$yearParam").optJSONArray("results")
        if ((results == null || results.length() == 0) && yearParam.isNotEmpty()) {
            results = get("search/$kind", "&query=${enc(title)}").optJSONArray("results")
        }
        val first = results?.optJSONObject(0) ?: return null
        val id = first.getInt("id")
        val details = get("$kind/$id", "&append_to_response=images,credits,external_ids," + (if (movie) "release_dates" else "content_ratings") + "&include_image_language=nl,en,null")
        return parse(details, movie)
    }

    /** Zoekt een film of serie op TMDB. Geeft null als er niets is gevonden of de aanvraag mislukt. */
    suspend fun lookup(movie: Boolean, title: String, year: String?): Meta? = withContext(Dispatchers.IO) {
        permits.withPermit {
            try {
                fetch(movie, title, year)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }

    /** IMDb-id van een titel (voor oudere opgeslagen gegevens die dat nog niet hebben). */
    suspend fun imdbId(movie: Boolean, id: Int): String? = withContext(Dispatchers.IO) {
        try {
            get((if (movie) "movie" else "tv") + "/$id/external_ids").optString("imdb_id").takeIf { it.isNotBlank() && it != "null" }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** IMDb-cijfer en Rotten Tomatoes-percentage via OMDb (optionele gratis sleutel). */
    suspend fun scores(imdbId: String, omdbKey: String): OmdbScores? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("https://www.omdbapi.com/?i=$imdbId&apikey=${enc(omdbKey.trim())}")
                .header("User-Agent", USER_AGENT).build()
            val o = Repo.http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use null
                JSONObject(r.body?.string().orEmpty())
            } ?: return@withContext null
            if (o.optString("Response") == "False") return@withContext null
            val imdb = o.optString("imdbRating").toDoubleOrNull()
            var rt: Int? = null
            val arr = o.optJSONArray("Ratings")
            if (arr != null) for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                if (r.optString("Source") == "Rotten Tomatoes") rt = r.optString("Value").removeSuffix("%").toIntOrNull()
            }
            val ms = o.optString("Metascore").toIntOrNull()
            val rated = o.optString("Rated").takeIf { it.isNotBlank() && it != "N/A" && it != "Not Rated" && it != "Unrated" } ?: "-"
            OmdbScores(imdb, rt, ms, rated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** Posters voor de welkomstpagina (trending en populair), gehusseld. */
    suspend fun posterWall(): List<String> = withContext(Dispatchers.IO) {
        val out = LinkedHashSet<String>()
        try {
            for (path in listOf("trending/movie/week", "trending/tv/week", "movie/popular", "tv/popular")) {
                for (page in 1..2) {
                    val arr = get(path, "&page=$page").optJSONArray("results") ?: continue
                    for (i in 0 until arr.length()) {
                        arr.getJSONObject(i).s("poster_path")?.let { out += IMG + "w342" + it }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // geen posters beschikbaar
        }
        out.toList().shuffled()
    }

    /** Trending van deze week (twee pagina's). */
    suspend fun trending(movie: Boolean): List<Trend> = withContext(Dispatchers.IO) {
        val kind = if (movie) "movie" else "tv"
        val out = mutableListOf<Trend>()
        try {
            for (page in 1..2) {
                val arr = get("trending/$kind/week", "&page=$page").optJSONArray("results") ?: break
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out += Trend(
                        id = o.optInt("id"),
                        title = o.optString(if (movie) "title" else "name"),
                        original = o.optString(if (movie) "original_title" else "original_name"),
                        year = o.optString(if (movie) "release_date" else "first_air_date").take(4).ifBlank { null },
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // geen trending beschikbaar
        }
        out
    }

    /** YouTube-sleutel van de trailer, of null. */
    suspend fun trailerKey(movie: Boolean, id: Int): String? = withContext(Dispatchers.IO) {
        try {
            val arr = get((if (movie) "movie" else "tv") + "/$id/videos", "&include_video_language=nl,en,null").optJSONArray("results") ?: return@withContext null
            var best: String? = null
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("site") != "YouTube") continue
                if (o.optString("type") == "Trailer") return@withContext o.optString("key")
                if (best == null && o.optString("type") == "Teaser") best = o.optString("key")
            }
            best
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** Een TMDB-lijst (populair, top, een genre…) met een aantal pagina's. */
    suspend fun list(movie: Boolean, path: String, query: String, pages: Int): List<Trend> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Trend>()
        try {
            for (page in 1..pages) {
                val arr = permits.withPermit { get(path, "$query&page=$page") }.optJSONArray("results") ?: break
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out += Trend(
                        id = o.optInt("id"),
                        title = o.optString(if (movie) "title" else "name"),
                        original = o.optString(if (movie) "original_title" else "original_name"),
                        year = o.optString(if (movie) "release_date" else "first_air_date").take(4).ifBlank { null },
                        poster = o.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }?.let { IMG + "w342" + it },
                        rating = o.optDouble("vote_average", 0.0),
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // lijst niet beschikbaar
        }
        out
    }

    /** Titel, beschrijving en still per aflevering van één seizoen. */
    suspend fun season(tvId: Int, season: Int): Map<Int, EpMeta> = withContext(Dispatchers.IO) {
        permits.withPermit {
            try {
                val arr = get("tv/$tvId/season/$season").optJSONArray("episodes") ?: JSONArray()
                val map = HashMap<Int, EpMeta>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    map[o.optInt("episode_number")] = EpMeta(
                        name = o.optString("name"),
                        overview = o.optString("overview"),
                        still = o.s("still_path")?.let { IMG + "w300" + it },
                        runtime = o.optInt("runtime").takeIf { it > 0 },
                        airDate = o.s("air_date"),
                    )
                }
                map
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyMap()
            }
        }
    }
}
