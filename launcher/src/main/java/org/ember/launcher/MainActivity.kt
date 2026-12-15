package org.ember.launcher

import android.app.ActivityOptions
import android.app.SearchManager
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import org.ember.launcher.data.App
import org.ember.launcher.data.AppRepository
import org.ember.launcher.data.PrivateSpace
import org.ember.launcher.ui.EmberApp
import org.ember.launcher.ui.LauncherActions

class MainActivity : ComponentActivity(), LauncherActions {
    private lateinit var repo: AppRepository
    private var watcher: LauncherApps.Callback? = null
    private val apps = mutableStateOf<List<App>>(emptyList())
    private val pins = mutableStateOf<List<App>>(emptyList())
    private val drawerOpen = mutableStateOf(false)
    private val storeLabel = mutableStateOf<String?>(null)
    private val privateSpace = mutableStateOf<PrivateSpace?>(null)
    private val privateApps = mutableStateOf<List<App>>(emptyList())

    // Private space locked, unlocked, made or removed.
    private val profileReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = reloadPrivate()
    }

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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
                addAction(Intent.ACTION_PROFILE_ADDED)
                addAction(Intent.ACTION_PROFILE_REMOVED)
            }
            registerReceiver(profileReceiver, filter, RECEIVER_NOT_EXPORTED)
        }
        setContent {
            EmberApp(
                apps = apps.value,
                pins = pins.value,
                storeLabel = storeLabel.value,
                privateSpace = privateSpace.value,
                privateApps = privateApps.value,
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

    override fun onResume() {
        super.onResume()
        reloadPrivate()
    }

    override fun onDestroy() {
        watcher?.let(repo::unwatch)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            runCatching { unregisterReceiver(profileReceiver) }
        }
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
        reloadPrivate()
    }

    private fun reloadPrivate() {
        val space = repo.privateSpace()
        privateSpace.value = space
        privateApps.value = space?.let(repo::privateApps) ?: emptyList()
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
        start(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")).putExtra(Intent.EXTRA_USER, app.user))
    }

    override fun setPrivateLocked(locked: Boolean) {
        privateSpace.value?.let { repo.setPrivateLocked(it, locked) }
    }

    override fun privateSettings() {
        val sender = repo.privateSettings()
        if (sender == null) {
            Toast.makeText(this, "Private space settings are not available", Toast.LENGTH_SHORT).show()
            return
        }
        // The link is made by the system; Android 14+ only lets it open an
        // activity when the sender (us, on screen) allows that.
        val options = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA)
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
            else @Suppress("DEPRECATION") ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
        )
        runCatching { startIntentSender(sender, null, 0, 0, 0, options.toBundle()) }
    }

    override fun privateGetApps() {
        val space = privateSpace.value ?: return
        val store = repo.privateStore(space)
        if (store == null) {
            Toast.makeText(this, "No app store in the private space", Toast.LENGTH_SHORT).show()
            return
        }
        launch(App(store.label.toString(), store.componentName, store.user, private = true))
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
