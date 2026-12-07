package com.multiclone.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.multiclone.app.data.AppEntity
import com.multiclone.app.data.InstanceEntity
import com.multiclone.app.data.InstanceStatus
import com.multiclone.app.util.formatDate

@Composable
fun InstancesScreen(vm: DashboardViewModel) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val instances by vm.instances.collectAsStateWithLifecycle()
    val byId = apps.associateBy { it.id }
    var pending by remember { mutableStateOf<Pair<AppEntity, InstanceEntity>?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Instances", style = MaterialTheme.typography.titleLarge)
            Text(
                "Each instance is a separate copy inside your Android work profile. Android allows one work profile, so each app can have one instance.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (instances.isEmpty()) item { EmptyState("No instances yet. Add an app, then choose \"Create instance\" from its menu on Home.") }
        items(instances, key = { it.id }) { inst ->
            val app = byId[inst.appId]
            if (app != null) Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app.packageName, 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(app.appName, fontWeight = FontWeight.SemiBold)
                        Text("Instance #${inst.instanceNumber} · work profile", style = MaterialTheme.typography.bodySmall)
                        Text("Created: ${formatDate(inst.createdAt)}", style = MaterialTheme.typography.bodySmall)
                        Text("Last launched: ${formatDate(inst.lastLaunchedAt)}", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        StatusChip(statusLabel(inst.status), inst.status == InstanceStatus.CONFIRMED)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        FilledTonalButton(onClick = { vm.launchInstance(app, inst) }, enabled = inst.status == InstanceStatus.CONFIRMED) { Text("Launch") }
                        TextButton(onClick = { pending = app to inst }) { Text("Remove") }
                    }
                }
            }
        }
    }

    pending?.let { (app, inst) ->
        ConfirmDialog(
            title = "Remove instance?",
            text = "Only the work-profile copy of ${app.appName} is affected. Your original app and its data stay untouched.",
            confirm = "Remove", onConfirm = { vm.removeInstance(app, inst) }, onDismiss = { pending = null }
        )
    }
}
