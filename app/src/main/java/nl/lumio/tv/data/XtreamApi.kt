package nl.lumio.tv.data

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

const val USER_AGENT = "LumioTV/0.1"

internal fun JSONObject.s(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }

internal fun JSONObject.d(key: String): Double = optString(key, "0").toDoubleOrNull() ?: 0.0

internal fun JSONObject.l(key: String): Long = optString(key, "0").toLongOrNull() ?: 0L

class XtreamApi(
    server: String,
    private val user: String,
    private val pass: String,
    private val http: OkHttpClient,
) {
    private val base = normalize(server)

    companion object {
        fun normalize(input: String): String {
            var t = input.trim().trimEnd('/')
            if (!t.startsWith("http://") && !t.startsWith("https://")) t = "http://$t"
            return t
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun call(action: String? = null, extra: String = ""): String {
        val url = buildString {
            append(base)
            append("/player_api.php?username=").append(enc(user))
            append("&password=").append(enc(pass))
            if (action != null) append("&action=").append(action)
            append(extra)
        }
        val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Server antwoordde met code ${r.code}")
            return r.body?.string().orEmpty()
        }
    }

    private fun array(action: String, extra: String = ""): JSONArray =
        try {
            JSONArray(call(action, extra))
        } catch (e: JSONException) {
            JSONArray()
        }

    fun authenticate(): AccountInfo {
        val json = try {
            JSONObject(call())
        } catch (e: JSONException) {
            throw IOException("Ongeldig antwoord van de server. Controleer het serveradres.")
        }
        val info = json.optJSONObject("user_info")
            ?: throw IOException("Ongeldig antwoord van de server. Controleer het serveradres.")
        if (info.optString("auth") != "1") {
            throw IOException("Inloggen mislukt. Controleer gebruikersnaam en wachtwoord.")
        }
        val status = info.optString("status")
        if (status.isNotEmpty() && !status.equals("Active", ignoreCase = true)) {
            throw IOException("Het account is niet actief ($status).")
        }
        val fm = info.optJSONArray("allowed_output_formats")
        val formats = buildList { if (fm != null) for (i in 0 until fm.length()) add(fm.optString(i)) }
        return AccountInfo(
            status = status.ifEmpty { "Active" },
            createdAt = info.l("created_at").takeIf { it > 0 },
            expiresAt = info.l("exp_date").takeIf { it > 0 },
            activeConnections = info.optString("active_cons", "0").toIntOrNull() ?: 0,
            maxConnections = info.optString("max_connections", "0").toIntOrNull() ?: 0,
            formats = formats,
        )
    }

    private fun categories(action: String): List<Category> {
        val a = array(action)
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            Category(o.optString("category_id"), o.optString("category_name"))
        }
    }

    fun liveCategories() = categories("get_live_categories")
    fun movieCategories() = categories("get_vod_categories")
    fun showCategories() = categories("get_series_categories")

    fun channels(): List<Channel> {
        val a = array("get_live_streams")
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            val id = o.optString("stream_id")
            Channel(
                id = id,
                name = o.optString("name"),
                logo = o.s("stream_icon"),
                categoryId = o.optString("category_id"),
                url = "$base/live/$user/$pass/$id.m3u8",
                epgId = o.s("epg_channel_id"),
            )
        }
    }

    fun movies(): List<Movie> {
        val a = array("get_vod_streams")
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            val id = o.optString("stream_id")
            val ext = o.optString("container_extension").ifBlank { "mp4" }
            Movie(
                id = id,
                name = o.optString("name"),
                poster = o.s("stream_icon"),
                rating = o.d("rating"),
                categoryId = o.optString("category_id"),
                url = "$base/movie/$user/$pass/$id.$ext",
                added = o.l("added"),
                year = o.s("year"),
            )
        }
    }

    fun shows(): List<Show> {
        val a = array("get_series")
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            Show(
                id = o.optString("series_id"),
                name = o.optString("name"),
                cover = o.s("cover"),
                rating = o.d("rating"),
                categoryId = o.optString("category_id"),
                plot = o.s("plot"),
                added = o.l("last_modified"),
            )
        }
    }

    fun episodes(seriesId: String): List<Episode> {
        val json = JSONObject(call("get_series_info", "&series_id=$seriesId"))
        val eps = json.optJSONObject("episodes") ?: return emptyList()
        val out = mutableListOf<Episode>()
        for (seasonKey in eps.keys()) {
            val arr = eps.optJSONArray(seasonKey) ?: continue
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                val info = e.optJSONObject("info")
                val id = e.optString("id")
                val ext = e.optString("container_extension").ifBlank { "mp4" }
                val number = e.optString("episode_num").toIntOrNull() ?: (i + 1)
                out += Episode(
                    id = id,
                    title = e.optString("title").ifBlank { "Aflevering $number" },
                    season = e.optString("season").toIntOrNull() ?: seasonKey.toIntOrNull() ?: 1,
                    number = number,
                    url = "$base/series/$user/$pass/$id.$ext",
                    plot = info?.s("plot"),
                    image = info?.s("movie_image"),
                )
            }
        }
        return out.sortedWith(compareBy({ it.season }, { it.number }))
    }

    /** De volledige gids van een zender (bijna alle servers leveren hiermee een hele dag). */
    fun fullEpg(streamId: String): List<EpgItem> = parseEpg(call("get_simple_data_table", "&stream_id=$streamId"))

    fun shortEpg(streamId: String, limit: Int = 3): List<EpgItem> =
        parseEpg(call("get_short_epg", "&stream_id=$streamId&limit=$limit"))

    private fun parseEpg(text: String): List<EpgItem> {
        val json = JSONObject(text)
        val a = json.optJSONArray("epg_listings") ?: return emptyList()
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            EpgItem(
                title = decode(o.optString("title")),
                start = o.optString("start_timestamp").toLongOrNull() ?: 0L,
                end = o.optString("stop_timestamp").toLongOrNull() ?: 0L,
                description = decode(o.optString("description")),
            )
        }
    }

    private fun decode(s: String): String =
        try {
            String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8)
        } catch (e: Exception) {
            s
        }
}
