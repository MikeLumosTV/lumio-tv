package nl.lumio.tv.data

/** Eenvoudige M3U-parser. Alle items worden als live-kanalen behandeld. */
object M3uParser {
    private val attr = Regex("""([\w-]+)="([^"]*)"""")

    fun parse(text: String): Pair<List<Category>, List<Channel>> {
        val channels = mutableListOf<Channel>()
        var attrs: Map<String, String>? = null
        var name = ""
        var index = 0

        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF")) {
                attrs = attr.findAll(line).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                name = line.substringAfterLast(',').trim()
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                val a = attrs
                if (a != null) {
                    channels += Channel(
                        id = (index++).toString(),
                        name = name.ifBlank { a["tvg-name"].orEmpty() },
                        logo = a["tvg-logo"]?.takeIf { it.isNotBlank() },
                        categoryId = a["group-title"].orEmpty().ifBlank { "Overig" },
                        url = line,
                        epgId = a["tvg-id"]?.takeIf { it.isNotBlank() },
                    )
                    attrs = null
                }
            }
        }
        val cats = channels.map { it.categoryId }.distinct().map { Category(it, it) }
        return cats to channels
    }
}
