package nl.lumio.tv.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.lumio.tv.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** Een lopende koppeling: de gebruiker voert `code` in op `url`. */
class PairInfo(val service: String, val code: String, val url: String, val deviceCode: String, val interval: Int, val expiresAt: Long)

/** Koppelingen met Trakt, Simkl (koppelcode via de website) en MDBList (API-sleutel). */
object Sync {
    const val TRAKT = "trakt"
    const val SIMKL = "simkl"
    const val MDBLIST = "mdblist"

    /** Verhoogt bij elke wijziging, zodat schermen opnieuw tekenen. */
    var version by mutableIntStateOf(0)
        private set

    fun label(service: String) = when (service) {
        TRAKT -> "Trakt"
        SIMKL -> "Simkl"
        else -> "MDBList"
    }

    fun configured(service: String) = when (service) {
        TRAKT -> BuildConfig.TRAKT_CLIENT_ID.isNotBlank() && BuildConfig.TRAKT_CLIENT_SECRET.isNotBlank()
        SIMKL -> BuildConfig.SIMKL_CLIENT_ID.isNotBlank()
        else -> true
    }

    fun connected(service: String): Boolean {
        version // lees, zodat de aanroeper herschrijft bij een wijziging
        return Repo.sget("sync_$service", "").isNotBlank()
    }

    fun token(service: String): String = Repo.sget("sync_$service", "")

    fun disconnect(service: String) {
        Repo.sput("sync_$service", "")
        version++
    }

    private fun save(service: String, token: String) {
        Repo.sput("sync_$service", token)
        version++
    }

    private val json = "application/json".toMediaType()
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    private fun traktReq(url: String) = Request.Builder().url(url)
        .header("Authorization", "Bearer ${token(TRAKT)}")
        .header("trakt-api-version", "2")
        .header("trakt-api-key", BuildConfig.TRAKT_CLIENT_ID)
        .header("User-Agent", "LumioTV")

    private fun simklReq(url: String) = Request.Builder().url(url)
        .header("Authorization", "Bearer ${token(SIMKL)}")
        .header("simkl-api-key", BuildConfig.SIMKL_CLIENT_ID)
        .header("User-Agent", "LumioTV")

