package org.ember.launcher

import android.app.SearchManager
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import org.ember.launcher.data.App
import org.ember.launcher.data.AppRepository
import org.ember.launcher.ui.EmberApp
import org.ember.launcher.ui.LauncherActions

class MainActivity : ComponentActivity(), LauncherActions {
    private lateinit var repo: AppRepository
    private var watcher: LauncherApps.Callback? = null
    private val apps = mutableStateOf<List<App>>(emptyList())
    private val pins = mutableStateOf<List<App>>(emptyList())
    private val drawerOpen = mutableStateOf(false)
    private val storeLabel = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        repo = AppRepository(this)
        resetWallpaperOnce()
        reload()
        watcher = repo.watch { reload() }
        setContent {
            EmberApp(
                apps = apps.value,
                pins = pins.value,
                storeLabel = storeLabel.value,
                drawerOpen = drawerOpen.value,
                onDrawer = { drawerOpen.value = it },
                actions = this,
            )
        }
    }

    // Pressing Home while already home closes the app list.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        drawerOpen.value = false
    }

    override fun onDestroy() {
        watcher?.let(repo::unwatch)
        super.onDestroy()
    }

    // On first start, drop any wallpaper left from an earlier system so the
    // Ember default (from the framework overlay) shows on home and lock.
    private fun resetWallpaperOnce() {
        val prefs = getSharedPreferences("ember", MODE_PRIVATE)
        if (prefs.getInt(WALLPAPER_RESET, 0) >= 1) return
        runCatching {
            WallpaperManager.getInstance(this).clear(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
        }
        prefs.edit().putInt(WALLPAPER_RESET, 1).apply()
    }

    private fun reload() {
        apps.value = repo.loadApps()
        pins.value = repo.pins(apps.value)
        storeLabel.value = repo.storeLabel()
    }

    private fun start(intent: Intent): Boolean = try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    override fun launch(app: App) {
        try {
            repo.launch(app)
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun isPinned(app: App) = repo.isPinned(app)

    override fun togglePin(app: App) {
        repo.togglePin(app)
        pins.value = repo.pins(apps.value)
    }

    override fun appInfo(app: App) = repo.openAppInfo(app)

    override fun uninstall(app: App) {
        start(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")))
    }

    override fun getApps() {
        val store = repo.storePackage()?.let { packageManager.getLaunchIntentForPackage(it) }
        if (store == null || !start(store)) start(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/")))
    }

    override fun webSearch(query: String) {
        val search = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        if (!start(search)) {
            start(Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(query))))
        }
    }

    private companion object {
        const val WALLPAPER_RESET = "wallpaper_reset"
    }
}
