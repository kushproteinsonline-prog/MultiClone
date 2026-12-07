package com.multiclone.app.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.multiclone.app.data.*
import com.multiclone.app.util.friendly
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

private val keepAlive = SharingStarted.WhileSubscribed(5_000)

@HiltViewModel
class DashboardViewModel @Inject constructor(private val repo: CloneRepository) : ViewModel() {
    val apps = repo.managedApps.stateIn(viewModelScope, keepAlive, emptyList())
    val instances = repo.instances.stateIn(viewModelScope, keepAlive, emptyList())
    val recents = repo.recentPackages.stateIn(viewModelScope, keepAlive, emptyList())

    private val _installed = MutableStateFlow(0)
    val installedCount = _installed.asStateFlow()
    private val _status = MutableStateFlow(repo.profile.status())
    val profileStatus = _status.asStateFlow()
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        _status.value = repo.profile.status()
        _installed.value = repo.scanDeviceApps().size
        repo.syncInstances()
    }

    fun notify(text: String) { if (text.isNotBlank()) _messages.tryEmit(text) }
    private fun report(r: Result<String>) = notify(r.fold({ it }, { e -> e.friendly() }))

    fun provisioningIntent() = repo.profile.provisioningIntent()

    fun onProvisionResult(code: Int) {
        notify(
            if (code == Activity.RESULT_OK) "Work profile created. Finish setup in the Work tab of your launcher."
            else "Work profile setup was cancelled or failed."
        )
        refresh()
    }

    fun launchOriginal(app: AppEntity) = viewModelScope.launch { report(repo.launchOriginal(app)) }
    fun launchInstance(app: AppEntity, inst: InstanceEntity) =
        viewModelScope.launch { report(repo.launchInstance(app, inst)) }
    fun createInstance(app: AppEntity) = viewModelScope.launch { report(repo.createInstance(app)) }
    fun removeInstance(app: AppEntity, inst: InstanceEntity) =
        viewModelScope.launch { report(repo.removeInstance(app, inst)) }
    fun removeApp(app: AppEntity) = viewModelScope.launch {
        repo.removeApp(app)
        notify("${app.appName} removed from MultiClone. The app itself was not touched.")
    }
}

enum class AppFilter(val label: String) {
    ALL("All"), SUPPORTED("Compatible"), LIMITED("Limited"), UNSUPPORTED("Unsupported")
}

data class AppRow(val app: DeviceApp, val compat: Compat, val added: Boolean) {
    val selectable get() = !added && (compat == Compat.SUPPORTED || compat == Compat.LIMITED)
}

@HiltViewModel
class AppsViewModel @Inject constructor(private val repo: CloneRepository) : ViewModel() {
    private val all = MutableStateFlow<List<DeviceApp>>(emptyList())
    private val _loading = MutableStateFlow(true)
    val loading = _loading.asStateFlow()
    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()
    private val _filter = MutableStateFlow(AppFilter.ALL)
    val filter = _filter.asStateFlow()
    private val _selected = MutableStateFlow<Set<String>>(emptySet())
    val selected = _selected.asStateFlow()
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private val managed = repo.managedApps.map { l -> l.map { it.packageName }.toSet() }

    val visible: StateFlow<List<AppRow>> = combine(all, _query, _filter, managed) { list, q, f, m ->
        list.filter { it.name.contains(q, ignoreCase = true) }
            .map { AppRow(it, repo.compat(it), it.packageName in m) }
            .filter {
                when (f) {
                    AppFilter.ALL -> true
                    AppFilter.SUPPORTED -> it.compat == Compat.SUPPORTED
                    AppFilter.LIMITED -> it.compat == Compat.LIMITED
                    AppFilter.UNSUPPORTED -> it.compat == Compat.SELF || it.compat == Compat.DEVICE_UNSUPPORTED
                }
            }
    }.stateIn(viewModelScope, keepAlive, emptyList())

    init {
        viewModelScope.launch {
            all.value = repo.scanDeviceApps()
            _loading.value = false
        }
    }

    fun setQuery(q: String) { _query.value = q }
    fun setFilter(f: AppFilter) { _filter.value = f }
    fun toggle(pkg: String) = _selected.update { if (pkg in it) it - pkg else it + pkg }

    fun addSelected(onDone: () -> Unit) = viewModelScope.launch {
        val chosen = all.value.filter { it.packageName in _selected.value }
        val n = try { repo.addApps(chosen) } catch (e: Exception) { _messages.tryEmit(e.friendly()); return@launch }
        _selected.value = emptySet()
        repo.syncInstances()
        _messages.tryEmit("Added $n application(s) to MultiClone.")
        onDone()
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repo: CloneRepository) : ViewModel() {
    val settings = repo.settings.stateIn(viewModelScope, keepAlive, SettingsEntity())
    private val _cache = MutableStateFlow(0L)
    val cacheSize = _cache.asStateFlow()
    private val _db = MutableStateFlow(0L)
    val dbSize = _db.asStateFlow()
    private val _status = MutableStateFlow(repo.profile.status())
    val profileStatus = _status.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch(Dispatchers.IO) {
        _cache.value = repo.cacheSize()
        _db.value = repo.databaseSize()
        _status.value = repo.profile.status()
    }

    fun setTheme(t: String) = viewModelScope.launch { repo.updateSettings { it.copy(theme = t) } }
    fun setNotifications(on: Boolean) =
        viewModelScope.launch { repo.updateSettings { it.copy(notificationsEnabled = on) } }

    fun clearCache() = viewModelScope.launch(Dispatchers.IO) {
        repo.clearCache()
        refresh()
    }
}
