package nl.lumio.tv.data

import nl.lumio.tv.BuildConfig

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object Repo {
    private lateinit var prefs: SharedPreferences
    private lateinit var metaFile: File

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    /** Alle playlists. Ids van zenders, films, series en mappen beginnen met het id van hun playlist ("p1~123"). */
    val sources = mutableStateListOf<Source>()
    val source: Source? get() = sources.firstOrNull()
    /** Playlist die in Verbindingen is gekozen om te bewerken; null = nieuwe playlist. */
    var editingId by mutableStateOf<String?>(null)
    private val apis = HashMap<String, XtreamApi>()
    val accounts = mutableStateMapOf<String, AccountInfo>()

    fun sourceName(sid: String): String =
        sources.firstOrNull { it.id == sid }?.let { it.name.ifBlank { it.username }.ifBlank { null } } ?: "Playlist"
    /** Is het laden van déze playlist mislukt? Bij meerdere playlists staat de naam voor de foutmelding. */
    fun loadFailedFor(sid: String): Boolean {
        val e = error ?: return false
        return sources.size <= 1 || e.contains(sourceName(sid) + ":")
    }
    fun sourceOf(id: String): String = id.substringBefore('~', "")
    fun rawId(id: String): String = id.substringAfter('~')
    fun newSourceId(): String { var n = 1; while (sources.any { it.id == "p$n" }) n++; return "p$n" }
    var catalog by mutableStateOf(Catalog())
    var account by mutableStateOf<AccountInfo?>(null)

    // Voortgang van het bijwerken (playlist/EPG); de balk rechtsboven toont dit.
    var expiryNotice by mutableStateOf<String?>(null)
    var expiryDate by mutableStateOf("")
    var expiryUrgent by mutableStateOf(false)
    var expiryDays by mutableStateOf(0)
    private var expiryShown = false

    /** Toont (één keer per start) een melding als de playlist bijna verloopt. */
    private fun checkExpiry() {
        if (expiryShown) return
        // Kies de playlist die het eerst verloopt (van alle playlists met een einddatum).
        val (sid, exp) = sources.mapNotNull { src -> accounts[src.id]?.expiresAt?.let { src.id to it } }.minByOrNull { it.second } ?: return
        val ms = exp * 1000
        val days = Math.floorDiv(ms - System.currentTimeMillis(), 86_400_000L)
        val limit = 7L
        if (days > limit) return
        expiryShown = true
        expiryUrgent = days <= 3
        expiryDays = days.coerceAtLeast(0L).toInt()
        val who = if (sources.size > 1) sourceName(sid) else "Playlist"
        expiryDate = "Verloopt op " + java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale("nl", "NL")).format(java.util.Date(ms))
        expiryNotice = when {
            ms < System.currentTimeMillis() -> "$who is verlopen"
            days <= 0L -> "$who verloopt vandaag"
            days == 1L -> "$who verloopt morgen"
            else -> "$who verloopt over $days dagen"
        }
    }

    /** Tekst voor onder het merk op het instellingenscherm, of null als de playlist geen einddatum heeft. */
    fun subscriptionText(): String? {
        val exp = sources.mapNotNull { accounts[it.id]?.expiresAt }.minOrNull() ?: return null
        val ms = exp * 1000
        val days = Math.floorDiv(ms - System.currentTimeMillis(), 86_400_000L)
        return when {
            ms < System.currentTimeMillis() -> "Abonnement verlopen"
            days <= 0L -> "Abonnement verloopt vandaag"
            days == 1L -> "Abonnement actief · nog 1 dag"
            else -> "Abonnement actief · nog $days dagen"
        }
    }

    // Melding over het abonnement van de Lumio-app zelf (voorlopig alleen te testen via Instellingen › Meldingen).
    var appExpiryNotice by mutableStateOf<String?>(null)
    var appExpiryDate by mutableStateOf("")
    var appExpiryDays by mutableStateOf(0)

    fun showAppExpiryTest(v: String) {
        val d = v.toIntOrNull()
        if (d == null) {
            appExpiryNotice = null
            return
        }
        val ms = System.currentTimeMillis() + d * 86_400_000L
        appExpiryDate = "Verloopt op " + java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale("nl", "NL")).format(java.util.Date(ms)) 
        appExpiryDays = d
        appExpiryNotice = null // opnieuw zetten zodat de melding ook verschijnt als dezelfde keuze nog eens gekozen wordt
        appExpiryNotice = if (d == 1) "Lumio-abonnement verloopt morgen" else "Lumio-abonnement: nog $d dagen"
    }

    var syncText by mutableStateOf<String?>(null)
    var syncProgress by mutableStateOf(0f)
    var syncDone by mutableStateOf(false)

    private var syncGen = 0
    private val syncScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

    private fun syncStart(text: String) {
        syncGen++
        syncText = text
        syncProgress = 0f
        syncDone = false
    }

    /** Bij 100% laat de ring even zijn laatste stukje lopen en verdwijnt de status daarna; er komt geen aparte "Bijgewerkt"-melding. Start er intussen een nieuwe ronde (bijvoorbeeld de TV-gids na de playlist), dan blijft die staan. */
    private fun syncFinish(ok: Boolean) {
        if (ok) {
            syncProgress = 1f
            val gen = syncGen
            syncScope.launch {
                kotlinx.coroutines.delay(600)
                if (gen == syncGen) {
                    syncText = null
                    syncDone = false
                }
            }
        } else {
            syncText = null
        }
    }

    /** Haalt de TV-gids van de eerste zenders opnieuw op, met voortgang. */
    suspend fun refreshEpg() {
        if (apis.isEmpty()) return
        syncStart("TV-gids wordt bijgewerkt")
        try {
            epgCache.clear()
            epgFailed.clear()
            val chunks = catalog.channels.take(60).chunked(6)
            coroutineScope {
                chunks.forEachIndexed { i, grp ->
                    grp.map { async { epg(it, 3) } }.forEach { it.await() }
                    syncProgress = (i + 1f) / chunks.size
                }
            }
            sput("last_epg", System.currentTimeMillis().toString())
            syncFinish(true)
        } catch (e: CancellationException) {
            sput("last_epg", System.currentTimeMillis().toString())
            syncFinish(false)
            throw e
        } catch (e: Exception) {
            sput("last_epg", System.currentTimeMillis().toString())
            syncFinish(false)
        }
    }
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    val profiles = mutableStateListOf<Profile>()
    var activeProfile by mutableStateOf<Profile?>(null)
    /** Backdrop van de huidige hero-slide; vormt de wazige achtergrond van de hele app. */
    var ambient by mutableStateOf<String?>(null)
    var profilePicked by mutableStateOf(false)
    var wallPosters by mutableStateOf<List<String>>(emptyList())

    /** Live TV: "list" (lijst met preview) of "guide" (TV-gids). */
    var liveView by mutableStateOf("list")
    var liveFolder by mutableStateOf<String?>(null)
    var liveSelected by mutableStateOf<String?>(null)
    var liveSidebar by mutableStateOf(false)
    private val epgCache = ConcurrentHashMap<String, Pair<Long, List<EpgItem>>>()

    var tmdbKey by mutableStateOf("")
    var omdbKey by mutableStateOf("")
    var dynamicBg by mutableStateOf(true)
    /** Wazige hero-slide als achtergrond van de hele app. */
    var ambientOn by mutableStateOf(true)
    private val scoreDone: MutableSet<String> = ConcurrentHashMap.newKeySet()
    /** Dezelfde film of serie komt maar één keer voor, ook als hij in meerdere kwaliteiten of playlists staat. */
    var uniqueMovies by mutableStateOf<List<Movie>>(emptyList())
    var uniqueShows by mutableStateOf<List<Show>>(emptyList())
    val moviesUnique: List<Movie> get() = uniqueMovies.ifEmpty { catalog.movies }
    val showsUnique: List<Show> get() = uniqueShows.ifEmpty { catalog.shows }
    /** Eigen categorieën (Populair, Top, genres): TMDB-lijsten, gekoppeld aan wat in je playlist staat. "tmdb:"-items staan niet in je playlist. */
    var movieCols by mutableStateOf<Map<String, List<Movie>>>(emptyMap())
    var showCols by mutableStateOf<Map<String, List<Show>>>(emptyMap())

    @Volatile var movieIdx: Map<String, List<Movie>> = emptyMap()
    @Volatile var showIdx: Map<String, List<Show>> = emptyMap()
    @Volatile var movieTitleIdx: Map<String, Movie> = emptyMap()
    @Volatile var showTitleIdx: Map<String, Show> = emptyMap()

    fun versionKey(name: String, year: String?): String {
        val c = TitleCleaner.clean(name)
        return TitleCleaner.norm(c.title) + (year ?: c.year ?: "")
    }

    /** Dezelfde film maar één keer: gelijke titel en jaar (of een versie zonder jaar) tellen als dubbel. */
    private fun dedupeMovies(list: List<Movie>): List<Movie> {
        val seen = HashMap<String, MutableSet<String>>()
        val out = ArrayList<Movie>()
        for (m in list) {
            val c = TitleCleaner.clean(m.name)
            val t = TitleCleaner.norm(c.title)
            val y = c.year ?: m.year?.take(4)?.takeIf { it.length == 4 } ?: ""
            val years = seen.getOrPut(t) { mutableSetOf() }
            val ok = years.isEmpty() || (y.isNotEmpty() && "" !in years && y !in years)
            if (ok) {
                years += y
                out += m
            }
        }
        return out
    }

    private fun dedupeShows(list: List<Show>): List<Show> {
        val seen = HashSet<String>()
        return list.filter { seen.add(TitleCleaner.norm(TitleCleaner.clean(it.name).title)) }
    }

    fun catLabel(id: String, raw: String): String =
        sget("catname_$id", "").ifBlank { if (sbool("clean_titles", true)) TitleCleaner.category(raw) else raw }

    /** Mapnaam voor films/series zoals getoond (opgeschoond als "Titels opschonen" aanstaat). */
    fun catName(raw: String?): String? = raw?.let { if (sbool("clean_titles", true)) TitleCleaner.category(it) else it }

    var trendingMovies by mutableStateOf<List<Movie>>(emptyList())
        private set
    var trendingShows by mutableStateOf<List<Show>>(emptyList())
        private set

    val continueWatching = mutableStateListOf<WatchItem>()
    val recentChannelIds = mutableStateListOf<String>()

    /** TMDB-gegevens die al zijn opgehaald, op sleutel (zie [metaKey]). */
    val metas = mutableStateMapOf<String, Meta>()
    private val misses: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val inflight: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private var unsaved = 0


    lateinit var appContext: Context
        private set

    private var initialized = false

    fun init(ctx: Context) {
        // De activity kan opnieuw worden gemaakt terwijl Repo al bestaat (terugkeren uit een andere speler, systeemwijziging).
        // Opnieuw inladen zou playlists en profielen dubbel aan de lijsten toevoegen.
        if (initialized) return
        initialized = true
        appContext = ctx.applicationContext
        prefs = ctx.getSharedPreferences("lumio", Context.MODE_PRIVATE)
        metaFile = File(ctx.filesDir, "tmdb_cache.json")
        val saved = prefs.getString("sources", null)
        if (saved != null) {
            val arr = JSONArray(saved)
            for (k in 0 until arr.length()) {
                val o = arr.getJSONObject(k)
                sources += Source(o.optString("type"), o.optString("server"), o.optString("username"), o.optString("password"), o.optString("m3u"), o.optString("name"), o.optString("id", "p${k + 1}"))
            }
        } else {
            prefs.getString("type", null)?.let { type ->
                sources += Source(
                    type = type,
                    server = prefs.getString("server", "").orEmpty(),
                    username = prefs.getString("username", "").orEmpty(),
                    password = prefs.getString("password", "").orEmpty(),
                    m3uUrl = prefs.getString("m3u", "").orEmpty(),
                    name = prefs.getString("pl_name", "").orEmpty(),
                    id = "p1",
                )
            }
        }
        tmdbKey = BuildConfig.TMDB_API_KEY
        Tmdb.apiKey = tmdbKey
        omdbKey = BuildConfig.OMDB_API_KEY
        dynamicBg = prefs.getBoolean("dynbg", true)
        ambientOn = true // hoort vast bij het thema Frosted glass
        liveView = prefs.getString("liveview", "list") ?: "list"
        prefs.all.forEach { (k, v) -> if (k.startsWith("set_") && v is String) settings[k.removePrefix("set_")] = v }
        loadProfiles()
        autoProfileId = prefs.getString("auto_profile", null)
        loadMetaCache()
        // Dubbele playlists of profielen (zelfde id) uit eerdere versies opruimen.
        if (sources.distinctBy { it.id }.size != sources.size) {
            val clean = sources.distinctBy { it.id }
            sources.clear(); sources.addAll(clean)
            persistSources()
        }
        if (profiles.distinctBy { it.id }.size != profiles.size) {
            val clean = profiles.distinctBy { it.id }
            profiles.clear(); profiles.addAll(clean)
            saveProfiles()
        }
        // Automatisch inloggen: het gekozen standaardprofiel direct openen.
        autoProfileId?.let { id -> profiles.firstOrNull { it.id == id }?.let { selectProfile(it) } }
    }

    /** Het profiel dat bij het starten automatisch wordt geopend (maximaal één). */
    var autoProfileId by mutableStateOf<String?>(null)
        private set

    fun setAutoProfile(p: Profile, on: Boolean) {
        autoProfileId = if (on) p.id else null
        prefs.edit().apply { if (on) putString("auto_profile", p.id) else remove("auto_profile") }.apply()
    }

    /** Alles in Verder kijken van een profiel (nieuwste eerst), zonder dat profiel te activeren. */
    fun watchingFor(p: Profile): List<WatchItem> {
        val text = prefs.getString("progress_" + p.id, null) ?: return emptyList()
        return try {
            val arr = JSONArray(text)
            List(minOf(arr.length(), 8)) { i ->
                val o = arr.getJSONObject(i)
                WatchItem(
                    key = o.optString("key"), title = o.optString("title"), subtitle = o.optString("subtitle"),
                    url = o.optString("url"), image = o.s("image"), positionMs = o.optLong("pos"), durationMs = o.optLong("dur"),
                    tmdb = if (o.isNull("tmdb")) null else o.optInt("tmdb"), season = o.optInt("season"), episode = o.optInt("episode"),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun lastWatchedFor(p: Profile): WatchItem? = watchingFor(p).firstOrNull()

    /** Nieuwe, populaire films en series uit de playlist: alternatief voor profielen zonder Verder kijken. */
    suspend fun newestFor(): List<WatchItem> {
        val picks = ArrayList<Triple<Boolean, String, String?>>()
        val m = trendingMovies.take(4)
        val sh = trendingShows.take(4)
        for (i in 0 until maxOf(m.size, sh.size)) {
            m.getOrNull(i)?.let { picks.add(Triple(true, it.name, it.poster)) }
            sh.getOrNull(i)?.let { picks.add(Triple(false, it.name, it.cover)) }
        }
        if (picks.isEmpty()) return emptyList()
        kotlinx.coroutines.withTimeoutOrNull(6_000) {
            coroutineScope { picks.map { (isMovie, n, _) -> async { runCatching { ensureMeta(isMovie, n) } } }.forEach { it.await() } }
        }
        return picks.map { (isMovie, n, img) ->
            val meta = metas[metaKey(isMovie, n)]
            WatchItem(
                key = "new:$n", title = meta?.title ?: n, subtitle = if (isMovie) "Film" else "Serie",
                url = "", image = meta?.backdrop ?: img, positionMs = 0, durationMs = 0,
            )
        }
    }

    /** TMDB-gegevens van een titel uit Verder kijken, voor beschrijving en extra info. */
    fun metaFor(w: WatchItem): Meta? = metas.values.firstOrNull { it.title == w.title }

    /** Liggend achtergrondbeeld van een titel als TMDB dat kent, anders het opgeslagen beeld. */
    fun backdropFor(w: WatchItem): String? = metas.values.firstOrNull { it.title == w.title }?.backdrop ?: w.image

    // ---- Profielen (altijd bewaard, los van de playlist) ---------------------------------

    private fun pk(base: String) = base + "_" + (activeProfile?.id ?: "none")

    private fun loadProfiles() {
        val text = prefs.getString("profiles", null) ?: return
        try {
            val arr = JSONArray(text)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                profiles += Profile(o.optString("id"), o.optString("name"), o.optInt("color"), o.optBoolean("kids", false), o.optString("avatar", ""))
            }
        } catch (e: Exception) {
            // beschadigde data negeren
        }
    }

    private fun saveProfiles() {
        val arr = JSONArray()
        profiles.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color).put("kids", it.kids).put("avatar", it.avatar)) }
        prefs.edit().putString("profiles", arr.toString()).apply()
    }

    fun addProfile(name: String, color: Int, kids: Boolean = false, avatar: String = ""): Profile {
        val p = Profile(System.currentTimeMillis().toString(), name.trim(), color, kids, avatar)
        profiles += p
        saveProfiles()
        return p
    }

    fun updateProfile(p: Profile, name: String, color: Int, kids: Boolean = p.kids, avatar: String = p.avatar) {
        val i = profiles.indexOfFirst { it.id == p.id }
        if (i < 0) return
        val np = p.copy(name = name.trim(), color = color, kids = kids, avatar = avatar)
        profiles[i] = np
        if (activeProfile?.id == p.id) activeProfile = np
        saveProfiles()
    }

    fun deleteProfile(p: Profile) {
        profiles.removeAll { it.id == p.id }
        if (autoProfileId == p.id) setAutoProfile(p, false)
        prefs.edit().apply { prefs.all.keys.filter { it.endsWith("_" + p.id) }.forEach { remove(it) } }.apply()
        if (activeProfile?.id == p.id) {
            activeProfile = null
            continueWatching.clear()
            recentChannelIds.clear()
        }
        saveProfiles()
    }

    /** Maakt een kopie van een profiel met al zijn instellingen, voortgang, favorieten en indeling. */
    fun duplicateProfile(p: Profile): Profile {
        val copy = Profile((System.currentTimeMillis() + 1).toString(), (p.name + " kopie").take(20), p.color, p.kids, p.avatar)
        val suffix = "_" + p.id
        val ed = prefs.edit()
        prefs.all.forEach { (k, v) ->
            if (k.endsWith(suffix)) {
                val nk = k.removeSuffix(suffix) + "_" + copy.id
                when (v) {
                    is String -> ed.putString(nk, v)
                    is Boolean -> ed.putBoolean(nk, v)
                    is Int -> ed.putInt(nk, v)
                    is Long -> ed.putLong(nk, v)
                    is Float -> ed.putFloat(nk, v)
                }
            }
        }
        ed.apply()
        layouts.keys.filter { it.endsWith(suffix) }.forEach { k -> layouts[k.removeSuffix(suffix) + "_" + copy.id] = layouts[k].orEmpty() }
        profiles += copy
        saveProfiles()
        return copy
    }

    /** Kiest een profiel en laadt zijn eigen "Verder kijken" en recente zenders. */
    fun selectProfile(p: Profile) {
        activeProfile = p
        continueWatching.clear()
        recentChannelIds.clear()
        prefs.getString(pk("recent"), null)?.split(',')?.filter { it.isNotBlank() }?.let { recentChannelIds.addAll(it) }
        loadProgress()
        profilePicked = true
        CoroutineScope(Dispatchers.IO).launch { runCatching { checkNextUps() } }
    }

    // ---- Indeling van rijen (per profiel en per scherm) ----------------------------------

    val layouts = mutableStateMapOf<String, List<RowPref>>()

    private fun lk(screen: String) = "layout_${screen}_${activeProfile?.id ?: "none"}"

    private fun readLayout(key: String): List<RowPref>? {
        val text = prefs.getString(key, null) ?: return null
        return try {
            val arr = JSONArray(text)
            List(arr.length()) { i -> arr.getJSONObject(i).let { RowPref(it.optString("id"), it.optBoolean("v", true)) } }
        } catch (e: Exception) {
            null
        }
    }

    /** Opgeslagen volgorde en zichtbaarheid, aangevuld met nieuwe rijen (zichtbaar, achteraan). */
    fun rowPrefs(screen: String, defs: List<RowDef>): List<RowPref> {
        val key = lk(screen)
        val saved = layouts[key] ?: readLayout(key) ?: emptyList()
        val ids = defs.map { it.id }.toSet()
        val kept = saved.filter { it.id in ids }
        val known = kept.map { it.id }.toSet()
        val fresh = defs.filter { it.id !in known }.map { RowPref(it.id, !(it.id.startsWith("mcol:g") || it.id.startsWith("scol:g") || it.id.startsWith("pl:"))) }
        // Favorieten komt standaard direct onder Verder kijken.
        val fav = fresh.firstOrNull { it.id == "favorites" }
        val ci = kept.indexOfFirst { it.id == "continue" }
        if (fav != null && ci >= 0) return kept.take(ci + 1) + fav + kept.drop(ci + 1) + fresh.filter { it.id != "favorites" }
        return kept + fresh
    }

    fun saveRowPrefs(screen: String, list: List<RowPref>) {
        val key = lk(screen)
        layouts[key] = list
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("v", it.visible)) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun resetRowPrefs(screen: String) {
        val key = lk(screen)
        layouts.remove(key)
        prefs.edit().remove(key).apply()
    }

    suspend fun loadWall() {
        if (wallPosters.isNotEmpty() || tmdbKey.isBlank()) return
        wallPosters = Tmdb.posterWall()
    }

    // ---- Algemene instellingen (sleutel/waarde, blijven bewaard) --------------------------

    val settings = mutableStateMapOf<String, String>()

    fun sget(key: String, def: String): String = settings[key] ?: def
    fun sbool(key: String, def: Boolean): Boolean = (settings[key] ?: def.toString()) == "true"

    fun sput(key: String, value: String) {
        settings[key] = value
        prefs.edit().putString("set_$key", value).apply()
    }

    /** Interval voor automatisch vernieuwen in ms; null = alleen bij het opstarten. */
    /** Favorieten: sleutels als "m:<id>" (film) en "s:<id>" (serie). */
    val favorites by lazy {
        androidx.compose.runtime.mutableStateListOf<String>().also { l -> l.addAll(sget("favs", "").split("\n").filter { it.isNotBlank() }) }
    }

    fun toggleFav(key: String) {
        if (!favorites.remove(key)) favorites.add(key)
        sput("favs", favorites.joinToString("\n"))
    }

    fun autoInterval(key: String): Long? = when (sget(key, "start")) {
        "1h" -> 3_600_000L
        "3h" -> 3 * 3_600_000L
        "6h" -> 6 * 3_600_000L
        "12h" -> 12 * 3_600_000L
        "day" -> 24 * 3_600_000L
        else -> null
    }

    fun clearEpg() = epgCache.clear()

    private fun persistSources() {
        val arr = JSONArray()
        sources.forEach { arr.put(JSONObject().put("id", it.id).put("type", it.type).put("server", it.server).put("username", it.username).put("password", it.password).put("m3u", it.m3uUrl).put("name", it.name)) }
        prefs.edit().putString("sources", arr.toString()).apply()
    }

    /** Verwijdert alle playlists; de app toont daarna weer het welkomstscherm. Profielen blijven bestaan. */
    fun clearSource() {
        sources.clear()
        persistSources()
        catalog = Catalog()
        apis.clear()
        accounts.clear()
        epgCache.clear()
        account = null
    }

    /** Verwijdert één playlist en laat de rest staan. */
    fun removeSource(id: String) {
        sources.removeAll { it.id == id }
        persistSources()
        apis.remove(id)
        accounts.remove(id)
        account = sources.firstOrNull()?.let { accounts[it.id] }
        catalog = Catalog(
            liveCategories = catalog.liveCategories.filter { it.sourceId != id },
            channels = catalog.channels.filter { sourceOf(it.id) != id },
            movieCategories = catalog.movieCategories.filter { it.sourceId != id },
            movies = catalog.movies.filter { sourceOf(it.id) != id },
            showCategories = catalog.showCategories.filter { it.sourceId != id },
            shows = catalog.shows.filter { sourceOf(it.id) != id },
        )
        if (editingId == id) editingId = null
    }

    fun saveSource(s: Source) {
        val i = sources.indexOfFirst { it.id == s.id }
        if (i >= 0) sources[i] = s else sources += s
        persistSources()
    }

    fun saveTmdbKey(key: String) {
        val k = key.trim()
        prefs.edit().putString("tmdb", k).apply()
        tmdbKey = k.ifBlank { BuildConfig.TMDB_API_KEY }
        Tmdb.apiKey = tmdbKey
        misses.clear()
    }

    fun saveOmdbKey(key: String) {
        prefs.edit().putString("omdb", key.trim()).apply()
        omdbKey = key.trim().ifBlank { BuildConfig.OMDB_API_KEY }
        scoreDone.clear()
    }

    fun saveLiveView(v: String) {
        liveView = v
        prefs.edit().putString("liveview", v).apply()
    }

    fun saveAmbient(on: Boolean) {
        ambientOn = on
        prefs.edit().putBoolean("ambient", on).apply()
    }

    fun saveDynamicBg(on: Boolean) {
        dynamicBg = on
        prefs.edit().putBoolean("dynbg", on).apply()
    }

    /** Haalt IMDb- en Rotten Tomatoes-scores op voor één titel (alleen op detailschermen). */
    suspend fun ensureScores(movie: Boolean, rawName: String) {
        if (omdbKey.isBlank()) return
        val key = metaKey(movie, rawName)
        val m = metas[key] ?: return
        if (m.rated != null || !scoreDone.add(key)) return
        val id = m.imdbId ?: Tmdb.imdbId(movie, m.tmdbId) ?: return
        val s = Tmdb.scores(id, omdbKey) ?: return
        val now = metas[key] ?: m
        metas[key] = now.copy(imdbId = id, imdb = s.imdb ?: now.imdb, rt = s.rt ?: now.rt, metascore = s.metascore, rated = s.rated)
        persistMetaCache()
    }

    suspend fun load() {
        val list = sources.toList()
        if (list.isEmpty()) return
        loading = true
        error = null
        syncStart("Playlist wordt bijgewerkt")
        val total = list.size * 6f
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val tick = { syncProgress = 0.1f + 0.9f * done.incrementAndGet() / total }
        val failures = mutableListOf<String>()
        var merged = Catalog()
        try {
            withContext(Dispatchers.IO) {
                for (s in list) {
                    val sid = s.id
                    fun p(x: String) = "$sid~$x"
                    try {
                        if (s.type == "xtream") {
                            val a = XtreamApi(s.server, s.username, s.password, http)
                            accounts[sid] = a.authenticate()
                            apis[sid] = a
                            syncProgress = 0.1f
                            val r = coroutineScope {
                                val lc = async { a.liveCategories().also { tick() } }
                                val ch = async { a.channels().also { tick() } }
                                val mc = async { a.movieCategories().also { tick() } }
                                val mv = async { a.movies().also { tick() } }
                                val sc = async { a.showCategories().also { tick() } }
                                val sh = async { a.shows().also { tick() } }
                                Catalog(
                                    liveCategories = lc.await(), channels = ch.await(),
                                    movieCategories = mc.await(), movies = mv.await(),
                                    showCategories = sc.await(), shows = sh.await(),
                                )
                            }
                            merged = Catalog(
                                liveCategories = merged.liveCategories + r.liveCategories.map { it.copy(id = p(it.id), sourceId = sid) },
                                channels = merged.channels + r.channels.map { it.copy(id = p(it.id), categoryId = p(it.categoryId)) },
                                movieCategories = merged.movieCategories + r.movieCategories.map { it.copy(id = p(it.id), sourceId = sid) },
                                movies = merged.movies + r.movies.map { it.copy(id = p(it.id), categoryId = p(it.categoryId)) },
                                showCategories = merged.showCategories + r.showCategories.map { it.copy(id = p(it.id), sourceId = sid) },
                                shows = merged.shows + r.shows.map { it.copy(id = p(it.id), categoryId = p(it.categoryId)) },
                            )
                        } else if (s.type == "webdav") {
                            val (cats, mv) = WebDav.movies(http, s.server, s.username, s.password)
                            apis.remove(sid)
                            repeat(6) { tick() }
                            merged = Catalog(
                                liveCategories = merged.liveCategories, channels = merged.channels,
                                movieCategories = merged.movieCategories + cats.map { it.copy(id = p(it.id), sourceId = sid) },
                                movies = merged.movies + mv.map { it.copy(id = p(it.id), categoryId = p(it.categoryId)) },
                                showCategories = merged.showCategories, shows = merged.shows,
                            )
                        } else {
                            val req = Request.Builder().url(s.m3uUrl.trim()).header("User-Agent", USER_AGENT).build()
                            val text = http.newCall(req).execute().use { r ->
                                if (!r.isSuccessful) throw IllegalStateException("Server antwoordde met code ${r.code}")
                                r.body?.string().orEmpty()
                            }
                            val (cats, ch) = M3uParser.parse(text)
                            apis.remove(sid)
                            repeat(6) { tick() }
                            merged = Catalog(
                                liveCategories = merged.liveCategories + cats.map { it.copy(id = p(it.id), sourceId = sid) },
                                channels = merged.channels + ch.map { it.copy(id = p(it.id), categoryId = p(it.categoryId)) },
                                movieCategories = merged.movieCategories, movies = merged.movies,
                                showCategories = merged.showCategories, shows = merged.shows,
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failures += (if (list.size > 1) sourceName(sid) + ": " else "") + (e.message ?: "Onbekende fout bij het laden")
                    }
                }
            }
            catalog = merged.copy(
                movies = merged.movies.sortedByDescending { it.added },
                shows = merged.shows.sortedByDescending { it.added },
            )
            account = list.firstOrNull()?.let { accounts[it.id] }
            withContext(Dispatchers.Default) {
                uniqueMovies = dedupeMovies(catalog.movies)
                uniqueShows = dedupeShows(catalog.shows)
                movieIdx = catalog.movies.groupBy { versionKey(it.name, it.year) }
                showIdx = catalog.shows.groupBy { versionKey(it.name, null) }
                movieTitleIdx = uniqueMovies.associateBy { TitleCleaner.norm(TitleCleaner.clean(it.name).title) }
                showTitleIdx = uniqueShows.associateBy { TitleCleaner.norm(TitleCleaner.clean(it.name).title) }
            }
            if (failures.isNotEmpty()) error = failures.joinToString("; ")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Onbekende fout bij het laden"
        } finally {
            loading = false
            syncFinish(error == null)
        }
        sput("last_content", System.currentTimeMillis().toString())
        if (error == null) {
            checkExpiry()
        }
        loadTrending()
        runCatching { checkNextUps() }
    }

    /** Maximaal een paar gids-aanvragen tegelijk; anders raakt de server (en de tv) overbelast bij een lange zenderlijst. */
    private val epgGate = kotlinx.coroutines.sync.Semaphore(3)
    private val epgFailed = ConcurrentHashMap<String, Long>()

    suspend fun epg(channel: Channel, limit: Int = 3): List<EpgItem> {
        val key = channel.id + ":" + limit
        val now = System.currentTimeMillis()
        epgCache[key]?.let { (t, v) -> if (now - t < 15 * 60_000) return v }
        epgFailed[key]?.let { if (now - it < 60_000) return emptyList() }
        // Wachtende aanvragen van zenders die al uit beeld zijn gescrold worden hier geannuleerd.
        return epgGate.withPermit {
            epgCache[key]?.let { (t, v) -> if (System.currentTimeMillis() - t < 15 * 60_000) return@withPermit v }
            withContext(Dispatchers.IO) {
                try {
                    val v = apis[sourceOf(channel.id)]?.shortEpg(rawId(channel.id), limit).orEmpty()
                    if (v.isNotEmpty()) {
                        if (epgCache.size > 250) epgCache.keys.take(100).forEach { epgCache.remove(it) }
                        epgCache[key] = System.currentTimeMillis() to v
                    } else {
                        epgFailed[key] = System.currentTimeMillis()
                    }
                    v
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    epgFailed[key] = System.currentTimeMillis()
                    emptyList()
                }
            }
        }
    }

    suspend fun episodes(show: Show): List<Episode> = withContext(Dispatchers.IO) {
        val a = apis[sourceOf(show.id)] ?: throw IllegalStateException("Geen Xtream-verbinding actief")
        val sid = sourceOf(show.id)
        a.episodes(rawId(show.id)).map { it.copy(id = "$sid~${it.id}") }
    }

    // ---- TMDB ----------------------------------------------------------------------------

    fun metaKey(movie: Boolean, rawName: String): String {
        val c = TitleCleaner.clean(rawName)
        return (if (movie) "m:" else "s:") + TitleCleaner.norm(c.title) + "|" + (c.year ?: "")
    }

    /** Haalt TMDB-gegevens op voor een IPTV-titel (als er een sleutel is) en bewaart ze. */
    /** Haalt oudere opgeslagen gegevens (zonder studio-logo's) één keer opnieuw op; scores blijven behouden. */
    suspend fun upgradeMeta(movie: Boolean, rawName: String) {
        if (tmdbKey.isBlank()) return
        val key = metaKey(movie, rawName)
        val cur = metas[key] ?: return
        if ((cur.studiosV && cur.cert != null) || !upgrading.add(key)) return
        try {
            val c = TitleCleaner.clean(rawName)
            val m = Tmdb.lookup(movie, c.title, c.year) ?: return
            metas[key] = m.copy(imdbId = cur.imdbId ?: m.imdbId, imdb = cur.imdb ?: m.imdb, rt = cur.rt ?: m.rt, metascore = cur.metascore ?: m.metascore, rated = cur.rated ?: m.rated, cert = m.cert)
            withContext(Dispatchers.IO) { persistMetaCache() }
        } finally {
            upgrading.remove(key)
        }
    }
    private val upgrading = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** Wordt waar zodra alles voor de Startpagina klaar is; pas dan wordt Start getoond. */
    var startReady by mutableStateOf(false)

    /** Haalt vooraf de gegevens en het eerste achtergrondbeeld van de slide op, zodat Start in één keer compleet verschijnt. */
    suspend fun prepareStart() {
        try {
            kotlinx.coroutines.withTimeoutOrNull(8_000) {
                val first = (trendingMovies.take(3).map { true to it.name } + trendingShows.take(3).map { false to it.name })
                coroutineScope { first.map { (m, n) -> async { runCatching { ensureMeta(m, n) } } }.forEach { it.await() } }
                val img = first.firstOrNull()?.let { (m, n) -> metas[metaKey(m, n)]?.backdrop }
                if (img != null) {
                    val ctx = appContext
                    coil.Coil.imageLoader(ctx).execute(coil.request.ImageRequest.Builder(ctx).data(img).build())
                }
            }
        } finally {
            startReady = true
        }
        // De rest op de achtergrond voorladen: gegevens en posters van de eerste rijen, zodat ze er al staan als je ze ziet.
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val items = (trendingMovies.map { true to it.name } + trendingShows.map { false to it.name })
                val ctx = appContext
                val loader = coil.Coil.imageLoader(ctx)
                fun pre(url: String?) { if (url != null) loader.enqueue(coil.request.ImageRequest.Builder(ctx).data(url).build()) }
                items.forEach { (m, n) -> ensureMeta(m, n); pre(metas[metaKey(m, n)]?.poster) }
                continueWatching.toList().forEach { pre(it.image) }
                moviesUnique.take(24).forEach { pre(it.poster) }
                showsUnique.take(24).forEach { pre(it.cover) }
            }
        }
    }

    suspend fun ensureMeta(movie: Boolean, rawName: String) {
        if (tmdbKey.isBlank()) return
        val key = metaKey(movie, rawName)
        if (metas.containsKey(key) || misses.contains(key)) return
        if (!inflight.add(key)) return
        try {
            val c = TitleCleaner.clean(rawName)
            val m = Tmdb.lookup(movie, c.title, c.year)
            if (m != null) metas[key] = m else misses.add(key)
            if (++unsaved >= 25) withContext(Dispatchers.IO) { persistMetaCache() }
        } finally {
            inflight.remove(key)
        }
    }

    private suspend fun loadTrending() {
        if (tmdbKey.isBlank()) {
            trendingMovies = emptyList()
            trendingShows = emptyList()
            movieCols = emptyMap()
            showCols = emptyMap()
            return
        }
        val c = catalog
        val tm = Tmdb.trending(true)
        val ts = Tmdb.trending(false)
        withContext(Dispatchers.Default) {
            val movieIndex = c.movies.groupBy { TitleCleaner.norm(TitleCleaner.clean(it.name).title) }
            val showIndex = c.shows.groupBy { TitleCleaner.norm(TitleCleaner.clean(it.name).title) }
            trendingMovies = tm.mapNotNull { t ->
                (movieIndex[TitleCleaner.norm(t.title)] ?: movieIndex[TitleCleaner.norm(t.original)])?.firstOrNull()
            }.distinct().take(10)
            trendingShows = ts.mapNotNull { t ->
                (showIndex[TitleCleaner.norm(t.title)] ?: showIndex[TitleCleaner.norm(t.original)])?.firstOrNull()
            }.distinct().take(10)
        }
        loadCollections(c)
    }

    private suspend fun loadCollections(c: Catalog) {
        val mIdx = withContext(Dispatchers.Default) { c.movies.groupBy { TitleCleaner.norm(TitleCleaner.clean(it.name).title) } }
        val sIdx = withContext(Dispatchers.Default) { c.shows.groupBy { TitleCleaner.norm(TitleCleaner.clean(it.name).title) } }
        coroutineScope {
            val md = Collections.movies.map { s -> s to async { Tmdb.list(true, s.path, s.query, if (s.id.startsWith("g")) 2 else 3) } }
            val sd = Collections.shows.map { s -> s to async { Tmdb.list(false, s.path, s.query, if (s.id.startsWith("g")) 2 else 3) } }
            val mm = LinkedHashMap<String, List<Movie>>()
            for ((s, d) in md) {
                val items = d.await().map { t ->
                    (mIdx[TitleCleaner.norm(t.title)] ?: mIdx[TitleCleaner.norm(t.original)])?.firstOrNull()
                        ?: Movie("tmdb:${t.id}", t.title, t.poster, t.rating, "", "", 0L, t.year)
                }.distinctBy { it.id }
                if (items.count { !it.id.startsWith("tmdb:") } >= 3) mm[s.id] = items
            }
            val ss = LinkedHashMap<String, List<Show>>()
            for ((s, d) in sd) {
                val items = d.await().map { t ->
                    (sIdx[TitleCleaner.norm(t.title)] ?: sIdx[TitleCleaner.norm(t.original)])?.firstOrNull()
                        ?: Show("tmdb:${t.id}", t.title, t.poster, t.rating, "", null, 0L)
                }.distinctBy { it.id }
                if (items.count { !it.id.startsWith("tmdb:") } >= 3) ss[s.id] = items
            }
            movieCols = mm
            showCols = ss
        }
    }

    fun persistMetaCache() {
        unsaved = 0
        try {
            val found = JSONObject()
            metas.forEach { (k, v) -> found.put(k, v.toJson()) }
            val root = JSONObject().put("found", found).put("miss", JSONArray(misses.toList()))
            metaFile.writeText(root.toString())
        } catch (e: Exception) {
            // cache is een extraatje, fouten negeren
        }
    }

    private fun loadMetaCache() {
        try {
            if (!metaFile.exists()) return
            val root = JSONObject(metaFile.readText())
            val found = root.optJSONObject("found")
            found?.keys()?.forEach { k ->
                val o = found.getJSONObject(k)
                if (o.has("cast")) metas[k] = metaFromJson(o) // oudere cache zonder cast wordt opnieuw opgehaald
            }
            val miss = root.optJSONArray("miss")
            if (miss != null) for (i in 0 until miss.length()) misses.add(miss.getString(i))
        } catch (e: Exception) {
            // beschadigde cache negeren
        }
    }

    fun clearCaches() {
        metas.clear()
        misses.clear()
        continueWatching.clear()
        recentChannelIds.clear()
        prefs.edit().remove(pk("progress")).remove(pk("recent")).apply()
        try {
            metaFile.delete()
        } catch (e: Exception) {
        }
    }

    // ---- Recente zenders -----------------------------------------------------------------

    fun addRecentChannel(id: String) {
        recentChannelIds.remove(id)
        recentChannelIds.add(0, id)
        while (recentChannelIds.size > 20) recentChannelIds.removeAt(recentChannelIds.lastIndex)
        prefs.edit().putString(pk("recent"), recentChannelIds.joinToString(",")).apply()
    }

    // ---- Verder kijken -------------------------------------------------------------------

    fun saveProgress(item: PlayItem, positionMs: Long, durationMs: Long) {
        if (item.isLive || durationMs <= 0) return
        continueWatching.removeAll { it.key == item.key }
        // Bijna uit (90%) telt als bekeken: vinkje in de app en doorgeven aan gekoppelde diensten.
        if (positionMs >= durationMs * 0.9) {
            val id = item.tmdb
            if (id != null) {
                if (item.season > 0 && item.episode > 0) setWatchedEp(id, item.season, item.episode, true) else setWatchedMovie(id, true)
            }
        }
        // Aflevering uitgekeken: onthoud het, zodat de volgende aflevering in Verder kijken komt zodra die er is.
        if (item.key.startsWith("ep:") && item.season > 0 && positionMs >= durationMs * 0.9) {
            recordLastEp(item)
            CoroutineScope(Dispatchers.IO).launch { runCatching { checkNextUps() } }
        }
        // Alleen bewaren als je ver genoeg bent, maar nog niet klaar.
        if (positionMs > 15_000 && positionMs < durationMs - 30_000) {
            if (item.key.startsWith("ep:")) continueWatching.removeAll { it.title == item.title && it.key.startsWith("ep:") }
            continueWatching.add(
                0,
                WatchItem(item.key, item.title, item.subtitle, item.url, item.image, positionMs, durationMs, item.tmdb, item.season, item.episode),
            )
        }
        while (continueWatching.size > 20) continueWatching.removeAt(continueWatching.lastIndex)
        persistProgress()
    }

    // ---- Bekeken-status (vinkjes), gesynchroniseerd met Trakt/Simkl ----------------------------
    /** Sleutels: "m:<tmdb>" voor films en "e:<tmdb>:<seizoen>:<aflevering>" voor afleveringen. */
    val watched = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()

    private fun loadWatched() {
        watched.clear()
        prefs.getString(pk("watched"), "")?.split("\n")?.filter { it.isNotBlank() }?.forEach { watched[it] = true }
    }

    private fun persistWatched() {
        prefs.edit().putString(pk("watched"), watched.keys.joinToString("\n")).apply()
    }

    fun isWatchedMovie(tmdb: Int?) = tmdb != null && watched["m:$tmdb"] == true
    fun isWatchedEp(tmdb: Int?, season: Int, episode: Int) = tmdb != null && watched["e:$tmdb:$season:$episode"] == true

    /** Een serie telt als bekeken als alle afleveringen (volgens TMDB) bekeken zijn. */
    fun showWatched(meta: Meta?): Boolean {
        val total = meta?.episodes ?: return false
        if (total <= 0) return false
        val prefix = "e:${meta.tmdbId}:"
        return watched.keys.count { it.startsWith(prefix) } >= total
    }

    fun setWatchedMovie(tmdb: Int, on: Boolean) {
        if (on) watched["m:$tmdb"] = true else watched.remove("m:$tmdb")
        persistWatched()
        Sync.push(tmdb, 0, 0, on)
    }

    fun setWatchedEp(tmdb: Int, season: Int, episode: Int, on: Boolean) {
        if (on) watched["e:$tmdb:$season:$episode"] = true else watched.remove("e:$tmdb:$season:$episode")
        persistWatched()
        Sync.push(tmdb, season, episode, on)
    }

    /** Voegt bekeken items toe die van een gekoppelde dienst komen (zonder terug te sturen). */
    fun mergeWatched(keys: Collection<String>) {
        var changed = false
        keys.forEach { if (watched.put(it, true) == null) changed = true }
        if (changed) persistWatched()
    }

    fun removeProgress(key: String) {
        val title = continueWatching.firstOrNull { it.key == key }?.title
        continueWatching.removeAll { it.key == key }
        persistProgress()
        // Zelf weggehaald: de volgende aflevering komt dan niet vanzelf terug.
        if (title != null && key.startsWith("ep:")) forgetLastEp(title)
    }

    // ---- Volgende aflevering in Verder kijken ---------------------------------------------

    private fun readLastEps(): JSONArray = try { JSONArray(prefs.getString(pk("lastep"), "[]")) } catch (e: Exception) { JSONArray() }

    private fun recordLastEp(item: PlayItem) {
        val old = readLastEps()
        val arr = JSONArray()
        for (i in 0 until old.length()) old.getJSONObject(i).let { if (it.optString("title") != item.title) arr.put(it) }
        arr.put(
            JSONObject().put("title", item.title).put("tmdb", item.tmdb ?: JSONObject.NULL)
                .put("season", item.season).put("episode", item.episode).put("image", item.image ?: JSONObject.NULL),
        )
        prefs.edit().putString(pk("lastep"), arr.toString()).apply()
    }

    private fun forgetLastEp(title: String) {
        val old = readLastEps()
        val arr = JSONArray()
        for (i in 0 until old.length()) old.getJSONObject(i).let { if (it.optString("title") != title) arr.put(it) }
        prefs.edit().putString(pk("lastep"), arr.toString()).apply()
    }

    /** Waar of dit de eerste keer is dat deze titel wordt gestart (voor het leeftijdslabel in de speler); onthoudt de titel meteen. */
    fun firstStart(title: String): Boolean {
        val seen = sget("badge_seen", "").split("|").filter { it.isNotBlank() }
        if (title in seen) return false
        sput("badge_seen", (seen + title).takeLast(400).joinToString("|"))
        return true
    }

    /** De aflevering na deze in je playlist, voor "Hierna" en automatisch doorspelen. Null bij films, losse afleveringen of de laatste aflevering. */
    suspend fun nextEpisode(item: PlayItem): Episode? {
        if (item.isLive || item.season <= 0) return null
        val show = findShow(item.title, item.tmdb) ?: return null
        val eps = runCatching { episodes(show) }.getOrNull() ?: return null
        return eps.filter { it.season > item.season || (it.season == item.season && it.number > item.episode) }
            .minWithOrNull(compareBy<Episode>({ it.season }, { it.number }))
    }

    private fun findShow(title: String, tmdb: Int?): Show? = showsUnique.firstOrNull { s ->
        val m = metas[metaKey(false, s.name)]
        (tmdb != null && m?.tmdbId == tmdb) || (m?.title ?: TitleCleaner.clean(s.name).title) == title
    }

    /**
     * Zet de volgende aflevering van uitgekeken series in Verder kijken, zodra die in je playlist staat (dus op de dag dat hij er is).
     * Is de laatste aflevering uitgekeken en is er nog geen nieuwe, dan staat de serie er niet in.
     */
    suspend fun checkNextUps() {
        if (activeProfile == null) return
        val arr = readLastEps()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val title = o.optString("title")
            if (continueWatching.any { it.title == title && it.key.startsWith("ep:") }) continue
            val tmdb = if (o.isNull("tmdb")) null else o.optInt("tmdb")
            val show = findShow(title, tmdb) ?: continue
            val eps = runCatching { episodes(show) }.getOrNull() ?: continue
            val s = o.optInt("season")
            val e = o.optInt("episode")
            val next = eps.filter { it.season > s || (it.season == s && it.number > e) }.minWithOrNull(compareBy<Episode>({ it.season }, { it.number })) ?: continue
            withContext(Dispatchers.Main) {
                if (continueWatching.none { it.title == title && it.key.startsWith("ep:") }) {
                    continueWatching.add(0, WatchItem("ep:${next.id}", title, "S${next.season} · E${next.number}", next.url, o.s("image"), 0L, 1L, tmdb, next.season, next.number))
                    persistProgress()
                }
            }
        }
    }

    private fun persistProgress() {
        val arr = JSONArray()
        continueWatching.forEach { w ->
            arr.put(
                JSONObject()
                    .put("key", w.key).put("title", w.title).put("subtitle", w.subtitle)
                    .put("url", w.url).put("image", w.image ?: JSONObject.NULL)
                    .put("pos", w.positionMs).put("dur", w.durationMs)
                    .put("tmdb", w.tmdb ?: JSONObject.NULL).put("season", w.season).put("episode", w.episode),
            )
        }
        prefs.edit().putString(pk("progress"), arr.toString()).apply()
    }

    private fun loadProgress() {
        loadWatched()
        val text = prefs.getString(pk("progress"), null) ?: return
        try {
            val arr = JSONArray(text)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                continueWatching += WatchItem(
                    key = o.optString("key"),
                    title = o.optString("title"),
                    subtitle = o.optString("subtitle"),
                    url = o.optString("url"),
                    image = o.s("image"),
                    positionMs = o.optLong("pos"),
                    durationMs = o.optLong("dur"),
                    tmdb = if (o.isNull("tmdb")) null else o.optInt("tmdb"),
                    season = o.optInt("season"),
                    episode = o.optInt("episode"),
                )
            }
        } catch (e: Exception) {
            // beschadigde data negeren
        }
    }
}
