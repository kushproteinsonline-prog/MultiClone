package com.multiclone.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.multiclone.app.data.AppEntity
import com.multiclone.app.data.InstanceEntity
import com.multiclone.app.data.InstanceStatus
import com.multiclone.app.profile.ProfileStatus

@Composable
fun HomeScreen(vm: DashboardViewModel, onAddApp: () -> Unit) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val instances by vm.instances.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    val installed by vm.installedCount.collectAsStateWithLifecycle()
    val status by vm.profileStatus.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Pair<AppEntity, InstanceEntity>?>(null) }

    val provisionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.onProvisionResult(it.resultCode)
    }

    val byApp = instances.groupBy { it.appId }
    val active = instances.count { it.status == InstanceStatus.CONFIRMED }
    val shown = apps.filter { it.appName.contains(query, ignoreCase = true) }
    val recentApps = recents.mapNotNull { p -> apps.firstOrNull { it.packageName == p } }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoBadge()
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("MultiClone", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Multiple accounts on one phone", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SearchField(query, { query = it }, "Search your applications") }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Installed apps", "$installed", Modifier.weight(1f))
                StatCard("Active instances", "$active", Modifier.weight(1f))
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            ProfileCard(status) {
                val intent = vm.provisioningIntent()
                if (intent == null) vm.notify(
                    "Android will not allow work-profile setup right now. A work profile may already exist, " +
                        "or this device is managed by an organisation."
                ) else provisionLauncher.launch(intent)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Button(onClick = onAddApp, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text("Add application")
            }
        }
        if (recentApps.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text("Recently opened", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        recentApps.forEach { app ->
                            Column(
                                Modifier.width(64.dp).clickable { vm.launchOriginal(app) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppIcon(app.packageName, 48.dp)
                                Text(app.appName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Text("Your applications", style = MaterialTheme.typography.titleMedium) }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(if (apps.isEmpty()) "No applications yet. Tap \"Add application\" to pick some." else "No match for \"$query\".")
            }
        }
        items(shown, key = { it.id }) { app ->
            AppCard(app, byApp[app.id].orEmpty(), vm) { inst -> pendingDelete = app to inst }
        }
    }

    pendingDelete?.let { (app, inst) ->
        ConfirmDialog(
            title = "Delete instance?",
            text = "This affects only the work-profile copy of ${app.appName}. Your original app and its data stay untouched.",
            confirm = "Delete", onConfirm = { vm.removeInstance(app, inst) }, onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun ProfileCard(status: ProfileStatus, onSetup: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (status) {
                ProfileStatus.UNSUPPORTED -> {
                    Text("Work profile not supported", fontWeight = FontWeight.SemiBold)
                    Text("This device does not offer Android work profiles, so instances cannot be created. You can still launch your original apps from here.", style = MaterialTheme.typography.bodySmall)
                }
                ProfileStatus.NOT_SET_UP -> {
                    Text("Set up your work profile", fontWeight = FontWeight.SemiBold)
                    Text("Instances live in an Android work profile: a separate space with its own copy of each app, its own data and its own logins. Your personal apps and data are not touched or read. Android asks you to confirm.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onSetup) { Text("Set up work profile") }
                }
                ProfileStatus.INSIDE_WORK -> {
                    Text("You are inside the work profile", fontWeight = FontWeight.SemiBold)
                    Text("This copy of MultiClone performs install/remove requests. Add apps and create instances from MultiClone in your personal profile.", style = MaterialTheme.typography.bodySmall)
                }
                ProfileStatus.ACTIVE -> {
                    Text("Work profile active", fontWeight = FontWeight.SemiBold)
                    Text("An instance is shown as Active only after Android confirms the app is installed in the work profile.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun AppCard(app: AppEntity, instances: List<InstanceEntity>, vm: DashboardViewModel, onDelete: (InstanceEntity) -> Unit) {
    val confirmed = instances.firstOrNull { it.status == InstanceStatus.CONFIRMED }
    var menu by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                AppIcon(app.packageName, 48.dp)
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Settings") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Launch original") }, onClick = { menu = false; vm.launchOriginal(app) })
                        if (confirmed != null) DropdownMenuItem(text = { Text("Launch work instance") }, onClick = { menu = false; vm.launchInstance(app, confirmed) })
                        if (instances.isEmpty()) DropdownMenuItem(text = { Text("Create instance") }, onClick = { menu = false; vm.createInstance(app) })
                        instances.forEach { inst ->
                            DropdownMenuItem(text = { Text("Delete instance #${inst.instanceNumber}") }, onClick = { menu = false; onDelete(inst) })
                        }
                        DropdownMenuItem(text = { Text("Remove from MultiClone") }, onClick = { menu = false; vm.removeApp(app) })
                    }
                }
            }
            Text(app.appName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val count = 1 + instances.count { it.status == InstanceStatus.CONFIRMED }
            Text(if (count == 1) "1 instance (original)" else "$count instances (original + work)", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { if (confirmed != null) vm.launchInstance(app, confirmed) else vm.launchOriginal(app) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.PlayArrow, null)
                Text(if (confirmed != null) "Launch work copy" else "Launch")
            }
        }
    }
}
