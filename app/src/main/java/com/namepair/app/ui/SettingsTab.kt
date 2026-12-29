package com.namepair.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.namepair.app.BuildConfig
import com.namepair.app.data.AppState
import com.namepair.app.data.NameLogic
import com.namepair.app.data.Room
import com.namepair.app.data.Store
import com.namepair.app.update.UpdateController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SettingsTab(state: AppState, store: Store, updates: UpdateController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        SectionTitle("Your partner's phone")
        val code = state.code
        if (code != null) {
            Text("Install the app on the other phone and enter this code there. Anyone with the code can see and change your list.")
            SelectionContainer { Text(NameLogic.showCode(code), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.headlineSmall) }
            Button(onClick = {
                val text = "Join our baby name list.\n1. Install the app: https://github.com/${BuildConfig.GITHUB_REPO}/releases/tag/latest\n" +
                    "2. Enter this code: ${NameLogic.showCode(code)}"
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
            }) { Text("Send invite") }
            TextButton(onClick = { confirming = true }) { Text("Disconnect this phone", color = MaterialTheme.colorScheme.error) }
        } else if (!store.canConnect) {
            Text("This build has no database yet, so swipes stay on this phone. They'll carry over once it's connected.")
        } else {
            Text("Share this phone's list, or join one started on the other phone. Your swipes so far come along.")
            Button(
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            store.createShared()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = e.message ?: "Couldn't connect"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) { Text(if (busy) "Connecting…" else "Get a code") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            JoinForm(store)
        }

        SectionTitle("Names")
        // Starts over whenever the other phone changes these, so old text can't overwrite new.
        val saved = Room(state.nameA, state.nameB, state.middle, state.last)
        var draft by remember(saved) { mutableStateOf(saved) }
        NameField(draft.nameA, "First person") { draft = draft.copy(nameA = it) }
        NameField(draft.nameB, "Second person") { draft = draft.copy(nameB = it) }
        NameField(draft.middle, "Middle name to try (optional)") { draft = draft.copy(middle = it) }
        NameField(draft.last, "Last name (optional)") { draft = draft.copy(last = it) }
        OutlinedButton(
            onClick = { store.saveNames(Room(draft.nameA.trim(), draft.nameB.trim(), draft.middle.trim(), draft.last.trim())) },
            enabled = draft != saved && draft.nameA.isNotBlank(),
        ) { Text("Save names") }

        SectionTitle("App updates")
        Text("Version ${BuildConfig.VERSION_NAME}")
        UpdateControls(updates)
        if (updates.available == null) OutlinedButton(onClick = { updates.check(quiet = false) }, modifier = Modifier.padding(top = 8.dp)) { Text("Check for updates") }

        SectionTitle("About the names")
        Text(
            "Ranks and charts come from US Social Security births through ${store.dataYear}. Meanings were written by Claude and not checked " +
                "against a reference, so look up any finalist.",
        )
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Disconnect this phone?") },
        text = { Text("Your swipes stay on this phone. The shared list keeps its copy, and you can rejoin with the code ${state.code?.let { NameLogic.showCode(it) }.orEmpty()}.") },
        confirmButton = { TextButton(onClick = { confirming = false; store.disconnect() }) { Text("Disconnect") } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
    )
}
