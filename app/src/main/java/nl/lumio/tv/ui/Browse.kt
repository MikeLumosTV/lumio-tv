package nl.lumio.tv.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.lumio.tv.data.Repo

private fun hideMissing() = !Repo.sbool("show_missing", false)

@Composable
fun MoviesScreen() {
    val c = Repo.catalog
    if (c.movies.isEmpty() && Repo.trendingMovies.isEmpty()) {
        EmptyState("Geen films gevonden. Controleer je verbinding bij Instellingen.")
        return
    }
    val rows = catPrefs("films", rememberRowDefs("films"))
    val noMissing = hideMissing()
    LazyColumn(Modifier.fillMaxSize().focusRequester(Nav.contentFocus).focusGroup(), contentPadding = PaddingValues(top = 100.dp, bottom = 48.dp)) {
        items(rows.filter { it.visible }, key = { it.id }) { p ->
            when {
                p.id == "trending" -> if (Repo.trendingMovies.isNotEmpty()) {
                    ContentRow("Trending Films", Repo.trendingMovies.withIndex().toList(), chevron = true, onMore = { Nav.open(Overlay.Collection("Trending Films", Repo.trendingMovies)) }) { (i, m) ->
                        MoviePoster(m, rank = i + 1) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
                p.id == "recent" -> ContentRow("Recent toegevoegd", Repo.moviesUnique.take(30), chevron = true, onMore = { Nav.open(Overlay.Collection("Recent toegevoegd · Films", Repo.moviesUnique.take(300))) }) { m ->
                    MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                }
                p.id.startsWith("col:") -> {
                    val id = p.id.removePrefix("col:")
                    val list = Repo.movieCols[id]?.filter { !(noMissing && it.id.startsWith("tmdb:")) }
                    if (!list.isNullOrEmpty()) {
                        val label = nl.lumio.tv.data.Collections.movies.firstOrNull { it.id == id }?.label ?: id
                        ContentRow(label, list, chevron = true, onMore = { Nav.open(Overlay.Collection(label, list)) }) { m ->
                            MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
                        }
                    }
                }
            }
        }
        item { ManageButton("films") }
    }
}

@Composable
fun ShowsScreen() {
    val c = Repo.catalog
    if (c.shows.isEmpty() && Repo.trendingShows.isEmpty()) {
        EmptyState("Geen series gevonden. Controleer je verbinding bij Instellingen.")
        return
    }
    val rows = catPrefs("series", rememberRowDefs("series"))
    val noMissing = hideMissing()
    LazyColumn(Modifier.fillMaxSize().focusRequester(Nav.contentFocus).focusGroup(), contentPadding = PaddingValues(top = 100.dp, bottom = 48.dp)) {
        items(rows.filter { it.visible }, key = { it.id }) { p ->
            when {
                p.id == "trending" -> if (Repo.trendingShows.isNotEmpty()) {
                    ContentRow("Trending Series", Repo.trendingShows.withIndex().toList(), chevron = true, onMore = { Nav.open(Overlay.Collection("Trending Series", Repo.trendingShows)) }) { (i, s) ->
                        ShowPoster(s, rank = i + 1) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
                p.id == "recent" -> ContentRow("Recent toegevoegd", Repo.showsUnique.take(30), chevron = true, onMore = { Nav.open(Overlay.Collection("Recent toegevoegd · Series", Repo.showsUnique.take(300))) }) { s ->
                    ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                }
                p.id.startsWith("col:") -> {
                    val id = p.id.removePrefix("col:")
                    val list = Repo.showCols[id]?.filter { !(noMissing && it.id.startsWith("tmdb:")) }
                    if (!list.isNullOrEmpty()) {
                        val label = nl.lumio.tv.data.Collections.shows.firstOrNull { it.id == id }?.label ?: id
                        ContentRow(label, list, chevron = true, onMore = { Nav.open(Overlay.Collection(label, list)) }) { s ->
                            ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                        }
                    }
                }
            }
        }
        item { ManageButton("series") }
    }
}
