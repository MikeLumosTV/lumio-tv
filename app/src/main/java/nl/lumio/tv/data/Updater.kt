package nl.lumio.tv.data

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.lumio.tv.BuildConfig
import okhttp3.Request
import org.json.JSONObject
import java.io.File

class UpdateInfo(val code: Int, val name: String, val url: String, val notes: String, val size: Long = 0L)

/** Zoekt op GitHub (Releases) naar een nieuwere versie en installeert die. */
object Updater {
    var available by mutableStateOf<UpdateInfo?>(null)
        private set
    var dialog by mutableStateOf(false)
    var checking by mutableStateOf(false)
        private set
    var progress by mutableStateOf<Float?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    /** Versiecode die je met "Negeer" hebt weggedrukt; die update komt niet meer terug in beeld. */
    var ignoredCode by mutableStateOf(0)
        private set
    val showBadge get() = available?.let { it.code != ignoredCode } == true

    fun ignore() {
        val u = available ?: return
        ignoredCode = u.code
        Repo.sput("upd_ignored", u.code.toString())
    }

    val enabled get() = BuildConfig.UPDATE_REPO.isNotBlank()

    /** Controleert op een nieuwe versie. `userAsked`: toon ook een bericht als je al de nieuwste hebt. */
    suspend fun check(userAsked: Boolean = false) {
        if (!enabled) {
            if (userAsked) message = "Updates zijn niet ingesteld in deze build."
            return
        }
        checking = true
        if (userAsked) message = null
        try {
            val info = withContext(Dispatchers.IO) {
                val req = Request.Builder()
                    .url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "LumioTV")
                    .build()
                Repo.http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) throw IllegalStateException("GitHub antwoordde met code ${r.code}")
                    val o = JSONObject(r.body?.string().orEmpty())
                    val code = o.optString("tag_name").trim().removePrefix("v").toIntOrNull() ?: return@use null
                    val assets = o.optJSONArray("assets")
                    var url: String? = null
                    var size = 0L
                    if (assets != null) for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk", true)) { url = a.optString("browser_download_url"); size = a.optLong("size"); break }
                    }
                    if (url == null) null else UpdateInfo(code, o.optString("name").ifBlank { "Versie $code" }.removePrefix("Lumio TV "), url, o.optString("body"), size)
                }
            }
            if (info != null && info.code > BuildConfig.VERSION_CODE) {
                available = info
                ignoredCode = Repo.sget("upd_ignored", "0").toIntOrNull() ?: 0
                // Bij het opstarten alleen de melding rechtsboven; het infoscherm opent pas als je erop drukt of zelf controleert.
                if (userAsked) dialog = true
            } else {
                available = null
                if (userAsked) message = "Je hebt de nieuwste versie (${BuildConfig.VERSION_NAME})."
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (userAsked) message = "Controleren mislukt: ${e.message}"
        } finally {
            checking = false
        }
    }

    /** Downloadt de nieuwe versie en opent het installatiescherm van Android. */
    suspend fun install() {
        val info = available ?: return
        val ctx = Repo.appContext
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            message = "Sta eerst installeren toe: zet Lumio TV aan bij 'Onbekende apps installeren' en probeer het opnieuw."
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (e: Exception) { /* sommige TV's hebben dit scherm niet; de melding hierboven blijft staan */ }
            return
        }
        message = null
        progress = 0f
        try {
            val file = withContext(Dispatchers.IO) {
                val dir = File(ctx.cacheDir, "updates").also { it.mkdirs() }
                val out = File(dir, "update.apk")
                val req = Request.Builder().url(info.url).header("User-Agent", "LumioTV").build()
                Repo.http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) throw IllegalStateException("Downloaden mislukt (code ${r.code})")
                    val body = r.body ?: throw IllegalStateException("Leeg bestand")
                    val total = body.contentLength().coerceAtLeast(1L)
                    var read = 0L
                    body.byteStream().use { input ->
                        out.outputStream().use { o ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                o.write(buf, 0, n)
                                read += n
                                progress = (read.toFloat() / total).coerceIn(0f, 1f)
                            }
                        }
                    }
                }
                out
            }
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message ?: "Installeren mislukt"
        } finally {
            progress = null
        }
    }
}
