package com.namepair.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.namepair.app.data.AppState
import com.namepair.app.data.BabyName
import com.namepair.app.data.CompareFilters
import com.namepair.app.data.CompareSort
import com.namepair.app.data.LOVE
import com.namepair.app.data.MAYBE
import com.namepair.app.data.NameLogic
import com.namepair.app.data.PASS
import com.namepair.app.data.Pairing
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val VOTES = listOf(LOVE, MAYBE, PASS)
private val MaybeBlue = Color(0xFF3F6BEB)
private val PassGrey = Color(0xFF8790B8)
private val VOTE_WIDTH = 76.dp

private fun voteColor(vote: String) = when (vote) { LOVE -> LoveRed; MAYBE -> MaybeBlue; else -> PassGrey }

/** Both people's swipes side by side. Only reads the list. */
@Composable
fun CompareTab(state: AppState, names: List<BabyName>, year: String, onOpen: (BabyName) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filters by remember { mutableStateOf(CompareFilters()) }
    var sort by remember { mutableStateOf(CompareSort.NAME) }
    var pairing by remember { mutableStateOf<Pairing?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val everyone = remember(state.a.votes, state.b.votes, names) { NameLogic.compare(state, names, CompareFilters(), CompareSort.NAME) }
    val scoped = remember(state.a.votes, state.b.votes, names, filters, sort) { NameLogic.compare(state, names, filters, sort) }
    val shown = if (pairing == null) scoped else scoped.filter { NameLogic.pairing(state, it.id) == pairing }
    val origins = remember(everyone) { everyone.map { NameLogic.originOf(it) }.distinct().sorted() }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val text = NameLogic.csv(state, shown, year)
            scope.launch { message = if (writeText(context, uri, text)) "Saved ${shown.size} names." else "Couldn't save the file. Try another folder." }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "totals") { Totals(state, everyone) }
        item(key = "filters") {
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
                OutlinedTextField(
                    value = filters.query, onValueChange = { filters = filters.copy(query = it) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search names or meanings") }, leadingIcon = { Icon(Icons.Filled.Search, null) },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy((-8).dp)) {
                    FilterChip(selected = pairing == null, onClick = { pairing = null }, label = { Text("All ${scoped.size}") })
                    val counts = scoped.groupingBy { NameLogic.pairing(state, it.id) }.eachCount()
                    // Empty groups are left out to keep the names near the top.
                    Pairing.entries.filter { it in counts || it == pairing }.forEach { p ->
                        FilterChip(selected = pairing == p, onClick = { pairing = p }, label = { Text("${p.label} ${counts[p] ?: 0}") })
                    }
                }
                val voteOptions = VOTES + NameLogic.NOT_SWIPED
                val voteName: (String) -> String = { NameLogic.voteLabel(it).ifEmpty { "Not swiped" } }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy((-8).dp)) {
                    FilterDropdown(state.personName("a"), voteOptions, filters.a, voteName) { filters = filters.copy(a = it) }
                    FilterDropdown(state.personName("b"), voteOptions, filters.b, voteName) { filters = filters.copy(b = it) }
                    FilterDropdown("Origin", origins, filters.origin) { filters = filters.copy(origin = it) }
                    FilterDropdown("Style", NameLogic.STYLES, filters.style) { filters = filters.copy(style = it) }
                    SortDropdown(state, sort) { sort = it }
                    if (filters != CompareFilters() || pairing != null) TextButton(onClick = { filters = CompareFilters(); pairing = null }) { Text("Clear") }
                    TextButton(
                        onClick = {
                            message = null
                            try {
                                save.launch("namepair.csv")
                            } catch (e: ActivityNotFoundException) {
                                message = "This phone has no app for saving files."
                            }
                        },
                        enabled = shown.isNotEmpty(),
                    ) { Text("Export CSV") }
                }
                message?.let { Text(it, Modifier.padding(bottom = 8.dp)) }
            }
        }
        stickyHeader(key = "header") {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (shown.size == 1) "1 name" else "${shown.size} names", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    listOf("a", "b").forEach {
                        Text(
                            state.personName(it), Modifier.width(VOTE_WIDTH), textAlign = TextAlign.Center, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                HorizontalDivider()
            }
        }
        if (shown.isEmpty()) item(key = "empty") {
            Text(if (everyone.isEmpty()) "Names show up here once either of you swipes." else "Nothing matches these filters.", Modifier.padding(16.dp))
        }
        items(shown, key = { "name:" + it.id }) { n ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(n) }.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(n.name, style = MaterialTheme.typography.titleMedium)
                    val by = n.addedBy?.let { "Added by ${state.personName(it)}" }.orEmpty()
                    val detail = listOf(by, n.origin, n.meaning).filter { it.isNotEmpty() }.joinToString(": ")
                    if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                VoteTag(state.a.votes[n.id])
                VoteTag(state.b.votes[n.id])
            }
        }
    }
}

