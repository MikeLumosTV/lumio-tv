package nl.lumio.tv.data

data class Cleaned(val title: String, val year: String?)

/** Maakt van IPTV-namen zoals "NL - Titel (2023) 4K" een zoekbare titel en jaar voor TMDB. */
object TitleCleaner {
    private val prefix = Regex("""^\s*[A-Z0-9]{2,4}\s*[|\-:]\s*""")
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

    fun clean(raw: String): Cleaned {
        var s = prefix.replace(raw.trim(), "")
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
}
