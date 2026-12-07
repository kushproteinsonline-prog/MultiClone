package com.multiclone.app.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.Intent
import com.multiclone.app.di.DataModule
import com.multiclone.app.profile.OsState
import com.multiclone.app.profile.ProfileManager
import com.multiclone.app.profile.WorkProfileSetup
import com.multiclone.app.util.CompatibilityChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class DeviceApp(val packageName: String, val name: String, val isSystem: Boolean)

@Singleton
class CloneRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val appDao: AppDao,
    private val instanceDao: InstanceDao,
    private val settingsDao: SettingsDao,
    val profile: ProfileManager,
    private val recents: RecentsStore
) {
    val managedApps: Flow<List<AppEntity>> = appDao.observeAll()
    val instances: Flow<List<InstanceEntity>> = instanceDao.observeAll()
    val recentPackages: Flow<List<String>> = recents.recents
    val settings: Flow<SettingsEntity> = settingsDao.observe().map { it ?: SettingsEntity() }

    suspend fun settingsNow(): SettingsEntity = settingsDao.get() ?: SettingsEntity()
    suspend fun updateSettings(change: (SettingsEntity) -> SettingsEntity) =
        settingsDao.upsert(change(settingsNow()))

    // ---------- discovery ----------
    suspend fun scanDeviceApps(): List<DeviceApp> = withContext(Dispatchers.Default) {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0).map { ri ->
            val ai = ri.activityInfo.applicationInfo
            val system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            DeviceApp(ai.packageName, ri.loadLabel(pm).toString(), system)
        }.distinctBy { it.packageName }.sortedBy { it.name.lowercase() }
    }

    fun compat(app: DeviceApp): Compat = CompatibilityChecker.decide(
        app.packageName, ctx.packageName, profile.supportsManagedProfiles, app.isSystem
    )

    suspend fun addApps(apps: List<DeviceApp>): Int {
        var added = 0
        for (app in apps) {
            val c = compat(app)
            if (c == Compat.SELF || c == Compat.DEVICE_UNSUPPORTED) continue
            val id = appDao.insert(
                AppEntity(
                    packageName = app.packageName, appName = app.name,
                    iconReference = app.packageName, compatibilityStatus = c.name
                )
            )
            if (id != -1L) added++
        }
        return added
    }

    suspend fun removeApp(app: AppEntity) = appDao.delete(app.id)

    // ---------- instances ----------
    private suspend fun addInstance(app: AppEntity, status: String) {
        instanceDao.insert(
            InstanceEntity(
                appId = app.id,
                profileIdentifier = profile.workProfileId(),
                instanceNumber = instanceDao.maxNumber(app.id) + 1,
                createdAt = System.currentTimeMillis(),
                lastLaunchedAt = null,
                status = status
            )
        )
    }

    /** Only one work profile exists, so each app can have at most one work-profile instance. */
    suspend fun createInstance(app: AppEntity): Result<String> = runCatching {
        require(app.compatibilityStatus == Compat.SUPPORTED.name || app.compatibilityStatus == Compat.LIMITED.name) {
            "This application is not supported for instances."
        }
        check(!profile.insideWorkProfile) {
            "Create instances from MultiClone in your personal profile, not from inside the work profile."
        }
        check(profile.supportsManagedProfiles) {
            "This device does not support work profiles, so instances cannot be created."
        }
        val existing = instanceDao.all().firstOrNull { it.appId == app.id }
        when (profile.osState(app.packageName)) {
            OsState.NO_PROFILE -> error("Work profile is unavailable. Set it up from the Home screen first.")
            OsState.INSTALLED -> {
                if (existing == null) addInstance(app, InstanceStatus.CONFIRMED)
                else instanceDao.setStatus(existing.id, InstanceStatus.CONFIRMED)
                "${app.appName} is already installed in your work profile. Instance confirmed by Android."
            }
            OsState.NOT_INSTALLED -> {
                profile.requestWork(app.packageName, WorkProfileSetup.OP_INSTALL).getOrThrow()
                if (existing == null) addInstance(app, InstanceStatus.PENDING)
                else instanceDao.setStatus(existing.id, InstanceStatus.PENDING)
                "Install request sent to your work profile. It shows as Active only after Android confirms it."
            }
        }
    }

    suspend fun removeInstance(app: AppEntity, inst: InstanceEntity): Result<String> = runCatching {
        if (inst.status == InstanceStatus.CONFIRMED && !profile.insideWorkProfile) {
            profile.requestWork(app.packageName, WorkProfileSetup.OP_REMOVE).getOrThrow()
            "Confirm the uninstall dialog in your work profile. Your original app is not affected. " +
                "Once Android reports the copy gone, press Remove again to clear the record."
        } else {
            instanceDao.delete(inst.id)
            "Instance record removed. Your original app was not touched."
        }
    }

    /** Re-checks every instance with the OS. Returns names of apps whose work copy disappeared. */
    suspend fun syncInstances(): List<String> = withContext(Dispatchers.IO) {
        val gone = mutableListOf<String>()
        val allInstances = instanceDao.all()
        for (app in appDao.all()) {
            val existing = allInstances.filter { it.appId == app.id }
            when (profile.osState(app.packageName)) {
                OsState.INSTALLED ->
                    if (existing.isEmpty()) addInstance(app, InstanceStatus.CONFIRMED)
                    else existing.filter { it.status != InstanceStatus.CONFIRMED }
                        .forEach { instanceDao.setStatus(it.id, InstanceStatus.CONFIRMED) }
                OsState.NOT_INSTALLED -> existing.forEach {
                    when (it.status) {
                        InstanceStatus.CONFIRMED -> {
                            gone += app.appName
                            instanceDao.setStatus(it.id, InstanceStatus.MISSING)
                        }
                        InstanceStatus.PROFILE_UNAVAILABLE -> instanceDao.setStatus(it.id, InstanceStatus.MISSING)
                    }
                }
                OsState.NO_PROFILE -> existing.filter { it.status != InstanceStatus.PROFILE_UNAVAILABLE }
                    .forEach { instanceDao.setStatus(it.id, InstanceStatus.PROFILE_UNAVAILABLE) }
            }
        }
        gone
    }

    // ---------- launching ----------
    suspend fun launchOriginal(app: AppEntity): Result<String> = runCatching {
        check(profile.isInstalledLocally(app.packageName)) { "${app.appName} is not installed on this device." }
        profile.launchOriginal(app.packageName).getOrThrow()
        recents.push(app.packageName)
        ""
    }

    suspend fun launchInstance(app: AppEntity, inst: InstanceEntity): Result<String> = runCatching {
        when (profile.osState(app.packageName)) {
            OsState.NO_PROFILE -> {
                instanceDao.setStatus(inst.id, InstanceStatus.PROFILE_UNAVAILABLE)
                error("Work profile is unavailable.")
            }
            OsState.NOT_INSTALLED -> {
                instanceDao.setStatus(inst.id, InstanceStatus.MISSING)
                error("Android reports that ${app.appName} is not installed in the work profile.")
            }
            OsState.INSTALLED -> Unit
        }
        profile.launchWorkInstance(app.packageName).getOrThrow()
        instanceDao.setLaunched(inst.id, System.currentTimeMillis())
        recents.push(app.packageName)
        ""
    }

    // ---------- storage ----------
    fun cacheSize(): Long = ctx.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun databaseSize(): Long {
        val db = ctx.getDatabasePath(DataModule.DB_NAME)
        return listOf(db, java.io.File(db.path + "-wal"), java.io.File(db.path + "-shm"))
            .filter { it.exists() }.sumOf { it.length() }
    }

    fun clearCache() {
        ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }
}
