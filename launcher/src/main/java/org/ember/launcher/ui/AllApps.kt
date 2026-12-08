package org.ember.launcher.ui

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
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
import org.ember.launcher.theme.EmberDark
import org.ember.launcher.theme.EmberType

private sealed interface ListRow {
    data class Header(val letter: Char) : ListRow
    data class Entry(val app: App) : ListRow
}

private fun letterOf(label: String): Char =
    label.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllAppsScreen(
    apps: List<App>,
    storeLabel: String?,
    focusSearch: Boolean,
    onClose: () -> Unit,
    onLaunch: (App) -> Unit,
    onLongPress: (App) -> Unit,
    onGetApps: () -> Unit,
    onWebSearch: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
    }
    val rows = remember(filtered) {
        buildList {
            var last: Char? = null
            for (app in filtered) {
                val l = letterOf(app.label)
                if (l != last) { add(ListRow.Header(l)); last = l }
                add(ListRow.Entry(app))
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
        if (filtered.isNotEmpty()) onLaunch(filtered.first()) else onWebSearch(q)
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
        if (q.isEmpty() || filtered.isEmpty()) {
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
