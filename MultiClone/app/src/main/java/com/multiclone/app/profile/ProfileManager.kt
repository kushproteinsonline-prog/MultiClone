package com.multiclone.app.profile

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.app.Activity
import android.content.*
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.widget.Toast
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class ProfileStatus { UNSUPPORTED, NOT_SET_UP, ACTIVE, INSIDE_WORK }
enum class OsState { INSTALLED, NOT_INSTALLED, NO_PROFILE }

/**
 * All interaction with Android's managed-profile APIs.
 *
 * - Creating the work profile: DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE (user confirms in system UI).
 * - Checking an app inside the work profile: LauncherApps.getActivityList (asks the OS, no guessing).
 * - Installing/removing inside the work profile: only possible from the profile owner, i.e. the copy of
 *   MultiClone that lives in the work profile. The personal copy sends it a request through a
 *   cross-profile intent filter (same approach as the open-source "Shelter" app).
 */
@Singleton
class ProfileManager @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val pm = ctx.packageManager
    private val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
    private val launcherApps = ctx.getSystemService(LauncherApps::class.java)
    private val userManager = ctx.getSystemService(UserManager::class.java)
    private val admin = ComponentName(ctx, CloneAdminReceiver::class.java)

    val supportsManagedProfiles: Boolean
        get() = pm.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)

    val insideWorkProfile: Boolean
        get() = dpm.isProfileOwnerApp(ctx.packageName)

    /** The other profile in this profile group (normally the work profile). */
    fun workProfile(): UserHandle? {
        if (insideWorkProfile) return null
        return launcherApps.profiles.firstOrNull { it != Process.myUserHandle() }
    }

    fun workProfileId(): String =
        workProfile()?.let { userManager.getSerialNumberForUser(it).toString() } ?: "none"

    fun status(): ProfileStatus = when {
        insideWorkProfile -> ProfileStatus.INSIDE_WORK
        !supportsManagedProfiles -> ProfileStatus.UNSUPPORTED
        workProfile() != null -> ProfileStatus.ACTIVE
        else -> ProfileStatus.NOT_SET_UP
    }

    fun provisioningIntent(): Intent? {
        if (!supportsManagedProfiles || insideWorkProfile) return null
        if (!dpm.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)) return null
        return Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
            .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, admin)
    }

    fun isInstalledLocally(pkg: String): Boolean = try {
        pm.getPackageInfo(pkg, 0); true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** What Android itself says about this package in the work profile. */
    fun osState(pkg: String): OsState {
        if (insideWorkProfile) return if (isInstalledLocally(pkg)) OsState.INSTALLED else OsState.NOT_INSTALLED
        val wp = workProfile() ?: return OsState.NO_PROFILE
        return if (launcherApps.getActivityList(pkg, wp).isNotEmpty()) OsState.INSTALLED else OsState.NOT_INSTALLED
    }

    fun launchOriginal(pkg: String): Result<Unit> = runCatching {
        val intent = pm.getLaunchIntentForPackage(pkg)
            ?: error("This application is not installed or has no launchable screen.")
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun launchWorkInstance(pkg: String): Result<Unit> = runCatching {
        if (insideWorkProfile) {
            launchOriginal(pkg).getOrThrow()
        } else {
            val wp = workProfile() ?: error("Work profile is unavailable.")
            val activity = launcherApps.getActivityList(pkg, wp).firstOrNull()
                ?: error("This application is not installed in the work profile.")
            launcherApps.startMainActivity(activity.componentName, wp, null, null)
        }
    }

    /** Personal side -> work side request (install or remove). */
    fun requestWork(pkg: String, op: String): Result<Unit> = runCatching {
        check(!insideWorkProfile) { "Requests must be sent from the personal profile." }
        check(workProfile() != null) { "Work profile is unavailable." }
        val intent = Intent(WorkProfileSetup.ACTION)
            .putExtra(WorkProfileSetup.EXTRA_PKG, pkg)
            .putExtra(WorkProfileSetup.EXTRA_OP, op)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }
}

/** Runs inside the work profile (profile owner) to finish setup. Safe no-op elsewhere. */
object WorkProfileSetup {
    const val ACTION = "com.multiclone.app.action.WORK_REQUEST"
    const val EXTRA_PKG = "pkg"
    const val EXTRA_OP = "op"
    const val OP_INSTALL = "install"
    const val OP_REMOVE = "remove"

    fun prepare(ctx: Context) {
        val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
        if (!dpm.isProfileOwnerApp(ctx.packageName)) return
        val admin = ComponentName(ctx, CloneAdminReceiver::class.java)
        runCatching { dpm.setProfileEnabled(admin) }
        runCatching {
            val filter = IntentFilter(ACTION).apply { addCategory(Intent.CATEGORY_DEFAULT) }
            dpm.addCrossProfileIntentFilter(admin, filter, DevicePolicyManager.FLAG_PARENT_CAN_ACCESS)
        }
        runCatching {
            ctx.packageManager.setComponentEnabledSetting(
                ComponentName(ctx, InstallRequestActivity::class.java),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}

class CloneAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, CloneAdminReceiver::class.java)
        runCatching { dpm.setProfileName(admin, "MultiClone Work") }
        WorkProfileSetup.prepare(context)
    }
}

class ProvisioningModeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(
            RESULT_OK,
            Intent().putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_MODE,
                DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE
            )
        )
        finish()
    }
}

class PolicyComplianceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_OK)
        finish()
    }
}

/** Lives in the work profile. Installs an app that already exists on the personal side, or asks Android to remove it. */
class InstallRequestActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dpm = getSystemService(DevicePolicyManager::class.java)
        val pkg = intent.getStringExtra(WorkProfileSetup.EXTRA_PKG)
        if (pkg.isNullOrBlank() || !dpm.isProfileOwnerApp(packageName)) {
            finish(); return
        }
        when (intent.getStringExtra(WorkProfileSetup.EXTRA_OP)) {
            WorkProfileSetup.OP_INSTALL -> {
                val admin = ComponentName(this, CloneAdminReceiver::class.java)
                val ok = runCatching { dpm.installExistingPackage(admin, pkg) }.getOrDefault(false)
                Toast.makeText(
                    this,
                    if (ok) "Installed in work profile: $pkg" else "Android refused to install $pkg in the work profile.",
                    Toast.LENGTH_LONG
                ).show()
            }
            WorkProfileSetup.OP_REMOVE -> runCatching {
                startActivity(
                    Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
        finish()
    }
}
