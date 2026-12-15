package org.ember.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.ember.launcher.data.App
import org.ember.launcher.data.PrivateSpace

interface LauncherActions {
    fun launch(app: App)
    fun isPinned(app: App): Boolean
    fun togglePin(app: App)
    fun appInfo(app: App)
    fun uninstall(app: App)
    fun getApps()
    fun webSearch(query: String)
    fun setPrivateLocked(locked: Boolean)
    fun privateSettings()
    fun privateGetApps()
}

@Composable
fun EmberApp(
    apps: List<App>,
    pins: List<App>,
    storeLabel: String?,
    privateSpace: PrivateSpace?,
    privateApps: List<App>,
    drawerOpen: Boolean,
    onDrawer: (Boolean) -> Unit,
    actions: LauncherActions,
) {
    var focusSearch by remember { mutableStateOf(false) }
    var menuApp by remember { mutableStateOf<App?>(null) }

    BackHandler {
        when {
            menuApp != null -> menuApp = null
            drawerOpen -> onDrawer(false)
        }
    }

    Box(Modifier.fillMaxSize()) {
        HomeScreen(
            pins = pins,
            onLaunch = actions::launch,
            onLongPress = { menuApp = it },
            onOpenDrawer = { focus -> focusSearch = focus; onDrawer(true) },
        )
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically { it / 4 } + fadeIn(),
            exit = slideOutVertically { it / 4 } + fadeOut(),
        ) {
            AllAppsScreen(
                apps = apps,
                storeLabel = storeLabel,
                privateSpace = privateSpace,
                privateApps = privateApps,
                focusSearch = focusSearch,
                onClose = { onDrawer(false) },
                onLaunch = { actions.launch(it) },
                onLongPress = { menuApp = it },
                onGetApps = actions::getApps,
                onWebSearch = actions::webSearch,
                onPrivateLocked = actions::setPrivateLocked,
                onPrivateSettings = actions::privateSettings,
                onPrivateGetApps = actions::privateGetApps,
            )
        }
        menuApp?.let { app ->
            AppMenu(
                app = app,
                pinned = actions.isPinned(app),
                canPin = !app.private,
                onDismiss = { menuApp = null },
                onTogglePin = { actions.togglePin(app) },
                onInfo = { actions.appInfo(app) },
                onUninstall = { actions.uninstall(app) },
            )
        }
    }
}
