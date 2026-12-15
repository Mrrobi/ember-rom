package org.ember.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.ember.launcher.data.App
import org.ember.launcher.data.PrivateSpace
import org.ember.launcher.theme.EmberDark
import org.ember.launcher.theme.EmberType

private sealed interface ListRow {
    data class Header(val letter: Char) : ListRow
    data class Entry(val app: App) : ListRow
    data class PrivateHeader(val locked: Boolean) : ListRow
    data object PrivateGetApps : ListRow
}

private fun matchesPrivate(q: String): Boolean =
    q.length >= 3 && "private space".contains(q, ignoreCase = true)

private fun letterOf(label: String): Char =
    label.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllAppsScreen(
    apps: List<App>,
    storeLabel: String?,
    privateSpace: PrivateSpace?,
    privateApps: List<App>,
    focusSearch: Boolean,
    onClose: () -> Unit,
    onLaunch: (App) -> Unit,
    onLongPress: (App) -> Unit,
    onGetApps: () -> Unit,
    onWebSearch: (String) -> Unit,
    onPrivateLocked: (Boolean) -> Unit,
    onPrivateSettings: () -> Unit,
    onPrivateGetApps: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
    }
    // Searching "private" lists the whole private space.
    val privateFiltered = remember(privateApps, query) {
        val q = query.trim()
        if (q.isEmpty() || matchesPrivate(q)) privateApps
        else privateApps.filter { it.label.contains(q, ignoreCase = true) }
    }
    // The private section goes last, as in Android's own launcher. While
    // searching it shows only for matching apps, or for "private" itself, which
    // is also how to reach it when it is set to hide while locked.
    val showPrivate = remember(privateSpace, privateFiltered, query) {
        val q = query.trim()
        when {
            privateSpace == null -> false
            q.isEmpty() -> !(privateSpace.locked && privateSpace.hiddenWhenLocked)
            else -> privateFiltered.isNotEmpty() || matchesPrivate(q)
        }
    }
    val rows = remember(filtered, showPrivate, privateSpace, privateFiltered, query) {
        buildList {
            var last: Char? = null
            for (app in filtered) {
                val l = letterOf(app.label)
                if (l != last) { add(ListRow.Header(l)); last = l }
                add(ListRow.Entry(app))
            }
            if (showPrivate && privateSpace != null) {
                add(ListRow.PrivateHeader(privateSpace.locked))
                privateFiltered.forEach { add(ListRow.Entry(it)) }
                if (!privateSpace.locked && (query.isBlank() || matchesPrivate(query.trim()))) add(ListRow.PrivateGetApps)
            }
        }
    }
    val letterIndex = remember(rows) {
        rows.withIndex().filter { it.value is ListRow.Header }
            .associate { (it.value as ListRow.Header).letter to it.index }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusSearch) { if (focusSearch) focus.requestFocus() }
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }

    // Pull down past the top of the list to go back home.
    val pullToClose = remember {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > 160f) { pulled = 0f; onClose() }
                } else if (consumed.y != 0f) {
                    pulled = 0f
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity { pulled = 0f; return Velocity.Zero }
        }
    }

    fun go() {
        val q = query.trim()
        if (q.isEmpty()) return
        when {
            filtered.isNotEmpty() -> onLaunch(filtered.first())
            privateFiltered.isNotEmpty() -> onLaunch(privateFiltered.first())
            else -> onWebSearch(q)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(EmberDark.ground)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .padding(horizontal = 28.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            BasicText("Apps", style = EmberType.title, modifier = Modifier.weight(1f))
            BasicText("${apps.size} installed", style = EmberType.small, modifier = Modifier.padding(bottom = 6.dp))
        }
        Spacer(Modifier.height(18.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(EmberDark.surface)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SearchIcon(EmberDark.textQuiet)
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = EmberType.body,
                cursorBrush = SolidColor(EmberDark.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { go() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) BasicText("Find an app", style = EmberType.body.copy(color = EmberDark.textQuiet))
                        inner()
                    }
                },
            )
        }
        Spacer(Modifier.height(16.dp))

        val q = query.trim()
        if (q.isEmpty() || (filtered.isEmpty() && privateFiltered.isEmpty())) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(EmberDark.accent)
                    .clickable { if (q.isEmpty()) onGetApps() else onWebSearch(q) }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                val onAccent = EmberType.body.copy(color = EmberDark.onAccent)
                if (q.isEmpty()) {
                    BasicText("Get more apps", style = onAccent.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
                    BasicText(
                        storeLabel?.let { "Opens $it" } ?: "Opens F-Droid in the browser",
                        style = onAccent.copy(fontSize = 13.sp),
                    )
                } else {
                    BasicText("Search the web", style = onAccent.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
                    BasicText("for “$q”", style = onAccent.copy(fontSize = 13.sp), maxLines = 1)
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Row(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxHeight().nestedScroll(pullToClose),
            ) {
                items(rows, key = {
                    when (it) {
                        is ListRow.Header -> "h-${it.letter}"
                        is ListRow.Entry -> it.app.key
                        is ListRow.PrivateHeader -> "private"
                        ListRow.PrivateGetApps -> "private-get-apps"
                    }
                }) { row ->
                    when (row) {
                        is ListRow.Header -> BasicText(
                            row.letter.toString(),
                            style = EmberType.label,
                            modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                        )
                        is ListRow.Entry -> BasicText(
                            row.app.label,
                            style = EmberType.appList,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onLaunch(row.app) },
                                    onLongClick = { onLongPress(row.app) },
                                )
                                .padding(vertical = 10.dp),
                        )
                        is ListRow.PrivateHeader -> PrivateHeader(
                            locked = row.locked,
                            onLocked = onPrivateLocked,
                            onSettings = onPrivateSettings,
                        )
                        ListRow.PrivateGetApps -> BasicText(
                            "+ Install apps",
                            style = EmberType.appList.copy(color = EmberDark.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onPrivateGetApps)
                                .padding(vertical = 10.dp),
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }

            if (q.isEmpty() && letterIndex.size > 1) {
                Column(
                    Modifier.width(24.dp).fillMaxHeight().padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    letterIndex.keys.forEach { letter ->
                        BasicText(
                            letter.toString(),
                            style = EmberType.label.copy(fontSize = 11.sp, color = EmberDark.textQuiet),
                            modifier = Modifier
                                .clickable { scope.launch { listState.scrollToItem(letterIndex.getValue(letter)) } }
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Top of the private section: tap to unlock; Lock and Settings once open. */
@Composable
private fun PrivateHeader(locked: Boolean, onLocked: (Boolean) -> Unit, onSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 4.dp)) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(EmberDark.line))
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(EmberDark.surface)
                .clickable(enabled = locked) { onLocked(false) }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LockIcon(if (locked) EmberDark.textSoft else EmberDark.accent, open = !locked)
            Column(Modifier.weight(1f)) {
                BasicText("Private", style = EmberType.body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
                BasicText(if (locked) "Locked. Tap to unlock" else "Open", style = EmberType.small)
            }
            if (!locked) {
                PillButton("Settings", filled = false, onClick = onSettings)
                PillButton("Lock", filled = true) { onLocked(true) }
            }
        }
    }
}

@Composable
private fun PillButton(text: String, filled: Boolean, onClick: () -> Unit) {
    BasicText(
        text,
        style = EmberType.small.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) EmberDark.onAccent else EmberDark.text,
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (filled) EmberDark.accent else EmberDark.surfaceRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun LockIcon(color: Color, open: Boolean) {
    Canvas(Modifier.size(20.dp)) {
        val s = size.width / 24f
        val stroke = Stroke(1.8f * s, cap = StrokeCap.Round)
        drawRoundRect(
            color,
            topLeft = Offset(5f * s, 11f * s),
            size = Size(14f * s, 10f * s),
            cornerRadius = CornerRadius(2.5f * s),
            style = stroke,
        )
        val shackle = Path().apply {
            moveTo(8f * s, 11f * s)
            lineTo(8f * s, 7.5f * s)
            arcTo(Rect(8f * s, 3.5f * s, 16f * s, 11.5f * s), 180f, 180f, false)
            lineTo(16f * s, if (open) 6f * s else 11f * s)
        }
        drawPath(shackle, color, style = stroke)
    }
}
