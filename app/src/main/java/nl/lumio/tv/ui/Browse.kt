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

@Composable
fun MoviesScreen() {
    val c = Repo.catalog
    val byCat = remember(c) { c.movies.groupBy { it.categoryId } }
    val names = remember(c) { c.movieCategories.associate { it.id to it.name } }
    if (byCat.isEmpty() && Repo.trendingMovies.isEmpty()) {
        EmptyState("Geen films gevonden. Controleer je verbinding bij Instellingen.")
        return
    }
    val rows = catPrefs("films", rememberRowDefs("films"))
    LazyColumn(Modifier.fillMaxSize().focusRequester(Nav.contentFocus).focusGroup(), contentPadding = PaddingValues(top = 100.dp, bottom = 48.dp)) {
        items(rows.filter { it.visible }, key = { it.id }) { p ->
            if (p.id == "trending") {
                if (Repo.trendingMovies.isNotEmpty()) {
                    ContentRow("Trending Films", Repo.trendingMovies.withIndex().toList(), chevron = true) { (i, m) ->
                        MoviePoster(m, rank = i + 1) { Nav.open(Overlay.MovieDetail(m)) }
                    }
                }
            } else {
                val id = p.id.removePrefix("cat:")
                val list = byCat[id]?.take(40)
                if (list != null) {
                    ContentRow(names[id] ?: id, list, chevron = true) { m ->
                        MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) }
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
    val byCat = remember(c) { c.shows.groupBy { it.categoryId } }
    val names = remember(c) { c.showCategories.associate { it.id to it.name } }
    if (byCat.isEmpty() && Repo.trendingShows.isEmpty()) {
        EmptyState("Geen series gevonden. Controleer je verbinding bij Instellingen.")
        return
    }
    val rows = catPrefs("series", rememberRowDefs("series"))
    LazyColumn(Modifier.fillMaxSize().focusRequester(Nav.contentFocus).focusGroup(), contentPadding = PaddingValues(top = 100.dp, bottom = 48.dp)) {
        items(rows.filter { it.visible }, key = { it.id }) { p ->
            if (p.id == "trending") {
                if (Repo.trendingShows.isNotEmpty()) {
                    ContentRow("Trending Series", Repo.trendingShows.withIndex().toList(), chevron = true) { (i, s) ->
                        ShowPoster(s, rank = i + 1) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
            } else {
                val id = p.id.removePrefix("cat:")
                val list = byCat[id]?.take(40)
                if (list != null) {
                    ContentRow(names[id] ?: id, list, chevron = true) { s ->
                        ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) }
                    }
                }
            }
        }
        item { ManageButton("series") }
    }
}
