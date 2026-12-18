package nl.lumio.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import nl.lumio.tv.data.PlayItem
import nl.lumio.tv.data.Repo

@Composable
fun SearchScreen() {
    var query by remember { mutableStateOf("") }
    var debounced by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(query) {
        delay(300)
        debounced = query.trim()
    }
    val c = Repo.catalog
    val movies = remember(debounced, c) {
        if (debounced.length < 2) emptyList() else c.movies.filter { it.name.contains(debounced, ignoreCase = true) }.take(30)
    }
    val shows = remember(debounced, c) {
        if (debounced.length < 2) emptyList() else c.shows.filter { it.name.contains(debounced, ignoreCase = true) }.take(30)
    }
    val channels = remember(debounced, c) {
        if (debounced.length < 2) emptyList() else c.channels.filter { it.name.contains(debounced, ignoreCase = true) }.take(30)
    }

    Column(Modifier.fillMaxSize().padding(top = 100.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
            androidx.compose.material3.OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { androidx.compose.material3.Text("Zoek films, series en zenders") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 64.dp)
                    .focusRequester(focus),
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 48.dp)) {
            if (shows.isNotEmpty()) item {
                ContentRow("Series", shows) { s -> ShowPoster(s) { Nav.open(Overlay.ShowDetail(s)) } }
            }
            if (movies.isNotEmpty()) item {
                ContentRow("Films", movies) { m -> MoviePoster(m) { Nav.open(Overlay.MovieDetail(m)) } }
            }
            if (channels.isNotEmpty()) item {
                ContentRow("Zenders", channels) { ch ->
                    PosterCard(ch.logo, ch.label) {
                        Nav.open(Overlay.Player(PlayItem("live:${ch.id}", ch.name, "Live", ch.url, ch.logo, true)))
                    }
                }
            }
        }
    }
}