    private fun refreshTrakt(): Boolean {
        val refresh = Repo.sget("sync_trakt_refresh", "")
        if (refresh.isBlank()) return false
        val body = JSONObject().put("refresh_token", refresh).put("client_id", BuildConfig.TRAKT_CLIENT_ID)
            .put("client_secret", BuildConfig.TRAKT_CLIENT_SECRET).put("redirect_uri", "urn:ietf:wg:oauth:2.0:oob")
            .put("grant_type", "refresh_token").toString().toRequestBody(json)
        val req = Request.Builder().url("https://api.trakt.tv/oauth/token").post(body).header("User-Agent", "LumioTV").build()
        return Repo.http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return@use false
            val o = JSONObject(r.body?.string().orEmpty())
            save(TRAKT, o.getString("access_token"))
            Repo.sput("sync_trakt_refresh", o.optString("refresh_token"))
            true
        }
    }

    /** Roept Trakt aan en probeert na een 401 één keer opnieuw met een vernieuwde sleutel. */
    private fun traktCall(make: () -> Request): Pair<Int, String> {
        fun run() = Repo.http.newCall(make()).execute().use { it.code to it.body?.string().orEmpty() }
        var r = run()
        if (r.first == 401 && refreshTrakt()) r = run()
        return r
    }

    private fun historyBody(tmdb: Int, season: Int, episode: Int): JSONObject {
        val ids = JSONObject().put("tmdb", tmdb)
        return if (season > 0 && episode > 0) {
            JSONObject().put("shows", JSONArray().put(JSONObject().put("ids", ids)
                .put("seasons", JSONArray().put(JSONObject().put("number", season)
                    .put("episodes", JSONArray().put(JSONObject().put("number", episode)))))))
        } else {
            JSONObject().put("movies", JSONArray().put(JSONObject().put("ids", ids)))
        }
    }

    /** Stuurt een film (season/episode = 0) of aflevering als bekeken (of weer niet bekeken) naar de gekoppelde diensten. */
    fun push(tmdb: Int, season: Int, episode: Int, add: Boolean) {
        val path = if (add) "sync/history" else "sync/history/remove"
        if (connected(TRAKT)) scope.launch {
            runCatching {
                val body = historyBody(tmdb, season, episode).toString().toRequestBody(json)
                traktCall { traktReq("https://api.trakt.tv/$path").post(body).header("Content-Type", "application/json").build() }
            }
        }
        if (connected(SIMKL)) scope.launch {
            runCatching {
                val body = historyBody(tmdb, season, episode).toString().toRequestBody(json)
                Repo.http.newCall(simklReq("https://api.simkl.com/$path").post(body).build()).execute().close()
            }
        }
    }

    /** Haalt alles op wat je al bekeken hebt en zet daar direct een vinkje bij. */
    suspend fun pullAll() = withContext(Dispatchers.IO) {
        val keys = mutableSetOf<String>()
        if (connected(TRAKT)) runCatching {
            val (c1, t1) = traktCall { traktReq("https://api.trakt.tv/sync/watched/movies").build() }
            if (c1 == 200) {
                val a = JSONArray(t1)
                for (i in 0 until a.length()) a.getJSONObject(i).optJSONObject("movie")?.optJSONObject("ids")?.optInt("tmdb", 0)?.takeIf { it > 0 }?.let { keys += "m:$it" }
            }
            val (c2, t2) = traktCall { traktReq("https://api.trakt.tv/sync/watched/shows").build() }
            if (c2 == 200) addShows(JSONArray(t2), keys)
        }
        if (connected(SIMKL)) runCatching {
            Repo.http.newCall(simklReq("https://api.simkl.com/sync/all-items/movies/completed").build()).execute().use { r ->
                if (!r.isSuccessful) return@use
                val a = JSONObject(r.body?.string().orEmpty()).optJSONArray("movies") ?: return@use
                for (i in 0 until a.length()) {
                    a.getJSONObject(i).optJSONObject("movie")?.optJSONObject("ids")?.optString("tmdb")?.toIntOrNull()?.let { keys += "m:$it" }
                }
            }
            Repo.http.newCall(simklReq("https://api.simkl.com/sync/all-items/shows/?episode_watched_at=yes").build()).execute().use { r ->
                if (!r.isSuccessful) return@use
                val a = JSONObject(r.body?.string().orEmpty()).optJSONArray("shows") ?: return@use
                addShows(a, keys)
            }
        }
        if (keys.isNotEmpty()) Repo.mergeWatched(keys)
    }

    /** Leest series met seizoenen en afleveringen (Trakt- en Simkl-indeling zijn hier gelijk). */
    private fun addShows(a: JSONArray, keys: MutableSet<String>) {
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val ids = o.optJSONObject("show")?.optJSONObject("ids") ?: continue
            val id = ids.optString("tmdb").toIntOrNull() ?: continue
            val seasons = o.optJSONArray("seasons") ?: continue
            for (s in 0 until seasons.length()) {
                val so = seasons.getJSONObject(s)
                val sn = so.optInt("number")
                val eps = so.optJSONArray("episodes") ?: continue
                for (e in 0 until eps.length()) keys += "e:$id:$sn:${eps.getJSONObject(e).optInt("number")}"
            }
        }
    }

    /** Vraagt een koppelcode aan. Geeft null als het niet lukt. */
    suspend fun begin(service: String): PairInfo? = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            when (service) {
                TRAKT -> {
                    val body = JSONObject().put("client_id", BuildConfig.TRAKT_CLIENT_ID).toString().toRequestBody(json)
                    val req = Request.Builder().url("https://api.trakt.tv/oauth/device/code").post(body)
                        .header("User-Agent", "LumioTV").build()
                    Repo.http.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) return@use null
                        val o = JSONObject(r.body?.string().orEmpty())
                        PairInfo(service, o.getString("user_code"), o.optString("verification_url", "https://trakt.tv/activate"),
                            o.getString("device_code"), o.optInt("interval", 5), now + o.optInt("expires_in", 600) * 1000L)
                    }
                }
                SIMKL -> {
                    val req = Request.Builder().url("https://api.simkl.com/oauth/pin?client_id=${BuildConfig.SIMKL_CLIENT_ID}")
                        .header("User-Agent", "LumioTV").build()
                    Repo.http.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) return@use null
                        val o = JSONObject(r.body?.string().orEmpty())
                        val code = o.getString("user_code")
                        PairInfo(service, code, o.optString("verification_url", "https://simkl.com/pin/"),
                            code, o.optInt("interval", 5), now + o.optInt("expires_in", 900) * 1000L)
                    }
                }
                else -> null
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** Vraagt of de code al is ingevoerd. Geeft "ok", "pending" of een foutmelding terug. */
    suspend fun poll(p: PairInfo): String = withContext(Dispatchers.IO) {
        try {
            when (p.service) {
                TRAKT -> {
                    val body = JSONObject().put("code", p.deviceCode)
                        .put("client_id", BuildConfig.TRAKT_CLIENT_ID).put("client_secret", BuildConfig.TRAKT_CLIENT_SECRET)
                        .toString().toRequestBody(json)
                    val req = Request.Builder().url("https://api.trakt.tv/oauth/device/token").post(body)
                        .header("User-Agent", "LumioTV").build()
                    Repo.http.newCall(req).execute().use { r ->
                        when (r.code) {
                            200 -> {
                                val o = JSONObject(r.body?.string().orEmpty())
                                save(TRAKT, o.getString("access_token"))
                                Repo.sput("sync_trakt_refresh", o.optString("refresh_token"))
                                "ok"
                            }
                            400, 429 -> "pending"
                            410 -> "De code is verlopen."
                            418 -> "De koppeling is geweigerd."
                            else -> "Koppelen mislukt (code ${r.code})."
                        }
                    }
                }
                SIMKL -> {
                    val req = Request.Builder().url("https://api.simkl.com/oauth/pin/${p.deviceCode}?client_id=${BuildConfig.SIMKL_CLIENT_ID}")
                        .header("User-Agent", "LumioTV").build()
                    Repo.http.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) return@use "Koppelen mislukt (code ${r.code})."
                        val o = JSONObject(r.body?.string().orEmpty())
                        val tok = o.optString("access_token")
                        if (o.optString("result") == "OK" && tok.isNotBlank()) {
                            save(SIMKL, tok)
                            "ok"
                        } else {
                            "pending"
                        }
                    }
                }
                else -> "Onbekende dienst."
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            "pending" // tijdelijk netwerkprobleem: later opnieuw proberen
        }
    }

    /** MDBList werkt met een API-sleutel (van mdblist.com, onder je instellingen). */
    suspend fun connectMdbList(key: String): String? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("https://api.mdblist.com/user?apikey=${java.net.URLEncoder.encode(key.trim(), "UTF-8")}")
                .header("User-Agent", "LumioTV").build()
            Repo.http.newCall(req).execute().use { r ->
                if (r.isSuccessful) {
                    save(MDBLIST, key.trim())
                    null
                } else {
                    "Die sleutel werkt niet (code ${r.code})."
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            "Verbinden mislukt: ${e.message ?: "onbekende fout"}"
        }
    }
}
