package com.namepair.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.namepair.app.data.Filters
import com.namepair.app.data.MAYBE
import com.namepair.app.data.NameLogic
import com.namepair.app.data.Store
import com.namepair.app.update.UpdateController

@Composable
fun NamePairRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { Store.get(context) }
    val state by store.state.collectAsState()
    val problem by store.problem.collectAsState()
    val updates = remember { UpdateController(context.applicationContext, scope) }
    var tab by rememberSaveable { mutableStateOf("swipe") }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }

    // Quietly look for a newer build once per launch.
    LaunchedEffect(Unit) { updates.check(quiet = true) }

    if (state.me == null) {
        SetupScreen(store, updates)
        return
    }
    BackHandler(enabled = tab != "swipe") { tab = "swipe" }

    val names = remember(state.custom) { NameLogic.allNames(store.base, state.custom) }
    val matches = remember(state.a.votes, state.b.votes) { NameLogic.matchIds(state) }
    val fresh = matches - state.seenMatches.toSet()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (tab) { "swipe" -> "NamePair"; "matches" -> "Matches"; "names" -> "All names"; "compare" -> "Compare"; else -> "Settings" },
                        fontFamily = Marker, style = MaterialTheme.typography.headlineMedium,
                    )
                },
                actions = { if (tab != "settings") IconButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, "Add a name") } },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == "swipe", onClick = { tab = "swipe" }, label = { Text("Swipe") }, icon = { Icon(Icons.Filled.Person, null) },
                )
                NavigationBarItem(
                    selected = tab == "matches", onClick = { tab = "matches" }, label = { Text("Matches") },
                    icon = {
                        BadgedBox(badge = { if (matches.isNotEmpty()) Badge { Text("${matches.size}") } }) { Icon(Icons.Filled.Favorite, null) }
                    },
                )
                NavigationBarItem(
                    selected = tab == "names", onClick = { tab = "names" }, label = { Text("Names") },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, null) },
                )
                NavigationBarItem(
                    selected = tab == "compare", onClick = { tab = "compare" }, label = { Text("Compare") },
                    icon = { Icon(Icons.Filled.CheckCircle, null) },
                )
                NavigationBarItem(
                    selected = tab == "settings", onClick = { tab = "settings" }, label = { Text("Settings") },
                    icon = { Icon(Icons.Filled.Settings, null) },
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (tab != "settings") UpdateBanner(updates)
            problem?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error) }
            when (tab) {
                "swipe" -> SwipeTab(
                    state, names, store, onOpen = { openId = it.id }, onAdd = { adding = true },
                    onMaybes = { store.setFilters(Filters()); query = ""; status = MAYBE; tab = "names" },
                )
                "matches" -> MatchesTab(state, names, store, onOpen = { openId = it.id }, onConnect = { tab = "settings" })
                "names" -> NamesTab(state, names, store, status, { status = it }, query, { query = it }) { openId = it.id }
                "compare" -> CompareTab(state, names, store.dataYear) { openId = it.id }
                else -> SettingsTab(state, store, updates)
            }
        }
    }

    names.firstOrNull { it.id == openId }?.let { n ->
        NameDetails(
            n, store.dataYear, state.mine.votes[n.id], onVote = { store.vote(n.id, it) },
            onRemove = if (n.addedBy == null) null else ({ openId = null; store.removeName(n.id) }),
            onDismiss = { openId = null },
        )
    }
    if (adding) AddNameDialog(onDismiss = { adding = false }) { name, note -> adding = false; store.addName(name, note) }

    val freshNames = names.filter { it.id in fresh }
    if (freshNames.isNotEmpty() && openId == null && !adding) AlertDialog(
        onDismissRequest = { store.markSeen(matches) },
        title = { Text(if (freshNames.size == 1) "You both love" else "${freshNames.size} new matches") },
        text = {
            Text(
                freshNames.take(8).joinToString("\n") { it.name } + if (freshNames.size > 8) "\nand ${freshNames.size - 8} more" else "",
                Modifier.padding(vertical = 8.dp), fontFamily = Marker, textAlign = TextAlign.Start,
                style = if (freshNames.size == 1) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineMedium,
            )
        },
        confirmButton = { TextButton(onClick = { store.markSeen(matches); tab = "matches" }) { Text("See matches") } },
        dismissButton = { TextButton(onClick = { store.markSeen(matches) }) { Text("Keep swiping") } },
    )
}
