package org.ember.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ember.launcher.data.App
import org.ember.launcher.theme.EmberDark
import org.ember.launcher.theme.EmberType

/** Long-press sheet: pin or unpin, app info, uninstall. */
@Composable
fun AppMenu(
    app: App,
    pinned: Boolean,
    canPin: Boolean,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(EmberDark.surface)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(vertical = 8.dp),
        ) {
            BasicText(
                app.label,
                style = EmberType.title.copy(fontSize = 22.sp),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
            )
            // Private space apps stay off the home screen, so they never show while locked.
            if (canPin) MenuRow(if (pinned) "Remove from home" else "Add to home") { onTogglePin(); onDismiss() }
            MenuRow("App info") { onInfo(); onDismiss() }
            MenuRow("Uninstall", danger = true) { onUninstall(); onDismiss() }
        }
    }
}

@Composable
private fun MenuRow(text: String, danger: Boolean = false, onClick: () -> Unit) {
    BasicText(
        text,
        style = EmberType.body.copy(fontSize = 17.sp, color = if (danger) EmberDark.accent else EmberDark.text),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 15.dp),
    )
}
