package nl.lumio.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** Leest een WebDAV-map (bijvoorbeeld Nextcloud) en maakt van de videobestanden films. Mappen worden categorieën. */
object WebDav {
    private val VIDEO = setOf("mkv", "mp4", "m4v", "avi", "mov", "ts", "webm", "wmv")
    private const val MAX_DEPTH = 4
    private const val MAX_FILES = 4000

    private class Entry(val path: String, val folder: Boolean)

    suspend fun movies(http: OkHttpClient, server: String, user: String, pass: String): Pair<List<Category>, List<Movie>> =
        withContext(Dispatchers.IO) {
            val base = server.trim().trimEnd('/') + "/"
            val baseUri = URI(base)
            val basePath = baseUri.rawPath ?: "/"
            val movies = mutableListOf<Movie>()
            val cats = linkedMapOf<String, Category>()

            fun crawl(path: String, depth: Int, category: String) {
                if (movies.size >= MAX_FILES) return
                for (e in list(http, baseUri, path, user, pass)) {
                    if (e.folder) {
                        if (depth < MAX_DEPTH) {
                            val name = decode(e.path.trimEnd('/').substringAfterLast('/'))
                            crawl(e.path, depth + 1, if (depth == 0) name else category)
                        }
                    } else {
                        val ext = e.path.substringAfterLast('.', "").lowercase()
                        if (ext in VIDEO) {
                            val cat = category.ifBlank { "Cloud" }
                            cats.getOrPut(cat) { Category(cat, cat) }
                            val fileName = decode(e.path.substringAfterLast('/')).substringBeforeLast('.')
                            movies += Movie(
                                id = e.path.hashCode().toUInt().toString(),
                                name = fileName,
                                poster = null,
                                rating = 0.0,
                                categoryId = cat,
                                url = withCredentials(baseUri, e.path, user, pass),
                                added = movies.size.toLong(),
                                year = null,
                            )
                        }
                    }
                }
            }
            crawl(basePath, 0, "")
            cats.values.toList() to movies
        }

    private fun decode(s: String) = runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrDefault(s)

    private fun withCredentials(base: URI, path: String, user: String, pass: String): String {
        val u = URI(base.scheme, null, base.host, base.port, null, null, null).toString().trimEnd('/')
        val auth = if (user.isNotBlank()) URLEncoder.encode(user, "UTF-8").replace("+", "%20") + ":" + URLEncoder.encode(pass, "UTF-8").replace("+", "%20") + "@" else ""
        return u.replaceFirst("://", "://$auth") + path
    }

    private fun list(http: OkHttpClient, base: URI, path: String, user: String, pass: String): List<Entry> {
        val url = URI(base.scheme, null, base.host, base.port, null, null, null).toString().trimEnd('/') + path
        val body = "<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/></d:prop></d:propfind>"
            .toRequestBody("application/xml".toMediaType())
        val req = Request.Builder().url(url).method("PROPFIND", body).header("Depth", "1")
            .header("User-Agent", USER_AGENT)
            .apply { if (user.isNotBlank()) header("Authorization", Credentials.basic(user, pass)) }
            .build()
        http.newCall(req).execute().use { r ->
            if (r.code == 401) throw IllegalStateException("Inloggen mislukt: controleer je gebruikersnaam en wachtwoord.")
            if (!r.isSuccessful) throw IllegalStateException("WebDAV-server antwoordde met code ${r.code}")
            val doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                .newDocumentBuilder().parse(r.body!!.byteStream())
            val nodes = doc.getElementsByTagNameNS("*", "response")
            val self = path.trimEnd('/')
            val out = mutableListOf<Entry>()
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as Element
                val href = el.getElementsByTagNameNS("*", "href").item(0)?.textContent?.trim() ?: continue
                val p = runCatching { URI(href).rawPath }.getOrDefault(href) ?: href
                if (p.trimEnd('/') == self) continue
                val folder = el.getElementsByTagNameNS("*", "collection").length > 0
                out += Entry(p, folder)
            }
            return out
        }
    }
}
