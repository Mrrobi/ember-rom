package org.ember.launcher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.ember.launcher.data.App
import org.ember.launcher.theme.EmberDark
import org.ember.launcher.theme.EmberType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(60_000 - value % 60_000)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    pins: List<App>,
    onLaunch: (App) -> Unit,
    onLongPress: (App) -> Unit,
    onOpenDrawer: (focusSearch: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val now by rememberNow()
    val is24 = DateFormat.is24HourFormat(context)
    val timeFmt = remember(is24) { SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE d MMM", Locale.getDefault()) }

    Column(
        Modifier
            .fillMaxSize()
            .background(EmberDark.ground)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 28.dp)
            .pointerInput(Unit) {
                var pulled = 0f
                detectVerticalDragGestures(
                    onDragStart = { pulled = 0f },
                    onDragEnd = { if (pulled < -80.dp.toPx()) onOpenDrawer(false) },
                ) { _, dy -> pulled += dy }
            },
    ) {
        Spacer(Modifier.height(48.dp))
        BasicText(timeFmt.format(Date(now)), style = EmberType.clockHome)
        Spacer(Modifier.height(4.dp))
        BasicText(dateFmt.format(Date(now)), style = EmberType.quiet)

        Spacer(Modifier.height(56.dp))
        pins.forEach { app ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { onLongPress(app) })
                    .drawBehind {
                        drawLine(
                            EmberDark.line.copy(alpha = 0.7f),
                            Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx(),
                        )
                    }
                    .padding(vertical = 13.dp),
            ) {
                BasicText(app.label, style = EmberType.pinned, maxLines = 1)
            }
        }
        if (pins.isEmpty()) {
            BasicText("Long-press an app in the list to put it here.", style = EmberType.quiet)
        }

        Spacer(Modifier.weight(1f))

        Row(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(EmberDark.surface)
                .clickable { onOpenDrawer(true) }
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SearchIcon(EmberDark.textQuiet)
            BasicText("Search apps and the web", style = EmberType.body.copy(color = EmberDark.textQuiet))
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(EmberDark.lineStrong),
            )
            Spacer(Modifier.height(6.dp))
            BasicText("Swipe up for all apps", style = EmberType.small.copy(fontSize = EmberType.small.fontSize * 0.92f))
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun SearchIcon(color: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
        val s = size.width / 24f
        drawCircle(color, radius = 6.5f * s, center = Offset(11f * s, 11f * s), style = androidx.compose.ui.graphics.drawscope.Stroke(1.8f * s))
        drawLine(color, Offset(16f * s, 16f * s), Offset(20f * s, 20f * s), 1.8f * s, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}
