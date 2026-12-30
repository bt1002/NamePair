package com.namepair.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.namepair.app.data.AppState
import com.namepair.app.data.BabyName
import com.namepair.app.data.LOVE
import com.namepair.app.data.NameLogic
import com.namepair.app.data.Store

@Composable
fun MatchesTab(state: AppState, names: List<BabyName>, store: Store, onOpen: (BabyName) -> Unit, onConnect: () -> Unit) {
    var playing by rememberSaveable { mutableStateOf(false) }
    val matches = remember(state.a, state.b, names) { NameLogic.rankedMatches(state, names) }
    val near = remember(state.a.votes, state.b.votes, names) {
        val ids = NameLogic.nearIds(state)
        names.filter { it.id in ids }.sortedBy { it.name }
    }
    if (playing) {
        HeadToHead(state, names, store) { playing = false }
        return
    }
    val left = NameLogic.duelsLeft(state)
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (state.code == null) item(key = "connect") {
            NoteCard("Not connected yet", "Matches appear once both phones share a list.", "Connect phones", onConnect)
        } else if (matches.isEmpty()) item(key = "empty") {
            NoteCard("No matches yet", "You both see names in the same order, so matches turn up early.", null) {}
        }
        if (matches.size > 1) item(key = "play") {
            Button(onClick = { playing = true }, enabled = left > 0, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(if (left > 0) "Head to head ($left to go)" else "Head to head finished")
            }
        }
        if (matches.isNotEmpty()) item(key = "title") { SectionTitle(if (matches.size == 1) "You both love 1 name" else "You both love ${matches.size} names") }
        items(matches, key = { it.id }) { n ->
            val mine = state.mine.stars[n.id] == true
            val (won, played) = NameLogic.record(state, n.id)
            val detail = listOf(
                if (state.choices(state.other).stars[n.id] == true) "${state.personName(state.other)} starred this" else n.meaning,
                if (played > 0) "Won $won of $played" else "",
            ).filter { it.isNotEmpty() }.joinToString("\n")
            NameCard(n, state, detail, { onOpen(n) }) {
                IconToggleButton(checked = mine, onCheckedChange = { store.star(n.id, it) }) {
                    Icon(
                        Icons.Filled.Star, if (mine) "Remove star from ${n.name}" else "Star ${n.name}",
                        tint = if (mine) LoveRed else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    )
                }
            }
        }
        if (near.isNotEmpty()) {
            item(key = "near") { SectionTitle("Worth a talk") }
            items(near, key = { "near:" + it.id }) { n ->
                val lover = if (state.a.votes[n.id] == LOVE) "a" else "b"
                val other = if (lover == "a") "b" else "a"
                NameCard(n, state, "${state.personName(lover)} loves it, ${state.personName(other)} says maybe", { onOpen(n) }) {}
            }
        }
    }
}

@Composable
private fun NoteCard(title: String, text: String, action: String?, onAction: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(text)
            if (action != null) Button(onClick = onAction, modifier = Modifier.padding(top = 8.dp)) { Text(action) }
        }
    }
}

@Composable
private fun NameCard(n: BabyName, state: AppState, detail: String, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    listOf(n.name, state.middle, state.last).filter { it.isNotBlank() }.joinToString(" "),
                    fontFamily = Marker, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface,
                )
                if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodyMedium)
            }
            trailing()
        }
    }
}

/** Two matches at a time. Both people's picks count towards the ranking. */
@Composable
private fun HeadToHead(state: AppState, names: List<BabyName>, store: Store, onDone: () -> Unit) {
    var previous by remember { mutableStateOf<Pair<String, String>?>(null) }
    val pair = remember(state.a, state.b) { NameLogic.nextDuel(state) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (pair == null) {
            Text("That's every pair", fontFamily = Marker, style = MaterialTheme.typography.headlineLarge)
            Text("Your matches are ranked by both of your picks.")
        } else {
            Text("Which one?", fontFamily = Marker, style = MaterialTheme.typography.headlineLarge)
            listOf(pair.first, pair.second).forEach { id ->
                val n = names.firstOrNull { it.id == id }
                Card(
                    onClick = { store.duel(pair.first, pair.second, id); previous = pair },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                        Text(n?.name ?: id, fontFamily = Marker, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(listOf(state.middle, state.last).filter { it.isNotBlank() }.joinToString(" "), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { previous?.let { store.duel(it.first, it.second, null) }; previous = null }, enabled = previous != null) { Text("Undo") }
            TextButton(onClick = onDone) { Text("Done") }
        }
    }
}
