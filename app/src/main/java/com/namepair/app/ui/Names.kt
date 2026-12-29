package com.namepair.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.namepair.app.data.AppState
import com.namepair.app.data.BabyName
import com.namepair.app.data.LOVE
import com.namepair.app.data.MAYBE
import com.namepair.app.data.NameLogic
import com.namepair.app.data.PASS
import com.namepair.app.data.Store

@Composable
fun NamesTab(
    state: AppState, names: List<BabyName>, store: Store, status: String, onStatus: (String) -> Unit,
    query: String, onQuery: (String) -> Unit, onOpen: (BabyName) -> Unit,
) {
    val votes = state.mine.votes
    val scoped = remember(names, state.filters, query) {
        names.filter { NameLogic.matchesFilters(it, state.filters) && it.name.contains(query.trim(), ignoreCase = true) }.sortedBy { it.name }
    }
    val shown = when (status) {
        "all" -> scoped
        "new" -> scoped.filter { it.id !in votes }
        else -> scoped.filter { votes[it.id] == status }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query, onValueChange = onQuery, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search names") }, leadingIcon = { Icon(Icons.Filled.Search, null) },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All", LOVE to "Love", MAYBE to "Maybe", PASS to "Pass", "new" to "Not swiped").forEach { (key, label) ->
                    val count = when (key) {
                        "all" -> scoped.size
                        "new" -> scoped.count { it.id !in votes }
                        else -> scoped.count { votes[it.id] == key }
                    }
                    FilterChip(selected = status == key, onClick = { onStatus(key) }, label = { Text("$label $count") })
                }
            }
            FilterRow(names, state.filters) { store.setFilters(it) }
        }
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 88.dp)) {
            if (shown.isEmpty()) item { Text("Nothing matches. Clear a filter or add the name yourself.", Modifier.padding(16.dp)) }
            items(shown, key = { it.id }) { n ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(n) }.heightIn(min = 44.dp).padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(n.name, style = MaterialTheme.typography.titleMedium)
                        val detail = listOf(n.origin, n.meaning).filter { it.isNotEmpty() }.joinToString(": ")
                        if (detail.isNotEmpty()) Text(
                            detail, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    votes[n.id]?.let { v ->
                        Text(
                            VOTE_LABELS.first { it.first == v }.second, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
