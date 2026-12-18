package nl.lumio.tv.data

/** Eigen categorieën voor Films en Series, gevuld met TMDB-lijsten en gekoppeld aan je playlist. */
object Collections {
    data class Spec(val id: String, val label: String, val path: String, val query: String = "")

    private const val POP = "&sort_by=popularity.desc&vote_count.gte=250"

    val movies = listOf(
        Spec("popular", "Populaire films", "movie/popular"),
        Spec("top", "Hoogst beoordeeld", "movie/top_rated"),
        Spec("new", "Nieuw in de bioscoop", "movie/now_playing", "&region=NL"),
        Spec("g28", "Actiefilms", "discover/movie", "&with_genres=28$POP"),
        Spec("g35", "Komedies", "discover/movie", "&with_genres=35$POP"),
        Spec("g18", "Drama", "discover/movie", "&with_genres=18$POP"),
        Spec("g53", "Spannende thrillers", "discover/movie", "&with_genres=53$POP"),
        Spec("g27", "Horror", "discover/movie", "&with_genres=27$POP"),
        Spec("g878", "Sciencefiction", "discover/movie", "&with_genres=878$POP"),
        Spec("g16", "Animatie", "discover/movie", "&with_genres=16$POP"),
        Spec("g10751", "Voor het hele gezin", "discover/movie", "&with_genres=10751$POP"),
        Spec("g80", "Misdaad", "discover/movie", "&with_genres=80$POP"),
        Spec("g10749", "Romantiek", "discover/movie", "&with_genres=10749$POP"),
        Spec("g12", "Avontuur", "discover/movie", "&with_genres=12$POP"),
        Spec("g14", "Fantasy", "discover/movie", "&with_genres=14$POP"),
        Spec("g9648", "Mysterie", "discover/movie", "&with_genres=9648$POP"),
        Spec("g10752", "Oorlogsfilms", "discover/movie", "&with_genres=10752$POP"),
        Spec("g99", "Documentaires", "discover/movie", "&with_genres=99$POP"),
    )

    private const val TVPOP = "&sort_by=popularity.desc&vote_count.gte=100"

    val shows = listOf(
        Spec("popular", "Populaire series", "tv/popular"),
        Spec("top", "Hoogst beoordeeld", "tv/top_rated"),
        Spec("new", "Nu op tv", "tv/on_the_air"),
        Spec("g10759", "Actie en avontuur", "discover/tv", "&with_genres=10759$TVPOP"),
        Spec("g35", "Komedies", "discover/tv", "&with_genres=35$TVPOP"),
        Spec("g18", "Drama", "discover/tv", "&with_genres=18$TVPOP"),
        Spec("g80", "Misdaad", "discover/tv", "&with_genres=80$TVPOP"),
        Spec("g10765", "Sciencefiction en fantasy", "discover/tv", "&with_genres=10765$TVPOP"),
        Spec("g9648", "Mysterie", "discover/tv", "&with_genres=9648$TVPOP"),
        Spec("g16", "Animatie", "discover/tv", "&with_genres=16$TVPOP"),
        Spec("g10751", "Voor het hele gezin", "discover/tv", "&with_genres=10751$TVPOP"),
        Spec("g10762", "Kinderen", "discover/tv", "&with_genres=10762$TVPOP"),
        Spec("g10764", "Realityshows", "discover/tv", "&with_genres=10764$TVPOP"),
        Spec("g99", "Documentaires", "discover/tv", "&with_genres=99$TVPOP"),
    )
}
