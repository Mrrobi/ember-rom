package org.ember.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Settings

data class App(
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val private: Boolean = false,
) {
    val pkg: String get() = component.packageName
    val key: String get() = component.flattenToString() + "#" + user.hashCode()
}

/**
 * Android's private space: a separate profile whose apps only show, and only
 * run, while it is unlocked. Android 15 and later; the launcher sees it
 * through ACCESS_HIDDEN_PROFILES while it is the default home app.
 */
data class PrivateSpace(
    val user: UserHandle,
    val locked: Boolean,
    /** Settings > Private space > "Hide private space when it's locked". */
    val hiddenWhenLocked: Boolean,
)

/** Installed apps, launching them, and the apps pinned to the home screen. */
class AppRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val pm = context.packageManager
    private val userManager = context.getSystemService(UserManager::class.java)
    private val prefs = context.getSharedPreferences("ember", Context.MODE_PRIVATE)

    fun loadApps(): List<App> =
        launcherApps.getActivityList(null, Process.myUserHandle())
            .filter { it.componentName.packageName != context.packageName }
            .map { App(it.label.toString(), it.componentName, it.user) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })

    /** The private space, if one was set up in Settings. */
    fun privateSpace(): PrivateSpace? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return null
        val user = runCatching {
            launcherApps.profiles.firstOrNull {
                launcherApps.getLauncherUserInfo(it)?.userType == UserManager.USER_TYPE_PROFILE_PRIVATE
            }
        }.getOrNull() ?: return null
        val hidden = runCatching {
            Settings.Secure.getInt(context.contentResolver, HIDE_PRIVATE_SPACE, 0) == 1
        }.getOrDefault(false)
        return PrivateSpace(user, userManager.isQuietModeEnabled(user), hidden)
    }

    /** The private space's apps; none while it is locked. */
    fun privateApps(space: PrivateSpace): List<App> =
        if (space.locked) emptyList()
        else launcherApps.getActivityList(null, space.user)
            .map { App(it.label.toString(), it.componentName, it.user, private = true) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })

    /** Unlocking makes Android ask for the private space's lock first. */
    fun setPrivateLocked(space: PrivateSpace, locked: Boolean) {
        userManager.requestQuietModeEnabled(locked, space.user)
    }

    /** Settings > Security & privacy > Private space, opened for the launcher. */
    fun privateSettings(): IntentSender? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) null
        else runCatching { launcherApps.privateSpaceSettingsIntent }.getOrNull()

    /** The app store installed inside the private space, if there is one. */
    fun privateStore(space: PrivateSpace): LauncherActivityInfo? =
        STORES.firstNotNullOfOrNull { launcherApps.getActivityList(it, space.user).firstOrNull() }

    fun launch(app: App) {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }

    fun openAppInfo(app: App) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    fun watch(onChange: () -> Unit): LauncherApps.Callback {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackagesAvailable(names: Array<out String>?, user: UserHandle?, replacing: Boolean) = onChange()
            override fun onPackagesUnavailable(names: Array<out String>?, user: UserHandle?, replacing: Boolean) = onChange()
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        return callback
    }

    fun unwatch(callback: LauncherApps.Callback) = launcherApps.unregisterCallback(callback)

    /** The store to open from "Get more apps": the first one installed. */
    fun storePackage(): String? =
        STORES.firstOrNull { pm.getLaunchIntentForPackage(it) != null }

    fun pinnedPackages(): List<String> {
        val stored = prefs.getString(PINS, null)
        if (stored != null) return stored.split('\n').filter { it.isNotBlank() }
        val defaults = defaultPins()
        savePins(defaults)
        return defaults
    }

    fun pins(apps: List<App>): List<App> {
        val byPkg = apps.associateBy { it.pkg }
        return pinnedPackages().mapNotNull { byPkg[it] }
    }

    fun isPinned(app: App) = app.pkg in pinnedPackages()

    fun togglePin(app: App) {
        val now = pinnedPackages().toMutableList()
        if (!now.remove(app.pkg)) now.add(app.pkg)
        savePins(now)
    }

    private fun savePins(pkgs: List<String>) {
        prefs.edit().putString(PINS, pkgs.joinToString("\n")).apply()
    }

    /** Name of the store "Get more apps" opens, for its subtitle. */
    fun storeLabel(): String? = storePackage()?.let {
        runCatching { pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString() }.getOrNull()
    }

    /** First run: browser, camera, photos, music, store, settings, as installed. No SMS app: Wi-Fi only. */
    private fun defaultPins(): List<String> {
        fun resolve(intent: Intent): String? =
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName
                ?.takeIf { it != "android" }

        fun category(cat: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, cat)

        return listOfNotNull(
            resolve(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")).addCategory(Intent.CATEGORY_BROWSABLE)),
            resolve(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
            resolve(category(Intent.CATEGORY_APP_GALLERY)),
            resolve(category(Intent.CATEGORY_APP_MUSIC)),
            storePackage(),
            resolve(Intent(Settings.ACTION_SETTINGS)),
        ).distinct()
    }

    private companion object {
        const val PINS = "pins"
        const val HIDE_PRIVATE_SPACE = "hide_privatespace_entry_point"
        val STORES = listOf("org.fdroid.fdroid", "com.aurora.store", "com.android.vending")
    }
}
