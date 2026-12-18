package nl.lumio.tv.data

data class Cleaned(val title: String, val year: String?)

/** Maakt van IPTV-namen zoals "NL - Titel (2023) 4K" een zoekbare titel en jaar voor TMDB. */
object TitleCleaner {
    private val prefix = Regex("""^\s*[A-Z0-9]{2,4}\s*[\-:]\s*""")
    private val pipePrefix = Regex("""^\s*[\p{L}0-9+]{1,8}\s*[|\uFF5C\u2503\u2502\u00A6]+\s*""")
    private val yearParen = Regex("""[(\[]((?:19|20)\d{2})[)\]]""")
    private val brackets = Regex("""\[[^\]]*]""")
    private val parens = Regex("""\([^)]*\)""")
    private val quality = Regex(
        """\b(8K|4320p|2160p|1080p|1080i|720p|480p|4K|2K|UHD|FHD|HD|SD|HDR10\+?|HDR|SDR|DV|DOLBY ?VISION|ATMOS|DDP5\.1|DD5\.1|DTS|10BIT|HEVC|x265|x264|H\.?265|H\.?264|AV1|REMUX|BluRay|BDRIP|WEB-DL|WEBRIP|MULTI|DUTCH|NL ?SUB|SUBBED|DUBBED|RAW)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val trailingYear = Regex("""\s((?:19|20)\d{2})\s*$""")
    private val afterPipe = Regex("""\s*[|•].*$""")
    private val spaces = Regex("""\s+""")
    private val symbols = Regex("""[\u2605\u2606\u2B50\u25CF\u25B6\u2022\u00B7_~*#\[\]{}<>]""")
    private val dashes = Regex("""\s[-\u2013\u2014]+(?=\s|$)|(?<=^|\s)[-\u2013\u2014]+\s""")

    private val cleanCache = java.util.concurrent.ConcurrentHashMap<String, Cleaned>()

    fun clean(raw: String): Cleaned = cleanCache.getOrPut(raw) { doClean(raw) }

    private fun doClean(raw: String): Cleaned {
        var s = raw.trim()
        repeat(3) { s = pipePrefix.replace(s, "") }
        s = prefix.replace(s, "")
        var year: String? = null
        yearParen.find(s)?.let {
            year = it.groupValues[1]
            s = s.replace(it.value, " ")
        }
        s = brackets.replace(s, " ")
        s = parens.replace(s, " ")
        s = afterPipe.replace(s, "")
        s = quality.replace(s, " ")
        if (year == null) {
            trailingYear.find(s)?.let {
                year = it.groupValues[1]
                s = s.removeRange(it.range)
            }
        }
        s = symbols.replace(s, " ")
        s = dashes.replace(s, " ")
        s = spaces.replace(s, " ").trim(' ', '-', '|', ':', '.', '_', '~', '\u2013', '\u2014')
        return Cleaned(s.ifBlank { raw.trim() }, year)
    }

    /** Vergelijkbare sleutel: kleine letters en cijfers, zonder leestekens. */
    fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    private val channelCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val channelTags = Regex(
        """\b(8K|4K|UHD|FHD|HD\+?|SD|RAW|HEVC|H\.?26[45]|50 ?FPS|60 ?FPS|1080p?|720p?|576p?|MULTI|VIP|BACKUP|PREMIUM)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val channelPrefix = Regex("""^\s*[A-Z0-9]{2,4}\s*[:]\s*|^\s*[A-Z]{2}\s+-\s+""")

    /** Alleen de zendernaam: zonder landcode, 4K/8K/HD-aanduidingen en losse streepjes of symbolen. */
    fun channel(raw: String): String = channelCache.getOrPut(raw) {
        var s = raw.trim()
        repeat(3) { s = pipePrefix.replace(s, "") }
        s = channelPrefix.replace(s, "")
        s = brackets.replace(s, " ")
        s = Regex("""\((?:[^)]*\b(?:HD|FHD|4K|8K|SD|RAW|HEVC)\b[^)]*)\)""", RegexOption.IGNORE_CASE).replace(s, " ")
        s = channelTags.replace(s, " ")
        s = symbols.replace(s, " ")
        s = dashes.replace(s, " ")
        s = spaces.replace(s, " ").trim(' ', '-', '|', ':', '.', '_', '~', '\u2013', '\u2014')
        s.ifBlank { raw.trim() }
    }

    /** Mapnaam zonder landcode, kwaliteit en schreeuwletters: "NL | ACTION 4K" wordt "Action". */
    private val catEmoji = Regex("""[\uD83C-\uDBFF\uDC00-\uDFFF\u2600-\u27BF\uFE0F\u200D]""")
    private val catSuper = Regex("""[\u1D00-\u1DBF\u2070-\u209F]+""")
    private val catCodeBrackets = Regex("""[\[(]\s*(?:[A-Z]{2,3}|MULTI)\s*[\])]""")
    private val catCodeLead = Regex("""^\s*(?:NL|BE|DE|FR|UK|GB|US|EN|ES|IT|TR|PT|PL|AR|RU|MULTI|VOD)\s+(?=\S)""")

    fun category(raw: String): String {
        var s = catEmoji.replace(raw.trim(), " ")
        s = catSuper.replace(s, " ")
        s = catCodeBrackets.replace(s, " ").trim()
        repeat(3) { s = pipePrefix.replace(s, "") }
        s = prefix.replace(s, "")
        s = catCodeLead.replace(s, "")
        s = channelTags.replace(s, " ")
        s = symbols.replace(s, " ")
        s = dashes.replace(s, " ")
        s = spaces.replace(s, " ").trim(' ', '-', '|', ':', '.', '_', '~', '\u2013', '\u2014')
        if (s.isBlank()) return raw.trim()
        if (s == s.uppercase() && s.any { it.isLetter() }) {
            s = s.lowercase().split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        }
        return s
    }
}
