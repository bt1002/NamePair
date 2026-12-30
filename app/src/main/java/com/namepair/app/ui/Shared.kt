package com.namepair.app.ui

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.namepair.app.data.BabyName
import com.namepair.app.data.Filters
import com.namepair.app.data.LOVE
import com.namepair.app.data.MAYBE
import com.namepair.app.data.NameLogic
import com.namepair.app.data.PASS
import com.namepair.app.update.UpdateController

val VOTE_LABELS = listOf(PASS to "Pass", MAYBE to "Maybe", LOVE to "Love")

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
fun NameField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.take(40)) }, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
    )
}

/** The drop-downs used by both the deck and the list. They wrap instead of running off screen. */
@Composable
fun FilterRow(names: List<BabyName>, filters: Filters, onChange: (Filters) -> Unit) {
    val origins = remember(names) { names.map { NameLogic.originOf(it) }.distinct().sorted() }
    val firsts = remember(names) { names.map { it.name.take(1).uppercase() }.distinct().sorted() }
    val lasts = remember(names) { names.map { it.name.takeLast(1).uppercase() }.distinct().sorted() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterDropdown("Style", NameLogic.STYLES, filters.style) { onChange(filters.copy(style = it)) }
        FilterDropdown("Origin", origins, filters.origin) { onChange(filters.copy(origin = it)) }
        FilterDropdown("Length", NameLogic.LENGTHS, filters.length) { onChange(filters.copy(length = it)) }
        FilterDropdown("Starts with", firsts, filters.first) { onChange(filters.copy(first = it)) }
        FilterDropdown("Ends with", lasts, filters.last) { onChange(filters.copy(last = it)) }
        if (filters.count > 0) TextButton(onClick = { onChange(Filters()) }) { Text("Clear") }
    }
}

/** A chip that opens a list of checkboxes. Nothing chosen means no limit. */
@Composable
fun FilterDropdown(
    label: String, options: List<String>, chosen: List<String>, show: (String) -> String = { it }, onChange: (List<String>) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = chosen.isNotEmpty(), onClick = { open = true },
            label = { Text(if (chosen.isEmpty()) label else "$label ${chosen.size}") },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 420.dp)) {
            options.forEach { option ->
                val on = option in chosen
                DropdownMenuItem(
                    text = { Text(show(option)) },
                    leadingIcon = { Checkbox(checked = on, onCheckedChange = null) },
                    onClick = { onChange(if (on) chosen - option else chosen + option) },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Show all") }, onClick = { onChange(emptyList()); open = false })
        }
    }
}

/** Bars for each decade from the 1900s, scaled to the name's own peak. */
@Composable
fun TrendChart(name: BabyName, color: Color, ink: Color, modifier: Modifier = Modifier) {
    val peak = name.rates.maxOrNull() ?: 0
    if (peak == 0) return
    val peakDecade = 1900 + name.rates.indexOf(peak) * 10
    Column(modifier.semantics { contentDescription = "Most popular in the ${peakDecade}s" }) {
        Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            name.rates.forEach { rate ->
                Box(Modifier.weight(1f).fillMaxHeight((rate.toFloat() / peak).coerceAtLeast(0.03f)).background(color))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("1900s", style = MaterialTheme.typography.labelMedium, color = ink)
            Text("Peak: ${peakDecade}s", style = MaterialTheme.typography.labelMedium, color = ink)
            Text("2020", style = MaterialTheme.typography.labelMedium, color = ink)
        }
    }
}

fun rankText(n: BabyName, year: String): String = when {
    n.addedBy != null -> ""
    n.rank == 0 -> "Not ranked in $year"
    else -> "No. ${n.rank} for US boys in $year"
}

@Composable
fun VoteChips(vote: String?, onVote: (String?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        VOTE_LABELS.forEach { (key, label) ->
            FilterChip(selected = vote == key, onClick = { onVote(if (vote == key) null else key) }, label = { Text(label) })
        }
    }
}

@Composable
fun NameDetails(n: BabyName, year: String, vote: String?, onVote: (String?) -> Unit, onRemove: (() -> Unit)?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(n.name, fontFamily = Marker, style = MaterialTheme.typography.displaySmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(listOf(n.origin, n.meaning).filter { it.isNotEmpty() }.joinToString(": ").ifEmpty { "No meaning listed yet." })
                val facts = (listOf(rankText(n, year)) + n.styles).filter { it.isNotEmpty() }
                if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                TrendChart(n, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onSurfaceVariant)
                VoteChips(vote, onVote)
                TextButton(onClick = { searchWeb(context, "${n.name} boy name meaning origin") }) { Text("Look it up online") }
                if (onRemove != null) TextButton(onClick = onRemove) {
                    Text("Remove this name for both of you", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun searchWeb(context: Context, query: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query))
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
        } catch (e: ActivityNotFoundException) {
            // No browser on this phone, so there is nothing to open.
        }
    }
}

@Composable
fun AddNameDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a name") },
        text = {
            Column {
                Text("Counts as a love from you and goes to the front of the other deck.")
                NameField(name, "Name") { name = it }
                NameField(note, "Why you like it (optional)") { note = it }
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(name, note) }, enabled = name.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun MiddleNameDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Middle name") },
        text = {
            Column {
                Text("Shows after every first name, on both phones.")
                NameField(name, "Middle name") { name = it }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim()) }, enabled = name.trim() != initial) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun UpdateControls(updates: UpdateController) {
    val progress = updates.progress
    updates.message?.let { Text(it, Modifier.padding(top = 4.dp)) }
    if (progress != null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    else if (updates.available != null) Button(onClick = { updates.install() }, modifier = Modifier.padding(top = 8.dp)) { Text("Update") }
}

@Composable
fun UpdateBanner(updates: UpdateController) {
    val info = updates.available ?: return
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Version 1.${info.versionCode} is ready", style = MaterialTheme.typography.titleMedium)
            UpdateControls(updates)
        }
    }
}
