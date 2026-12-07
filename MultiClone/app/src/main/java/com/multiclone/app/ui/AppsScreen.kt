package com.multiclone.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(snackbar: SnackbarHostState, onDone: () -> Unit, vm: AppsViewModel = hiltViewModel()) {
    val rows by vm.visible.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Installed applications", style = MaterialTheme.typography.titleLarge)
            Text(
                "Pick apps to manage. Compatible apps can get a separate copy inside the Android work profile. Nothing is copied or modified without your confirmation.",
                style = MaterialTheme.typography.bodySmall
            )
            SearchField(query, vm::setQuery, "Search installed apps")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppFilter.entries.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { vm.setFilter(f) }, label = { Text(f.label) })
                }
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f)) {
            items(rows, key = { it.app.packageName }) { row ->
                ListItem(
                    modifier = Modifier.clickable(enabled = row.selectable) { vm.toggle(row.app.packageName) },
                    leadingContent = { AppIcon(row.app.packageName) },
                    headlineContent = { Text(row.app.name) },
                    supportingContent = { Text(if (row.added) "Already added" else compatLabel(row.compat.name)) },
                    trailingContent = {
                        Checkbox(
                            checked = row.app.packageName in selected,
                            onCheckedChange = { vm.toggle(row.app.packageName) },
                            enabled = row.selectable
                        )
                    }
                )
            }
            if (!loading && rows.isEmpty()) item { EmptyState("No applications match.") }
        }
        if (selected.isNotEmpty()) {
            Button(onClick = { vm.addSelected(onDone) }, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Add ${selected.size} selected")
            }
        }
    }
}
