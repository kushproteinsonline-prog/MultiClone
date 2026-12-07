package com.multiclone.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val PRIVACY = """MultiClone Privacy Policy

What MultiClone does
MultiClone helps you keep separate copies of apps (for example two accounts) by using Android's official work-profile feature. It does not copy APK files, read other apps' data or bypass Android's sandbox.

Data stored on your device
- The apps you chose to manage (package name and display name).
- Instance records: creation time, last launch time and status.
- Your settings: theme, language and notification choice.
- A short list of recently opened apps.
All of this stays in MultiClone's private storage on your phone.

What MultiClone does not do
- It does not collect passwords, authentication tokens, messages or files.
- It does not read other apps' private data.
- It contains no ads, analytics or trackers, and has no internet permission, so it cannot send data anywhere.

Permissions
- Notifications (optional): only if you turn on status notifications.
- Package visibility: lets MultiClone see apps that have a launcher icon, to show your app list.
- Delete packages: only to ask Android to show its own uninstall dialog for a work-profile copy.

Work profile and data separation
When you set up a work profile, Android creates a separate space on your phone. Apps installed there have their own data and their own logins, separate from your personal apps. Android, not MultiClone, enforces this separation. Deleting the work profile in Android settings deletes the data of the copies inside it. Your personal apps are never changed.

Your control
You can remove apps and instances at any time, clear the cache in Settings, or uninstall MultiClone. 

Children
MultiClone does not knowingly collect information from anyone.

Changes
If this policy changes, the new version will be shown here in the app.

Contact
Add your support contact here before publishing the app."""

private const val HELP = """Help and support

How do I create an instance?
1. On the Home screen, tap "Set up work profile" and confirm in the Android screen.
2. Open Apps, select apps and tap Add.
3. On Home, open an app's menu and choose "Create instance".
4. The instance shows as Active only after Android confirms the app is installed in the work profile.

Why can't I create instances on my phone?
Some phones do not support work profiles, or a company-managed phone may block them. MultiClone shows this honestly instead of pretending.

Why can't I log in to two accounts at once in some apps?
A few apps detect work profiles or limit second copies. That is controlled by the app, not by MultiClone.

Does this touch my original app?
No. The original app and its data are never read or changed.

How do I remove an instance?
Use Delete/Remove. Android shows its own uninstall dialog inside the work profile; confirm it. Then press Remove again to clear the record.

Instance not launching?
Open the Work tab in your launcher once, start MultiClone there, then try again."""

@Composable
fun InfoScreen(key: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val (title, body) = when (key) {
        "privacy" -> "Privacy policy" to PRIVACY
        "help" -> "Help and support" to HELP
        else -> {
            val v = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1.0"
            "About MultiClone" to "MultiClone $v\n\nManage separate app instances using Android's work-profile feature.\n\nInstances are created only through supported Android APIs. Where the device or an app does not allow it, MultiClone says so."
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        Text(body, modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
