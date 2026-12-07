package com.multiclone.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.multiclone.app.profile.ProfileStatus
import com.multiclone.app.util.formatBytes
import kotlinx.coroutines.launch

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    ListItem(
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        leadingContent = { Icon(icon, null) },
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = trailing
    )
}

@Composable
fun SettingsScreen(snackbar: SnackbarHostState, onOpenInfo: (String) -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val cache by vm.cacheSize.collectAsStateWithLifecycle()
    val db by vm.dbSize.collectAsStateWithLifecycle()
    val status by vm.profileStatus.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var themeDialog by remember { mutableStateOf(false) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setNotifications(granted)
        if (!granted) scope.launch { snackbar.showSnackbar("Notification permission was denied, so notifications stay off.") }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item { Text("Settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp)) }
        item {
            SettingRow(Icons.Filled.Palette, "Theme", when (s.theme) { "light" -> "Light"; "dark" -> "Dark"; else -> "System default" }, onClick = { themeDialog = true })
        }
        item {
            SettingRow(Icons.Filled.Language, "Language", "Uses the system language. Tap to open Android's per-app language setting.", onClick = {
                if (Build.VERSION.SDK_INT >= 33) {
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                    }.onFailure { scope.launch { snackbar.showSnackbar("Could not open language settings.") } }
                } else scope.launch { snackbar.showSnackbar("On this Android version MultiClone follows the system language.") }
            })
        }
        item {
            SettingRow(Icons.Filled.Notifications, "Notifications", "Tell me if a work-profile app disappears", trailing = {
                Switch(checked = s.notificationsEnabled, onCheckedChange = { on ->
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else vm.setNotifications(on)
                })
            })
        }
        item {
            SettingRow(Icons.Filled.Layers, "Work profile", when (status) {
                ProfileStatus.ACTIVE -> "Active"
                ProfileStatus.NOT_SET_UP -> "Not set up. Use the card on the Home screen."
                ProfileStatus.UNSUPPORTED -> "Not supported on this device"
                ProfileStatus.INSIDE_WORK -> "You are inside the work profile"
            })
        }
        item { HorizontalDivider() }
        item { SettingRow(Icons.Filled.Storage, "Storage used by MultiClone", "Cache ${formatBytes(cache)} · Instance database ${formatBytes(db)}") }
        item {
            SettingRow(Icons.Filled.Delete, "Clear application cache", "Frees MultiClone's own cache only", onClick = {
                vm.clearCache()
                scope.launch { snackbar.showSnackbar("Cache cleared.") }
            })
        }
        item { HorizontalDivider() }
        item { SettingRow(Icons.Filled.Lock, "Privacy policy", onClick = { onOpenInfo("privacy") }) }
        item { SettingRow(Icons.Filled.Info, "Help and support", onClick = { onOpenInfo("help") }) }
        item { SettingRow(Icons.Filled.Info, "About MultiClone", onClick = { onOpenInfo("about") }) }
    }

    if (themeDialog) {
        AlertDialog(
            onDismissRequest = { themeDialog = false },
            title = { Text("Theme") },
            text = {
                Column {
                    listOf("system" to "System default", "light" to "Light", "dark" to "Dark").forEach { (key, label) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.setTheme(key); themeDialog = false },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = s.theme == key, onClick = { vm.setTheme(key); themeDialog = false })
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { themeDialog = false }) { Text("Close") } }
        )
    }
}
