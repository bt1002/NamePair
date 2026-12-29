package com.namepair.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.namepair.app.data.NameLogic
import com.namepair.app.data.Room
import com.namepair.app.data.Store
import com.namepair.app.update.UpdateController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(store: Store, updates: UpdateController) {
    var nameA by rememberSaveable { mutableStateOf("") }
    var nameB by rememberSaveable { mutableStateOf("") }
    var middle by rememberSaveable { mutableStateOf("") }
    var last by rememberSaveable { mutableStateOf("") }
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
            UpdateBanner(updates)
            Text("Find his name together", fontFamily = Marker, style = MaterialTheme.typography.displaySmall)
            Text("Swipe on your own phones. A name you both love is a match.", Modifier.padding(top = 8.dp))
            SectionTitle("First phone")
            NameField(nameA, "Your name") { nameA = it }
            NameField(nameB, "Your partner's name") { nameB = it }
            NameField(middle, "Middle name, if you know it (optional)") { middle = it }
            NameField(last, "Baby's last name (optional)") { last = it }
            Button(
                onClick = { store.start(Room(nameA.trim(), nameB.trim(), middle.trim(), last.trim())) },
                enabled = nameA.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Text("Start swiping") }
            SectionTitle("Second phone")
            JoinForm(store)
        }
    }
}

/** Enter a code, then say which of the two people you are. */
@Composable
fun JoinForm(store: Store, onJoined: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var typed by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<Pair<String, Room>?>(null) }
    val hit = found
    if (hit == null) {
        OutlinedTextField(
            value = typed, onValueChange = { typed = it.take(20); error = null }, label = { Text("Code from the other phone") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
        )
        OutlinedButton(
            onClick = {
                val code = NameLogic.readCode(typed)
                if (code == null) error = "The code has 12 letters and numbers, like ABCD-EFGH-JKLM."
                else {
                    busy = true
                    scope.launch {
                        try {
                            val room = store.find(code)
                            if (room == null) error = "No shared list has that code." else found = code to room
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "Couldn't connect"
                        } finally {
                            busy = false
                        }
                    }
                }
            },
            enabled = typed.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) { Text(if (busy) "Connecting…" else "Join") }
        error?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error) }
    } else {
        Text("Who are you?", style = MaterialTheme.typography.titleMedium)
        // The second person is the usual one to join, so they come first.
        listOf("b" to hit.second.nameB.ifBlank { "The second person" }, "a" to hit.second.nameA.ifBlank { "The first person" }).forEach { (slot, name) ->
            Button(onClick = { store.join(hit.first, slot, hit.second); onJoined() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(name) }
        }
    }
}
