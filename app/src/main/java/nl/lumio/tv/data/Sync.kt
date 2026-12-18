package nl.lumio.tv.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.lumio.tv.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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