@Composable
private fun VoteTag(vote: String?) {
    val filled = vote == LOVE || vote == MAYBE
    Text(
        NameLogic.voteLabel(vote).ifEmpty { "Not yet" },
        Modifier.width(VOTE_WIDTH).clip(RoundedCornerShape(8.dp))
            .background(if (vote == null) Color.Transparent else if (filled) voteColor(vote) else MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 4.dp),
        color = if (filled) Color.White else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
    )
}

/** One bar per person, then what the two have in common. */
@Composable
private fun Totals(state: AppState, swiped: List<BabyName>) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("a", "b").forEach { slot ->
                val votes = state.choices(slot).votes
                val counts = VOTES.map { v -> v to swiped.count { votes[it.id] == v } }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        Text(state.personName(slot), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text("${counts.sumOf { it.second }} swiped", style = MaterialTheme.typography.labelLarge)
                    }
                    Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.background.copy(alpha = 0.3f))) {
                        counts.filter { it.second > 0 }.forEach { (v, n) -> Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(voteColor(v))) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        counts.forEach { (v, n) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.width(10.dp).height(10.dp).clip(RoundedCornerShape(3.dp)).background(voteColor(v)))
                                Text("${NameLogic.voteLabel(v)} $n", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            if (state.code == null) Text("Connect both phones in Settings to see your partner's swipes here.")
            else Row(Modifier.fillMaxWidth()) {
                val kinds = swiped.map { NameLogic.pairing(state, it.id) }
                val matches = kinds.count { it == Pairing.BOTH_LOVE }
                listOf(
                    matches to if (matches == 1) "match" else "matches",
                    kinds.count { it == Pairing.NEAR } to "worth a talk",
                    kinds.count { it != Pairing.WAITING } to "swiped by both",
                ).forEach { (n, label) ->
                    Column(Modifier.weight(1f)) {
                        Text("$n", fontFamily = Marker, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SortDropdown(state: AppState, sort: CompareSort, onSort: (CompareSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun label(s: CompareSort) = when (s) {
        CompareSort.FIRST -> state.personName("a")
        CompareSort.SECOND -> state.personName("b")
        else -> s.label
    }
    Box {
        FilterChip(
            selected = sort != CompareSort.NAME, onClick = { open = true }, label = { Text("Sort: ${label(sort)}") },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            CompareSort.entries.forEach { s ->
                DropdownMenuItem(
                    text = { Text(label(s)) }, leadingIcon = { RadioButton(selected = s == sort, onClick = null) },
                    onClick = { onSort(s); open = false },
                )
            }
        }
    }
}

private suspend fun writeText(context: Context, uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
    try {
        // The first character tells Excel the file is UTF-8, so accents survive.
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(("\uFEFF" + text).toByteArray()) } != null
    } catch (e: IOException) {
        false
    } catch (e: SecurityException) {
        false
    }
}
