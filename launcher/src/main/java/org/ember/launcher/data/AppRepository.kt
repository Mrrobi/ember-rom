package org.ember.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import android.provider.Settings

data class App(val label: String, val component: ComponentName, val user: UserHandle) {
    val pkg: String get() = component.packageName
    val key: String get() = component.flattenToString()
}

/** Installed apps, launching them, and the apps pinned to the home screen. */
class AppRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val pm = context.packageManager
    private val prefs = context.getSharedPreferences("ember", Context.MODE_PRIVATE)

    fun loadApps(): List<App> =
        launcherApps.getActivityList(null, Process.myUserHandle())
            .filter { it.componentName.packageName != context.packageName }
            .map { App(it.label.toString(), it.componentName, it.user) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })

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
        listOf("org.fdroid.fdroid", "com.aurora.store", "com.android.vending")
            .firstOrNull { pm.getLaunchIntentForPackage(it) != null }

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
    }
}
