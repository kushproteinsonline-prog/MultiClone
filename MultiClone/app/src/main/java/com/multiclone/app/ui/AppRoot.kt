package com.multiclone.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val dash: DashboardViewModel = hiltViewModel()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val tabs = listOf(
        Tab("home", "Home", Icons.Filled.Home),
        Tab("apps", "Apps", Icons.Filled.Apps),
        Tab("instances", "Instances", Icons.Filled.Layers),
        Tab("settings", "Settings", Icons.Filled.Settings)
    )
    fun goTab(r: String) = nav.navigate(r) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    LaunchedEffect(Unit) { dash.messages.collect { snackbar.showSnackbar(it) } }
    // Re-ask Android about the work profile whenever the app comes back to the foreground.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { dash.refresh() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (route in tabs.map { it.route }) NavigationBar {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route, onClick = { goTab(t.route) },
                        icon = { Icon(t.icon, null) }, label = { Text(t.label) }
                    )
                }
            }
        }
    ) { pad ->
        NavHost(
            nav, startDestination = "home", modifier = Modifier.padding(pad),
            enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(200)) },
            popEnterTransition = { fadeIn(tween(200)) }, popExitTransition = { fadeOut(tween(200)) }
        ) {
            composable("home") { HomeScreen(dash, onAddApp = { goTab("apps") }) }
            composable("apps") { AppsScreen(snackbar, onDone = { goTab("home") }) }
            composable("instances") { InstancesScreen(dash) }
            composable("settings") { SettingsScreen(snackbar, onOpenInfo = { nav.navigate("info/$it") }) }
            composable("info/{key}") { entry ->
                InfoScreen(entry.arguments?.getString("key").orEmpty(), onBack = { nav.popBackStack() })
            }
        }
    }
}
